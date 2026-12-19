package com.example.data.model

import java.util.Locale
import kotlin.math.roundToInt

enum class ChemStatus { IN_SPEC, LOW, HIGH, NO_SPEC }

data class FurnaceSummary(
    val furnace: String,
    val ratedKg: Int,
    val maxFillKg: Int,
    val heatCount: Int,
    val totalChargeKg: Double,
    val avgChargeKg: Double,
    val peakChargeKg: Double,
    val overfillCount: Int,
    val initialUnit: Double?,
    val finalUnit: Double?,
    val totalUnits: Double,
    val unitsPerKg: Double,
    val totalDurationMinutes: Int,
    val totalTimeLossMinutes: Int,
    val avgTempC: Double,
) {
    val peakFillRatio: Double
        get() = if (maxFillKg > 0) peakChargeKg / maxFillKg else 0.0
}

data class DaySummary(
    val heatCount: Int,
    val totalBathMetalKg: Double,
    val totalChargeKg: Double,
    val totalUnits: Double,
    val combinedUnitsPerKg: Double,
    val totalDurationMinutes: Int,
    val totalTimeLossMinutes: Int,
    val avgKgPerHr: Double,
    val avgTempC: Double,
    val minTempC: Double,
    val maxTempC: Double,
    val cumulativeMeltingKg: Double,
    val furnaceSummaries: List<FurnaceSummary>,
    val baseTotals: Map<String, Double>,
    val lateTotals: Map<String, Double>,
    val gradeCounts: Map<String, Int>,
) {
    val furnaceB: FurnaceSummary
        get() = furnaceSummaryFor("B")
    val furnaceD: FurnaceSummary
        get() = furnaceSummaryFor("D")
    val activeFurnaces: List<FurnaceSummary>
        get() = furnaceSummaries.filter { it.heatCount > 0 }

    fun furnaceSummaryFor(furnaceId: String): FurnaceSummary {
        val spec = FoundrySchema.specFor(furnaceId)
        return furnaceSummaries.firstOrNull { it.furnace == furnaceId } ?: FurnaceSummary(
            furnace = furnaceId,
            ratedKg = spec.ratedKg,
            maxFillKg = spec.maxFillKg,
            heatCount = 0,
            totalChargeKg = 0.0,
            avgChargeKg = 0.0,
            peakChargeKg = 0.0,
            overfillCount = 0,
            initialUnit = null,
            finalUnit = null,
            totalUnits = 0.0,
            unitsPerKg = 0.0,
            totalDurationMinutes = 0,
            totalTimeLossMinutes = 0,
            avgTempC = 0.0,
        )
    }
}

object MeltCalculations {

    fun computeDurationMinutes(initialMinutes: Int, finalMinutes: Int): Int {
        if (initialMinutes == finalMinutes) return 0
        return if (finalMinutes > initialMinutes) {
            finalMinutes - initialMinutes
        } else {
            (1440 - initialMinutes) + finalMinutes
        }
    }

    fun computeTotalCharge(
        baseCharge: Map<String, Double>,
        lateAddition: Map<String, Double>,
    ): Double = (baseCharge.values.sum() + lateAddition.values.sum())

    fun computeFillPercent(furnace: String, totalChargeKg: Double): Double {
        val maxFill = FoundrySchema.specFor(furnace).maxFillKg
        if (maxFill <= 0) return 0.0
        return (totalChargeKg / maxFill) * 100.0
    }

    fun isOverfilled(furnace: String, totalChargeKg: Double): Boolean {
        return totalChargeKg > FoundrySchema.specFor(furnace).maxFillKg
    }

    fun computeKgPerHr(totalChargeKg: Double, durationMinutes: Int): Double {
        if (durationMinutes <= 0 || totalChargeKg <= 0.0) return 0.0
        return totalChargeKg / (durationMinutes / 60.0)
    }

