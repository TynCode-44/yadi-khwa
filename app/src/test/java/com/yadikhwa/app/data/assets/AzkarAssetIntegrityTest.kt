package com.yadikhwa.app.data.assets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AzkarAssetIntegrityTest {

    private fun resolveProjectAppDir(): File {
        val candidates = listOf(
            File("app"),
            File(".")
        )
        return candidates.first { File(it, "src/main/assets/azkar.json").exists() }
    }

    @Test
    fun `azkar json entries are valid and every referenced raw audio file exists`() {
        val appDir = resolveProjectAppDir()
        val jsonFile = File(appDir, "src/main/assets/azkar.json")
        val rawDir = File(appDir, "src/main/res/raw")

        assertTrue("azkar.json must exist", jsonFile.exists())
        assertTrue("res/raw must exist", rawDir.exists())

        val rawBaseNames = rawDir.listFiles()
            ?.map { it.nameWithoutExtension }
            ?.toSet()
            ?: emptySet()
        assertTrue("fallback_chime must exist", "fallback_chime" in rawBaseNames)

        val content = jsonFile.readText(Charsets.UTF_8)
        val idRegex = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"")
        val orderRegex = Regex("\"order\"\\s*:\\s*(\\d+)")
        val arRegex = Regex("\"arabicPrompt\"\\s*:\\s*\"([^\"]+)\"")
        val ckbRegex = Regex("\"kurdishPrompt\"\\s*:\\s*\"([^\"]+)\"")
        val audioCkbRegex = Regex("\"audioResCkb\"\\s*:\\s*\"([^\"]+)\"")
        val audioArRegex = Regex("\"audioResAr\"\\s*:\\s*\"([^\"]+)\"")

        val ids = idRegex.findAll(content).map { it.groupValues[1] }.toList()
        val orders = orderRegex.findAll(content).map { it.groupValues[1].toInt() }.toList()
        val arPrompts = arRegex.findAll(content).map { it.groupValues[1] }.toList()
        val ckbPrompts = ckbRegex.findAll(content).map { it.groupValues[1] }.toList()
        val audioCkb = audioCkbRegex.findAll(content).map { it.groupValues[1] }.toList()
        val audioAr = audioArRegex.findAll(content).map { it.groupValues[1] }.toList()

        assertEquals(31, ids.size)
        assertEquals(31, ids.toSet().size)
        assertEquals((1..31).toList(), orders)
        assertTrue(arPrompts.all { it.isNotBlank() })
        assertTrue(ckbPrompts.all { it.isNotBlank() })

        audioCkb.forEach { resName ->
            assertTrue("Missing raw audio $resName", resName in rawBaseNames)
        }
        audioAr.forEach { resName ->
            assertTrue("Missing raw audio $resName", resName in rawBaseNames)
        }
    }
}
