package com.nuvio.app.features.plugins.cloudstream

import android.app.Activity
import android.content.Context
import android.os.Build
import android.util.Log
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.AcraApplication
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.extractorApis
import dalvik.system.DexClassLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.lang.reflect.Modifier
import java.security.MessageDigest
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

private const val TAG = "CS3ExtensionLoader"
private const val MAX_DEX_SIZE = 15L * 1024L * 1024L

private fun looksLikePlugin(instance: Any): Boolean {
    if (instance is BasePlugin) return true
    val clazz = instance.javaClass
    val hasLoad = try {
        clazz.getMethod("load", Context::class.java) != null
    } catch (_: NoSuchMethodException) {
        try {
            clazz.getMethod("load", Activity::class.java) != null
        } catch (_: NoSuchMethodException) {
            try {
                clazz.getMethod("load") != null
            } catch (_: NoSuchMethodException) {
                false
            }
        }
    }
    val hasRegisteredAPIs = try {
        clazz.getMethod("getRegisteredMainAPIs") != null
    } catch (_: NoSuchMethodException) {
        false
    }
    return hasLoad || hasRegisteredAPIs
}

private class ReflectivePluginWrapper(private val foreignInstance: Any) : Plugin() {
    override fun load(activity: Activity?) {
        load(activity as? Context ?: AcraApplication.context ?: return)
    }

    override fun load(context: Context) {
        val providersBefore = synchronized(APIHolder.allProviders) {
            APIHolder.allProviders.toList()
        }
        val extractorsBefore = synchronized(extractorApis) {
            extractorApis.toList()
        }

        val clazz = foreignInstance.javaClass
        try {
            val m = clazz.getMethod("load", Context::class.java)
            m.invoke(foreignInstance, context)
        } catch (e: java.lang.reflect.InvocationTargetException) {
            if (e.cause is ClassCastException) {
                try {
                    val m = clazz.getMethod("load", Activity::class.java)
                    m.invoke(foreignInstance, null)
                } catch (e2: Exception) {
                    Log.w(TAG, "ReflectivePluginWrapper load(Activity) failed: ${e2.message}")
                }
            } else {
                Log.w(TAG, "ReflectivePluginWrapper load(Context) threw: ${e.cause?.message ?: e.message}")
            }
        } catch (_: NoSuchMethodException) {
            try {
                val m = clazz.getMethod("load", Activity::class.java)
                m.invoke(foreignInstance, null)
            } catch (_: NoSuchMethodException) {
                try {
                    val m = clazz.getMethod("load")
                    m.invoke(foreignInstance)
                } catch (e: Exception) {
                    Log.w(TAG, "ReflectivePluginWrapper load() failed: ${e.message}")
                }
            } catch (e: Exception) {
                Log.w(TAG, "ReflectivePluginWrapper load(Activity) failed: ${e.message}")
            }
        } catch (e: Exception) {
            Log.w(TAG, "ReflectivePluginWrapper load failed: ${e.message}")
        }

        try {
            val getter = clazz.getMethod("getRegisteredMainAPIs")
            @Suppress("UNCHECKED_CAST")
            val apis = getter.invoke(foreignInstance) as? List<MainAPI> ?: emptyList()
            apis.forEach { registerMainAPI(it) }
        } catch (_: Exception) {
            val newProviders = synchronized(APIHolder.allProviders) {
                APIHolder.allProviders.toList()
            } - providersBefore.toSet()
            newProviders.forEach { registerMainAPI(it) }
        }

        try {
            val getter = clazz.getMethod("getRegisteredExtractorAPIs")
            @Suppress("UNCHECKED_CAST")
            val extractors = getter.invoke(foreignInstance) as? List<ExtractorApi> ?: emptyList()
            extractors.forEach { registerExtractorAPI(it) }
        } catch (_: Exception) {
            val newExtractors = synchronized(extractorApis) {
                extractorApis.toList()
            } - extractorsBefore.toSet()
            newExtractors.forEach { registerExtractorAPI(it) }
        }
    }
}

internal object CloudStreamExtensionLoader {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val apiCache = ConcurrentHashMap<String, MainAPI>()
    private val classLoaderCache = ConcurrentHashMap<String, DexClassLoader>()
    private val extractorPreloadedIds = Collections.synchronizedSet(mutableSetOf<String>())

    private fun extensionsDir(context: Context): File =
        File(context.filesDir, "cs_extensions").also { it.mkdirs() }

    private fun codeCacheDir(context: Context): File =
        File(context.codeCacheDir, "cs_dex_cache").also { it.mkdirs() }

