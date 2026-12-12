package com.nuvio.app.features.plugins.cloudstream

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import com.lagradost.cloudstream3.AcraApplication
import com.lagradost.cloudstream3.app
import com.lagradost.nicehttp.ignoreAllSSLErrors
import okhttp3.Cache
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import org.conscrypt.Conscrypt
import java.io.File
import java.security.Security
import java.util.concurrent.ConcurrentHashMap

internal object CloudStreamRuntimeHooks {
    private const val TAG = "CS3RuntimeHooks"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var lifecycleRegistered = false

    @Volatile
    private var isCloudstreamInitialized = false

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    private val extensionCookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val host = url.host
            val list = cookieStore.getOrPut(host) { mutableListOf() }
            synchronized(list) {
                cookies.forEach { cookie ->
                    list.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
                    if (cookie.expiresAt > System.currentTimeMillis()) {
                        list.add(cookie)
                    }
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val host = url.host
            val list = cookieStore[host] ?: return emptyList()
            val now = System.currentTimeMillis()
            synchronized(list) {
                list.removeAll { it.expiresAt <= now }
                return list.toList()
            }
        }
    }

    fun initialize(context: Context) {
        val applicationContext = context.applicationContext ?: context
        appContext = applicationContext
        AcraApplication.context = applicationContext

        if (context is Activity) {
            AcraApplication.setActivity(context)
        }

        val application = applicationContext as? Application
        if (application != null && !lifecycleRegistered) {
            synchronized(this) {
                if (!lifecycleRegistered) {
                    application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
                        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                            AcraApplication.setActivity(activity)
                        }

                        override fun onActivityStarted(activity: Activity) {
                            AcraApplication.setActivity(activity)
                        }

                        override fun onActivityResumed(activity: Activity) {
                            AcraApplication.setActivity(activity)
                        }

                        override fun onActivityPaused(activity: Activity) = Unit
                        override fun onActivityStopped(activity: Activity) = Unit
                        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

                        override fun onActivityDestroyed(activity: Activity) {
                            if (AcraApplication.getActivity() === activity) {
                                AcraApplication.setActivity(null)
                            }
                        }
                    })
                    lifecycleRegistered = true
                }
            }
        }
    }

    fun requireContext(): Context? = appContext ?: AcraApplication.context

    fun ensureCloudstreamInitialized() {
        if (isCloudstreamInitialized) return
        synchronized(this) {
            if (isCloudstreamInitialized) return
            val currentContext = requireContext() ?: return

            try {
                Security.insertProviderAt(Conscrypt.newProvider(), 1)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to install Conscrypt: ${e.message}")
            }

            try {
                app.baseClient = OkHttpClient.Builder()
                    .cookieJar(extensionCookieJar)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .ignoreAllSSLErrors()
                    .cache(
                        Cache(
                            directory = File(currentContext.cacheDir, "cs3_http_cache"),
                            maxSize = 50L * 1024L * 1024L,
                        ),
                    )
                    .build()
            } catch (e: Throwable) {
                Log.w(TAG, "Failed to initialize NiceHttp client (API ${Build.VERSION.SDK_INT}): ${e.message}")
            }

            isCloudstreamInitialized = true
        }
    }
}
