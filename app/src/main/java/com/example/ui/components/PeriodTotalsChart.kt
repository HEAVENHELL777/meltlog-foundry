package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FoundrySchema
import com.example.data.model.MeltCalculations
import com.example.data.model.ProductionTrendAggregator
import com.example.data.model.TrendBucket
import com.example.data.model.TrendMetric
import com.example.data.model.TrendPeriod
import com.example.data.model.TrendSummary
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.StatusWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodTotalsChart(
    summary: TrendSummary,
    onPeriodChange: (TrendPeriod) -> Unit,
    onMetricChange: (TrendMetric) -> Unit,
    onFurnaceFilterChange: (String) -> Unit,
    onOpenDate: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val buckets = summary.buckets
    var selectedKey by remember(summary.period, buckets.lastOrNull()?.key) {
        mutableStateOf(buckets.lastOrNull()?.key)
    }
    val selectedBucket = buckets.firstOrNull { it.key == selectedKey } ?: buckets.lastOrNull()

    val periodUnitWord = if (buckets.size == 1) summary.period.singularUnit else summary.period.pluralUnit
    val metricColor = metricAccentColor(summary.metric, summary.furnaceFilter)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("period_totals_chart_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = metricColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = null,
                            tint = metricColor,
                            modifier = Modifier.padding(7.dp).size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Total Data Trend",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val furnaceLabel = if (summary.furnaceFilter == "ALL") {
                            "All Furnaces (A–E)"
                        } else {
                            "Furnace ${summary.furnaceFilter}"
                        }
                        Text(
                            text = "${summary.totalDays} ${if (summary.totalDays == 1) "day" else "days"} · ${summary.totalHeats} heats · $furnaceLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Yearly / Monthly / Daily Segmented Switch
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TrendPeriod.entries.forEachIndexed { index, period ->
                    SegmentedButton(
                        selected = summary.period == period,
                        onClick = { onPeriodChange(period) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = TrendPeriod.entries.size),
                        modifier = Modifier.testTag("trend_period_${period.name.lowercase()}"),
                        label = {
                            Text(
                                text = period.label,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                    )
                }
            }

            // Parameter Selector Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TrendMetric.entries.forEach { metric ->
                    val selected = summary.metric == metric
                    val chipAccent = metricAccentColor(metric, summary.furnaceFilter)
                    FilterChip(
                        selected = selected,
                        onClick = { onMetricChange(metric) },
                        label = { Text(metric.shortLabel, maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = metricIcon(metric),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = chipAccent.copy(alpha = 0.16f),
                            selectedLabelColor = chipAccent,
                            selectedLeadingIconColor = chipAccent,
                        ),
                        modifier = Modifier.testTag("trend_metric_${metric.name.lowercase()}"),
                    )
                }
            }

            // Headline Totals Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val headlineLabel = if (summary.metric.isWeightedRatio) "OVERALL" else "TOTAL"
                TrendStatColumn(
                    label = "$headlineLabel ${summary.metric.shortLabel.uppercase()}",
                    value = ProductionTrendAggregator.formatMetricValue(summary.metric, summary.headlineValue),
                    sub = summary.metric.unit,
                    accent = metricColor,
                    modifier = Modifier.weight(1.2f),
                )
                TrendStatColumn(
                    label = "AVG / ${summary.period.singularUnit.uppercase()}",
                    value = ProductionTrendAggregator.formatMetricValue(summary.metric, summary.averageValue),
                    sub = summary.metric.unit,
                    accent = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TrendStatColumn(
                    label = "PEAK",
                    value = summary.peakBucket?.let {
                        ProductionTrendAggregator.formatMetricValue(summary.metric, it.valueFor(summary.metric))
                    } ?: "-",
                    sub = summary.peakBucket?.shortLabel ?: "",
                    accent = MaterialTheme.colorScheme.onSurface,
                    alignEnd = true,
                    modifier = Modifier.weight(1f),
                )
            }

            // Furnace Filter Strip (All, A, B, C, D, E)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = summary.furnaceFilter == "ALL",
                    onClick = { onFurnaceFilterChange("ALL") },
                    label = { Text("All A–E") },
                    modifier = Modifier.testTag("trend_furnace_all"),
                )
                FoundrySchema.FURNACES.forEach { fid ->
                    val fAccent = furnaceAccentColor(fid)
                    val selected = summary.furnaceFilter == fid
                    FilterChip(
                        selected = selected,
                        onClick = { onFurnaceFilterChange(if (selected) "ALL" else fid) },
                        label = { Text("F-$fid") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = fAccent.copy(alpha = 0.16f),
                            selectedLabelColor = fAccent,
                        ),
                        modifier = Modifier.testTag("trend_furnace_${fid.lowercase()}"),
                    )
                }
            }

            // Bar Chart Area
            if (buckets.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No logsheets recorded yet for ${summary.period.label.lowercase()} totals.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val values = buckets.map { it.valueFor(summary.metric) }
                val rawMax = values.maxOrNull() ?: 0.0
                val refLineValue = if (summary.metric == TrendMetric.KWH_PER_TON) {
                    FoundrySchema.TARGET_MAX_UNITS_PER_KG
                } else {
                    summary.averageValue
                }
                val chartMax = (maxOf(rawMax, refLineValue, 1.0) * 1.18)
                    .let { if (summary.metric == TrendMetric.KWH_PER_TON) maxOf(it, 0.90) else it }
                val refLabel = if (summary.metric == TrendMetric.KWH_PER_TON) {
                    "Target ${MeltCalculations.formatUnitsPerKg(FoundrySchema.TARGET_MAX_UNITS_PER_KG)}"
                } else {
                    "Avg ${ProductionTrendAggregator.formatCompactAxisValue(summary.metric, summary.averageValue)}"
                }
                val refColor = if (summary.metric == TrendMetric.KWH_PER_TON) StatusWarning else metricColor.copy(alpha = 0.65f)
                val gridColor = MaterialTheme.colorScheme.outlineVariant
                val chartScrollState = rememberScrollState()
                val shouldScroll = buckets.size > 5

                LaunchedEffect(summary.period, buckets.size) {
                    if (shouldScroll) {
                        chartScrollState.scrollTo(chartScrollState.maxValue)
                    }
                }

                // Legend line for dashed reference
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${summary.metric.label} (${summary.metric.unit})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (summary.metric == TrendMetric.KWH_PER_TON) {
                            TrendLegendDot(color = StatusOptimal, label = "≤0.750")
                            TrendLegendDot(color = StatusCritical, label = ">0.750")
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(12.dp)
                                    .height(2.dp)
                                    .background(refColor, RoundedCornerShape(1.dp)),
                            )
                            Text(
                                text = refLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    // Fixed Y-Axis labels
                    Column(
                        modifier = Modifier
                            .height(168.dp)
                            .width(40.dp)
                            .padding(end = 6.dp, top = 16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = ProductionTrendAggregator.formatCompactAxisValue(summary.metric, chartMax),
                            style = NumericTextStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = ProductionTrendAggregator.formatCompactAxisValue(summary.metric, chartMax / 2.0),
                            style = NumericTextStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "0",
                            style = NumericTextStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Plot area + X labels
                    val refRatio = (refLineValue / chartMax).toFloat().coerceIn(0f, 1f)
                    val rowModifier = if (shouldScroll) {
                        Modifier
                            .weight(1f)
                            .horizontalScroll(chartScrollState)
                    } else {
                        Modifier.weight(1f)
                    }

                    Column(modifier = rowModifier) {
                        val barContainerHeight = 168.dp
                        Box(
                            modifier = Modifier
                                .then(if (shouldScroll) Modifier.width((buckets.size * 58).dp) else Modifier.fillMaxWidth())
                                .height(barContainerHeight)
                                .drawBehind {
                                    val topPad = 16.dp.toPx()
                                    val plotH = size.height - topPad
                                    for (i in 0..2) {
                                        val gy = topPad + plotH * (i / 2f)
                                        drawLine(
                                            color = gridColor,
                                            start = Offset(0f, gy),
                                            end = Offset(size.width, gy),
                                            strokeWidth = 1.dp.toPx(),
                                        )
                                    }
                                    if (refLineValue > 0.0) {
                                        val ry = topPad + plotH * (1f - refRatio)
                                        drawLine(
                                            color = refColor,
                                            start = Offset(0f, ry),
                                            end = Offset(size.width, ry),
                                            strokeWidth = 1.6.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                                        )
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                buckets.forEach { bucket ->
                                    val value = bucket.valueFor(summary.metric)
                                    val targetFraction = (value / chartMax).toFloat().coerceIn(0f, 1f)
                                    val animatedFraction by animateFloatAsState(
                                        targetValue = targetFraction,
                                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 360f),
                                        label = "trend_bar_${bucket.key}",
                                    )
                                    val isSelected = selectedBucket?.key == bucket.key
                                    val barColor = barColorFor(summary.metric, value, metricColor)
                                    val showValueLabel = isSelected || buckets.size <= 6

                                    val slotModifier = if (shouldScroll) {
                                        Modifier.width(58.dp)
                                    } else {
                                        Modifier.weight(1f)
                                    }

                                    Column(
                                        modifier = slotModifier
                                            .fillMaxHeight()
                                            .clickable { selectedKey = bucket.key }
                                            .testTag("trend_bar_${bucket.key}"),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom,
                                    ) {
                                        Box(
                                            modifier = Modifier.height(16.dp),
                                            contentAlignment = Alignment.BottomCenter,
                                        ) {
                                            if (showValueLabel && value > 0.0) {
                                                Text(
                                                    text = ProductionTrendAggregator.formatCompactAxisValue(summary.metric, value),
                                                    style = NumericTextStyle.copy(
                                                        fontSize = 9.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    ),
                                                    color = if (isSelected) barColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth(),
                                            contentAlignment = Alignment.BottomCenter,
                                        ) {
                                            val barWidth = when {
                                                buckets.size == 1 -> 64.dp
                                                buckets.size <= 4 -> 42.dp
                                                else -> 24.dp
                                            }
                                            val barAlpha = if (selectedBucket == null || isSelected) 1f else 0.42f
                                            if (animatedFraction > 0.005f) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(barWidth)
                                                        .fillMaxHeight(animatedFraction.coerceAtLeast(0.03f))
                                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                        .background(barColor.copy(alpha = barAlpha)),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // X-Axis period labels
                        Row(
                            modifier = if (shouldScroll) Modifier.width((buckets.size * 58).dp) else Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            buckets.forEach { bucket ->
                                val isSelected = selectedBucket?.key == bucket.key
                                val labelModifier = if (shouldScroll) Modifier.width(58.dp) else Modifier.weight(1f)
                                Box(
                                    modifier = labelModifier
                                        .clickable { selectedKey = bucket.key }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = bucket.shortLabel,
                                        style = NumericTextStyle.copy(
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                        color = if (isSelected) metricColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip,
                                    )
                                }
                            }
                        }
                    }
                }

                // Helpful hint when only 1 bucket exists (e.g. Monthly / Yearly with Dec 2026 data)
                if (buckets.size == 1) {
                    Text(
                        text = "1 $periodUnitWord recorded so far — add sheets in additional $periodUnitWord to compare trends.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Selected Period Detail Breakdown Card
                if (selectedBucket != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SelectedBucketDetailRow(
                        bucket = selectedBucket,
                        metric = summary.metric,
                        period = summary.period,
                        accent = metricColor,
                        onOpenDate = if (summary.period == TrendPeriod.DAILY && onOpenDate != null) {
                            { onOpenDate(selectedBucket.key) }
                        } else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendStatColumn(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    alignEnd: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = NumericTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1,
        )
        if (sub.isNotBlank()) {
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SelectedBucketDetailRow(
    bucket: TrendBucket,
    metric: TrendMetric,
    period: TrendPeriod,
    accent: Color,
    onOpenDate: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = bucket.fullLabel + if (period != TrendPeriod.DAILY) " · ${bucket.dayCount} ${if (bucket.dayCount == 1) "day" else "days"}" else "",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "${metric.label}: ${ProductionTrendAggregator.formatMetricValue(metric, bucket.valueFor(metric), includeUnit = true)}",
                    style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = accent,
                )
            }
            if (onOpenDate != null) {
                TextButton(
                    onClick = onOpenDate,
                    modifier = Modifier.testTag("trend_open_day_button"),
                ) {
                    Text("Open Sheet")
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DetailMini("HEATS", "${bucket.heatCount}")
            DetailMini("CHARGE", "${MeltCalculations.formatWeight(bucket.totalChargeKg)} kg")
            DetailMini("POWER", "${MeltCalculations.formatWeight(bucket.totalUnits)} kWh")
            DetailMini(
                "KWH/T",
                if (bucket.totalChargeKg > 0) MeltCalculations.formatUnitsPerKg(bucket.unitsPerKg) else "-",
                color = when {
                    bucket.totalChargeKg <= 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                    bucket.unitsPerKg > FoundrySchema.TARGET_MAX_UNITS_PER_KG -> StatusCritical
                    else -> StatusOptimal
                },
            )
            DetailMini("LOSS", "${bucket.totalTimeLossMinutes}m")
        }
    }
}

@Composable
private fun DetailMini(
    label: String,
    value: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = color,
        )
    }
}

@Composable
private fun TrendLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(7.dp).background(color, CircleShape))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun metricAccentColor(metric: TrendMetric, furnaceFilter: String): Color {
    if (furnaceFilter != "ALL" && metric != TrendMetric.KWH_PER_TON && metric != TrendMetric.TIME_LOSS) {
        return furnaceAccentColor(furnaceFilter)
    }
    return when (metric) {
        TrendMetric.TOTAL_CHARGE -> MaterialTheme.colorScheme.primary
        TrendMetric.TOTAL_UNITS -> MaterialTheme.colorScheme.secondary
        TrendMetric.KWH_PER_TON -> StatusOptimal
        TrendMetric.HEAT_COUNT -> Color(0xFF0E7C7B)
        TrendMetric.MELT_RATE -> Color(0xFF6B4C9A)
        TrendMetric.TIME_LOSS -> StatusWarning
        TrendMetric.BATH_METAL -> Color(0xFF2B6CB0)
        TrendMetric.BASE_CHARGE -> MaterialTheme.colorScheme.primary
        TrendMetric.LATE_ADDITION -> MaterialTheme.colorScheme.tertiary
    }
}

@Composable
private fun barColorFor(metric: TrendMetric, value: Double, defaultColor: Color): Color {
    return if (metric == TrendMetric.KWH_PER_TON && value > 0.0) {
        if (value > FoundrySchema.TARGET_MAX_UNITS_PER_KG) StatusCritical else StatusOptimal
    } else {
        defaultColor
    }
}

private fun metricIcon(metric: TrendMetric): ImageVector = when (metric) {
    TrendMetric.TOTAL_CHARGE -> Icons.Rounded.Scale
    TrendMetric.TOTAL_UNITS -> Icons.Rounded.Bolt
    TrendMetric.KWH_PER_TON -> Icons.Rounded.LocalFireDepartment
    TrendMetric.HEAT_COUNT -> Icons.Rounded.Layers
    TrendMetric.MELT_RATE -> Icons.Rounded.Speed
    TrendMetric.TIME_LOSS -> Icons.Rounded.Schedule
    TrendMetric.BATH_METAL -> Icons.Rounded.WaterDrop
    TrendMetric.BASE_CHARGE -> Icons.Rounded.Scale
    TrendMetric.LATE_ADDITION -> Icons.Rounded.AddCircleOutline
}