    private fun safeFileName(scraperId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(scraperId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return digest
    }

    private fun extensionFile(context: Context, scraperId: String): File =
        File(extensionsDir(context), "${safeFileName(scraperId)}.cs3")

    fun hasExtension(scraperId: String): Boolean {
        val context = CloudStreamRuntimeHooks.requireContext() ?: return false
        val file = extensionFile(context, scraperId)
        return file.exists() && file.length() > 0L
    }

    suspend fun downloadExtension(scraperId: String, downloadUrl: String): Boolean = withContext(Dispatchers.IO) {
        val context = CloudStreamRuntimeHooks.requireContext() ?: return@withContext false
        CloudStreamRuntimeHooks.ensureCloudstreamInitialized()
        try {
            val targetFile = extensionFile(context, scraperId)
            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "NavPlay/1.0")
                .header("Cache-Control", "no-cache")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Failed to download .cs3 $scraperId: HTTP ${response.code}")
                    return@withContext false
                }

                val contentLength = response.header("Content-Length")?.toLongOrNull() ?: 0L
                if (contentLength > MAX_DEX_SIZE) {
                    Log.w(TAG, "Extension $scraperId too large: $contentLength bytes")
                    return@withContext false
                }

                val bytes = response.body?.bytes() ?: return@withContext false
                if (bytes.isEmpty() || bytes.size > MAX_DEX_SIZE) {
                    Log.w(TAG, "Extension $scraperId invalid size: ${bytes.size} bytes")
                    return@withContext false
                }

                val partialFile = File(extensionsDir(context), "${safeFileName(scraperId)}.cs3.part")
                partialFile.writeBytes(bytes)

                if (targetFile.exists()) {
                    targetFile.setWritable(true)
                    targetFile.delete()
                }
                if (!partialFile.renameTo(targetFile)) {
                    partialFile.delete()
                    Log.e(TAG, "Failed to move downloaded .cs3 for $scraperId")
                    return@withContext false
                }

                ensureDexReadOnly(targetFile)
                evictCache(scraperId)
                Log.d(TAG, "Downloaded .cs3 $scraperId (${bytes.size} bytes)")
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error downloading .cs3 $scraperId: ${e.message}", e)
            false
        }
    }

    fun getApi(scraperId: String): MainAPI? {
        return apiCache[scraperId] ?: loadExtension(scraperId).firstOrNull()
    }

    fun loadExtension(scraperId: String): List<MainAPI> {
        apiCache[scraperId]?.let { return listOf(it) }
        val context = CloudStreamRuntimeHooks.requireContext() ?: return emptyList()
        CloudStreamRuntimeHooks.ensureCloudstreamInitialized()

        val dexFile = extensionFile(context, scraperId)
        if (!dexFile.exists()) {
            Log.e(TAG, "DEX file not found for $scraperId")
            return emptyList()
        }

        ensureDexReadOnly(dexFile)

        return try {
            val classLoader = classLoaderCache.getOrPut(scraperId) {
                DexClassLoader(
                    dexFile.absolutePath,
                    codeCacheDir(context).absolutePath,
                    null,
                    context.classLoader,
                )
            }

            val plugin = findAndLoadPlugin(classLoader, dexFile)
            AcraApplication.context = context
            CloudStreamExtractorRegistry.installGlobal()

            var apis: List<MainAPI> = emptyList()
            if (plugin != null) {
                val activity = AcraApplication.getActivity()
                try {
                    plugin.load((activity as Context?) ?: context)
                } catch (e: Exception) {
                    Log.w(TAG, "plugin.load() threw: ${e.message}", e)
                } catch (e: Error) {
                    Log.w(TAG, "plugin.load() linkage error: ${e.message}", e)
                }
                CloudStreamExtractorRegistry.registerAll(plugin.registeredExtractorAPIs)
                apis = plugin.registeredMainAPIs
            }

            if (apis.isEmpty() || (plugin?.registeredExtractorAPIs?.isEmpty() != false)) {
                val fallbackApis = mutableListOf<MainAPI>()
                val fallbackExtractors = mutableListOf<ExtractorApi>()
                try {
                    @Suppress("DEPRECATION")
                    val inspectDex = dalvik.system.DexFile(dexFile)
                    val allClasses = inspectDex.entries().toList()
                    inspectDex.close()

                    val candidates = allClasses.filter { className ->
                        !className.contains('$') &&
                            !className.contains("Plugin") &&
                            !className.contains("Fragment") &&
                            className.startsWith("com.")
                    }

                    for (className in candidates) {
                        try {
                            val clazz = classLoader.loadClass(className)
                            if (apis.isEmpty() &&
                                MainAPI::class.java.isAssignableFrom(clazz) &&
                                !Modifier.isAbstract(clazz.modifiers) &&
                                !clazz.isInterface
                            ) {
                                val instance = clazz.getDeclaredConstructor().newInstance() as MainAPI
                                fallbackApis.add(instance)
                            } else if (ExtractorApi::class.java.isAssignableFrom(clazz) &&
                                !Modifier.isAbstract(clazz.modifiers)
                            ) {
                                val instance = clazz.getDeclaredConstructor().newInstance() as ExtractorApi
                                fallbackExtractors.add(instance)
                            }
                        } catch (error: Throwable) {
                            Log.d(TAG, "Skipping incompatible extension class $className: ${error.message}")
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Fallback DEX scan failed: ${e.message}")
                }

                if (fallbackApis.isNotEmpty()) apis = fallbackApis
                if (fallbackExtractors.isNotEmpty()) CloudStreamExtractorRegistry.registerAll(fallbackExtractors)
            }

            apis.forEach { api -> apiCache["$scraperId:${api.name}"] = api }
            if (apis.isNotEmpty()) {
                apiCache[scraperId] = apis.first()
            }
            apis
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to load extension $scraperId: ${e.message}", e)
            emptyList()
        }
    }

    fun ensureExtractorsLoaded(scraperId: String) {
        if (scraperId in extractorPreloadedIds) return
        val context = CloudStreamRuntimeHooks.requireContext() ?: return
        CloudStreamRuntimeHooks.ensureCloudstreamInitialized()
        extractorPreloadedIds.add(scraperId)

        val dexFile = extensionFile(context, scraperId)
        if (!dexFile.exists()) return
        ensureDexReadOnly(dexFile)
        CloudStreamExtractorRegistry.installGlobal()

        try {
            val classLoader = classLoaderCache.getOrPut(scraperId) {
                DexClassLoader(
                    dexFile.absolutePath,
                    codeCacheDir(context).absolutePath,
                    null,
                    context.classLoader,
                )
            }
            val plugin = findAndLoadPlugin(classLoader, dexFile)
            if (plugin != null) {
                val activity = AcraApplication.getActivity()
                runCatching { plugin.load((activity as Context?) ?: context) }
                if (plugin.registeredExtractorAPIs.isNotEmpty()) {
                    CloudStreamExtractorRegistry.registerAll(plugin.registeredExtractorAPIs)
                    return
                }
            }

            @Suppress("DEPRECATION")
            val inspectDex = dalvik.system.DexFile(dexFile)
            val allClasses = inspectDex.entries().toList()
            inspectDex.close()
            for (className in allClasses) {
                if (className.contains('$')) continue
                runCatching {
                    val clazz = classLoader.loadClass(className)
                    if (ExtractorApi::class.java.isAssignableFrom(clazz) && !Modifier.isAbstract(clazz.modifiers)) {
                        val instance = clazz.getDeclaredConstructor().newInstance() as ExtractorApi
                        CloudStreamExtractorRegistry.registerExtractor(instance)
                    }
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "ensureExtractorsLoaded failed for $scraperId: ${e.message}")
        }
    }

    fun evictCache(scraperId: String) {
        apiCache.keys.filter { it == scraperId || it.startsWith("$scraperId:") }.forEach { apiCache.remove(it) }
        classLoaderCache.remove(scraperId)
        extractorPreloadedIds.remove(scraperId)
    }

    private fun ensureDexReadOnly(dexFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && dexFile.canWrite()) {
            dexFile.setReadOnly()
        }
    }

    private fun findAndLoadPlugin(classLoader: DexClassLoader, cs3File: File): Plugin? {
        val pluginClassName = readPluginClassNameFromZip(cs3File)
        if (!pluginClassName.isNullOrBlank()) {
            try {
                val clazz = classLoader.loadClass(pluginClassName)
                val instance = clazz.getDeclaredConstructor().newInstance()
                if (instance is Plugin) return instance
                if (looksLikePlugin(instance)) return ReflectivePluginWrapper(instance)
            } catch (e: Throwable) {
                Log.w(TAG, "Failed to load manifest class $pluginClassName: ${e.message}")
            }
        }
        return scanForPluginClass(classLoader, cs3File)
    }

    private fun readPluginClassNameFromZip(cs3File: File): String? {
        return try {
            ZipFile(cs3File).use { zip ->
                val manifestEntry = zip.getEntry("manifest.json") ?: return null
                val json = zip.getInputStream(manifestEntry).bufferedReader().readText()
                JSONObject(json).optString("pluginClassName", "").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scanForPluginClass(classLoader: DexClassLoader, cs3File: File): Plugin? {
        try {
            @Suppress("DEPRECATION")
            val dex = dalvik.system.DexFile(cs3File)
            val entries = dex.entries()
            while (entries.hasMoreElements()) {
                val className = entries.nextElement()
                try {
                    val clazz = classLoader.loadClass(className)
                    if (clazz.isAnnotationPresent(CloudstreamPlugin::class.java)) {
                        val instance = clazz.getDeclaredConstructor().newInstance()
                        if (instance is Plugin) {
                            dex.close()
                            return instance
                        }
                        if (looksLikePlugin(instance)) {
                            dex.close()
                            return ReflectivePluginWrapper(instance)
                        }
                    }
                } catch (error: Throwable) {
                    Log.d(TAG, "Skipping CloudstreamPlugin candidate $className: ${error.message}")
                }
            }
            dex.close()
        } catch (error: Exception) {
            Log.w(TAG, "Failed scanning DEX for CloudstreamPlugin: ${error.message}")
        }
        return null
    }
}
