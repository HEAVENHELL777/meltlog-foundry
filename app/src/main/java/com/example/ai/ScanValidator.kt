package com.example.ai

import com.example.data.model.FoundrySchema
import com.example.data.model.MeltCalculations
import java.util.Locale
import kotlin.math.abs

/**
 * Pure-Kotlin cross-field and cross-heat validator for extracted handwritten register drafts.
 * Runs right after AI extraction and again whenever the user edits a draft in review.
 *
 * Catches real foundry register OCR mistakes:
 * - Duplicate Heat Nos when overlapping photos capture the same form twice.
 * - Non-monotonic 7-digit meter readings per furnace (e.g., 5096894 misread vs next 5094318).
 * - Implausible meter jumps (> 1200 kWh for one heat).
 * - Unusual tapping temperatures outside 1450..1740°C (e.g., 1050 for 1650 or dropped digit).
 * - Abnormal heat durations (< 25 min or > 360 min) and 12-hour shift rollovers.
 * - Written Total Charge discrepancies (> 3 kg) and furnace overfill alerts.
 */
object ScanValidator {

    private const val MIN_VALID_TEMP_C = 1450.0
    private const val MAX_VALID_TEMP_C = 1740.0
    private const val MAX_SINGLE_HEAT_KWH = 1200.0
    private const val MIN_PLAUSIBLE_DURATION_MIN = 25
    private const val MAX_PLAUSIBLE_DURATION_MIN = 360

