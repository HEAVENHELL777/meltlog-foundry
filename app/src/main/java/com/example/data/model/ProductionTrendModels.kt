package com.example.data.model

import java.util.Locale
import kotlin.math.roundToInt

enum class TrendPeriod(val label: String, val singularUnit: String, val pluralUnit: String) {
    DAILY("Daily", "day", "days"),
    MONTHLY("Monthly", "month", "months"),
    YEARLY("Yearly", "year", "years"),
}

enum class TrendMetric(
    val label: String,
    val shortLabel: String,
    val unit: String,
    val isWeightedRatio: Boolean = false,
) {
    TOTAL_CHARGE("Total Charge", "Charge", "kg"),
    TOTAL_UNITS("Power Used", "Power", "kWh"),
    KWH_PER_TON("KWH / Ton", "kWh/T", "kWh/kg", isWeightedRatio = true),
    HEAT_COUNT("Total Heats", "Heats", "heats"),
    MELT_RATE("Melt Rate", "kg/hr", "kg/hr", isWeightedRatio = true),
    TIME_LOSS("Time Loss", "Loss", "min"),
    BATH_METAL("Bath Metal", "Bath", "kg"),
    BASE_CHARGE("Base Charge", "Base", "kg"),
    LATE_ADDITION("Late Addition", "Late", "kg"),
}

data class TrendBucket(
    val key: String,
    val shortLabel: String,
    val fullLabel: String,
    val dayCount: Int,
    val heatCount: Int,
    val totalChargeKg: Double,
    val totalBaseChargeKg: Double,
    val totalLateAdditionKg: Double,
    val totalBathMetalKg: Double,
    val totalUnits: Double,
    val totalDurationMinutes: Int,
    val totalTimeLossMinutes: Int,
) {
    val unitsPerKg: Double
        get() = if (totalChargeKg > 0.0) totalUnits / totalChargeKg else 0.0

    val avgKgPerHr: Double
        get() = if (totalDurationMinutes > 0) totalChargeKg / (totalDurationMinutes / 60.0) else 0.0

    fun valueFor(metric: TrendMetric): Double = when (metric) {
        TrendMetric.TOTAL_CHARGE -> totalChargeKg
        TrendMetric.TOTAL_UNITS -> totalUnits
        TrendMetric.KWH_PER_TON -> unitsPerKg
        TrendMetric.HEAT_COUNT -> heatCount.toDouble()
        TrendMetric.MELT_RATE -> avgKgPerHr
        TrendMetric.TIME_LOSS -> totalTimeLossMinutes.toDouble()
        TrendMetric.BATH_METAL -> totalBathMetalKg
        TrendMetric.BASE_CHARGE -> totalBaseChargeKg
        TrendMetric.LATE_ADDITION -> totalLateAdditionKg
    }
}

data class TrendSummary(
    val period: TrendPeriod,
    val metric: TrendMetric,
    val furnaceFilter: String,
    val buckets: List<TrendBucket>,
    val headlineValue: Double,
    val averageValue: Double,
    val peakBucket: TrendBucket?,
    val totalDays: Int,
    val totalHeats: Int,
    val totalChargeKg: Double,
    val totalUnits: Double,
    val combinedUnitsPerKg: Double,
)

object ProductionTrendAggregator {

