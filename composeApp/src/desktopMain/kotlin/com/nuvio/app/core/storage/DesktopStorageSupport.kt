package com.nuvio.app.core.storage

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap

internal object DesktopStorageSupport {
    private val locks = ConcurrentHashMap<String, Any>()

    val appDataDir: File by lazy {
        val localAppData = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("user.home")
        File(localAppData, "NavPlay").apply { mkdirs() }
    }

    val storageDir: File by lazy {
        File(appDataDir, "storage").apply { mkdirs() }
    }

    val downloadsDir: File by lazy {
        val home = System.getProperty("user.home").orEmpty().ifBlank { appDataDir.absolutePath }
        File(File(home, "Downloads"), "NavPlay").apply { mkdirs() }
    }

    private fun lockFor(name: String): Any = locks.computeIfAbsent(name) { Any() }

    private fun payloadFile(storeName: String): File {
        val safe = storeName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(storageDir, "$safe.dat")
    }

    private fun propsFile(storeName: String): File {
        val safe = storeName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(storageDir, "$safe.properties")
    }

    fun loadPayload(storeName: String): String? = synchronized(lockFor(storeName)) {
        val file = payloadFile(storeName)
        if (!file.isFile) null else runCatching { file.readText() }.getOrNull()
    }

    fun savePayload(storeName: String, payload: String?) = synchronized(lockFor(storeName)) {
        val file = payloadFile(storeName)
        if (payload == null) {
            file.delete()
            return@synchronized
        }
        val tmp = File(storageDir, "${file.name}.tmp")
        tmp.writeText(payload)
        runCatching {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.getOrElse {
            file.writeText(payload)
            tmp.delete()
        }
    }

    fun loadProperties(storeName: String): Properties = synchronized(lockFor(storeName)) {
        val props = Properties()
        val file = propsFile(storeName)
        if (file.isFile) {
            runCatching { file.inputStream().use { props.load(it) } }
        }
        props
    }

    fun updateProperties(storeName: String, block: (Properties) -> Unit) = synchronized(lockFor(storeName)) {
        val props = loadProperties(storeName)
        block(props)
        val file = propsFile(storeName)
        val tmp = File(storageDir, "${file.name}.tmp")
        tmp.outputStream().use { props.store(it, null) }
        runCatching {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.getOrElse {
            file.outputStream().use { props.store(it, null) }
            tmp.delete()
        }
    }

    fun getString(storeName: String, key: String): String? =
        loadProperties(storeName).getProperty(key)

    fun putString(storeName: String, key: String, value: String?) {
        updateProperties(storeName) { props ->
            if (value == null) props.remove(key) else props.setProperty(key, value)
        }
    }

    fun getBoolean(storeName: String, key: String, default: Boolean = false): Boolean =
        loadProperties(storeName).getProperty(key)?.toBooleanStrictOrNull() ?: default

    fun putBoolean(storeName: String, key: String, value: Boolean) {
        putString(storeName, key, value.toString())
    }

    fun getLong(storeName: String, key: String, default: Long = 0L): Long =
        loadProperties(storeName).getProperty(key)?.toLongOrNull() ?: default

    fun putLong(storeName: String, key: String, value: Long) {
        putString(storeName, key, value.toString())
    }

    fun clearAll() {
        storageDir.listFiles()?.forEach { it.delete() }
    }

    fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
