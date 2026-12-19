package com.nikhidev.smstacker.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

interface ActivityLogRepository {
    val logsFlow: Flow<List<ActivityLogEntry>>

    suspend fun log(entry: ActivityLogEntry)

    suspend fun clearAll()

    suspend fun count(): Int
}

object NoOpActivityLogRepository : ActivityLogRepository {
    override val logsFlow: Flow<List<ActivityLogEntry>> = emptyFlow()

    override suspend fun log(entry: ActivityLogEntry) = Unit

    override suspend fun clearAll() = Unit

    override suspend fun count(): Int = 0
}
