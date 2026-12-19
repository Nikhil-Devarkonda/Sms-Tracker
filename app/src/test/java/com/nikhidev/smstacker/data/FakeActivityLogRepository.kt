package com.nikhidev.smstacker.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FakeActivityLogRepository(
    initialEntries: List<ActivityLogEntry> = emptyList()
) : ActivityLogRepository {

    private var nextId = (initialEntries.maxOfOrNull { it.id } ?: 0L) + 1L
    private val entries = MutableStateFlow(initialEntries)

    override val logsFlow: Flow<List<ActivityLogEntry>> = entries.asStateFlow()

    val snapshot: List<ActivityLogEntry>
        get() = entries.value

    override suspend fun log(entry: ActivityLogEntry) {
        val assigned = if (entry.id == 0L) entry.copy(id = nextId++) else entry
        entries.update { current -> listOf(assigned) + current }
    }

    override suspend fun clearAll() {
        entries.value = emptyList()
    }

    override suspend fun count(): Int = entries.value.size
}
