package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ExtractedHeatDraft
import com.example.data.model.DaySummary
import com.example.data.model.FoundrySchema
import com.example.data.model.HeatRecord
import com.example.data.model.Logsheet
import com.example.data.model.MeltCalculations
import com.example.data.model.ProductionTrendAggregator
import com.example.data.model.SampleLogsheetData
import com.example.data.model.TrendMetric
import com.example.data.model.TrendPeriod
import com.example.data.model.TrendSummary
import com.example.data.repository.MeltLogDataSource
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActiveDayState(
    val logsheet: Logsheet? = null,
    val heats: List<HeatRecord> = emptyList(),
    val summary: DaySummary = MeltCalculations.summarizeDay(null, emptyList()),
)

@OptIn(ExperimentalCoroutinesApi::class)
class MeltLogViewModel(
    private val repository: MeltLogDataSource,
    val currentUserId: String,
) : ViewModel() {

    private val _selectedLogsheetId = MutableStateFlow<String?>(null)
    val selectedLogsheetId: StateFlow<String?> = _selectedLogsheetId.asStateFlow()

    private val _furnaceFilter = MutableStateFlow("ALL") // "ALL", "A".."E"
    val furnaceFilter: StateFlow<String> = _furnaceFilter.asStateFlow()

    private val _trendPeriod = MutableStateFlow(TrendPeriod.DAILY)
    val trendPeriod: StateFlow<TrendPeriod> = _trendPeriod.asStateFlow()

    private val _trendMetric = MutableStateFlow(TrendMetric.TOTAL_CHARGE)
    val trendMetric: StateFlow<TrendMetric> = _trendMetric.asStateFlow()

    private val _trendFurnaceFilter = MutableStateFlow("ALL")
    val trendFurnaceFilter: StateFlow<String> = _trendFurnaceFilter.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var didAutoSeedCheck = false

    val logsheetsState: StateFlow<UiState<List<Logsheet>>> =
        repository.observeLogsheets(currentUserId)
            .onEach { list ->
                if (list.isEmpty() && !didAutoSeedCheck) {
                    didAutoSeedCheck = true
                    seedSampleData(silent = true)
                } else {
                    didAutoSeedCheck = true
                    val current = _selectedLogsheetId.value
                    if (current == null || list.none { it.id == current }) {
                        _selectedLogsheetId.value = list.firstOrNull()?.id
                    }
                }
            }
            .map<List<Logsheet>, UiState<List<Logsheet>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Error observing logsheets", root)
                emit(UiState.Error(root.message ?: "Failed to load logsheets"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    private val activeHeatsFlow = _selectedLogsheetId
        .flatMapLatest { sheetId ->
            if (sheetId.isNullOrBlank()) {
                flowOf<UiState<List<HeatRecord>>>(UiState.Success(emptyList()))
            } else {
                repository.observeHeats(currentUserId, sheetId)
                    .map<List<HeatRecord>, UiState<List<HeatRecord>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        val root = fsErr ?: error
                        Log.w(TAG, "Error observing heats", root)
                        emit(UiState.Error(root.message ?: "Failed to load heats"))
                    }
            }
        }

    val activeDayState: StateFlow<UiState<ActiveDayState>> = combine(
        logsheetsState,
        _selectedLogsheetId,
        activeHeatsFlow,
    ) { sheetsUi, selectedId, heatsUi ->
        when {
            sheetsUi is UiState.Error -> UiState.Error(sheetsUi.message)
            heatsUi is UiState.Error -> UiState.Error(heatsUi.message)
            sheetsUi is UiState.Loading -> UiState.Loading
            sheetsUi is UiState.Success -> {
                val sheet = sheetsUi.data.firstOrNull { it.id == selectedId }
                    ?: sheetsUi.data.firstOrNull()
                val heats = (heatsUi as? UiState.Success)?.data ?: emptyList()
                UiState.Success(
                    ActiveDayState(
                        logsheet = sheet,
                        heats = heats,
                        summary = MeltCalculations.summarizeDay(sheet, heats),
                    )
                )
            }
            else -> UiState.Loading
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
    )

    private val allHeatsBySheetFlow: StateFlow<Map<String, List<HeatRecord>>> =
        logsheetsState
            .map { state -> (state as? UiState.Success)?.data?.map { it.id }?.sorted().orEmpty() }
            .distinctUntilChanged()
            .flatMapLatest { ids ->
                if (ids.isEmpty()) {
                    flowOf(emptyMap())
                } else {
                    repository.observeAllHeats(currentUserId, ids)
                        .catch { error ->
                            val fsErr = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fsErr == null && error is CancellationException) throw error
                            Log.w(TAG, "Error observing all heats for trends", fsErr ?: error)
                            emit(emptyMap())
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyMap(),
            )

    val trendSummary: StateFlow<TrendSummary> = combine(
        logsheetsState,
        allHeatsBySheetFlow,
        _trendPeriod,
        _trendMetric,
        _trendFurnaceFilter,
    ) { sheetsUi, heatsBySheet, period, metric, furnace ->
        val sheets = (sheetsUi as? UiState.Success)?.data.orEmpty()
        ProductionTrendAggregator.aggregate(
            logsheets = sheets,
            heatsBySheet = heatsBySheet,
            period = period,
            metric = metric,
            furnaceFilter = furnace,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ProductionTrendAggregator.aggregate(
            logsheets = emptyList(),
            heatsBySheet = emptyMap(),
            period = TrendPeriod.DAILY,
            metric = TrendMetric.TOTAL_CHARGE,
            furnaceFilter = "ALL",
        ),
    )

    fun selectLogsheet(id: String) {
        _selectedLogsheetId.value = id
    }

    fun setFurnaceFilter(filter: String) {
        _furnaceFilter.value = filter
    }

    fun setTrendPeriod(period: TrendPeriod) {
        _trendPeriod.value = period
    }

    fun setTrendMetric(metric: TrendMetric) {
        _trendMetric.value = metric
    }

    fun setTrendFurnaceFilter(filter: String) {
        _trendFurnaceFilter.value = filter
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun seedSampleData(silent: Boolean = false) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.seedSampleLogsheet()
            _isBusy.value = false
            result.onSuccess { id ->
                _selectedLogsheetId.value = id
                if (!silent) {
                    _snackbarMessage.value = "Loaded 34 F-MFG-001 sheets (01.11–17.12.2026)"
                }
            }.onFailure { err ->
                _snackbarMessage.value = "Could not load sample: ${err.localizedMessage ?: "error"}"
            }
        }
    }

    fun createNewLogsheet(
        dateIso: String,
        liningHeatA: String,
        liningHeatB: String,
        liningHeatC: String,
        liningHeatD: String,
        liningHeatE: String,
        preparedBy: String,
        priorCumulativeKg: Double,
        onCreated: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val newSheet = Logsheet(
                id = dateIso.replace(Regex("[^a-zA-Z0-9_-]"), "-"),
                userId = currentUserId,
                date = dateIso,
                formCode = FoundrySchema.DEFAULT_FORM_CODE,
                liningHeatA = liningHeatA,
                liningHeatB = liningHeatB,
                liningHeatC = liningHeatC,
                liningHeatD = liningHeatD,
                liningHeatE = liningHeatE,
                priorCumulativeKg = priorCumulativeKg,
                preparedBy = preparedBy,
            )
            val result = repository.createLogsheet(newSheet)
            _isBusy.value = false
            result.onSuccess { id ->
                _selectedLogsheetId.value = id
                _snackbarMessage.value = "Created logsheet for ${MeltCalculations.formatDisplayDate(dateIso)}"
                onCreated(id)
            }.onFailure { err ->
                _snackbarMessage.value = "Create failed: ${err.localizedMessage ?: "error"}"
            }
        }
    }

    fun updateLogsheetMetadata(logsheet: Logsheet) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateLogsheet(logsheet)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Logsheet details saved"
            }.onFailure { err ->
                _snackbarMessage.value = "Save failed: ${err.localizedMessage ?: "error"}"
            }
        }
    }

    fun deleteLogsheet(logsheetId: String, currentHeats: List<HeatRecord>) {
        viewModelScope.launch {
            _isBusy.value = true
            val heatIds = currentHeats.filter { it.logsheetId == logsheetId }.map { it.id }
            val result = repository.deleteLogsheet(logsheetId, heatIds)
            _isBusy.value = false
            result.onSuccess {
                if (_selectedLogsheetId.value == logsheetId) {
                    _selectedLogsheetId.value = null
                }
                _snackbarMessage.value = "Logsheet deleted"
            }.onFailure { err ->
                _snackbarMessage.value = "Delete failed: ${err.localizedMessage ?: "error"}"
            }
        }
    }

    fun saveHeat(heat: HeatRecord, isNew: Boolean, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveHeat(heat, isNew)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = if (isNew) {
                    "Added heat ${heat.heatNo}"
                } else {
                    "Updated heat ${heat.heatNo}"
                }
                onSaved()
            }.onFailure { err ->
                _snackbarMessage.value = "Failed to save heat: ${err.localizedMessage ?: "error"}"
            }
        }
    }

    fun deleteHeat(logsheetId: String, heat: HeatRecord, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteHeat(logsheetId, heat.id)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Deleted heat ${heat.heatNo}"
                onDeleted()
            }.onFailure { err ->
                _snackbarMessage.value = "Delete failed: ${err.localizedMessage ?: "error"}"
            }
        }
    }

    fun buildDefaultNewHeat(furnace: String = "B"): HeatRecord {
        val active = (activeDayState.value as? UiState.Success)?.data
        val logsheetId = active?.logsheet?.id ?: SampleLogsheetData.SAMPLE_LOGSHEET_ID
        val heats = active?.heats ?: emptyList()
        val nextSrNo = (heats.maxOfOrNull { it.srNo } ?: 0) + 1
        val safeFurnace = furnace.uppercase().takeIf { it in FoundrySchema.FURNACES } ?: "B"
        val sameFurnace = heats.filter { it.furnace == safeFurnace }.sortedBy { it.srNo }
        val lastSame = sameFurnace.lastOrNull()
        val suggestedInitTime = lastSame?.let { (it.finalTimeMinutes + 15) % 1440 } ?: 540
        val suggestedFinalTime = (suggestedInitTime + 90) % 1440
        val suggestedInitUnit = lastSame?.finalUnit ?: 0.0
        val nextHeatNumber = when (safeFurnace) {
            "B" -> "B-${7595 + sameFurnace.size}/${95 + sameFurnace.size}"
            "D" -> "D-${8799 + sameFurnace.size}/${35 + sameFurnace.size}"
            else -> "$safeFurnace-${1001 + sameFurnace.size}/${sameFurnace.size + 1}"
        }
        return HeatRecord(
            id = "heat_${System.currentTimeMillis()}",
            userId = currentUserId,
            logsheetId = logsheetId,
            srNo = nextSrNo,
            furnace = safeFurnace,
            grade = "HK",
            heatNo = nextHeatNumber,
            bathMetalKg = 0.0,
            measuredTempC = 1650.0,
            initialTimeMinutes = suggestedInitTime,
            finalTimeMinutes = suggestedFinalTime,
            durationMinutes = 90,
            initialUnit = suggestedInitUnit,
            finalUnit = suggestedInitUnit,
            timeLossMinutes = if (lastSame != null) MeltCalculations.computeInterHeatTimeLoss(lastSame.finalTimeMinutes, suggestedInitTime) else 0,
        )
    }

    fun importScannedDrafts(
        drafts: List<ExtractedHeatDraft>,
        createSheetForDetectedDate: Boolean,
        onDone: () -> Unit = {},
    ) {
        if (drafts.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val activeSheet = (activeDayState.value as? UiState.Success)?.data?.logsheet
                val allSheets = (logsheetsState.value as? UiState.Success)?.data ?: emptyList()

                val targetDateIso = if (createSheetForDetectedDate) {
                    drafts.map { it.dateIso }.filter { it.isNotBlank() }.minOrNull()
                        ?: activeSheet?.date
                        ?: "2026-12-15"
                } else {
                    activeSheet?.date
                        ?: drafts.firstOrNull()?.dateIso
                        ?: "2026-12-15"
                }

                val existingTargetSheet = allSheets.firstOrNull { it.date == targetDateIso }
                val targetSheetId: String
                if (existingTargetSheet != null) {
                    targetSheetId = existingTargetSheet.id
                } else if (!createSheetForDetectedDate && activeSheet != null) {
                    targetSheetId = activeSheet.id
                } else {
                    val sheetId = targetDateIso.replace(Regex("[^a-zA-Z0-9_-]"), "-")
                    val newSheet = Logsheet(
                        id = sheetId,
                        userId = currentUserId,
                        date = targetDateIso,
                        formCode = FoundrySchema.DEFAULT_FORM_CODE,
                        preparedBy = activeSheet?.preparedBy.orEmpty(),
                        notes = "Auto-fed from Charge Calculation Register photo(s)",
                    )
                    val createRes = repository.createLogsheet(newSheet)
                    if (createRes.isFailure) {
                        _snackbarMessage.value = "Could not create $targetDateIso logsheet: ${createRes.exceptionOrNull()?.localizedMessage}"
                        return@launch
                    }
                    targetSheetId = createRes.getOrThrow()
                }

                val existingHeats = try {
                    repository.observeHeats(currentUserId, targetSheetId).first()
                } catch (_: Exception) {
                    emptyList()
                }
                var nextSrNo = (existingHeats.maxOfOrNull { it.srNo } ?: 0) + 1
                val lastUnitByFurnace = mutableMapOf<String, Double>()
                existingHeats.sortedBy { it.finalUnit }.forEach { h ->
                    if (h.finalUnit > 0) {
                        lastUnitByFurnace[h.furnace] = h.finalUnit
                    }
                }

                val ordered = drafts.sortedWith(
                    compareBy<ExtractedHeatDraft>({ it.furnace }, { if (it.finalUnit > 0) it.finalUnit else Double.MAX_VALUE }, { it.startTimeMinutes })
                )

                var savedCount = 0
                var failCount = 0
                ordered.forEach { draft ->
                    val baseRecord = draft.toHeatRecord(
                        userId = currentUserId,
                        logsheetId = targetSheetId,
                        srNo = nextSrNo,
                    )
                    val prevUnit = lastUnitByFurnace[baseRecord.furnace] ?: 0.0
                    val chainedInitUnit = if (prevUnit > 0.0 && baseRecord.finalUnit >= prevUnit) prevUnit else 0.0
                    val unitDiff = if (chainedInitUnit > 0.0) {
                        MeltCalculations.computeUnitDiff(chainedInitUnit, baseRecord.finalUnit)
                    } else 0.0
                    val unitsPerKg = MeltCalculations.computeUnitsPerKg(unitDiff, baseRecord.totalChargeKg)

                    val finalRecord = baseRecord.copy(
                        initialUnit = chainedInitUnit,
                        unitDiff = unitDiff,
                        unitsPerKg = unitsPerKg,
                    )
                    val res = repository.saveHeat(finalRecord, isNew = true)
                    if (res.isSuccess) {
                        savedCount++
                        nextSrNo++
                        if (finalRecord.finalUnit > 0.0) {
                            lastUnitByFurnace[finalRecord.furnace] = finalRecord.finalUnit
                        }
                    } else {
                        failCount++
                    }
                }

                _selectedLogsheetId.value = targetSheetId
                _furnaceFilter.value = "ALL"
                _snackbarMessage.value = if (failCount == 0) {
                    "Auto-fed $savedCount heat${if (savedCount == 1) "" else "s"} into ${MeltCalculations.formatDisplayDate(targetDateIso)}"
                } else {
                    "Imported $savedCount heat(s); $failCount failed"
                }
                if (savedCount > 0) onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto-feed import failed", e)
                _snackbarMessage.value = "Import failed: ${e.localizedMessage ?: "error"}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun applySpectrometerChemistry(
        drafts: List<com.example.ai.ExtractedChemistryDraft>,
        onDone: () -> Unit = {},
    ) {
        val applicable = drafts.filter { it.selected && it.matchedHeatId != null }
        if (applicable.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val active = (activeDayState.value as? UiState.Success)?.data
                val sheet = active?.logsheet ?: run {
                    _snackbarMessage.value = "No active logsheet selected"
                    return@launch
                }
                val heatsById = active.heats.associateBy { it.id }
                var updatedCount = 0
                var failCount = 0

                applicable.forEach { draft ->
                    val target = heatsById[draft.matchedHeatId] ?: return@forEach
                    val mergedChem = com.example.ai.SpectrometerMatcher.mergeChemistry(
                        existing = target.chemistry,
                        incoming = draft.chemistry,
                    )
                    val updated = target.copy(chemistry = mergedChem)
                    val res = repository.saveHeat(updated, isNew = false)
                    if (res.isSuccess) {
                        updatedCount++
                    } else {
                        failCount++
                    }
                }

                _snackbarMessage.value = if (failCount == 0) {
                    "Updated chemistry for $updatedCount heat${if (updatedCount == 1) "" else "s"} on ${MeltCalculations.formatDisplayDate(sheet.date)}"
                } else {
                    "Updated $updatedCount heat(s); $failCount failed"
                }
                if (updatedCount > 0) onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Spectrometer apply failed", e)
                _snackbarMessage.value = "Chemistry update failed: ${e.localizedMessage ?: "error"}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun buildCsvText(): String? {
        val active = (activeDayState.value as? UiState.Success)?.data ?: return null
        val sheet = active.logsheet ?: return null
        return MeltCalculations.buildCsvExport(sheet, active.heats)
    }

    private companion object {
        const val TAG = "MeltLogVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