    fun computeUnitDiff(initialUnit: Double, finalUnit: Double): Double {
        return (finalUnit - initialUnit).coerceAtLeast(0.0)
    }

    fun computeUnitsPerKg(unitDiff: Double, totalChargeKg: Double): Double {
        if (totalChargeKg <= 0.0 || unitDiff <= 0.0) return 0.0
        return unitDiff / totalChargeKg
    }

    fun computeInterHeatTimeLoss(prevFinalMin: Int, currentInitialMin: Int): Int {
        if (currentInitialMin >= prevFinalMin) {
            return (currentInitialMin - prevFinalMin).coerceIn(0, 1440)
        }
        val wrap = (1440 - prevFinalMin) + currentInitialMin
        return if (wrap <= 360) wrap else 0
    }

    fun summarizeDay(logsheet: Logsheet?, heats: List<HeatRecord>): DaySummary {
        val totalBath = heats.sumOf { it.bathMetalKg }
        val totalCharge = heats.sumOf { it.totalChargeKg }
        val totalUnits = heats.sumOf { it.unitDiff }
        val totalDur = heats.sumOf { it.durationMinutes }
        val totalLoss = heats.sumOf { it.timeLossMinutes }
        val temps = heats.map { it.measuredTempC }.filter { it > 0 }
        val avgTemp = if (temps.isNotEmpty()) temps.average() else 0.0
        val minTemp = temps.minOrNull() ?: 0.0
        val maxTemp = temps.maxOrNull() ?: 0.0
        val avgKgPerHr = if (totalDur > 0) totalCharge / (totalDur / 60.0) else 0.0
        val combinedUnitsPerKg = if (totalCharge > 0) totalUnits / totalCharge else 0.0

        val baseTotals = mutableMapOf<String, Double>()
        FoundrySchema.BASE_CHARGE_COLUMNS.forEach { col ->
            baseTotals[col.key] = heats.sumOf { it.baseCharge[col.key] ?: 0.0 }
        }
        heats.forEach { h ->
            h.baseCharge.forEach { (k, v) ->
                if (!baseTotals.containsKey(k)) {
                    baseTotals[k] = (baseTotals[k] ?: 0.0) + v
                }
            }
        }
        val lateTotals = mutableMapOf<String, Double>()
        FoundrySchema.LATE_ADDITION_COLUMNS.forEach { col ->
            lateTotals[col.key] = heats.sumOf { it.lateAddition[col.key] ?: 0.0 }
        }
        heats.forEach { h ->
            h.lateAddition.forEach { (k, v) ->
                if (!lateTotals.containsKey(k)) {
                    lateTotals[k] = (lateTotals[k] ?: 0.0) + v
                }
            }
        }

        val gradeCounts = heats.groupingBy { it.grade.uppercase(Locale.US) }.eachCount()

        val furnaceSummaries = FoundrySchema.FURNACE_SPECS.map { spec ->
            summarizeFurnace(spec, heats.filter { it.furnace.equals(spec.id, ignoreCase = true) })
        }

        return DaySummary(
            heatCount = heats.size,
            totalBathMetalKg = totalBath,
            totalChargeKg = totalCharge,
            totalUnits = totalUnits,
            combinedUnitsPerKg = combinedUnitsPerKg,
            totalDurationMinutes = totalDur,
            totalTimeLossMinutes = totalLoss,
            avgKgPerHr = avgKgPerHr,
            avgTempC = avgTemp,
            minTempC = minTemp,
            maxTempC = maxTemp,
            cumulativeMeltingKg = (logsheet?.priorCumulativeKg ?: 0.0) + totalCharge,
            furnaceSummaries = furnaceSummaries,
            baseTotals = baseTotals,
            lateTotals = lateTotals,
            gradeCounts = gradeCounts,
        )
    }

