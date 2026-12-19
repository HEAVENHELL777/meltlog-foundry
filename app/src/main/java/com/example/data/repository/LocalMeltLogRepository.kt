package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.model.CastingItem
import com.example.data.model.HeatRecord
import com.example.data.model.Logsheet
import com.example.data.model.MeltCalculations
import com.example.data.model.ReferenceArchiveData
import com.example.data.model.SampleLogsheetData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * On-device JSON-backed data source used when the user skips login.
 * Makes zero Firestore requests and keeps all edits persisted locally on device.
 */
class LocalMeltLogRepository(
    context: Context,
) : MeltLogDataSource {

    private val storeFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val mutex = Mutex()

    private val logsheetsFlow = MutableStateFlow<List<Logsheet>>(emptyList())
    private val heatsBySheetFlow = MutableStateFlow<Map<String, List<HeatRecord>>>(emptyMap())

    init {
        loadOrSeedSync()
    }

    override fun observeLogsheets(userId: String): Flow<List<Logsheet>> =
        logsheetsFlow.map { list -> list.sortedByDescending { it.date } }

    override fun observeHeats(userId: String, logsheetId: String): Flow<List<HeatRecord>> =
        heatsBySheetFlow.map { map -> map[logsheetId].orEmpty().sortedBy { it.srNo } }

    override fun observeAllHeats(userId: String, logsheetIds: List<String>): Flow<Map<String, List<HeatRecord>>> =
        heatsBySheetFlow.map { map ->
            logsheetIds.associateWith { id -> map[id].orEmpty().sortedBy { it.srNo } }
        }

    override suspend fun createLogsheet(logsheet: Logsheet): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            mutex.withLock {
                val id = logsheet.id.ifBlank { logsheet.date.replace(Regex("[^a-zA-Z0-9_-]"), "-") }
                val stored = logsheet.copy(id = id, userId = LOCAL_USER_ID)
                logsheetsFlow.value = logsheetsFlow.value.filterNot { it.id == id } + stored
                if (!heatsBySheetFlow.value.containsKey(id)) {
                    heatsBySheetFlow.value = heatsBySheetFlow.value + (id to emptyList())
                }
                persistLocked()
                id
            }
        }
    }

    override suspend fun updateLogsheet(logsheet: Logsheet): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            mutex.withLock {
                logsheetsFlow.value = logsheetsFlow.value.map {
                    if (it.id == logsheet.id) logsheet.copy(userId = LOCAL_USER_ID) else it
                }
                persistLocked()
            }
        }
    }

    override suspend fun deleteLogsheet(logsheetId: String, heatIds: List<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                mutex.withLock {
                    logsheetsFlow.value = logsheetsFlow.value.filterNot { it.id == logsheetId }
                    heatsBySheetFlow.value = heatsBySheetFlow.value - logsheetId
                    persistLocked()
                }
            }
        }

    override suspend fun saveHeat(heat: HeatRecord, isNew: Boolean): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                mutex.withLock {
                    val heatId = heat.id.ifBlank { "heat_${System.currentTimeMillis()}" }
                    val sanitizedBase = heat.baseCharge.filterValues { it > 0.0 }
                    val sanitizedLate = heat.lateAddition.filterValues { it > 0.0 }
                    val total = MeltCalculations.computeTotalCharge(sanitizedBase, sanitizedLate)
                    val duration = MeltCalculations.computeDurationMinutes(heat.initialTimeMinutes, heat.finalTimeMinutes)
                    val kgHr = MeltCalculations.computeKgPerHr(total, duration)
                    val unitDiff = MeltCalculations.computeUnitDiff(heat.initialUnit, heat.finalUnit)
                    val unitsPerKg = MeltCalculations.computeUnitsPerKg(unitDiff, total)
                    val normalized = heat.copy(
                        id = heatId,
                        userId = LOCAL_USER_ID,
                        baseCharge = sanitizedBase,
                        lateAddition = sanitizedLate,
                        totalChargeKg = total,
                        durationMinutes = duration,
                        kgPerHr = kgHr,
                        unitDiff = unitDiff,
                        unitsPerKg = unitsPerKg,
                        castings = heat.castings.filter { it.name.isNotBlank() },
                        chemistry = heat.chemistry.filterValues { it > 0.0 },
                    )
                    val currentList = heatsBySheetFlow.value[heat.logsheetId].orEmpty()
                    val updatedList = if (isNew || currentList.none { it.id == heatId }) {
                        currentList + normalized
                    } else {
                        currentList.map { if (it.id == heatId) normalized else it }
                    }
                    heatsBySheetFlow.value = heatsBySheetFlow.value + (heat.logsheetId to updatedList)
                    persistLocked()
                    heatId
                }
            }
        }

    override suspend fun deleteHeat(logsheetId: String, heatId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                mutex.withLock {
                    val updatedList = heatsBySheetFlow.value[logsheetId].orEmpty().filterNot { it.id == heatId }
                    heatsBySheetFlow.value = heatsBySheetFlow.value + (logsheetId to updatedList)
                    persistLocked()
                }
            }
        }

    override suspend fun seedSampleLogsheet(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            mutex.withLock {
                val refs = ReferenceArchiveData.allReferenceDays(LOCAL_USER_ID)
                val refIds = refs.map { it.first.id }.toSet()
                val keptSheets = logsheetsFlow.value.filterNot { it.id in refIds }
                logsheetsFlow.value = keptSheets + refs.map { it.first }
                val updatedHeats = heatsBySheetFlow.value.toMutableMap()
                refs.forEach { (sheet, heats) ->
                    updatedHeats[sheet.id] = heats
                }
                heatsBySheetFlow.value = updatedHeats
                persistLocked()
                SampleLogsheetData.SAMPLE_LOGSHEET_ID
            }
        }
    }

    private fun loadOrSeedSync() {
        try {
            if (storeFile.exists()) {
                val root = JSONObject(storeFile.readText())
                val sheetsJson = root.optJSONArray("logsheets") ?: JSONArray()
                val loadedSheets = mutableListOf<Logsheet>()
                for (i in 0 until sheetsJson.length()) {
                    loadedSheets.add(parseLogsheet(sheetsJson.getJSONObject(i)))
                }
                val heatsObj = root.optJSONObject("heats") ?: JSONObject()
                val loadedHeats = mutableMapOf<String, List<HeatRecord>>()
                val keys = heatsObj.keys()
                while (keys.hasNext()) {
                    val sheetId = keys.next()
                    val arr = heatsObj.optJSONArray(sheetId) ?: JSONArray()
                    val list = mutableListOf<HeatRecord>()
                    for (j in 0 until arr.length()) {
                        list.add(parseHeat(arr.getJSONObject(j)))
                    }
                    loadedHeats[sheetId] = list
                }
                if (loadedSheets.isNotEmpty()) {
                    // Gently add any missing Dec 2026 reference sheets, preserving all user edits.
                    val existingIds = loadedSheets.map { it.id }.toSet()
                    val extraRefs = ReferenceArchiveData.allReferenceDays(LOCAL_USER_ID)
                        .filter { it.first.id !in existingIds }
                    logsheetsFlow.value = loadedSheets + extraRefs.map { it.first }
                    extraRefs.forEach { (sheet, heats) ->
                        loadedHeats[sheet.id] = heats
                    }
                    heatsBySheetFlow.value = loadedHeats
                    if (extraRefs.isNotEmpty()) {
                        persistLocked()
                    }
                    return
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read local store, seeding sample sheet", e)
        }

        val refs = ReferenceArchiveData.allReferenceDays(LOCAL_USER_ID)
        logsheetsFlow.value = refs.map { it.first }
        heatsBySheetFlow.value = refs.associate { it.first.id to it.second }
        persistLocked()
    }

    private fun persistLocked() {
        try {
            val sheetsArr = JSONArray()
            logsheetsFlow.value.forEach { s ->
                sheetsArr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("date", s.date)
                        put("formCode", s.formCode)
                        put("liningHeatA", s.liningHeatA)
                        put("liningHeatB", s.liningHeatB)
                        put("liningHeatC", s.liningHeatC)
                        put("liningHeatD", s.liningHeatD)
                        put("liningHeatE", s.liningHeatE)
                        put("priorCumulativeKg", s.priorCumulativeKg)
                        put("preparedBy", s.preparedBy)
                        put("checkedBy", s.checkedBy)
                        put("approvedBy", s.approvedBy)
                        put("notes", s.notes)
                    }
                )
            }
            val heatsObj = JSONObject()
            heatsBySheetFlow.value.forEach { (sheetId, list) ->
                val arr = JSONArray()
                list.forEach { h ->
                    val castingsArr = JSONArray()
                    h.castings.forEach { c ->
                        castingsArr.put(JSONObject().apply { put("name", c.name); put("qty", c.qty) })
                    }
                    arr.put(
                        JSONObject().apply {
                            put("id", h.id)
                            put("logsheetId", h.logsheetId)
                            put("srNo", h.srNo)
                            put("furnace", h.furnace)
                            put("grade", h.grade)
                            put("heatNo", h.heatNo)
                            put("bathMetalKg", h.bathMetalKg)
                            put("measuredTempC", h.measuredTempC)
                            put("baseCharge", mapToJson(h.baseCharge))
                            put("lateAddition", mapToJson(h.lateAddition))
                            put("totalChargeKg", h.totalChargeKg)
                            put("initialTimeMinutes", h.initialTimeMinutes)
                            put("finalTimeMinutes", h.finalTimeMinutes)
                            put("durationMinutes", h.durationMinutes)
                            put("kgPerHr", h.kgPerHr)
                            put("initialUnit", h.initialUnit)
                            put("finalUnit", h.finalUnit)
                            put("unitDiff", h.unitDiff)
                            put("unitsPerKg", h.unitsPerKg)
                            put("timeLossMinutes", h.timeLossMinutes)
                            put("holdNote", h.holdNote)
                            put("castings", castingsArr)
                            put("chemistry", mapToJson(h.chemistry))
                        }
                    )
                }
                heatsObj.put(sheetId, arr)
            }
            val root = JSONObject().apply {
                put("logsheets", sheetsArr)
                put("heats", heatsObj)
            }
            storeFile.writeText(root.toString())
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist local store", e)
        }
    }

    private fun parseLogsheet(o: JSONObject): Logsheet = Logsheet(
        id = o.optString("id"),
        userId = LOCAL_USER_ID,
        date = o.optString("date"),
        formCode = o.optString("formCode", "F-MFG-001, Rev. 1"),
        liningHeatA = o.optString("liningHeatA"),
        liningHeatB = o.optString("liningHeatB"),
        liningHeatC = o.optString("liningHeatC"),
        liningHeatD = o.optString("liningHeatD"),
        liningHeatE = o.optString("liningHeatE"),
        priorCumulativeKg = o.optDouble("priorCumulativeKg", 0.0),
        preparedBy = o.optString("preparedBy"),
        checkedBy = o.optString("checkedBy"),
        approvedBy = o.optString("approvedBy"),
        notes = o.optString("notes"),
    )

    private fun parseHeat(o: JSONObject): HeatRecord {
        val castingsArr = o.optJSONArray("castings") ?: JSONArray()
        val castings = mutableListOf<CastingItem>()
        for (i in 0 until castingsArr.length()) {
            val c = castingsArr.getJSONObject(i)
            castings.add(CastingItem(c.optString("name"), c.optString("qty")))
        }
        return HeatRecord(
            id = o.optString("id"),
            userId = LOCAL_USER_ID,
            logsheetId = o.optString("logsheetId"),
            srNo = o.optInt("srNo", 1),
            furnace = o.optString("furnace", "B").uppercase().takeIf { it in setOf("A", "B", "C", "D", "E") } ?: "B",
            grade = o.optString("grade", "HK"),
            heatNo = o.optString("heatNo"),
            bathMetalKg = o.optDouble("bathMetalKg", 0.0),
            measuredTempC = o.optDouble("measuredTempC", 0.0),
            baseCharge = jsonToMap(o.optJSONObject("baseCharge")),
            lateAddition = jsonToMap(o.optJSONObject("lateAddition")),
            totalChargeKg = o.optDouble("totalChargeKg", 0.0),
            initialTimeMinutes = o.optInt("initialTimeMinutes", 0),
            finalTimeMinutes = o.optInt("finalTimeMinutes", 0),
            durationMinutes = o.optInt("durationMinutes", 0),
            kgPerHr = o.optDouble("kgPerHr", 0.0),
            initialUnit = o.optDouble("initialUnit", 0.0),
            finalUnit = o.optDouble("finalUnit", 0.0),
            unitDiff = o.optDouble("unitDiff", 0.0),
            unitsPerKg = o.optDouble("unitsPerKg", 0.0),
            timeLossMinutes = o.optInt("timeLossMinutes", 0),
            holdNote = o.optString("holdNote"),
            castings = castings,
            chemistry = jsonToMap(o.optJSONObject("chemistry")),
        )
    }

    private fun mapToJson(map: Map<String, Double>): JSONObject = JSONObject().apply {
        map.forEach { (k, v) -> put(k, v) }
    }

    private fun jsonToMap(o: JSONObject?): Map<String, Double> {
        if (o == null) return emptyMap()
        val result = mutableMapOf<String, Double>()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            result[k] = o.optDouble(k, 0.0)
        }
        return result
    }

    companion object {
        const val LOCAL_USER_ID = "local_device_user"
        private const val FILE_NAME = "meltlog_local_store.json"
        private const val TAG = "LocalMeltLogRepo"
    }
}
