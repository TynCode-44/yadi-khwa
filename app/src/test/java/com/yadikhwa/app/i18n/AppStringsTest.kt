package com.yadikhwa.app.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStringsTest {

    @Test
    fun `all supported languages have non-blank core strings and OEM guides`() {
        val manufacturers = listOf("HONOR", "HUAWEI", "Xiaomi", "samsung", "Google")

        for (lang in AppLanguage.entries) {
            val s = StringsRepository.forLanguage(lang)
            assertTrue("${lang.name} appName blank", s.appName.isNotBlank())
            assertTrue("${lang.name} navHome blank", s.navHome.isNotBlank())
            assertTrue("${lang.name} onboardingWelcomeTitle blank", s.onboardingWelcomeTitle.isNotBlank())
            assertTrue("${lang.name} onboardingOverlaySteps blank", s.onboardingOverlaySteps.isNotBlank())
            assertTrue("${lang.name} onboardingUsageSteps blank", s.onboardingUsageSteps.isNotBlank())
            assertTrue("${lang.name} onboardingNotifSteps blank", s.onboardingNotifSteps.isNotBlank())
            assertTrue("${lang.name} onboardingBatterySteps blank", s.onboardingBatterySteps.isNotBlank())
            assertTrue("${lang.name} chooseLanguageTitle blank", s.chooseLanguageTitle.isNotBlank())
            assertTrue("${lang.name} chooseLanguageSubtitle blank", s.chooseLanguageSubtitle.isNotBlank())
            assertTrue("${lang.name} mainLanguageBadge blank", s.mainLanguageBadge.isNotBlank())
            assertTrue("${lang.name} outputBoth blank", s.outputBoth.isNotBlank())
            assertTrue("${lang.name} styleFullTop blank", s.styleFullTop.isNotBlank())
            assertTrue("${lang.name} notifRecoveryTitle blank", s.notifRecoveryTitle.isNotBlank())
            assertTrue("${lang.name} notifRecoveryBody blank", s.notifRecoveryBody.isNotBlank())
            assertTrue("${lang.name} batteryRequiredTitle blank", s.batteryRequiredTitle.isNotBlank())
            assertTrue("${lang.name} batteryRequiredSubtitle blank", s.batteryRequiredSubtitle.isNotBlank())
            assertTrue("${lang.name} missingPermsBannerTitle(1) blank", s.missingPermsBannerTitle(1).isNotBlank())
            assertTrue("${lang.name} missingPermsBannerTitle(3) blank", s.missingPermsBannerTitle(3).contains("3"))
            assertTrue("${lang.name} missingPermsBannerSubtitle blank", s.missingPermsBannerSubtitle.isNotBlank())
            assertTrue("${lang.name} honorAppLaunchTitle blank", s.honorAppLaunchTitle.isNotBlank())
            assertTrue("${lang.name} honorAppLaunchDesc blank", s.honorAppLaunchDesc.isNotBlank())
            assertTrue("${lang.name} honorConfirmDoneBtn blank", s.honorConfirmDoneBtn.isNotBlank())
            assertTrue("${lang.name} onboardingIntroNoticeTitle blank", s.onboardingIntroNoticeTitle.isNotBlank())
            assertTrue("${lang.name} onboardingIntroNoticeBody blank", s.onboardingIntroNoticeBody.isNotBlank())
            assertTrue("${lang.name} onboardingOkBtn blank", s.onboardingOkBtn.isNotBlank())
            assertTrue("${lang.name} permRemoveRestrictionTitle blank", s.permRemoveRestrictionTitle.isNotBlank())
            assertTrue("${lang.name} permRemoveRestrictionDesc blank", s.permRemoveRestrictionDesc.isNotBlank())
            assertTrue("${lang.name} onboardingRemoveRestrictionSteps blank", s.onboardingRemoveRestrictionSteps.isNotBlank())
            assertTrue("${lang.name} onboardingOpenAppInfoBtn blank", s.onboardingOpenAppInfoBtn.isNotBlank())
            assertTrue("${lang.name} onboardingCheckRestrictionAgree blank", s.onboardingCheckRestrictionAgree.isNotBlank())

            assertTrue(s.secondsShort(0.3f).contains("0.3"))
            assertTrue(s.secondsShort(3.0f).contains("3.0"))
            assertTrue(s.appOpenEveryNValue(1).isNotBlank())
            assertTrue(s.appOpenEveryNValue(3).contains("3"))
            assertTrue(s.appOpenEveryNValue(10).contains("10"))
            assertTrue(s.onboardingStepProgress(1, 5).contains("1"))

            for (maker in manufacturers) {
                assertTrue("${lang.name} oemTipsBody($maker)", s.oemTipsBody(maker).isNotBlank())
                assertTrue("${lang.name} onboardingOemSteps($maker)", s.onboardingOemSteps(maker).isNotBlank())
            }
        }

        assertEquals(
            "پێویستە ئەم شتانە بکەیت بۆی ئەپەکە بەباشی کاربکات، ئەگینا کار ناکات",
            StringsRepository.forLanguage(AppLanguage.KURDISH_SORANI).onboardingIntroNoticeBody
        )
    }

    @Test
    fun `language parsing and locale defaults handle all codes`() {
        assertEquals(AppLanguage.KURDISH_SORANI, AppLanguage.fromCode("ckb"))
        assertEquals(AppLanguage.KURDISH_SORANI, AppLanguage.fromCode("ku"))
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromCode("ar"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.KURDISH_SORANI, AppLanguage.fromCode(null))

        assertEquals(AppLanguage.ARABIC, AppLanguage.defaultFromLocale("ar"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.defaultFromLocale("en"))
        assertEquals(AppLanguage.KURDISH_SORANI, AppLanguage.defaultFromLocale("fr"))
        assertEquals(AppLanguage.KURDISH_SORANI, AppLanguage.defaultFromLocale(null))
    }
}