    private fun summarizeFurnace(spec: FurnaceSpec, heats: List<HeatRecord>): FurnaceSummary {
        val sorted = heats.sortedBy { it.srNo }
        val totalCharge = sorted.sumOf { it.totalChargeKg }
        val avgCharge = if (sorted.isNotEmpty()) totalCharge / sorted.size else 0.0
        val peakCharge = sorted.maxOfOrNull { it.totalChargeKg } ?: 0.0
        val overfills = sorted.count { it.totalChargeKg > spec.maxFillKg }
        val totalUnits = sorted.sumOf { it.unitDiff }
        val totalDur = sorted.sumOf { it.durationMinutes }
        val totalLoss = sorted.sumOf { it.timeLossMinutes }
        val temps = sorted.map { it.measuredTempC }.filter { it > 0 }
        val initUnit = sorted.firstOrNull { it.initialUnit > 0 }?.initialUnit
        val finalUnit = sorted.lastOrNull { it.finalUnit > 0 }?.finalUnit
        return FurnaceSummary(
            furnace = spec.id,
            ratedKg = spec.ratedKg,
            maxFillKg = spec.maxFillKg,
            heatCount = sorted.size,
            totalChargeKg = totalCharge,
            avgChargeKg = avgCharge,
            peakChargeKg = peakCharge,
            overfillCount = overfills,
            initialUnit = initUnit,
            finalUnit = finalUnit,
            totalUnits = totalUnits,
            unitsPerKg = if (totalCharge > 0) totalUnits / totalCharge else 0.0,
            totalDurationMinutes = totalDur,
            totalTimeLossMinutes = totalLoss,
            avgTempC = if (temps.isNotEmpty()) temps.average() else 0.0,
        )
    }

    fun checkChemistry(grade: String, elementKey: String, value: Double?): ChemStatus {
        if (value == null || value <= 0.0) return ChemStatus.NO_SPEC
        val spec = FoundrySchema.GRADE_CHEM_TARGETS[grade.uppercase(Locale.US)]?.get(elementKey)
            ?: return ChemStatus.NO_SPEC
        return when {
            value < spec.min -> ChemStatus.LOW
            value > spec.max -> ChemStatus.HIGH
            else -> ChemStatus.IN_SPEC
        }
    }

