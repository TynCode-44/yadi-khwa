package com.yadikhwa.app.data.repository

import com.yadikhwa.app.data.assets.AzkarAssetLoader
import com.yadikhwa.app.data.datastore.UserPreferencesStore
import com.yadikhwa.app.data.model.CustomZikrSection
import com.yadikhwa.app.data.model.PlaybackMode
import com.yadikhwa.app.data.model.StatsTimeRange
import com.yadikhwa.app.data.model.TriggerType
import com.yadikhwa.app.data.model.UserSettings
import com.yadikhwa.app.data.model.ZikrItem
import com.yadikhwa.app.data.room.CustomZikrDao
import com.yadikhwa.app.data.room.CustomZikrEntity
import com.yadikhwa.app.data.room.TriggerCountTuple
import com.yadikhwa.app.data.room.ZikrHistoryDao
import com.yadikhwa.app.data.room.ZikrHistoryEntity
import com.yadikhwa.app.data.room.ZikrStatTuple
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ZikrRepository(
    private val assetLoader: AzkarAssetLoader,
    val preferences: UserPreferencesStore,
    private val historyDao: ZikrHistoryDao,
    private val customZikrDao: CustomZikrDao,
    private val selectorEngine: ZikrSelectorEngine = ZikrSelectorEngine()
) {

    fun getBuiltInAzkar(): List<ZikrItem> = assetLoader.loadAzkar()

    fun getAllAzkar(): List<ZikrItem> = getBuiltInAzkar()

    val allAzkarFlow: Flow<List<ZikrItem>> = customZikrDao.observeAll().map { customEntities ->
        mergeAzkar(getBuiltInAzkar(), customEntities)
    }

    suspend fun getAllAzkarWithCustom(): List<ZikrItem> {
        return mergeAzkar(getBuiltInAzkar(), customZikrDao.getAllOnce())
    }

    suspend fun getZikrByIdIncludingCustom(id: String): ZikrItem? {
        return getAllAzkarWithCustom().firstOrNull { it.id == id }
    }

    suspend fun initializeDefaultsIfNeeded() {
        val defaultDisabled = getBuiltInAzkar()
            .filter { !it.defaultEnabled }
            .map { it.id }
            .toSet()
        preferences.ensureDefaultDisabledInitialized(defaultDisabled)
    }

    suspend fun addCustomZikr(
        text: String,
        meaning: String,
        section: CustomZikrSection = CustomZikrSection.SHORT
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        val entity = CustomZikrEntity(
            id = "custom_${UUID.randomUUID()}",
            text = cleanText,
            meaning = meaning.trim(),
            createdAt = System.currentTimeMillis(),
            section = section.key
        )
        customZikrDao.insert(entity)
        if (section == CustomZikrSection.SPECIAL) {
            preferences.setZikrStarred(entity.id, true)
        }
    }

    suspend fun deleteCustomZikr(id: String) {
        customZikrDao.deleteById(id)
        preferences.setZikrEnabled(id, true)
        preferences.setZikrStarred(id, false)
    }

    val settingsFlow: Flow<UserSettings> = preferences.settingsFlow

    suspend fun getSettingsSnapshot(): UserSettings = preferences.getSnapshot()

    suspend fun selectAndAdvanceForTrigger(
        triggerType: TriggerType,
        settings: UserSettings
    ): ZikrItem? {
        val all = getAllAzkarWithCustom()
        if (all.isEmpty()) return null

        val mode: PlaybackMode
        val specificId: String
        val seqIndex: Int

        when (triggerType) {
            TriggerType.PHONE_UNLOCK -> {
                mode = settings.unlockMode
                specificId = settings.unlockSpecificZikrId
                seqIndex = settings.unlockSeqIndex
            }
            TriggerType.APP_OPEN -> {
                mode = settings.appOpenMode
                specificId = settings.appOpenSpecificZikrId
                seqIndex = settings.appOpenSeqIndex
            }
            TriggerType.MANUAL_TEST -> {
                mode = PlaybackMode.RANDOM
                specificId = settings.unlockSpecificZikrId
                seqIndex = 0
            }
        }

        val result = selectorEngine.selectNext(
            allAzkar = all,
            disabledIds = settings.disabledZikrIds,
            mode = mode,
            specificId = specificId,
            currentSequentialIndex = seqIndex
        ) ?: return null

        if (mode == PlaybackMode.SEQUENTIAL) {
            when (triggerType) {
                TriggerType.PHONE_UNLOCK -> preferences.setUnlockSeqIndex(result.nextSequentialIndex)
                TriggerType.APP_OPEN -> preferences.setAppOpenSeqIndex(result.nextSequentialIndex)
                TriggerType.MANUAL_TEST -> Unit
            }
        }

        return result.zikr
    }

    suspend fun logTriggerEvent(
        zikrId: String,
        triggerType: TriggerType,
        packageName: String?
    ) {
        if (triggerType == TriggerType.MANUAL_TEST) return
        historyDao.insert(
            ZikrHistoryEntity(
                zikrId = zikrId,
                triggerType = triggerType.storageKey,
                packageName = packageName,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    fun observeTotalCount(range: StatsTimeRange): Flow<Int> =
        historyDao.observeTotalCountSince(range.startTimestampMs())

    fun observeTriggerBreakdown(range: StatsTimeRange): Flow<List<TriggerCountTuple>> =
        historyDao.observeTriggerBreakdownSince(range.startTimestampMs())

    fun observePerZikrStats(range: StatsTimeRange): Flow<List<ZikrStatTuple>> =
        historyDao.observePerZikrCountsSince(range.startTimestampMs())

    private fun mergeAzkar(
        builtIn: List<ZikrItem>,
        customEntities: List<CustomZikrEntity>
    ): List<ZikrItem> {
        if (customEntities.isEmpty()) return builtIn
        val baseOrder = builtIn.size
        val customItems = customEntities.mapIndexed { idx, entity ->
            ZikrItem(
                id = entity.id,
                order = baseOrder + idx + 1,
                arabicPrompt = entity.text,
                kurdishPrompt = entity.text,
                kurdishMeaning = entity.meaning,
                ttsArabic = entity.text,
                audioResCkb = "",
                audioResAr = "",
                defaultEnabled = true,
                isLong = entity.section == CustomZikrSection.LONG.key,
                isCustom = true
            )
        }
        return builtIn + customItems
    }
}
