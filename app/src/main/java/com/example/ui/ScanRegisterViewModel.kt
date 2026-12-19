package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ExtractedHeatDraft
import com.example.ai.RegisterSheetExtractor
import com.example.ai.ScanAccuracyMode
import com.example.ai.ScanPageStatus
import com.example.ai.ScanUiState
import com.example.ai.ScanValidator
import com.example.ai.SelectedScanPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ScanRegisterViewModel(
    private val extractor: RegisterSheetExtractor = RegisterSheetExtractor(),
) : ViewModel() {

    private val _pages = MutableStateFlow<List<SelectedScanPage>>(emptyList())
    val pages: StateFlow<List<SelectedScanPage>> = _pages.asStateFlow()

    private val _uiState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private val _createSheetForDetectedDate = MutableStateFlow(true)
    val createSheetForDetectedDate: StateFlow<Boolean> = _createSheetForDetectedDate.asStateFlow()

    private val _enhanceContrast = MutableStateFlow(true)
    val enhanceContrast: StateFlow<Boolean> = _enhanceContrast.asStateFlow()

    private val _accuracyMode = MutableStateFlow(ScanAccuracyMode.STANDARD)
    val accuracyMode: StateFlow<ScanAccuracyMode> = _accuracyMode.asStateFlow()

    private var scanJob: Job? = null

    fun addImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _pages.update { current ->
            val existing = current.map { it.uri }.toSet()
            val added = uris.filterNot { it in existing }.take((MAX_PAGES - current.size).coerceAtLeast(0))
            current + added.mapIndexed { idx, uri ->
                SelectedScanPage(
                    id = "page_${System.nanoTime()}_$idx",
                    uri = uri,
                    label = "Sheet ${current.size + idx + 1}",
                )
            }
        }
        if (_uiState.value is ScanUiState.Error) {
            _uiState.value = ScanUiState.Idle
        }
    }

    fun removePage(id: String) {
        _pages.update { list ->
            list.filterNot { it.id == id }.mapIndexed { idx, page ->
                page.copy(label = "Sheet ${idx + 1}")
            }
        }
    }

    fun rotatePage(id: String) {
        _pages.update { list ->
            list.map { page ->
                if (page.id == id) {
                    page.copy(rotationDegrees = (page.rotationDegrees + 90) % 360)
                } else {
                    page
                }
            }
        }
    }

    fun setEnhanceContrast(enabled: Boolean) {
        _enhanceContrast.value = enabled
    }

    fun setAccuracyMode(mode: ScanAccuracyMode) {
        _accuracyMode.value = mode
    }

    fun setCreateSheetForDetectedDate(enabled: Boolean) {
        _createSheetForDetectedDate.value = enabled
    }

    fun startExtraction(context: Context, fallbackDateIso: String) {
        val currentPages = _pages.value
        if (currentPages.isEmpty()) return
        val enhance = _enhanceContrast.value
        val mode = _accuracyMode.value

        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val allDrafts = mutableListOf<ExtractedHeatDraft>()
            val pageWarnings = mutableListOf<String>()
            var lastError: String? = null

            _pages.update { list ->
                list.map { it.copy(status = ScanPageStatus.PENDING, extractedCount = 0, errorMessage = null) }
            }

            try {
                currentPages.forEachIndexed { index, page ->
                    _uiState.value = ScanUiState.Scanning(
                        currentPage = index + 1,
                        totalPages = currentPages.size,
                        foundSoFar = allDrafts.size,
                        accuracyMode = mode,
                    )
                    updatePageStatus(page.id, ScanPageStatus.SCANNING)

                    try {
                        val extracted = extractor.extractHeatsFromPage(
                            context = context.applicationContext,
                            uri = page.uri,
                            pageIndex = index,
                            fallbackDateIso = fallbackDateIso,
                            rotationDegrees = page.rotationDegrees,
                            enhanceContrast = enhance,
                            accuracyMode = mode,
                        )
                        allDrafts.addAll(extracted)
                        updatePageStatus(
                            id = page.id,
                            status = if (extracted.isEmpty()) ScanPageStatus.EMPTY else ScanPageStatus.DONE,
                            extractedCount = extracted.size,
                        )
                    } catch (e: TimeoutCancellationException) {
                        Log.e(TAG, "Timed out scanning ${page.label}", e)
                        val msg = "${page.label} timed out. Try Standard mode or retake closer."
                        lastError = msg
                        pageWarnings.add(msg)
                        updatePageStatus(page.id, ScanPageStatus.ERROR, error = msg)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed scanning ${page.label}", e)
                        val msg = e.localizedMessage ?: "Failed to read ${page.label}"
                        lastError = msg
                        pageWarnings.add("${page.label}: $msg")
                        updatePageStatus(page.id, ScanPageStatus.ERROR, error = msg)
                    }
                }

                val validated = ScanValidator.validateBatch(allDrafts)
                _uiState.value = when {
                    validated.isNotEmpty() -> ScanUiState.Review(
                        drafts = validated,
                        pageWarnings = pageWarnings,
                    )
                    lastError != null -> ScanUiState.Error(lastError)
                    else -> ScanUiState.Error(
                        "No filled heats were detected on the selected photo(s). Make sure the Heat wise Charge Calculation Register is upright, clearly lit, and not blank."
                    )
                }
            } catch (e: CancellationException) {
                _uiState.value = ScanUiState.Idle
                throw e
            }
        }
    }

    /**
     * Re-reads a single page in Deep Read mode and replaces only that page's drafts in Review,
     * preserving all other sheets and re-running batch validation.
     */
    fun rescanPageInDeepRead(
        context: Context,
        pageIndex: Int,
        fallbackDateIso: String,
    ) {
        val currentReview = _uiState.value as? ScanUiState.Review ?: return
        val currentPages = _pages.value
        val page = currentPages.getOrNull(pageIndex) ?: return

        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val previousDrafts = currentReview.drafts
            val previousWarnings = currentReview.pageWarnings
            _uiState.value = ScanUiState.Scanning(
                currentPage = 1,
                totalPages = 1,
                foundSoFar = previousDrafts.count { it.sourcePageIndex != pageIndex },
                accuracyMode = ScanAccuracyMode.DEEP_READ,
            )
            updatePageStatus(page.id, ScanPageStatus.SCANNING)

            try {
                val rescanned = extractor.extractHeatsFromPage(
                    context = context.applicationContext,
                    uri = page.uri,
                    pageIndex = pageIndex,
                    fallbackDateIso = fallbackDateIso,
                    rotationDegrees = page.rotationDegrees,
                    enhanceContrast = _enhanceContrast.value,
                    accuracyMode = ScanAccuracyMode.DEEP_READ,
                )
                updatePageStatus(
                    id = page.id,
                    status = if (rescanned.isEmpty()) ScanPageStatus.EMPTY else ScanPageStatus.DONE,
                    extractedCount = rescanned.size,
                )

                val keptOther = previousDrafts.filterNot { it.sourcePageIndex == pageIndex }
                val merged = (keptOther + rescanned).sortedBy { it.sourcePageIndex }
                val validated = ScanValidator.validateBatch(merged)
                val updatedWarnings = previousWarnings.filterNot { it.startsWith(page.label) }
                _uiState.value = ScanUiState.Review(
                    drafts = validated,
                    pageWarnings = updatedWarnings,
                )
            } catch (e: CancellationException) {
                _uiState.value = currentReview
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Deep re-read failed for ${page.label}", e)
                val msg = "${page.label} re-read failed: ${e.localizedMessage ?: "error"}"
                updatePageStatus(page.id, ScanPageStatus.ERROR, error = msg)
                _uiState.value = currentReview.copy(
                    pageWarnings = (previousWarnings + msg).distinct(),
                )
            }
        }
    }

    fun cancelExtraction() {
        scanJob?.cancel()
        scanJob = null
        _uiState.value = ScanUiState.Idle
    }

    fun toggleDraftSelected(draftId: String) {
        val current = _uiState.value as? ScanUiState.Review ?: return
        _uiState.value = current.copy(
            drafts = current.drafts.map { if (it.id == draftId) it.copy(selected = !it.selected) else it }
        )
    }

    fun setAllDraftsSelected(selected: Boolean) {
        val current = _uiState.value as? ScanUiState.Review ?: return
        _uiState.value = current.copy(drafts = current.drafts.map { it.copy(selected = selected) })
    }

    fun updateDraft(updated: ExtractedHeatDraft) {
        val current = _uiState.value as? ScanUiState.Review ?: return
        val replaced = current.drafts.map { if (it.id == updated.id) updated else it }
        val revalidated = ScanValidator.validateBatch(replaced)
        _uiState.value = current.copy(drafts = revalidated)
    }

    fun resetToPicker() {
        scanJob?.cancel()
        scanJob = null
        _uiState.value = ScanUiState.Idle
    }

    fun clearAll() {
        scanJob?.cancel()
        scanJob = null
        _pages.value = emptyList()
        _uiState.value = ScanUiState.Idle
    }

    private fun updatePageStatus(
        id: String,
        status: ScanPageStatus,
        extractedCount: Int = 0,
        error: String? = null,
    ) {
        _pages.update { list ->
            list.map {
                if (it.id == id) {
                    it.copy(status = status, extractedCount = extractedCount, errorMessage = error)
                } else {
                    it
                }
            }
        }
    }

    companion object {
        private const val TAG = "ScanRegisterVM"
        const val MAX_PAGES = 10
    }
}
