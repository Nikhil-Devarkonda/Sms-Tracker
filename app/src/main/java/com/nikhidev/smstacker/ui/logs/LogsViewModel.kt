package com.nikhidev.smstacker.ui.logs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nikhidev.smstacker.data.ActivityLogRepository
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogSeverity
import com.nikhidev.smstacker.domain.ActivityLogFilter
import com.nikhidev.smstacker.domain.ActivityLogGroup
import com.nikhidev.smstacker.domain.ActivityLogKpis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LogsUiState(
    val kpis: ActivityLogKpis = ActivityLogKpis(),
    val totalCount: Int = 0,
    val filteredCount: Int = 0,
    val groups: List<ActivityLogGroup> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: LogCategory? = null,
    val selectedSeverity: LogSeverity? = null,
    val isLoading: Boolean = true
)

class LogsViewModel(
    private val logRepository: ActivityLogRepository,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<LogCategory?>(null)
    private val selectedSeverity = MutableStateFlow<LogSeverity?>(null)

    val uiState: StateFlow<LogsUiState> = combine(
        logRepository.logsFlow,
        searchQuery,
        selectedCategory,
        selectedSeverity
    ) { entries, query, category, severity ->
        val filtered = ActivityLogFilter.filter(entries, query, category, severity)
        LogsUiState(
            kpis = ActivityLogFilter.computeKpis(entries),
            totalCount = entries.size,
            filteredCount = filtered.size,
            groups = ActivityLogFilter.groupByDate(filtered, nowMs = clock()),
            searchQuery = query,
            selectedCategory = category,
            selectedSeverity = severity,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LogsUiState()
    )

    fun onSearchChange(query: String) {
        searchQuery.value = query
    }

    fun onCategorySelected(category: LogCategory?) {
        selectedCategory.value = category
    }

    fun onSeveritySelected(severity: LogSeverity?) {
        selectedSeverity.value = severity
    }

    fun resetFilters() {
        searchQuery.value = ""
        selectedCategory.value = null
        selectedSeverity.value = null
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            logRepository.clearAll()
        }
    }

    class Factory(
        private val logRepository: ActivityLogRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LogsViewModel(logRepository) as T
        }
    }
}
