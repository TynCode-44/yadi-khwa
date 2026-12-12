package com.yadikhwa.app.data.model

import com.yadikhwa.app.i18n.AppLanguage

data class ZikrItem(
    val id: String,
    val order: Int,
    val arabicPrompt: String,
    val kurdishPrompt: String,
    val kurdishMeaning: String,
    val ttsArabic: String,
    val audioResCkb: String,
    val audioResAr: String,
    val defaultEnabled: Boolean,
    val isLong: Boolean = false,
    val isCustom: Boolean = false
) {
    fun localizedPrompt(language: AppLanguage): String = when (language) {
        AppLanguage.KURDISH_SORANI -> kurdishPrompt
        AppLanguage.ARABIC, AppLanguage.ENGLISH -> arabicPrompt
    }

    fun localizedSubtitle(language: AppLanguage): String = when (language) {
        AppLanguage.KURDISH_SORANI -> kurdishMeaning
        AppLanguage.ARABIC, AppLanguage.ENGLISH ->
            if (isCustom && kurdishMeaning.isNotBlank()) kurdishMeaning else ttsArabic
    }
}
