package com.yadikhwa.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yadikhwa.app.data.model.StatsTimeRange
import com.yadikhwa.app.data.model.TriggerType
import com.yadikhwa.app.data.model.ZikrItem
import com.yadikhwa.app.data.repository.ZikrRepository
import com.yadikhwa.app.i18n.AppLanguage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class ZikrBreakdownRow(
    val zikr: ZikrItem,
    val count: Int,
    val fraction: Float
)

data class StatsUiState(
    val language: AppLanguage = AppLanguage.KURDISH_SORANI,
    val selectedRange: StatsTimeRange = StatsTimeRange.TODAY,
    val totalCount: Int = 0,
    val unlockCount: Int = 0,
    val appOpenCount: Int = 0,
    val breakdown: List<ZikrBreakdownRow> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(
    private val repository: ZikrRepository
) : ViewModel() {

    private val selectedRange = MutableStateFlow(StatsTimeRange.TODAY)
    private val currentDay = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<StatsUiState> = combine(selectedRange, currentDay) { range, _ -> range }
        .flatMapLatest { range ->
        combine(
            repository.settingsFlow,
            repository.allAzkarFlow,
            repository.observeTotalCount(range),
            repository.observeTriggerBreakdown(range),
            repository.observePerZikrStats(range)
        ) { settings, allAzkar, total, triggerTuples, zikrTuples ->
            val azkarById = allAzkar.associateBy { it.id }
            val unlockCount = triggerTuples
                .firstOrNull { it.triggerType == TriggerType.PHONE_UNLOCK.storageKey }?.count ?: 0
            val appOpenCount = triggerTuples
                .firstOrNull { it.triggerType == TriggerType.APP_OPEN.storageKey }?.count ?: 0

            val maxCount = (zikrTuples.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
            val rows = zikrTuples.mapNotNull { tuple ->
                val item = azkarById[tuple.zikrId] ?: return@mapNotNull null
                ZikrBreakdownRow(
                    zikr = item,
                    count = tuple.count,
                    fraction = (tuple.count.toFloat() / maxCount.toFloat()).coerceIn(0.05f, 1f)
                )
            }

            StatsUiState(
                language = settings.language,
                selectedRange = range,
                totalCount = total,
                unlockCount = unlockCount,
                appOpenCount = appOpenCount,
                breakdown = rows
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StatsUiState()
    )

    fun selectRange(range: StatsTimeRange) {
        refreshDayIfNeeded()
        selectedRange.value = range
    }

    fun refreshDayIfNeeded() {
        val today = LocalDate.now()
        if (currentDay.value != today) {
            currentDay.value = today
        }
    }

    class Factory(private val repository: ZikrRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StatsViewModel(repository) as T
        }
    }
}