    private val MONTH_NAMES = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    fun aggregate(
        logsheets: List<Logsheet>,
        heatsBySheet: Map<String, List<HeatRecord>>,
        period: TrendPeriod,
        metric: TrendMetric,
        furnaceFilter: String = "ALL",
    ): TrendSummary {
        val normalizeFilter = furnaceFilter.uppercase(Locale.US)
        val sortedSheets = logsheets
            .filter { it.date.isNotBlank() }
            .sortedBy { it.date }

        val grouped = linkedMapOf<String, MutableList<Pair<Logsheet, List<HeatRecord>>>>()
        sortedSheets.forEach { sheet ->
            val rawHeats = heatsBySheet[sheet.id].orEmpty()
            val filtered = if (normalizeFilter == "ALL") {
                rawHeats
            } else {
                rawHeats.filter { it.furnace.equals(normalizeFilter, ignoreCase = true) }
            }
            val bucketKey = bucketKeyFor(sheet.date, period)
            grouped.getOrPut(bucketKey) { mutableListOf() }.add(sheet to filtered)
        }

        val buckets = grouped.entries
            .sortedBy { it.key }
            .map { (key, entries) ->
                val allHeats = entries.flatMap { it.second }
                val baseTotal = allHeats.sumOf { it.baseCharge.values.sum() }
                val lateTotal = allHeats.sumOf { it.lateAddition.values.sum() }
                val chargeTotal = allHeats.sumOf { h ->
                    if (h.totalChargeKg > 0.0) h.totalChargeKg else h.baseCharge.values.sum() + h.lateAddition.values.sum()
                }
                TrendBucket(
                    key = key,
                    shortLabel = shortLabelFor(key, period),
                    fullLabel = fullLabelFor(key, period),
                    dayCount = entries.size,
                    heatCount = allHeats.size,
                    totalChargeKg = chargeTotal,
                    totalBaseChargeKg = baseTotal,
                    totalLateAdditionKg = lateTotal,
                    totalBathMetalKg = allHeats.sumOf { it.bathMetalKg },
                    totalUnits = allHeats.sumOf { it.unitDiff },
                    totalDurationMinutes = allHeats.sumOf { it.durationMinutes },
                    totalTimeLossMinutes = allHeats.sumOf { it.timeLossMinutes },
                )
            }

        val allFilteredHeats = buckets.sumOf { it.heatCount }
        val totalCharge = buckets.sumOf { it.totalChargeKg }
        val totalUnits = buckets.sumOf { it.totalUnits }
        val totalDuration = buckets.sumOf { it.totalDurationMinutes }
        val totalDays = buckets.sumOf { it.dayCount }
        val combinedUpk = if (totalCharge > 0.0) totalUnits / totalCharge else 0.0

        val headlineValue = when (metric) {
            TrendMetric.TOTAL_CHARGE -> totalCharge
            TrendMetric.TOTAL_UNITS -> totalUnits
            TrendMetric.KWH_PER_TON -> combinedUpk
            TrendMetric.HEAT_COUNT -> allFilteredHeats.toDouble()
            TrendMetric.MELT_RATE -> if (totalDuration > 0) totalCharge / (totalDuration / 60.0) else 0.0
            TrendMetric.TIME_LOSS -> buckets.sumOf { it.totalTimeLossMinutes }.toDouble()
            TrendMetric.BATH_METAL -> buckets.sumOf { it.totalBathMetalKg }
            TrendMetric.BASE_CHARGE -> buckets.sumOf { it.totalBaseChargeKg }
            TrendMetric.LATE_ADDITION -> buckets.sumOf { it.totalLateAdditionKg }
        }

        val nonEmptyBuckets = buckets.filter { it.heatCount > 0 }
        val avgValue = if (nonEmptyBuckets.isEmpty()) {
            0.0
        } else if (metric.isWeightedRatio) {
            headlineValue
        } else {
            nonEmptyBuckets.map { it.valueFor(metric) }.average()
        }

        val peakBucket = if (metric == TrendMetric.KWH_PER_TON) {
            nonEmptyBuckets.filter { it.unitsPerKg > 0.0 }.maxByOrNull { it.unitsPerKg }
        } else {
            nonEmptyBuckets.maxByOrNull { it.valueFor(metric) }
        }

        return TrendSummary(
            period = period,
            metric = metric,
            furnaceFilter = normalizeFilter,
            buckets = buckets,
            headlineValue = headlineValue,
            averageValue = avgValue,
            peakBucket = peakBucket,
            totalDays = totalDays,
            totalHeats = allFilteredHeats,
            totalChargeKg = totalCharge,
            totalUnits = totalUnits,
            combinedUnitsPerKg = combinedUpk,
        )
    }

    fun formatMetricValue(metric: TrendMetric, value: Double, includeUnit: Boolean = false): String {
        val core = when (metric) {
            TrendMetric.KWH_PER_TON -> MeltCalculations.formatUnitsPerKg(value)
            TrendMetric.HEAT_COUNT,
            TrendMetric.TIME_LOSS,
            TrendMetric.MELT_RATE -> String.format(Locale.US, "%,d", value.roundToInt())
            TrendMetric.TOTAL_CHARGE,
            TrendMetric.TOTAL_UNITS,
            TrendMetric.BATH_METAL,
            TrendMetric.BASE_CHARGE,
            TrendMetric.LATE_ADDITION -> MeltCalculations.formatWeight(value)
        }
        return if (includeUnit) "$core ${metric.unit}" else core
    }

    fun formatCompactAxisValue(metric: TrendMetric, value: Double): String {
        if (value <= 0.0) return "0"
        return when (metric) {
            TrendMetric.KWH_PER_TON -> String.format(Locale.US, "%.2f", value)
            TrendMetric.HEAT_COUNT, TrendMetric.TIME_LOSS -> value.roundToInt().toString()
            else -> when {
                value >= 100_000 -> String.format(Locale.US, "%.0fk", value / 1000.0)
                value >= 10_000 -> String.format(Locale.US, "%.1fk", value / 1000.0)
                value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1000.0)
                else -> value.roundToInt().toString()
            }
        }
    }

    private fun bucketKeyFor(isoDate: String, period: TrendPeriod): String {
        val parts = isoDate.trim().split("-")
        return when (period) {
            TrendPeriod.DAILY -> isoDate.trim()
            TrendPeriod.MONTHLY -> if (parts.size >= 2) "${parts[0]}-${parts[1]}" else isoDate.trim()
            TrendPeriod.YEARLY -> if (parts.isNotEmpty()) parts[0] else isoDate.trim()
        }
    }

    private fun shortLabelFor(key: String, period: TrendPeriod): String {
        val parts = key.split("-")
        return when (period) {
            TrendPeriod.DAILY -> if (parts.size == 3) {
                val monthIdx = (parts[1].toIntOrNull() ?: 1) - 1
                val m = MONTH_NAMES.getOrElse(monthIdx) { parts[1] }
                "${parts[2]} $m"
            } else key
            TrendPeriod.MONTHLY -> if (parts.size == 2) {
                val monthIdx = (parts[1].toIntOrNull() ?: 1) - 1
                val m = MONTH_NAMES.getOrElse(monthIdx) { parts[1] }
                "$m '${parts[0].takeLast(2)}"
            } else key
            TrendPeriod.YEARLY -> key
        }
    }

    private fun fullLabelFor(key: String, period: TrendPeriod): String {
        val parts = key.split("-")
        return when (period) {
            TrendPeriod.DAILY -> MeltCalculations.formatDisplayDate(key)
            TrendPeriod.MONTHLY -> if (parts.size == 2) {
                val monthIdx = (parts[1].toIntOrNull() ?: 1) - 1
                val m = MONTH_NAMES.getOrElse(monthIdx) { parts[1] }
                "$m ${parts[0]}"
            } else key
            TrendPeriod.YEARLY -> "Year $key"
        }
    }
}
