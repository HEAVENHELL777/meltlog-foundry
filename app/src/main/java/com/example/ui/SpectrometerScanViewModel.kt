package com.example.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ExtractedChemistryDraft
import com.example.ai.PdfPageRenderer
import com.example.ai.ScanPageStatus
import com.example.ai.SelectedSpectroSource
import com.example.ai.SpectroScanUiState
import com.example.ai.SpectrometerExtractor
import com.example.ai.SpectrometerMatcher
import com.example.data.model.HeatRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SpectrometerScanViewModel : ViewModel() {

    private val extractor = SpectrometerExtractor()

    private val _sources = MutableStateFlow<List<SelectedSpectroSource>>(emptyList())
    val sources: StateFlow<List<SelectedSpectroSource>> = _sources.asStateFlow()

    private val _uiState = MutableStateFlow<SpectroScanUiState>(SpectroScanUiState.Idle)
    val uiState: StateFlow<SpectroScanUiState> = _uiState.asStateFlow()

    private val _enhanceContrast = MutableStateFlow(false)
    val enhanceContrast: StateFlow<Boolean> = _enhanceContrast.asStateFlow()

    fun setEnhanceContrast(enabled: Boolean) {
        _enhanceContrast.value = enabled
    }

    fun addImages(uris: List<Uri>, context: Context) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val current = _sources.value.toMutableList()
            uris.forEach { uri ->
                if (current.size >= MAX_SOURCES) return@forEach
                if (current.any { it.uri == uri }) return@forEach
                val name = resolveDisplayName(context, uri) ?: "Photo ${current.size + 1}"
                current.add(
                    SelectedSpectroSource(
                        id = "spec_img_${System.nanoTime()}_${current.size}",
                        uri = uri,
                        isPdf = false,
                        label = name,
                        pageCount = 1,
                    )
                )
            }
            _sources.value = current
            if (_uiState.value is SpectroScanUiState.Error) {
                _uiState.value = SpectroScanUiState.Idle
            }
        }
    }

    fun addPdfs(uris: List<Uri>, context: Context) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val current = _sources.value.toMutableList()
            for (uri in uris) {
                if (current.size >= MAX_SOURCES) break
                if (current.any { it.uri == uri }) continue
                val pageCount = withContext(Dispatchers.IO) {
                    PdfPageRenderer.getPageCount(context, uri)
                }.coerceAtLeast(1).coerceAtMost(PdfPageRenderer.MAX_PAGES_PER_PDF)
                val name = resolveDisplayName(context, uri) ?: "Report ${current.size + 1}.pdf"
                current.add(
                    SelectedSpectroSource(
                        id = "spec_pdf_${System.nanoTime()}_${current.size}",
                        uri = uri,
                        isPdf = true,
                        label = name,
                        pageCount = pageCount,
                    )
                )
            }
            _sources.value = current
            if (_uiState.value is SpectroScanUiState.Error) {
                _uiState.value = SpectroScanUiState.Idle
            }
        }
    }

    fun rotateSource90(id: String) {
        _sources.value = _sources.value.map { s ->
            if (s.id == id && !s.isPdf) s.copy(rotationDegrees = (s.rotationDegrees + 90) % 360) else s
        }
    }

    fun removeSource(id: String) {
        _sources.value = _sources.value.filterNot { it.id == id }
        if (_sources.value.isEmpty()) {
            _uiState.value = SpectroScanUiState.Idle
        }
    }

    fun clearAll() {
        _sources.value = emptyList()
        _uiState.value = SpectroScanUiState.Idle
    }

    fun resetToPicker() {
        _uiState.value = SpectroScanUiState.Idle
    }

    fun startExtraction(context: Context, targetHeats: List<HeatRecord>) {
        val currentSources = _sources.value
        if (currentSources.isEmpty()) return
        if (_uiState.value is SpectroScanUiState.Scanning) return

        viewModelScope.launch {
            val totalSteps = currentSources.sumOf { if (it.isPdf) it.pageCount else 1 }
            var completedSteps = 0
            val collected = mutableListOf<ExtractedChemistryDraft>()
            val warnings = mutableListOf<String>()

            val updatedSources = currentSources.map {
                it.copy(status = ScanPageStatus.PENDING, extractedCount = 0, errorMessage = null)
            }.toMutableList()
            _sources.value = updatedSources.toList()

            try {
                for (i in updatedSources.indices) {
                    val src = updatedSources[i]
                    updatedSources[i] = src.copy(status = ScanPageStatus.SCANNING)
                    _sources.value = updatedSources.toList()

                    try {
                        val pageResults = mutableListOf<ExtractedChemistryDraft>()
                        if (src.isPdf) {
                            for (p in 0 until src.pageCount) {
                                completedSteps++
                                _uiState.value = SpectroScanUiState.Scanning(
                                    currentStep = completedSteps,
                                    totalSteps = totalSteps,
                                    currentLabel = "${src.label} (p.${p + 1}/${src.pageCount})",
                                    foundSoFar = collected.size + pageResults.size,
                                )
                                val extracted = extractor.extractFromPdfPage(
                                    context = context,
                                    uri = src.uri,
                                    pageIndex = p,
                                    sourceIndex = i,
                                    sourceLabel = src.label,
                                )
                                pageResults.addAll(extracted)
                            }
                        } else {
                            completedSteps++
                            _uiState.value = SpectroScanUiState.Scanning(
                                currentStep = completedSteps,
                                totalSteps = totalSteps,
                                currentLabel = src.label,
                                foundSoFar = collected.size,
                            )
                            val extracted = extractor.extractFromImage(
                                context = context,
                                uri = src.uri,
                                sourceIndex = i,
                                sourceLabel = src.label,
                                rotationDegrees = src.rotationDegrees,
                                enhanceContrast = _enhanceContrast.value,
                            )
                            pageResults.addAll(extracted)
                        }

                        val matched = pageResults.map { SpectrometerMatcher.matchAndValidate(it, targetHeats) }
                        collected.addAll(matched)
                        updatedSources[i] = src.copy(
                            status = if (matched.isEmpty()) ScanPageStatus.EMPTY else ScanPageStatus.DONE,
                            extractedCount = matched.size,
                        )
                    } catch (e: TimeoutCancellationException) {
                        warnings.add("${src.label}: timed out — try again.")
                        updatedSources[i] = src.copy(status = ScanPageStatus.ERROR, errorMessage = "Timed out")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(VM_TAG, "Failed extracting ${src.label}", e)
                        warnings.add("${src.label}: ${e.localizedMessage ?: "Extraction failed"}")
                        updatedSources[i] = src.copy(
                            status = ScanPageStatus.ERROR,
                            errorMessage = e.localizedMessage ?: "Failed",
                        )
                    }
                    _sources.value = updatedSources.toList()
                }

                if (collected.isEmpty()) {
                    _uiState.value = SpectroScanUiState.Error(
                        warnings.firstOrNull()
                            ?: "No chemical analysis readings detected. Ensure the element table is clear and legible."
                    )
                } else {
                    _uiState.value = SpectroScanUiState.Review(
                        drafts = collected,
                        warnings = warnings,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Extraction failed", e)
                _uiState.value = SpectroScanUiState.Error(e.localizedMessage ?: "Extraction failed")
            }
        }
    }

    fun toggleDraftSelected(id: String) {
        val review = _uiState.value as? SpectroScanUiState.Review ?: return
        _uiState.value = review.copy(
            drafts = review.drafts.map { if (it.id == id) it.copy(selected = !it.selected) else it }
        )
    }

    fun selectAllMatched() {
        val review = _uiState.value as? SpectroScanUiState.Review ?: return
        _uiState.value = review.copy(
            drafts = review.drafts.map { it.copy(selected = it.matchedHeatId != null) }
        )
    }

    fun assignTargetHeat(draftId: String, targetHeat: HeatRecord) {
        val review = _uiState.value as? SpectroScanUiState.Review ?: return
        _uiState.value = review.copy(
            drafts = review.drafts.map { d ->
                if (d.id == draftId) {
                    val hasExisting = targetHeat.chemistry.values.any { it > 0.0 }
                    d.copy(
                        matchedHeatId = targetHeat.id,
                        matchedHeatNo = targetHeat.heatNo,
                        matchedGrade = targetHeat.grade,
                        existingHasChemistry = hasExisting,
                        selected = true,
                    )
                } else d
            }
        )
    }

    fun updateDraftChemistry(draftId: String, updatedChem: Map<String, Double>, targetHeats: List<HeatRecord>) {
        val review = _uiState.value as? SpectroScanUiState.Review ?: return
        _uiState.value = review.copy(
            drafts = review.drafts.map { d ->
                if (d.id == draftId) {
                    SpectrometerMatcher.matchAndValidate(d.copy(chemistry = updatedChem), targetHeats)
                } else d
            }
        )
    }

    fun rematchAll(targetHeats: List<HeatRecord>) {
        val review = _uiState.value as? SpectroScanUiState.Review ?: return
        _uiState.value = review.copy(
            drafts = review.drafts.map { SpectrometerMatcher.matchAndValidate(it, targetHeats) }
        )
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val MAX_SOURCES = 12
        private const val VM_TAG = "SpectroScanVM"
    }
}
