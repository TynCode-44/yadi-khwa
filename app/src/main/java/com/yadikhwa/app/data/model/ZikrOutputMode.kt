package com.yadikhwa.app.data.model

enum class ZikrOutputMode(val storageKey: String) {
    BOTH("both"),
    BANNER_ONLY("banner_only"),
    SOUND_ONLY("sound_only");

    companion object {
        fun fromKey(key: String?): ZikrOutputMode =
            entries.firstOrNull { it.storageKey == key } ?: BOTH
    }
}
