package com.example.ai

import com.example.data.model.FoundrySchema
import com.example.data.model.HeatRecord
import java.util.Locale

/**
 * Pure-Kotlin heat-number normalizer, date parser, and chemistry matcher connecting
 * spectrometer reports (both multi-heat summary tables and individual lab certificate PDFs
 * such as "B.7600.II.JFE.F.17.12.026") to MeltLog HeatRecord rows.
 */
object SpectrometerMatcher {

    private val MONTH_MAP = mapOf(
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4,
        "may" to 5, "jun" to 6, "jul" to 7, "aug" to 8,
        "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
    )

    data class HeatKey(
        val furnace: String,
        val heatNumber: String,
        val liningSeq: String? = null,
    )

    /**
     * Parses heat identifiers in any common foundry format:
     * - "B-7600/100" -> HeatKey("B", "7600", "100")
     * - "D-8806/42" -> HeatKey("D", "8806", "42")
     * - "B.7600.II.JFE.F.17.12.026" -> HeatKey("B", "7600", null)
     * - "D.8806.I.HK.F.17.12.26" -> HeatKey("D", "8806", null)
     * - "B7600" -> HeatKey("B", "7600", null)
     */
    fun parseHeatKey(raw: String): HeatKey? {
        val cleaned = raw.trim().uppercase(Locale.US)
        if (cleaned.isBlank()) return null

        // Direct form: B-7600/100 or B 7600 / 100
        val slashMatch = Regex("^([A-E])[\\s.\\-/]*(\\d{2,5})\\s*/\\s*(\\d{1,4})").find(cleaned)
        if (slashMatch != null) {
            return HeatKey(
                furnace = slashMatch.groupValues[1],
                heatNumber = slashMatch.groupValues[2].trimStart('0').ifEmpty { "0" },
                liningSeq = slashMatch.groupValues[3].trimStart('0').ifEmpty { "0" },
            )
        }

        // Spectrometer lab certificate form: B.7600.II.JFE.F.17.12.026 or B-7600-F-HK
        val generalMatch = Regex("([A-E])[\\s.\\-/]+(\\d{3,5})(?:[\\s.\\-/]|$)").find(cleaned)
            ?: Regex("^([A-E])(\\d{3,5})(?:[\\s.\\-/]|$)").find(cleaned)
        if (generalMatch != null) {
            return HeatKey(
                furnace = generalMatch.groupValues[1],
                heatNumber = generalMatch.groupValues[2].trimStart('0').ifEmpty { "0" },
                liningSeq = null,
            )
        }
        return null
    }

