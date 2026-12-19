package com.example.ai

import android.net.Uri

data class SelectedSpectroSource(
    val id: String,
    val uri: Uri,
    val isPdf: Boolean,
    val label: String,
    val pageCount: Int = 1,
    val rotationDegrees: Int = 0,
    val status: ScanPageStatus = ScanPageStatus.PENDING,
    val extractedCount: Int = 0,
    val errorMessage: String? = null,
)

data class ExtractedChemistryDraft(
    val id: String,
    val sourceIndex: Int,
    val sourcePageNumber: Int = 1,
    val sourceLabel: String = "",
    val isPdfSource: Boolean = false,
    val selected: Boolean = true,
    val rawHeatNo: String,
    val grade: String,
    val dateIso: String = "",
    val sampleType: String = "",
    val checkedBy: String = "",
    val chemistry: Map<String, Double>,
    val extraNotes: String = "",
    val matchedHeatId: String? = null,
    val matchedHeatNo: String? = null,
    val matchedGrade: String? = null,
    val existingHasChemistry: Boolean = false,
    val modelConfidence: ScanConfidence = ScanConfidence.HIGH,
    val confidence: ScanConfidence = ScanConfidence.HIGH,
    val confidenceReason: String = "",
)

sealed interface SpectroScanUiState {
    data object Idle : SpectroScanUiState
    data class Scanning(
        val currentStep: Int,
        val totalSteps: Int,
        val currentLabel: String,
        val foundSoFar: Int,
    ) : SpectroScanUiState
    data class Review(
        val drafts: List<ExtractedChemistryDraft>,
        val warnings: List<String> = emptyList(),
    ) : SpectroScanUiState
    data class Error(val message: String) : SpectroScanUiState
}
