package com.nuvio.app.features.plugins.cloudstream

import android.util.Log
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.extractorApis

internal object CloudStreamExtractorRegistry {
    private const val TAG = "CS3ExtractorRegistry"

    @Volatile
    private var installed = false

    fun registerExtractor(extractor: ExtractorApi) {
        synchronized(extractorApis) {
            if (extractorApis.any { it.mainUrl == extractor.mainUrl && it.javaClass == extractor.javaClass }) return
            extractorApis.add(extractor)
        }
        Log.d(TAG, "Registered extractor: ${extractor.name} (${extractor.mainUrl})")
    }

    fun registerAll(extractorList: List<ExtractorApi>) {
        extractorList.forEach(::registerExtractor)
    }

    fun installGlobal() {
        if (installed) return
        installed = true
        Log.d(TAG, "installGlobal: library extractorApis has ${extractorApis.size} built-in extractors")
    }
}
