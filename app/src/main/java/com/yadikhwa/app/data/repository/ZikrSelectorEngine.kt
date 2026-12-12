package com.yadikhwa.app.data.repository

import com.yadikhwa.app.data.model.PlaybackMode
import com.yadikhwa.app.data.model.ZikrItem
import kotlin.random.Random

data class SelectionResult(
    val zikr: ZikrItem,
    val nextSequentialIndex: Int
)

class ZikrSelectorEngine(
    private val random: Random = Random.Default
) {
    private var lastRandomId: String? = null

    fun selectNext(
        allAzkar: List<ZikrItem>,
        disabledIds: Set<String>,
        mode: PlaybackMode,
        specificId: String,
        currentSequentialIndex: Int
    ): SelectionResult? {
        if (allAzkar.isEmpty()) return null
        val enabled = allAzkar.filterNot { disabledIds.contains(it.id) }
        val pool = enabled.ifEmpty { allAzkar }

        return when (mode) {
            PlaybackMode.SPECIFIC -> {
                val chosen = pool.firstOrNull { it.id == specificId }
                    ?: allAzkar.firstOrNull { it.id == specificId }
                    ?: pool.first()
                SelectionResult(chosen, currentSequentialIndex)
            }
            PlaybackMode.SEQUENTIAL -> {
                val safeIndex = ((currentSequentialIndex % pool.size) + pool.size) % pool.size
                val chosen = pool[safeIndex]
                val nextIndex = (safeIndex + 1) % pool.size
                SelectionResult(chosen, nextIndex)
            }
            PlaybackMode.RANDOM -> {
                val candidates = if (pool.size > 1 && lastRandomId != null) {
                    pool.filterNot { it.id == lastRandomId }.ifEmpty { pool }
                } else {
                    pool
                }
                val chosen = candidates[random.nextInt(candidates.size)]
                lastRandomId = chosen.id
                SelectionResult(chosen, currentSequentialIndex)
            }
        }
    }
}
