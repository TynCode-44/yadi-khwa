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
            assertTrue("${lang.name} outputBoth blank", s.outputBoth.isNotBlank())
            assertTrue("${lang.name} styleFullTop blank", s.styleFullTop.isNotBlank())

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