    /**
     * Attempts to normalize dates from spectrometer reports:
     * - "2026-12-17" -> "2026-12-17"
     * - "17.12.026" -> "2026-12-17" (3-digit year typo seen on real Aggarwal PDFs!)
     * - "17.12.2026" / "17/12/26" -> "2026-12-17"
     * - "18-Dec-26 1:38 AM" -> "2026-12-18"
     */
    fun normalizeReportDateIso(raw: String): String {
        val text = raw.trim()
        if (text.isBlank()) return ""
        Regex("(\\d{4})-(\\d{2})-(\\d{2})").find(text)?.let { return it.value }

        Regex("(\\d{1,2})[\\s\\-/]([A-Za-z]{3})[A-Za-z]*[\\s\\-/](\\d{2,4})").find(text)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return ""
            val month = MONTH_MAP[m.groupValues[2].lowercase(Locale.US)] ?: return ""
            val rawY = m.groupValues[3].toIntOrNull() ?: return ""
            val y = when {
                rawY < 100 -> 2000 + rawY
                rawY in 100..999 -> 2000 + (rawY % 100)
                else -> rawY
            }
            if (y in 2000..2100 && d in 1..31) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, month, d)
            }
        }

        Regex("(\\d{1,2})[./-](\\d{1,2})[./-](\\d{2,4})").find(text)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return ""
            val mo = m.groupValues[2].toIntOrNull() ?: return ""
            val rawY = m.groupValues[3].toIntOrNull() ?: return ""
            val y = when {
                rawY < 100 -> 2000 + rawY
                rawY in 100..999 -> 2000 + (rawY % 100)
                else -> rawY
            }
            if (y in 2000..2100 && mo in 1..12 && d in 1..31) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
            }
        }
        return ""
    }

    /**
     * Finds the best matching HeatRecord on the active logsheet for an extracted chemistry draft.
     */
    fun findMatchingHeat(draft: ExtractedChemistryDraft, heats: List<HeatRecord>): HeatRecord? {
        if (heats.isEmpty()) return null

        // 1. Exact case-insensitive compact string match
        val compactRaw = draft.rawHeatNo.uppercase(Locale.US).replace(Regex("\\s+"), "")
        heats.firstOrNull {
            it.heatNo.uppercase(Locale.US).replace(Regex("\\s+"), "") == compactRaw
        }?.let { return it }

        // 2. Parsed HeatKey match (exact liningSeq first, then furnace + core number)
        val draftKey = parseHeatKey(draft.rawHeatNo) ?: return null
        val parsedHeats = heats.mapNotNull { h -> parseHeatKey(h.heatNo)?.let { h to it } }

        if (draftKey.liningSeq != null) {
            parsedHeats.firstOrNull { (_, hk) ->
                hk.furnace == draftKey.furnace &&
                    hk.heatNumber == draftKey.heatNumber &&
                    hk.liningSeq == draftKey.liningSeq
            }?.let { return it.first }
        }

        val coreMatches = parsedHeats.filter { (_, hk) ->
            hk.furnace == draftKey.furnace && hk.heatNumber == draftKey.heatNumber
        }
        if (coreMatches.size == 1) return coreMatches.first().first
        if (coreMatches.size > 1 && draft.grade.isNotBlank()) {
            coreMatches.firstOrNull { (h, _) ->
                h.grade.equals(draft.grade, ignoreCase = true)
            }?.let { return it.first }
        }
        return coreMatches.firstOrNull()?.first
    }

    /**
     * Attaches match metadata & checks basic confidence flags against the target heat's grade specs.
     */
    fun matchAndValidate(
        draft: ExtractedChemistryDraft,
        heats: List<HeatRecord>,
    ): ExtractedChemistryDraft {
        val manualTarget = draft.matchedHeatId?.let { id -> heats.firstOrNull { it.id == id } }
        val target = manualTarget ?: findMatchingHeat(draft, heats)

        val cleanedChem = draft.chemistry
            .filterKeys { key -> FoundrySchema.CHEMISTRY_ELEMENTS.any { it.key == key } }
            .filterValues { it >= 0.0 && !it.isNaN() && !it.isInfinite() }

        val reasons = mutableListOf<String>()
        if (draft.confidenceReason.isNotBlank()) reasons.add(draft.confidenceReason)

        var confidence = draft.modelConfidence
        if (target == null) {
            if (confidence == ScanConfidence.HIGH) confidence = ScanConfidence.CHECK
            if (reasons.none { it.contains("match", ignoreCase = true) }) {
                reasons.add("No matching heat found on active sheet — tap to select target heat.")
            }
        } else if (draft.grade.isNotBlank() &&
            !target.grade.equals(draft.grade, ignoreCase = true)
        ) {
            if (confidence == ScanConfidence.HIGH) confidence = ScanConfidence.CHECK
            reasons.add("Report grade ${draft.grade} differs from sheet grade ${target.grade}.")
        }

        val elementCount = cleanedChem.count { it.value > 0.0 }
        if (elementCount < 5) {
            confidence = ScanConfidence.VERIFY
            reasons.add("Only $elementCount elements detected — verify before applying.")
        }

        val hasExisting = target?.chemistry?.values?.any { it > 0.0 } == true

        return draft.copy(
            chemistry = cleanedChem,
            matchedHeatId = target?.id,
            matchedHeatNo = target?.heatNo,
            matchedGrade = target?.grade,
            existingHasChemistry = hasExisting,
            confidence = confidence,
            confidenceReason = reasons.distinct().joinToString(" "),
            selected = if (target == null) false else draft.selected,
        )
    }

    /**
     * Merges newly extracted non-zero values into an existing heat's chemistry map
     * so absent columns never accidentally wipe out previously recorded elements.
     */
    fun mergeChemistry(
        existing: Map<String, Double>,
        incoming: Map<String, Double>,
    ): Map<String, Double> {
        val merged = linkedMapOf<String, Double>()
        FoundrySchema.CHEMISTRY_ELEMENTS.forEach { el ->
            val inc = incoming[el.key]
            val prev = existing[el.key]
            val value = when {
                inc != null && inc > 0.0 -> inc
                prev != null && prev > 0.0 -> prev
                else -> 0.0
            }
            if (value > 0.0) {
                merged[el.key] = value
            }
        }
        return merged
    }
}