    fun formatDuration(totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatClock(minutesFromMidnight: Int): String {
        val safe = ((minutesFromMidnight % 1440) + 1440) % 1440
        val h = safe / 60
        val m = safe % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatWeight(value: Double): String {
        return if (value == value.roundToInt().toDouble()) {
            String.format(Locale.US, "%,.0f", value)
        } else {
            String.format(Locale.US, "%,.1f", value)
        }
    }

    fun formatUnitsPerKg(value: Double): String {
        return String.format(Locale.US, "%.3f", value)
    }

    fun formatDisplayDate(isoDate: String): String {
        val parts = isoDate.split("-")
        return if (parts.size == 3) "${parts[2]}.${parts[1]}.${parts[0]}" else isoDate
    }

    fun formatElement(value: Double): String {
        return when {
            value == 0.0 -> "-"
            value < 1.0 -> String.format(Locale.US, "%.3f", value)
            else -> String.format(Locale.US, "%.2f", value)
        }
    }

    fun buildCsvExport(logsheet: Logsheet, heats: List<HeatRecord>): String {
        val summary = summarizeDay(logsheet, heats)
        val sb = StringBuilder()
        sb.appendLine("DAILY - MELTING LOG-SHEET,${logsheet.formCode}")
        sb.appendLine("Date,${formatDisplayDate(logsheet.date)},Lining Heat,${csvEsc(logsheet.liningSummary)}")
        sb.appendLine("Prepared By,${csvEsc(logsheet.preparedBy)},Checked By,${csvEsc(logsheet.checkedBy)},Approved By,${csvEsc(logsheet.approvedBy)}")
        sb.appendLine()

        val header = mutableListOf("Sr.No", "Furnace", "Max Fill (kg)", "Grade", "Heat No", "Bath Metal (kg)")
        FoundrySchema.BASE_CHARGE_COLUMNS.forEach { header.add(it.label) }
        FoundrySchema.LATE_ADDITION_COLUMNS.forEach { header.add("LATE_${it.label}") }
        header.addAll(
            listOf(
                "Total Charge (kg)", "Fill %", "Measured Temp C",
                "Initial Time", "Final Time", "Diff", "Kg/hr",
                "Initial Unit", "Final Unit", "Unit Diff", "Units/Kg", "Time Loss (min)", "Hold",
                "Castings Poured",
            )
        )
        FoundrySchema.CHEMISTRY_ELEMENTS.forEach { header.add(it.label) }
        sb.appendLine(header.joinToString(",") { csvEsc(it) })

        heats.sortedBy { it.srNo }.forEach { h ->
            val spec = FoundrySchema.specFor(h.furnace)
            val fillPct = computeFillPercent(h.furnace, h.totalChargeKg).roundToInt()
            val row = mutableListOf(
                h.srNo.toString(), h.furnace, spec.maxFillKg.toString(), h.grade, h.heatNo, cleanNum(h.bathMetalKg),
            )
            FoundrySchema.BASE_CHARGE_COLUMNS.forEach { row.add(cleanNum(h.baseCharge[it.key] ?: 0.0)) }
            FoundrySchema.LATE_ADDITION_COLUMNS.forEach { row.add(cleanNum(h.lateAddition[it.key] ?: 0.0)) }
            val castingsText = h.castings.joinToString(" | ") { "${it.name} (${it.qty})" }
            row.addAll(
                listOf(
                    cleanNum(h.totalChargeKg),
                    "$fillPct%",
                    cleanNum(h.measuredTempC),
                    formatClock(h.initialTimeMinutes),
                    formatClock(h.finalTimeMinutes),
                    formatDuration(h.durationMinutes),
                    cleanNum(h.kgPerHr.roundToInt().toDouble()),
                    cleanNum(h.initialUnit),
                    cleanNum(h.finalUnit),
                    cleanNum(h.unitDiff),
                    formatUnitsPerKg(h.unitsPerKg),
                    h.timeLossMinutes.toString(),
                    h.holdNote,
                    castingsText,
                )
            )
            FoundrySchema.CHEMISTRY_ELEMENTS.forEach {
                val v = h.chemistry[it.key] ?: 0.0
                row.add(if (v == 0.0) "" else v.toString())
            }
            sb.appendLine(row.joinToString(",") { csvEsc(it) })
        }

        sb.appendLine()
        sb.appendLine("TOTAL HEATS,${summary.heatCount},TOTAL CHARGE (kg),${cleanNum(summary.totalChargeKg)},TOTAL UNITS (kWh),${cleanNum(summary.totalUnits)},KWH/Ton,${formatUnitsPerKg(summary.combinedUnitsPerKg)}")
        summary.furnaceSummaries.forEach { f ->
            sb.appendLine("Furnace ${f.furnace} (${f.ratedKg}/${f.maxFillKg} kg),Heats: ${f.heatCount},Charge: ${cleanNum(f.totalChargeKg)},Units: ${cleanNum(f.totalUnits)},KWH/Ton: ${formatUnitsPerKg(f.unitsPerKg)}")
        }
        sb.appendLine("Cumulative Melting (kg),${cleanNum(summary.cumulativeMeltingKg)},Total Time Loss (min),${summary.totalTimeLossMinutes}")
        return sb.toString()
    }

    private fun cleanNum(v: Double): String {
        return if (v == 0.0) "" else if (v == v.roundToInt().toDouble()) v.roundToInt().toString() else String.format(Locale.US, "%.1f", v)
    }

    private fun csvEsc(text: String): String {
        return if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            "\"${text.replace("\"", "\"\"")}\""
        } else {
            text
        }
    }
}
