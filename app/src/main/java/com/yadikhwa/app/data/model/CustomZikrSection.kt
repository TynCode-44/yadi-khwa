package com.yadikhwa.app.data.model

enum class CustomZikrSection(val key: String) {
    SHORT("SHORT"),
    LONG("LONG"),
    SPECIAL("SPECIAL");

    companion object {
        fun fromKey(key: String?): CustomZikrSection =
            entries.firstOrNull { it.key == key } ?: SHORT
    }
}