    fun validateBatch(drafts: List<ExtractedHeatDraft>): List<ExtractedHeatDraft> {
        if (drafts.isEmpty()) return emptyList()

        // Strip previous auto-generated validator warnings so re-validation after edits is idempotent.
        val cleaned = drafts.map { draft ->
            val keptWarnings = draft.warnings.filterNot { it.startsWith(VALIDATOR_PREFIX) }
            draft.copy(
                warnings = keptWarnings,
                isDuplicate = false,
                estimatedUnitDiff = 0.0,
                estimatedUnitsPerKg = 0.0,
            )
        }

        val addedWarnings = Array(cleaned.size) { mutableListOf<String>() }
        val duplicateFlags = BooleanArray(cleaned.size)
        val unitDiffs = DoubleArray(cleaned.size)
        val unitsPerKgArr = DoubleArray(cleaned.size)

        // 1. Per-heat field checks
        cleaned.forEachIndexed { idx, draft ->
            val w = addedWarnings[idx]
            val spec = FoundrySchema.specFor(draft.furnace)
            val total = draft.computedTotalChargeKg

            if (total <= 0.0) {
                w.add("${VALIDATOR_PREFIX}No charge weights read")
            } else if (draft.isOverfilled) {
                w.add("${VALIDATOR_PREFIX}Overfill ${MeltCalculations.formatWeight(total)} > ${spec.maxFillKg} kg")
            }

            if (draft.paperTotalChargeKg > 0.0 && abs(total - draft.paperTotalChargeKg) > 3.0) {
                val diff = total - draft.paperTotalChargeKg
                val sign = if (diff > 0) "+" else ""
                w.add(
                    "${VALIDATOR_PREFIX}Diff vs sheet total: $sign${MeltCalculations.formatWeight(diff)} kg " +
                        "(sheet ${MeltCalculations.formatWeight(draft.paperTotalChargeKg)})"
                )
            }

            if (draft.measuredTempC > 0.0 && (draft.measuredTempC < MIN_VALID_TEMP_C || draft.measuredTempC > MAX_VALID_TEMP_C)) {
                w.add("${VALIDATOR_PREFIX}Check temp ${draft.measuredTempC.toInt()}°C (expected 1520–1680°C)")
            }

            if (draft.startTimeMinutes != draft.offTimeMinutes) {
                val duration = MeltCalculations.computeDurationMinutes(draft.startTimeMinutes, draft.offTimeMinutes)
                if (duration < MIN_PLAUSIBLE_DURATION_MIN || duration > MAX_PLAUSIBLE_DURATION_MIN) {
                    w.add(
                        "${VALIDATOR_PREFIX}Check timings: ${MeltCalculations.formatClock(draft.startTimeMinutes)}" +
                            "–${MeltCalculations.formatClock(draft.offTimeMinutes)} (${duration}m)"
                    )
                }
            }

            if (draft.unmappedMaterials.isNotEmpty()) {
                w.add("${VALIDATOR_PREFIX}${draft.unmappedMaterials.size} unmapped material(s)")
            }

            val prefix = draft.heatNo.trim().uppercase(Locale.US).take(1)
            if (prefix in FoundrySchema.FURNACES && prefix != draft.furnace.uppercase(Locale.US)) {
                w.add("${VALIDATOR_PREFIX}Heat No prefix '$prefix' differs from Furnace ${draft.furnace}")
            }
        }

        // 2. Duplicate Heat No check (normalized)
        val seenHeatNos = mutableMapOf<String, Int>()
        cleaned.forEachIndexed { idx, draft ->
            val normKey = "${draft.dateIso}|${normalizeHeatKey(draft.heatNo)}"
            if (normKey.endsWith("|")) return@forEachIndexed
            val firstIdx = seenHeatNos[normKey]
            if (firstIdx != null) {
                duplicateFlags[idx] = true
                addedWarnings[idx].add(
                    "${VALIDATOR_PREFIX}Duplicate of Sheet ${cleaned[firstIdx].sourcePageIndex + 1} (${draft.heatNo})"
                )
            } else {
                seenHeatNos[normKey] = idx
            }
        }

        // 3. Per-furnace sequential meter check (only non-duplicate heats with meter readings)
        val byFurnace = cleaned.indices
            .filter { !duplicateFlags[it] && cleaned[it].finalUnit > 0.0 }
            .groupBy { cleaned[it].furnace.uppercase(Locale.US) }

        byFurnace.values.forEach { indices ->
            val ordered = indices.sortedWith(
                compareBy<Int>(
                    { cleaned[it].dateIso },
                    { extractHeatSequence(cleaned[it].heatNo) ?: Int.MAX_VALUE },
                    { cleaned[it].startTimeMinutes },
                )
            )
            for (pos in 1 until ordered.size) {
                val prevIdx = ordered[pos - 1]
                val currIdx = ordered[pos]
                val prev = cleaned[prevIdx]
                val curr = cleaned[currIdx]

                // Only compare strictly adjacent-day or same-day readings.
                if (prev.dateIso != curr.dateIso) continue

                val delta = curr.finalUnit - prev.finalUnit
                if (delta < 0.0) {
                    val prevStr = MeltCalculations.formatWeight(prev.finalUnit)
                    val currStr = MeltCalculations.formatWeight(curr.finalUnit)
                    addedWarnings[prevIdx].add(
                        "${VALIDATOR_PREFIX}Meter $prevStr > next ${curr.heatNo} ($currStr) — verify digits!"
                    )
                    addedWarnings[currIdx].add(
                        "${VALIDATOR_PREFIX}Meter $currStr < prev ${prev.heatNo} ($prevStr) — verify digits!"
                    )
                } else if (delta > MAX_SINGLE_HEAT_KWH) {
                    val prevStr = MeltCalculations.formatWeight(prev.finalUnit)
                    val currStr = MeltCalculations.formatWeight(curr.finalUnit)
                    addedWarnings[currIdx].add(
                        "${VALIDATOR_PREFIX}Large meter jump +${MeltCalculations.formatWeight(delta)} kWh from $prevStr"
                    )
                } else {
                    unitDiffs[currIdx] = delta
                    unitsPerKgArr[currIdx] = MeltCalculations.computeUnitsPerKg(delta, curr.computedTotalChargeKg)
                }
            }
        }

        // 4. Assemble final list with updated confidence & duplicate auto-deselect
        return cleaned.mapIndexed { idx, draft ->
            val combinedWarnings = (draft.warnings + addedWarnings[idx]).distinct()
            val isDup = duplicateFlags[idx]
            val hasCriticalIssue = isDup ||
                draft.isOverfilled ||
                draft.computedTotalChargeKg <= 0.0 ||
                addedWarnings[idx].any { it.contains("verify digits") || it.contains("Check temp") }
            val hasCheckIssue = combinedWarnings.isNotEmpty() ||
                draft.unmappedMaterials.isNotEmpty() ||
                draft.modelConfidence == ScanConfidence.CHECK ||
                draft.modelConfidence == ScanConfidence.VERIFY

            val finalConfidence = when {
                hasCriticalIssue || draft.modelConfidence == ScanConfidence.VERIFY -> ScanConfidence.VERIFY
                hasCheckIssue -> ScanConfidence.CHECK
                else -> ScanConfidence.HIGH
            }

            draft.copy(
                selected = if (isDup) false else draft.selected,
                isDuplicate = isDup,
                warnings = combinedWarnings,
                confidence = finalConfidence,
                estimatedUnitDiff = unitDiffs[idx],
                estimatedUnitsPerKg = unitsPerKgArr[idx],
            )
        }
    }

    /**
     * Adjusts 12-hour shift rollovers common on handwritten Indian foundry registers:
     * - Morning start (10:00–12:59) -> Afternoon off (01:00–05:59) => +12h
     * - Afternoon start (13:00–17:59) -> Evening off (01:00–08:59) => +12h
     */
    fun normalizeShiftRollover(startMin: Int, offMin: Int): Int {
        if (startMin <= 0 || offMin <= 0) return offMin
        if (startMin in 600..779 && offMin in 1..359) return offMin + 720
        if (startMin in 780..1079 && offMin in 60..539) return offMin + 720
        return offMin
    }

    private fun normalizeHeatKey(heatNo: String): String =
        heatNo.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")

    private fun extractHeatSequence(heatNo: String): Int? {
        val main = Regex("(\\d{3,5})").find(heatNo)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return main
    }

    const val VALIDATOR_PREFIX = "Check: "
}
