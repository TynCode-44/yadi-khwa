package com.yadikhwa.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yadikhwa.app.data.model.PlaybackMode
import com.yadikhwa.app.data.model.StatsTimeRange
import com.yadikhwa.app.data.model.UserSettings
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
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomeUiState(
    val settings: UserSettings = UserSettings(),
    val todayCount: Int = 0,
    val allAzkar: List<ZikrItem> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: ZikrRepository
) : ViewModel() {

    private val currentDay = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<HomeUiState> = combine(
        repository.settingsFlow,
        currentDay.flatMapLatest { repository.observeTotalCount(StatsTimeRange.TODAY) },
        repository.allAzkarFlow
    ) { settings, todayCount, azkarList ->
        HomeUiState(
            settings = settings,
            todayCount = todayCount,
            allAzkar = azkarList
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(allAzkar = repository.getBuiltInAzkar())
    )

    fun refreshDayIfNeeded() {
        val today = LocalDate.now()
        if (currentDay.value != today) {
            currentDay.value = today
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = when (uiState.value.settings.language) {
                AppLanguage.KURDISH_SORANI -> AppLanguage.ARABIC
                AppLanguage.ARABIC -> AppLanguage.ENGLISH
                AppLanguage.ENGLISH -> AppLanguage.KURDISH_SORANI
            }
            repository.preferences.setLanguage(next)
        }
    }

    fun toggleServicePaused() {
        viewModelScope.launch {
            repository.preferences.setServicePaused(!uiState.value.settings.servicePaused)
        }
    }

    fun setUnlockEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setUnlockEnabled(enabled) }
    }

    fun setUnlockMode(mode: PlaybackMode) {
        viewModelScope.launch { repository.preferences.setUnlockMode(mode) }
    }

    fun setUnlockSpecificZikr(zikrId: String) {
        viewModelScope.launch { repository.preferences.setUnlockSpecificZikr(zikrId) }
    }

    fun setAppOpenEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setAppOpenEnabled(enabled) }
    }

    fun setAppOpenMode(mode: PlaybackMode) {
        viewModelScope.launch { repository.preferences.setAppOpenMode(mode) }
    }

    fun setAppOpenSpecificZikr(zikrId: String) {
        viewModelScope.launch { repository.preferences.setAppOpenSpecificZikr(zikrId) }
    }

    fun setAppOpenEveryN(n: Int) {
        viewModelScope.launch { repository.preferences.setAppOpenEveryN(n) }
    }

    class Factory(private val repository: ZikrRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository) as T
        }
    }
}
