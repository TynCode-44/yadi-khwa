package com.yadikhwa.app.ui.azkar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yadikhwa.app.data.model.CustomZikrSection
import com.yadikhwa.app.data.model.ZikrItem
import com.yadikhwa.app.data.repository.ZikrRepository
import com.yadikhwa.app.i18n.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AzkarFilter {
    ALL,
    SPECIAL,
    SHORT,
    LONG
}

data class AzkarUiState(
    val language: AppLanguage = AppLanguage.KURDISH_SORANI,
    val searchQuery: String = "",
    val selectedFilter: AzkarFilter = AzkarFilter.ALL,
    val azkar: List<ZikrItem> = emptyList(),
    val disabledIds: Set<String> = emptySet(),
    val starredIds: Set<String> = emptySet(),
    val activeCount: Int = 0,
    val totalCount: Int = 0
)

class AzkarViewModel(
    private val repository: ZikrRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(AzkarFilter.ALL)

    val uiState: StateFlow<AzkarUiState> = combine(
        repository.settingsFlow,
        repository.allAzkarFlow,
        searchQuery,
        selectedFilter
    ) { settings, allAzkar, query, filter ->
        val byFilter = when (filter) {
            AzkarFilter.ALL -> allAzkar
            AzkarFilter.SPECIAL -> allAzkar.filter { settings.starredZikrIds.contains(it.id) }
            AzkarFilter.SHORT -> allAzkar.filter { !it.isLong }
            AzkarFilter.LONG -> allAzkar.filter { it.isLong }
        }

        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            byFilter
        } else {
            byFilter.filter { item ->
                item.arabicPrompt.contains(trimmed, ignoreCase = true) ||
                    item.kurdishPrompt.contains(trimmed, ignoreCase = true) ||
                    item.kurdishMeaning.contains(trimmed, ignoreCase = true) ||
                    item.ttsArabic.contains(trimmed, ignoreCase = true)
            }
        }

        val active = allAzkar.count { !settings.disabledZikrIds.contains(it.id) }

        AzkarUiState(
            language = settings.language,
            searchQuery = query,
            selectedFilter = filter,
            azkar = filtered,
            disabledIds = settings.disabledZikrIds,
            starredIds = settings.starredZikrIds,
            activeCount = active,
            totalCount = allAzkar.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AzkarUiState(
            azkar = repository.getBuiltInAzkar(),
            totalCount = repository.getBuiltInAzkar().size
        )
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun selectFilter(filter: AzkarFilter) {
        selectedFilter.value = filter
    }

    fun setZikrEnabled(zikrId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setZikrEnabled(zikrId, enabled)
        }
    }

    fun toggleStarred(zikrId: String) {
        viewModelScope.launch {
            repository.preferences.toggleZikrStarred(zikrId)
        }
    }

    fun enableAllAzkar() {
        viewModelScope.launch {
            repository.preferences.enableAllAzkar()
        }
    }

    fun addCustomZikr(text: String, meaning: String, section: CustomZikrSection) {
        viewModelScope.launch {
            repository.addCustomZikr(text, meaning, section)
        }
    }

    fun deleteCustomZikr(id: String) {
        viewModelScope.launch {
            repository.deleteCustomZikr(id)
        }
    }

    class Factory(private val repository: ZikrRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AzkarViewModel(repository) as T
        }
    }
}
