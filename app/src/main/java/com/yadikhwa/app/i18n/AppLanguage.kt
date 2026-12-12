package com.yadikhwa.app.i18n

enum class AppLanguage(val code: String, val displayName: String) {
    KURDISH_SORANI("ckb", "کوردی"),
    ARABIC("ar", "العربية"),
    ENGLISH("en", "English");

    companion object {
        fun fromCode(code: String?): AppLanguage = when (code?.lowercase()) {
            "ar" -> ARABIC
            "en" -> ENGLISH
            "ckb", "ku" -> KURDISH_SORANI
            else -> KURDISH_SORANI
        }

        fun defaultFromLocale(localeLanguage: String?): AppLanguage = when (localeLanguage?.lowercase()) {
            "ar" -> ARABIC
            "en" -> ENGLISH
            else -> KURDISH_SORANI
        }
    }
}
