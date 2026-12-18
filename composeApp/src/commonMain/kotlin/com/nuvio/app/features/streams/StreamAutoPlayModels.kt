package com.nuvio.app.features.streams

enum class StreamAutoPlayMode {
    MANUAL,
    FIRST_STREAM,
    REGEX_MATCH,
}

enum class StreamAutoPlaySource {
    ALL_SOURCES,
    INSTALLED_ADDONS_ONLY,
    ENABLED_PLUGINS_ONLY,
}

enum class StreamAutoPlayQuality(val key: String, val label: String) {
    AUTO("auto", "Auto (Best)"),
    UHD_4K("4k", "4K / 2160p"),
    FHD_1080P("1080p", "1080p"),
    HD_720P("720p", "720p"),
    SD_480P("480p", "480p");

    companion object {
        fun fromKey(key: String?): StreamAutoPlayQuality =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: AUTO
    }
}
