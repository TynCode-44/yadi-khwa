package com.yadikhwa.app.data.model

enum class BannerStyle(val storageKey: String) {
    FULL_TOP("full_top"),
    TOP_RIGHT_CARD("top_right_card"),
    TOP_LEFT_CARD("top_left_card"),
    COMPACT_PILL("compact_pill"),
    DARK_COPPER("dark_copper");

    companion object {
        fun fromKey(key: String?): BannerStyle =
            entries.firstOrNull { it.storageKey == key } ?: FULL_TOP
    }
}
