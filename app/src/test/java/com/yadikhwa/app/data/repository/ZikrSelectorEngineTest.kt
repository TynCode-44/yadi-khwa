package com.yadikhwa.app.data.repository

import com.yadikhwa.app.data.model.PlaybackMode
import com.yadikhwa.app.data.model.ZikrItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ZikrSelectorEngineTest {

    private val sampleAzkar = listOf(
        ZikrItem("zikr_01", 1, "a1", "k1", "m1", "t1", "c1", "r1", true),
        ZikrItem("zikr_02", 2, "a2", "k2", "m2", "t2", "c2", "r2", true),
        ZikrItem("zikr_03", 3, "a3", "k3", "m3", "t3", "c3", "r3", true)
    )

    @Test
    fun `specific mode returns chosen zikr`() {
        val engine = ZikrSelectorEngine(Random(42))
        val res = engine.selectNext(
            allAzkar = sampleAzkar,
            disabledIds = emptySet(),
            mode = PlaybackMode.SPECIFIC,
            specificId = "zikr_02",
            currentSequentialIndex = 0
        )
        assertNotNull(res)
        assertEquals("zikr_02", res!!.zikr.id)
    }

    @Test
    fun `sequential mode cycles and wraps over enabled azkar`() {
        val engine = ZikrSelectorEngine(Random(42))
        val disabled = setOf("zikr_02")

        val first = engine.selectNext(sampleAzkar, disabled, PlaybackMode.SEQUENTIAL, "zikr_01", 0)!!
        assertEquals("zikr_01", first.zikr.id)
        assertEquals(1, first.nextSequentialIndex)

        val second = engine.selectNext(sampleAzkar, disabled, PlaybackMode.SEQUENTIAL, "zikr_01", first.nextSequentialIndex)!!
        assertEquals("zikr_03", second.zikr.id)
        assertEquals(0, second.nextSequentialIndex)
    }

    @Test
    fun `random mode skips disabled items and avoids immediate repeat`() {
        val engine = ZikrSelectorEngine(Random(7))
        val disabled = setOf("zikr_03")
        val first = engine.selectNext(sampleAzkar, disabled, PlaybackMode.RANDOM, "zikr_01", 0)!!
        val second = engine.selectNext(sampleAzkar, disabled, PlaybackMode.RANDOM, "zikr_01", 0)!!

        assertTrue(first.zikr.id in setOf("zikr_01", "zikr_02"))
        assertTrue(second.zikr.id in setOf("zikr_01", "zikr_02"))
        assertTrue(first.zikr.id != second.zikr.id)
    }
}
