package com.example.ai

import android.net.Uri
import com.example.data.model.CastingItem
import com.example.data.model.FoundrySchema
import com.example.data.model.HeatRecord
import com.example.data.model.MeltCalculations
import java.util.Locale

enum class ScanAccuracyMode(val label: String, val subtitle: String) {
    STANDARD("Standard", "Fast · Gemini Hydrogen Low"),
    DEEP_READ("Deep Read", "Best for messy/faint ink"),
}

enum class ScanConfidence(val label: String) {
    HIGH("High"),
    CHECK("Check"),
    VERIFY("Verify"),
}

data class SelectedScanPage(
    val id: String,
    val uri: Uri,
    val label: String,
    val rotationDegrees: Int = 0,
    val status: ScanPageStatus = ScanPageStatus.PENDING,
    val extractedCount: Int = 0,
    val errorMessage: String? = null,
)

enum class ScanPageStatus {
    PENDING,
    SCANNING,
    DONE,
    EMPTY,
    ERROR,
}

data class ExtractedMaterialEntry(
    val materialKey: String,
    val rawLabel: String,
    val kg: Double,
)

data class ExtractedCastingEntry(
    val name: String,
    val serialNo: String,
    val qty: String,
)

data class ExtractedHeatDraft(
    val id: String,
    val sourcePageIndex: Int,
    val selected: Boolean = true,
    val dateIso: String,
    val furnace: String,
    val heatNo: String,
    val grade: String,
    val bathMetalKg: Double,
    val baseCharge: Map<String, Double>,
    val lateAddition: Map<String, Double>,
    val unmappedMaterials: List<ExtractedMaterialEntry>,
    val paperTotalChargeKg: Double,
    val measuredTempC: Double,
    val startTimeMinutes: Int,
    val offTimeMinutes: Int,
    val finalUnit: Double,
    val timeLossMinutes: Int,
    val holdNote: String,
    val castings: List<ExtractedCastingEntry>,
    val warnings: List<String>,
    val modelConfidence: ScanConfidence = ScanConfidence.HIGH,
    val confidence: ScanConfidence = ScanConfidence.HIGH,
    val confidenceReason: String = "",
    val isDuplicate: Boolean = false,
    val estimatedUnitDiff: Double = 0.0,
    val estimatedUnitsPerKg: Double = 0.0,
) {
    val computedTotalChargeKg: Double
        get() = MeltCalculations.computeTotalCharge(baseCharge, lateAddition)

    val paperDiffKg: Double?
        get() = if (paperTotalChargeKg > 0.0) computedTotalChargeKg - paperTotalChargeKg else null

    val isOverfilled: Boolean
        get() = MeltCalculations.isOverfilled(furnace, computedTotalChargeKg)

    val fillPercent: Double
        get() = MeltCalculations.computeFillPercent(furnace, computedTotalChargeKg)

    fun toHeatRecord(
        userId: String,
        logsheetId: String,
        srNo: Int,
    ): HeatRecord {
        val safeFurnace = furnace.uppercase(Locale.US).takeIf { it in FoundrySchema.FURNACES } ?: "B"
        val duration = if (startTimeMinutes != offTimeMinutes) {
            MeltCalculations.computeDurationMinutes(startTimeMinutes, offTimeMinutes)
        } else 0
        val totalCharge = computedTotalChargeKg
        val kgPerHr = MeltCalculations.computeKgPerHr(totalCharge, duration)
        val noteParts = mutableListOf<String>()
        if (holdNote.isNotBlank()) noteParts.add(holdNote.trim())
        if (unmappedMaterials.isNotEmpty()) {
            val unmappedSummary = unmappedMaterials.joinToString(", ") {
                "${it.rawLabel} ${MeltCalculations.formatWeight(it.kg)}kg"
            }
            noteParts.add("Other RM: $unmappedSummary")
        }
        val mappedCastings = castings.map { item ->
            val combinedName = if (item.serialNo.isNotBlank() && item.serialNo != "-") {
                "${item.name} · Sl ${item.serialNo}".trim()
            } else {
                item.name.trim()
            }
            CastingItem(name = combinedName, qty = item.qty.trim())
        }.filter { it.name.isNotBlank() }

        return HeatRecord(
            id = "scan_${System.currentTimeMillis()}_${srNo}_${(100..999).random()}",
            userId = userId,
            logsheetId = logsheetId,
            srNo = srNo,
            furnace = safeFurnace,
            grade = grade.trim().ifBlank { "HK" },
            heatNo = heatNo.trim().ifBlank { "$safeFurnace-$srNo" },
            bathMetalKg = bathMetalKg.coerceAtLeast(0.0),
            measuredTempC = measuredTempC.coerceAtLeast(0.0),
            baseCharge = baseCharge.filterValues { it > 0.0 },
            lateAddition = lateAddition.filterValues { it > 0.0 },
            totalChargeKg = totalCharge,
            initialTimeMinutes = startTimeMinutes.coerceIn(0, 1439),
            finalTimeMinutes = offTimeMinutes.coerceIn(0, 1439),
            durationMinutes = duration,
            kgPerHr = kgPerHr,
            initialUnit = 0.0,
            finalUnit = finalUnit.coerceAtLeast(0.0),
            unitDiff = 0.0,
            unitsPerKg = 0.0,
            timeLossMinutes = timeLossMinutes.coerceAtLeast(0),
            holdNote = noteParts.joinToString(" | "),
            castings = mappedCastings,
            chemistry = emptyMap(),
        )
    }
}

sealed interface ScanUiState {
    data object Idle : ScanUiState
    data class Scanning(
        val currentPage: Int,
        val totalPages: Int,
        val foundSoFar: Int,
        val accuracyMode: ScanAccuracyMode = ScanAccuracyMode.STANDARD,
    ) : ScanUiState
    data class Review(
        val drafts: List<ExtractedHeatDraft>,
        val pageWarnings: List<String> = emptyList(),
    ) : ScanUiState
    data class Error(
        val message: String,
    ) : ScanUiState
}
