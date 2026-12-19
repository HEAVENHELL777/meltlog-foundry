package com.example.data.repository

import com.example.data.model.HeatRecord
import com.example.data.model.Logsheet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

interface MeltLogDataSource {
    fun observeLogsheets(userId: String): Flow<List<Logsheet>>
    fun observeHeats(userId: String, logsheetId: String): Flow<List<HeatRecord>>
    fun observeAllHeats(userId: String, logsheetIds: List<String>): Flow<Map<String, List<HeatRecord>>> {
        if (logsheetIds.isEmpty()) return flowOf(emptyMap())
        val flows = logsheetIds.map { sheetId ->
            observeHeats(userId, sheetId).map { heats -> sheetId to heats }
        }
        return combine(flows) { entries -> entries.toMap() }
    }
    suspend fun createLogsheet(logsheet: Logsheet): Result<String>
    suspend fun updateLogsheet(logsheet: Logsheet): Result<Unit>
    suspend fun deleteLogsheet(logsheetId: String, heatIds: List<String>): Result<Unit>
    suspend fun saveHeat(heat: HeatRecord, isNew: Boolean): Result<String>
    suspend fun deleteHeat(logsheetId: String, heatId: String): Result<Unit>
    suspend fun seedSampleLogsheet(): Result<String>
}
