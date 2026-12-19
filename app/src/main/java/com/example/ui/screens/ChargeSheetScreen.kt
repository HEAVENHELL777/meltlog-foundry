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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FoundrySchema
import com.example.data.model.HeatRecord
import com.example.data.model.MaterialColumn
import com.example.data.model.MeltCalculations
import com.example.ui.ActiveDayState
import com.example.ui.theme.NumericTextStyle

@Composable
fun ChargeSheetScreen(
    state: ActiveDayState,
    baseColumns: List<MaterialColumn>,
    lateColumns: List<MaterialColumn>,
    onOpenHeat: (HeatRecord) -> Unit,
    onEditMaterials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeOnly by remember { mutableStateOf(true) }
    var furnaceFilter by remember { mutableStateOf("ALL") }
    val hScroll = rememberScrollState()

    val heats = remember(state.heats, furnaceFilter) {
        if (furnaceFilter == "ALL") state.heats else state.heats.filter { it.furnace == furnaceFilter }
    }

    val baseCols = remember(heats, activeOnly, baseColumns) {
        if (!activeOnly) baseColumns
        else baseColumns.filter { col -> heats.any { (it.baseCharge[col.key] ?: 0.0) > 0.0 } }
    }

    val lateCols = remember(heats, activeOnly, lateColumns) {
        if (!activeOnly) lateColumns
        else lateColumns.filter { col -> heats.any { (it.lateAddition[col.key] ?: 0.0) > 0.0 } }
    }

    val lateTint = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
    val lateHeaderTint = MaterialTheme.colorScheme.tertiaryContainer
    val onLate = MaterialTheme.colorScheme.onTertiaryContainer

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 8.dp),
    ) {
        // Controls
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Charge & Late Addition Matrix",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Tap any row to edit · Bath metal excluded from Total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = activeOnly,
                    onClick = { activeOnly = !activeOnly },
                    label = {
                        Text(
                            if (activeOnly) "Active (${baseCols.size + lateCols.size})"
                            else "All (${baseColumns.size + lateColumns.size})"
                        )
                    },
                    modifier = Modifier.testTag("toggle_active_columns"),
                )
                FilterChip(
                    selected = false,
                    onClick = onEditMaterials,
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Edit Materials") },
                    modifier = Modifier.testTag("charge_edit_materials_button"),
                )
                FilterChip(
                    selected = furnaceFilter == "ALL",
                    onClick = { furnaceFilter = "ALL" },
                    label = { Text("All") },
                )
                FoundrySchema.FURNACES.forEach { f ->
                    FilterChip(
                        selected = furnaceFilter == f,
                        onClick = { furnaceFilter = f },
                        label = { Text(f) },
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Matrix Card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Row (sticky left + scrollable right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeaderCell(text = "SR / HEAT", width = 104.dp, alignLeft = true)
                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                        HeaderCell("GRD", 44.dp)
                        HeaderCell("BATH", 54.dp)
                        baseCols.forEach { col ->
                            HeaderCell(col.shortLabel, 58.dp)
                        }
                        lateCols.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .width(58.dp)
                                    .background(lateHeaderTint)
                                    .padding(vertical = 10.dp, horizontal = 3.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "+${col.shortLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = onLate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        HeaderCell("TOTAL", 66.dp)
                        HeaderCell("TEMP°C", 64.dp)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Body Rows
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(heats, key = { it.id }) { h ->
                        val rowBg = if (h.srNo % 2 == 0) {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .clickable { onOpenHeat(h) }
                                .testTag("charge_row_${h.srNo}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Sticky left cell
                            Column(
                                modifier = Modifier
                                    .width(104.dp)
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = "#${h.srNo} ${h.heatNo}",
                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = if (h.furnace == "B") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                )
                            }
                            Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                DataCell(h.grade, 44.dp, bold = true)
                                DataCell(fmtOrDash(h.bathMetalKg), 54.dp)
                                baseCols.forEach { col ->
                                    DataCell(fmtOrDash(h.baseCharge[col.key] ?: 0.0), 58.dp)
                                }
                                lateCols.forEach { col ->
                                    val v = h.lateAddition[col.key] ?: 0.0
                                    Box(
                                        modifier = Modifier
                                            .width(58.dp)
                                            .background(lateTint)
                                            .padding(vertical = 10.dp, horizontal = 3.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = fmtOrDash(v),
                                            style = NumericTextStyle.copy(
                                                fontSize = 11.sp,
                                                fontWeight = if (v > 0) FontWeight.Bold else FontWeight.Normal,
                                            ),
                                            color = if (v > 0) onLate else onLate.copy(alpha = 0.4f),
                                        )
                                    }
                                }
                                DataCell(
                                    text = MeltCalculations.formatWeight(h.totalChargeKg),
                                    width = 66.dp,
                                    bold = true,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                DataCell(
                                    text = "${MeltCalculations.formatWeight(h.measuredTempC)}°",
                                    width = 64.dp,
                                    bold = true,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                // Totals Footer Row
                HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.5.dp)
                val filteredSummary = MeltCalculations.summarizeDay(state.logsheet, heats)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "TOTAL (${heats.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                        DataCell("-", 44.dp, bold = true)
                        DataCell(fmtOrDash(filteredSummary.totalBathMetalKg), 54.dp, bold = true)
                        baseCols.forEach { col ->
                            DataCell(fmtOrDash(filteredSummary.baseTotals[col.key] ?: 0.0), 58.dp, bold = true)
                        }
                        lateCols.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .width(58.dp)
                                    .background(lateHeaderTint)
                                    .padding(vertical = 10.dp, horizontal = 3.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = fmtOrDash(filteredSummary.lateTotals[col.key] ?: 0.0),
                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = onLate,
                                )
                            }
                        }
                        DataCell(
                            text = MeltCalculations.formatWeight(filteredSummary.totalChargeKg),
                            width = 66.dp,
                            bold = true,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        DataCell(
                            text = if (filteredSummary.avgTempC > 0) "${filteredSummary.avgTempC.toInt()}°" else "-",
                            width = 64.dp,
                            bold = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: Dp, alignLeft: Boolean = false) {
    Box(
        modifier = Modifier
            .width(width)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = if (alignLeft) Alignment.CenterStart else Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DataCell(
    text: String,
    width: Dp,
    bold: Boolean = false,
    color: androidx.compose.ui.graphics.Color? = null,
) {
    val isDash = text == "-"
    Box(
        modifier = Modifier
            .width(width)
            .padding(vertical = 10.dp, horizontal = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = NumericTextStyle.copy(
                fontSize = 11.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            ),
            color = color ?: if (isDash) {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

private fun fmtOrDash(v: Double): String {
    if (v <= 0.0) return "-"
    return MeltCalculations.formatWeight(v)
}
