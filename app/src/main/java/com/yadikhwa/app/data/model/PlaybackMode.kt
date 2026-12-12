package com.yadikhwa.app.data.model

enum class PlaybackMode(val storageKey: String) {
    SPECIFIC("SPECIFIC"),
    SEQUENTIAL("SEQUENTIAL"),
    RANDOM("RANDOM");

    companion object {
        fun fromKey(key: String?): PlaybackMode = entries.firstOrNull { it.storageKey == key } ?: SEQUENTIAL
    }
}
