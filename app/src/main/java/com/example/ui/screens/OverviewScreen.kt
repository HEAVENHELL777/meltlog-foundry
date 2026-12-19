package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FoundrySchema
import com.example.data.model.FurnaceSummary
import com.example.data.model.HeatRecord
import com.example.data.model.MeltCalculations
import com.example.data.model.TrendMetric
import com.example.data.model.TrendPeriod
import com.example.data.model.TrendSummary
import com.example.ui.ActiveDayState
import com.example.ui.components.HeatSummaryCard
import com.example.ui.components.PeriodTotalsChart
import com.example.ui.components.furnaceAccentColor
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal

@Composable
fun OverviewScreen(
    state: ActiveDayState,
    trendSummary: TrendSummary,
    furnaceFilter: String,
    onFurnaceFilterChange: (String) -> Unit,
    onTrendPeriodChange: (TrendPeriod) -> Unit,
    onTrendMetricChange: (TrendMetric) -> Unit,
    onTrendFurnaceFilterChange: (String) -> Unit,
    onOpenDate: (String) -> Unit,
    onOpenHeat: (HeatRecord) -> Unit,
    onAddHeat: () -> Unit,
    onScanRegister: () -> Unit,
    onSwitchDay: () -> Unit,
    onLoadSample: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val logsheet = state.logsheet
    val summary = state.summary
    val filteredHeats = if (furnaceFilter == "ALL") {
        state.heats
    } else {
        state.heats.filter { it.furnace == furnaceFilter }
    }

    if (logsheet == null) {
        Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp),
                )
                Text("No daily logsheet selected", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Load the 16.12.2026 F-MFG-001 reference sheet or create a new day in Archive.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onLoadSample, modifier = Modifier.testTag("load_sample_button")) {
                    Text("Load 16.12.2026 Reference")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Hero Production Card
        item {
            val heroBrush = Brush.linearGradient(
                colors = listOf(Color(0xFF151E26), Color(0xFF212D38), Color(0xFF3E1E0F))
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
                color = Color.Transparent,
            ) {
                Box(modifier = Modifier.background(heroBrush).padding(18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = logsheet.formCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFB085),
                                )
                                Text(
                                    text = "Lining: ${logsheet.liningSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC0CDD8),
                                )
                            }
                            Surface(
                                color = Color(0x26FFFFFF),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                                modifier = Modifier
                                    .clickable(onClick = onSwitchDay)
                                    .testTag("switch_date_chip"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = Color(0xFFFFB085),
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = MeltCalculations.formatDisplayDate(logsheet.date),
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL MELTED CHARGE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF9FB0BF),
                                )
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = MeltCalculations.formatWeight(summary.totalChargeKg),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = "kg",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFFFFB085),
                                        modifier = Modifier.padding(bottom = 5.dp),
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "CUMULATIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF9FB0BF),
                                )
                                Text(
                                    text = "${MeltCalculations.formatWeight(summary.cumulativeMeltingKg)} kg",
                                    style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                    color = Color(0xFFF5B841),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HeroKpiPill(
                                label = "HEATS",
                                value = "${summary.heatCount}",
                                accent = Color.White,
                                modifier = Modifier.weight(1f),
                            )
                            HeroKpiPill(
                                label = "AVG TEMP",
                                value = if (summary.avgTempC > 0) "${summary.avgTempC.toInt()}°C" else "-",
                                accent = Color(0xFFFF9257),
                                modifier = Modifier.weight(1f),
                            )
                            HeroKpiPill(
                                label = "KWH/TON",
                                value = MeltCalculations.formatUnitsPerKg(summary.combinedUnitsPerKg),
                                accent = if (summary.combinedUnitsPerKg > FoundrySchema.TARGET_MAX_UNITS_PER_KG) Color(0xFFFF7A7A) else Color(0xFF5CE0A0),
                                modifier = Modifier.weight(1f),
                            )
                            HeroKpiPill(
                                label = "LOSS",
                                value = "${summary.totalTimeLossMinutes}m",
                                accent = Color(0xFFF5B841),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Schedule, null, tint = Color(0xFF9FB0BF), modifier = Modifier.size(14.dp))
                                Text(
                                    text = "Melt ${MeltCalculations.formatDuration(summary.totalDurationMinutes)} · ${MeltCalculations.formatWeight(summary.avgKgPerHr)} kg/hr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC0CDD8),
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Bolt, null, tint = Color(0xFF7CB8E8), modifier = Modifier.size(14.dp))
                                Text(
                                    text = "${MeltCalculations.formatWeight(summary.totalUnits)} kWh",
                                    style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFF7CB8E8),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Auto-Feed from Photo / Upload Banner
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onScanRegister)
                    .testTag("overview_scan_register_card"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp).size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Feed from Photo or Upload",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Scan handwritten Charge Calculation Register sheets",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "Scan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        // 5-Furnace Fleet Strip (A–E with Rated & Max Actual Fill)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Furnace Fleet (Rated / Max Fill)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    summary.furnaceSummaries.forEach { fSummary ->
                        val accent = furnaceAccentColor(fSummary.furnace)
                        val selected = furnaceFilter == fSummary.furnace
                        FurnaceCompareCard(
                            summary = fSummary,
                            accent = accent,
                            selected = selected,
                            shareRatio = if (summary.totalChargeKg > 0) (fSummary.totalChargeKg / summary.totalChargeKg).toFloat() else 0f,
                            onClick = { onFurnaceFilterChange(if (selected) "ALL" else fSummary.furnace) },
                            modifier = Modifier.width(156.dp),
                        )
                    }
                }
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

        // Heat Log Header + Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Daily Heats (${filteredHeats.size})",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (logsheet.preparedBy.isNotBlank()) {
                        Text(
                            text = "By ${logsheet.preparedBy}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = furnaceFilter == "ALL",
                        onClick = { onFurnaceFilterChange("ALL") },
                        label = { Text("All (${state.heats.size})") },
                        modifier = Modifier.testTag("filter_all"),
                    )
                    summary.furnaceSummaries.forEach { fSum ->
                        val fAccent = furnaceAccentColor(fSum.furnace)
                        FilterChip(
                            selected = furnaceFilter == fSum.furnace,
                            onClick = { onFurnaceFilterChange(fSum.furnace) },
                            label = { Text("${fSum.furnace} (${fSum.heatCount})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = fAccent.copy(alpha = 0.16f),
                                selectedLabelColor = fAccent,
                            ),
                            modifier = Modifier.testTag("filter_furnace_${fSum.furnace.lowercase()}"),
                        )
                    }
                }
            }
        }

        if (filteredHeats.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("No heats logged for this filter yet", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = onAddHeat) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Log First Heat")
                        }
                    }
                }
            }
        } else {
            items(filteredHeats, key = { it.id }) { heat ->
                HeatSummaryCard(
                    heat = heat,
                    onClick = { onOpenHeat(heat) },
                )
            }
        }
    }
}

@Composable
private fun HeroKpiPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color(0x18FFFFFF),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF9FB0BF),
            )
            Text(
                text = value,
                style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = accent,
            )
        }
    }
}

@Composable
private fun FurnaceCompareCard(
    summary: FurnaceSummary,
    accent: Color,
    selected: Boolean,
    shareRatio: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overTarget = summary.unitsPerKg > FoundrySchema.TARGET_MAX_UNITS_PER_KG
    val isActive = summary.heatCount > 0
    Surface(
        color = if (selected) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Furnace ${summary.furnace}",
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                )
                Text(
                    text = if (isActive) "${summary.heatCount}h" else "Idle",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${summary.ratedKg} kg (${summary.maxFillKg})",
                style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${MeltCalculations.formatWeight(summary.totalChargeKg)} kg",
                style = NumericTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(
                progress = { shareRatio.coerceIn(0f, 1f) },
                color = accent,
                trackColor = accent.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isActive) "${MeltCalculations.formatWeight(summary.totalUnits)} kWh" else "No heats",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isActive) {
                    Text(
                        text = MeltCalculations.formatUnitsPerKg(summary.unitsPerKg),
                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = if (overTarget) StatusCritical else StatusOptimal,
                    )
                }
            }
        }
    }
}
