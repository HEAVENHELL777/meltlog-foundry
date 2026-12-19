package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChemStatus
import com.example.data.model.FoundrySchema
import com.example.data.model.HeatRecord
import com.example.data.model.MeltCalculations
import com.example.data.model.TrendMetric
import com.example.data.model.TrendPeriod
import com.example.data.model.TrendSummary
import com.example.ui.ActiveDayState
import com.example.ui.components.FurnaceBadge
import com.example.ui.components.GradeBadge
import com.example.ui.components.PeriodTotalsChart
import com.example.ui.components.UnitsPerKgBarChart
import com.example.ui.components.furnaceAccentColor
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.StatusWarning

@Composable
fun AnalyticsScreen(
    state: ActiveDayState,
    trendSummary: TrendSummary,
    onTrendPeriodChange: (TrendPeriod) -> Unit,
    onTrendMetricChange: (TrendMetric) -> Unit,
    onTrendFurnaceFilterChange: (String) -> Unit,
    onOpenDate: (String) -> Unit,
    onOpenHeat: (HeatRecord) -> Unit,
    onScanSpectrometer: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val summary = state.summary
    val heats = state.heats
    val chemScroll = rememberScrollState()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Production Trends & Analytics", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Yearly, monthly & daily totals · power, chemistry & castings",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Yearly / Monthly / Daily Total Data Graph
        item {
            PeriodTotalsChart(
                summary = trendSummary,
                onPeriodChange = onTrendPeriodChange,
                onMetricChange = onTrendMetricChange,
                onFurnaceFilterChange = onTrendFurnaceFilterChange,
                onOpenDate = onOpenDate,
            )
        }

        // Power Meter Reconciliation Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Bolt, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                        Text("Power Meter Reconciliation (A–E)", style = MaterialTheme.typography.titleMedium)
                    }
                    summary.furnaceSummaries.forEachIndexed { idx, fSum ->
                        if (idx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        MeterRow(
                            furnace = fSum.furnace,
                            capacityLabel = "${fSum.ratedKg} (${fSum.maxFillKg}) kg",
                            initialUnit = fSum.initialUnit,
                            finalUnit = fSum.finalUnit,
                            diff = fSum.totalUnits,
                            kwhPerTon = fSum.unitsPerKg,
                            heatCount = fSum.heatCount,
                            accent = furnaceAccentColor(fSum.furnace),
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("TOTAL UNITS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${MeltCalculations.formatWeight(summary.totalUnits)} kWh",
                                style = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                            )
                        }
                        Surface(
                            color = if (summary.combinedUnitsPerKg > FoundrySchema.TARGET_MAX_UNITS_PER_KG) {
                                StatusCritical.copy(alpha = 0.12f)
                            } else {
                                StatusOptimal.copy(alpha = 0.14f)
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                Text("COMBINED KWH/TON", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    MeltCalculations.formatUnitsPerKg(summary.combinedUnitsPerKg),
                                    style = NumericTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                    color = if (summary.combinedUnitsPerKg > FoundrySchema.TARGET_MAX_UNITS_PER_KG) StatusCritical else StatusOptimal,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Units/Kg Bar Chart
        item {
            UnitsPerKgBarChart(heats = heats)
        }

        // Furnace Capacity & Fill Utilization Audit
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Furnace Capacity & Actual Fill", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Peak charge vs max actual metal fill capacity",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    summary.furnaceSummaries.forEach { f ->
                        val accent = furnaceAccentColor(f.furnace)
                        val over = f.overfillCount > 0
                        val barColor = if (over) StatusCritical else accent
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "F-${f.furnace} · ${f.ratedKg} kg (${f.maxFillKg} max)",
                                    style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = accent,
                                )
                                Text(
                                    text = if (f.heatCount == 0) {
                                        "Idle"
                                    } else {
                                        "Peak ${MeltCalculations.formatWeight(f.peakChargeKg)} (${(f.peakFillRatio * 100).toInt()}%)" +
                                            if (over) " · ${f.overfillCount} over" else ""
                                    },
                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = if (over) FontWeight.Bold else FontWeight.Normal),
                                    color = if (over) StatusCritical else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { f.peakFillRatio.toFloat().coerceIn(0f, 1f) },
                                color = barColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                            )
                        }
                    }
                }
            }
        }

        // Time Loss Breakdown Card
        item {
            val topLosses = heats.filter { it.timeLossMinutes > 0 }.sortedByDescending { it.timeLossMinutes }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Schedule, null, tint = StatusWarning, modifier = Modifier.size(20.dp))
                            Text("Inter-Heat Time Loss", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "${summary.totalTimeLossMinutes} min",
                            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = if (summary.totalTimeLossMinutes > 180) StatusCritical else StatusWarning,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        summary.activeFurnaces.forEach { f ->
                            Text(
                                "${f.furnace}: ${f.totalTimeLossMinutes}m",
                                style = MaterialTheme.typography.bodySmall,
                                color = furnaceAccentColor(f.furnace),
                            )
                        }
                    }
                    if (topLosses.isEmpty()) {
                        Text("Zero downtime recorded.", style = MaterialTheme.typography.bodySmall, color = StatusOptimal)
                    } else {
                        val maxLoss = topLosses.first().timeLossMinutes.coerceAtLeast(1)
                        topLosses.take(5).forEach { h ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenHeat(h) },
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        "${h.heatNo} (${MeltCalculations.formatClock(h.initialTimeMinutes)})",
                                        style = NumericTextStyle.copy(fontSize = 12.sp),
                                    )
                                    Text(
                                        "${h.timeLossMinutes} min",
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        color = if (h.timeLossMinutes >= 60) StatusCritical else StatusWarning,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { h.timeLossMinutes.toFloat() / maxLoss },
                                    color = if (h.timeLossMinutes >= 60) StatusCritical else StatusWarning,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Chemical Analysis Compliance Matrix
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(top = 14.dp, bottom = 10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Science, null, tint = StatusOptimal, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Chemical Analysis Matrix (%)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Green: in-spec · Red/Amber: outside range",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = onScanSpectrometer,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = androidx.compose.ui.Modifier.testTag("analytics_spectro_autofeed_button"),
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Auto-Feed", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Box(Modifier.width(96.dp).padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text("HEAT / GRD", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }
                        Row(modifier = Modifier.horizontalScroll(chemScroll)) {
                            FoundrySchema.CHEMISTRY_ELEMENTS.forEach { el ->
                                Box(Modifier.width(56.dp).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(el.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                }
                            }
                        }
                    }
                    heats.forEach { h ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenHeat(h) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.width(96.dp).padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    h.heatNo,
                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                )
                                Text(
                                    h.grade,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(modifier = Modifier.horizontalScroll(chemScroll)) {
                                FoundrySchema.CHEMISTRY_ELEMENTS.forEach { el ->
                                    val v = h.chemistry[el.key] ?: 0.0
                                    val status = MeltCalculations.checkChemistry(h.grade, el.key, v)
                                    val textColor = when (status) {
                                        ChemStatus.IN_SPEC -> StatusOptimal
                                        ChemStatus.LOW -> StatusWarning
                                        ChemStatus.HIGH -> StatusCritical
                                        ChemStatus.NO_SPEC -> MaterialTheme.colorScheme.onSurface
                                    }
                                    val bgColor = when (status) {
                                        ChemStatus.LOW -> StatusWarning.copy(alpha = 0.12f)
                                        ChemStatus.HIGH -> StatusCritical.copy(alpha = 0.12f)
                                        else -> Color.Transparent
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(56.dp)
                                            .background(bgColor)
                                            .padding(vertical = 9.dp, horizontal = 2.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = MeltCalculations.formatElement(v),
                                            style = NumericTextStyle.copy(
                                                fontSize = 11.sp,
                                                fontWeight = if (status == ChemStatus.LOW || status == ChemStatus.HIGH) FontWeight.Bold else FontWeight.Normal,
                                            ),
                                            color = if (v == 0.0) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f) else textColor,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Castings Poured Summary
        item {
            val allCastings = heats.flatMap { h -> h.castings.map { Triple(h, it.name, it.qty) } }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.PrecisionManufacturing, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text("Castings Poured (${allCastings.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    if (allCastings.isEmpty()) {
                        Text("No castings logged yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        allCastings.forEach { (heat, name, qty) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenHeat(heat) }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FurnaceBadge(furnace = heat.furnace)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${heat.heatNo} · ${heat.grade}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = "×$qty",
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MeterRow(
    furnace: String,
    capacityLabel: String,
    initialUnit: Double?,
    finalUnit: Double?,
    diff: Double,
    kwhPerTon: Double,
    heatCount: Int,
    accent: Color,
) {
    val high = kwhPerTon > FoundrySchema.TARGET_MAX_UNITS_PER_KG
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("F-$furnace", style = MaterialTheme.typography.titleSmall, color = accent)
                Text(capacityLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (heatCount > 0) {
                    GradeBadge(grade = "${MeltCalculations.formatWeight(diff)} kWh")
                }
            }
            Text(
                text = if (initialUnit != null && finalUnit != null) {
                    "${MeltCalculations.formatWeight(initialUnit)} → ${MeltCalculations.formatWeight(finalUnit)}"
                } else {
                    "Idle · no meter entries"
                },
                style = NumericTextStyle.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("KWH/TON", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = if (heatCount == 0) "-" else MeltCalculations.formatUnitsPerKg(kwhPerTon),
                style = NumericTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = if (kwhPerTon == 0.0) MaterialTheme.colorScheme.onSurfaceVariant else if (high) StatusCritical else StatusOptimal,
            )
        }
    }
}
