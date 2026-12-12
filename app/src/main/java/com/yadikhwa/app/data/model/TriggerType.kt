package com.yadikhwa.app.data.model

enum class TriggerType(val storageKey: String) {
    PHONE_UNLOCK("PHONE_UNLOCK"),
    APP_OPEN("APP_OPEN"),
    MANUAL_TEST("MANUAL_TEST");

    companion object {
        fun fromKey(key: String?): TriggerType = entries.firstOrNull { it.storageKey == key } ?: PHONE_UNLOCK
    }
}
