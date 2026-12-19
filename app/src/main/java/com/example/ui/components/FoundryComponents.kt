package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FoundrySchema
import com.example.data.model.HeatRecord
import com.example.data.model.MeltCalculations
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.StatusWarning
import java.util.Locale

@Composable
fun furnaceAccentColor(furnace: String): Color = when (furnace.uppercase(Locale.US)) {
    "A" -> Color(0xFF0E7C7B) // Teal
    "B" -> MaterialTheme.colorScheme.primary // Forge Orange
    "C" -> Color(0xFFB4690E) // Alloy Amber
    "D" -> MaterialTheme.colorScheme.secondary // Crucible Slate Blue
    "E" -> Color(0xFF6B4C9A) // Steel Violet
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun FurnaceBadge(furnace: String, modifier: Modifier = Modifier) {
    val accent = furnaceAccentColor(furnace)
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier,
    ) {
        Text(
            text = "F-${furnace.uppercase(Locale.US)}",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun GradeBadge(grade: String, modifier: Modifier = Modifier) {
    val color = when (grade.uppercase(Locale.US)) {
        "HK" -> MaterialTheme.colorScheme.primary
        "HU" -> MaterialTheme.colorScheme.secondary
        "HN" -> StatusOptimal
        "HA" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier,
    ) {
        Text(
            text = grade.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun UnitsPerKgBarChart(
    heats: List<HeatRecord>,
    modifier: Modifier = Modifier,
) {
    val active = heats.filter { it.unitsPerKg > 0.0 }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val optimalColor = StatusOptimal
    val criticalColor = StatusCritical

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, gridColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Specific Energy (Units / Kg)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Target ceiling: ${MeltCalculations.formatUnitsPerKg(FoundrySchema.TARGET_MAX_UNITS_PER_KG)} kWh/kg",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(color = optimalColor, label = "≤0.75")
                    LegendDot(color = criticalColor, label = ">0.75")
                }
            }
            Spacer(Modifier.height(14.dp))
            if (active.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    Text("No meter readings logged yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                val maxVal = (maxOf(active.maxOf { it.unitsPerKg }, FoundrySchema.TARGET_MAX_UNITS_PER_KG) * 1.15)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val targetY = h - (FoundrySchema.TARGET_MAX_UNITS_PER_KG / maxVal * h).toFloat()
                    val count = active.size
                    val slotW = w / count
                    val barW = (slotW * 0.62f).coerceAtMost(26.dp.toPx())

                    active.forEachIndexed { idx, heat ->
                        val barH = (heat.unitsPerKg / maxVal * h).toFloat().coerceAtLeast(4f)
                        val x = idx * slotW + (slotW - barW) / 2f
                        val barColor = if (heat.unitsPerKg > FoundrySchema.TARGET_MAX_UNITS_PER_KG) {
                            criticalColor
                        } else if (heat.furnace == "B") {
                            primaryColor
                        } else {
                            optimalColor
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, h - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }

                    drawLine(
                        color = StatusWarning,
                        start = Offset(0f, targetY),
                        end = Offset(w, targetY),
                        strokeWidth = 1.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    active.forEach { h ->
                        Text(
                            text = "${h.srNo}",
                            style = NumericTextStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun HeatSummaryCard(
    heat: HeatRecord,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = FoundrySchema.specFor(heat.furnace)
    val fillPct = MeltCalculations.computeFillPercent(heat.furnace, heat.totalChargeKg)
    val overfilled = heat.totalChargeKg > spec.maxFillKg
    val nearMax = !overfilled && fillPct >= 95.0
    val highEnergy = heat.unitsPerKg > FoundrySchema.TARGET_MAX_UNITS_PER_KG
    val highDuration = heat.durationMinutes > FoundrySchema.TARGET_MAX_DURATION_MIN
    val hasLate = heat.lateAddition.values.sum() > 0.0
    val tempColor = when {
        heat.measuredTempC >= 1650 -> MaterialTheme.colorScheme.primary
        heat.measuredTempC >= 1600 -> StatusWarning
        else -> MaterialTheme.colorScheme.secondary
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (highEnergy) StatusCritical.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("heat_card_${heat.srNo}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = String.format(Locale.US, "%02d", heat.srNo),
                            style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                    Text(
                        text = heat.heatNo,
                        style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FurnaceBadge(furnace = heat.furnace)
                    GradeBadge(grade = heat.grade)
                }

                // Temperature pill
                Surface(
                    color = tempColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = tempColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "${MeltCalculations.formatWeight(heat.measuredTempC)}°C",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = tempColor,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MiniStat(label = "CHARGE", value = "${MeltCalculations.formatWeight(heat.totalChargeKg)} kg")
                MiniStat(
                    label = "UNITS/KG",
                    value = if (heat.unitsPerKg > 0) MeltCalculations.formatUnitsPerKg(heat.unitsPerKg) else "-",
                    valueColor = if (highEnergy) StatusCritical else MaterialTheme.colorScheme.onSurface,
                )
                MiniStat(
                    label = "DURATION",
                    value = MeltCalculations.formatDuration(heat.durationMinutes),
                    valueColor = if (highDuration) StatusWarning else MaterialTheme.colorScheme.onSurface,
                )
                MiniStat(
                    label = "RATE",
                    value = "${MeltCalculations.formatWeight(heat.kgPerHr)} kg/h",
                )
            }

            val castingsPreview = heat.castings.joinToString(" · ") { "${it.name} (${it.qty})" }
            if (castingsPreview.isNotBlank() || hasLate || heat.timeLossMinutes > 0 || heat.bathMetalKg > 0 || overfilled || nearMax) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (overfilled) {
                        InlineFlag(
                            icon = Icons.Rounded.WarningAmber,
                            text = "Overfill ${fillPct.toInt()}% (>${spec.maxFillKg})",
                            color = StatusCritical,
                        )
                    } else if (nearMax) {
                        InlineFlag(
                            icon = Icons.Rounded.WarningAmber,
                            text = "Fill ${fillPct.toInt()}%",
                            color = StatusWarning,
                        )
                    }
                    if (heat.timeLossMinutes > 0) {
                        InlineFlag(
                            icon = Icons.Rounded.Schedule,
                            text = "${heat.timeLossMinutes}m loss",
                            color = if (heat.timeLossMinutes >= 30) StatusCritical else StatusWarning,
                        )
                    }
                    if (hasLate) {
                        InlineFlag(
                            icon = Icons.Rounded.WarningAmber,
                            text = "Late +${MeltCalculations.formatWeight(heat.lateAddition.values.sum())} kg",
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    if (heat.bathMetalKg > 0) {
                        InlineFlag(
                            icon = Icons.Rounded.Bolt,
                            text = "Bath ${MeltCalculations.formatWeight(heat.bathMetalKg)}",
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                if (castingsPreview.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = castingsPreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = valueColor,
        )
    }
}

@Composable
private fun InlineFlag(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: Color,
) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(6.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = color,
            )
        }
    }
}
