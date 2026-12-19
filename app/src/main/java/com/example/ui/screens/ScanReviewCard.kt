package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ExtractedHeatDraft
import com.example.ai.ExtractedMaterialEntry
import com.example.ai.ScanConfidence
import com.example.ai.ScanValidator
import com.example.data.model.FoundrySchema
import com.example.data.model.MeltCalculations
import com.example.ui.components.FurnaceBadge
import com.example.ui.components.furnaceAccentColor
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.StatusWarning
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanReviewCard(
    draft: ExtractedHeatDraft,
    onToggleSelected: () -> Unit,
    onEdit: () -> Unit,
    onViewPhoto: () -> Unit,
    onDeepRescanPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = furnaceAccentColor(draft.furnace)
    val totalKg = draft.computedTotalChargeKg
    val paperDiff = draft.paperDiffKg
    val spec = FoundrySchema.specFor(draft.furnace)
    val (confColor, confBg) = when (draft.confidence) {
        ScanConfidence.HIGH -> StatusOptimal to StatusOptimal.copy(alpha = 0.14f)
        ScanConfidence.CHECK -> StatusWarning to StatusWarning.copy(alpha = 0.16f)
        ScanConfidence.VERIFY -> StatusCritical to StatusCritical.copy(alpha = 0.14f)
    }

    Surface(
        color = if (draft.selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (draft.selected && (draft.isOverfilled || draft.confidence == ScanConfidence.VERIFY)) 1.5.dp else 1.dp,
            color = when {
                !draft.selected -> MaterialTheme.colorScheme.outlineVariant
                draft.isOverfilled || draft.confidence == ScanConfidence.VERIFY -> StatusCritical.copy(alpha = 0.72f)
                draft.confidence == ScanConfidence.CHECK -> StatusWarning.copy(alpha = 0.65f)
                else -> accent.copy(alpha = 0.35f)
            },
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = draft.selected,
                    onCheckedChange = { onToggleSelected() },
                    modifier = Modifier.testTag("scan_draft_check_${draft.heatNo}"),
                )
                FurnaceBadge(furnace = draft.furnace)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${draft.heatNo} · ${draft.grade}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(color = confBg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = if (draft.isDuplicate) "DUP" else draft.confidence.label.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = if (draft.isDuplicate) StatusCritical else confColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = "${MeltCalculations.formatDisplayDate(draft.dateIso)} · Sheet ${draft.sourcePageIndex + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onViewPhoto,
                    modifier = Modifier.testTag("scan_draft_photo_${draft.heatNo}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ImageSearch,
                        contentDescription = "Inspect source photo for ${draft.heatNo}",
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("scan_draft_edit_${draft.heatNo}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit extracted heat ${draft.heatNo}",
                    )
                }
            }

            // Key telemetry strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiniStatChip(
                    label = "CHARGE",
                    value = "${MeltCalculations.formatWeight(totalKg)} kg",
                    highlight = if (draft.isOverfilled) StatusCritical else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                MiniStatChip(
                    label = "TEMP",
                    value = if (draft.measuredTempC > 0) "${draft.measuredTempC.toInt()}°C" else "-",
                    highlight = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.9f),
                )
                MiniStatChip(
                    label = "TIME",
                    value = if (draft.startTimeMinutes != draft.offTimeMinutes) {
                        "${MeltCalculations.formatClock(draft.startTimeMinutes)}-${MeltCalculations.formatClock(draft.offTimeMinutes)}"
                    } else "-",
                    highlight = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.3f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = buildString {
                        if (draft.finalUnit > 0) append("Meter: ${MeltCalculations.formatWeight(draft.finalUnit)}")
                        if (draft.estimatedUnitDiff > 0) {
                            append(" (+${MeltCalculations.formatWeight(draft.estimatedUnitDiff)} kWh")
                            if (draft.estimatedUnitsPerKg > 0) {
                                append(", ${String.format(Locale.US, "%.3f", draft.estimatedUnitsPerKg)}/kg")
                            }
                            append(")")
                        }
                        if (draft.bathMetalKg > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("Bath: ${MeltCalculations.formatWeight(draft.bathMetalKg)} kg")
                        }
                        if (draft.timeLossMinutes > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("Hold: ${draft.timeLossMinutes}m")
                        }
                    }.ifBlank { "No meter/bath data read" },
                    style = NumericTextStyle.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (draft.isOverfilled) {
                    Text(
                        text = "OVERFILL > ${spec.maxFillKg}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = StatusCritical,
                    )
                } else if (paperDiff != null) {
                    val matches = abs(paperDiff) <= 3.0
                    Text(
                        text = if (matches) "≈ Sheet (${MeltCalculations.formatWeight(draft.paperTotalChargeKg)})"
                        else "Sheet: ${MeltCalculations.formatWeight(draft.paperTotalChargeKg)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (matches) StatusOptimal else StatusWarning,
                    )
                }
            }

            // Charge material pills
            if (draft.baseCharge.isNotEmpty() || draft.lateAddition.isNotEmpty() || draft.unmappedMaterials.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    draft.baseCharge.forEach { (key, kg) ->
                        val label = FoundrySchema.BASE_CHARGE_COLUMNS.firstOrNull { it.key == key }?.shortLabel ?: key
                        MaterialPill(text = "$label ${MeltCalculations.formatWeight(kg)}", isLate = false, isUnmapped = false)
                    }
                    draft.lateAddition.forEach { (key, kg) ->
                        val label = FoundrySchema.LATE_ADDITION_COLUMNS.firstOrNull { it.key == key }?.shortLabel ?: key
                        MaterialPill(text = "+$label ${MeltCalculations.formatWeight(kg)}", isLate = true, isUnmapped = false)
                    }
                    draft.unmappedMaterials.forEach { item ->
                        MaterialPill(text = "${item.rawLabel} ${MeltCalculations.formatWeight(item.kg)}?", isLate = false, isUnmapped = true)
                    }
                }
            }

            if (draft.castings.isNotEmpty()) {
                Text(
                    text = "Castings: " + draft.castings.joinToString(", ") {
                        buildString {
                            append(it.name)
                            if (it.serialNo.isNotBlank() && it.serialNo != "-") append(" [${it.serialNo}]")
                            if (it.qty.isNotBlank()) append(" ×${it.qty}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (draft.holdNote.isNotBlank()) {
                Text(
                    text = "Remarks: ${draft.holdNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (draft.warnings.isNotEmpty()) {
                Surface(
                    color = if (draft.confidence == ScanConfidence.VERIFY) {
                        StatusCritical.copy(alpha = 0.10f)
                    } else {
                        StatusWarning.copy(alpha = 0.12f)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = if (draft.confidence == ScanConfidence.VERIFY) StatusCritical else StatusWarning,
                                modifier = Modifier.size(14.dp).padding(top = 2.dp),
                            )
                            Text(
                                text = draft.warnings.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (draft.confidence != ScanConfidence.HIGH && !draft.isDuplicate) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = onDeepRescanPage,
                                    modifier = Modifier.testTag("scan_deep_reread_${draft.heatNo}"),
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Deep Re-read Sheet ${draft.sourcePageIndex + 1}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatChip(
    label: String,
    value: String,
    highlight: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = highlight,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MaterialPill(
    text: String,
    isLate: Boolean,
    isUnmapped: Boolean,
) {
    val bg = when {
        isUnmapped -> StatusWarning.copy(alpha = 0.18f)
        isLate -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    }
    val fg = when {
        isUnmapped -> MaterialTheme.colorScheme.onSurface
        isLate -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = text,
            style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun EditScannedDraftDialog(
    draft: ExtractedHeatDraft,
    onDismiss: () -> Unit,
    onSave: (ExtractedHeatDraft) -> Unit,
) {
    var furnace by remember { mutableStateOf(draft.furnace) }
    var heatNo by remember { mutableStateOf(draft.heatNo) }
    var grade by remember { mutableStateOf(draft.grade) }
    var dateIso by remember { mutableStateOf(draft.dateIso) }
    var startTimeText by remember {
        mutableStateOf(if (draft.startTimeMinutes > 0 || draft.offTimeMinutes > 0) MeltCalculations.formatClock(draft.startTimeMinutes) else "")
    }
    var offTimeText by remember {
        mutableStateOf(if (draft.startTimeMinutes > 0 || draft.offTimeMinutes > 0) MeltCalculations.formatClock(draft.offTimeMinutes) else "")
    }
    var tempText by remember { mutableStateOf(if (draft.measuredTempC > 0) draft.measuredTempC.toInt().toString() else "") }
    var finalUnitText by remember { mutableStateOf(if (draft.finalUnit > 0) formatPlain(draft.finalUnit) else "") }
    var bathText by remember { mutableStateOf(if (draft.bathMetalKg > 0) formatPlain(draft.bathMetalKg) else "") }
    var holdMinText by remember { mutableStateOf(if (draft.timeLossMinutes > 0) draft.timeLossMinutes.toString() else "") }
    var holdNote by remember { mutableStateOf(draft.holdNote) }

    val baseWeights = remember {
        mutableStateMapOf<String, String>().apply {
            draft.baseCharge.forEach { (k, v) -> put(k, formatPlain(v)) }
        }
    }
    val lateWeights = remember {
        mutableStateMapOf<String, String>().apply {
            draft.lateAddition.forEach { (k, v) -> put(k, formatPlain(v)) }
        }
    }
    var unmappedList by remember { mutableStateOf(draft.unmappedMaterials) }
    var showAddBaseMenu by remember { mutableStateOf(false) }
    var showAddLateMenu by remember { mutableStateOf(false) }
    var mappingTarget by remember { mutableStateOf<ExtractedMaterialEntry?>(null) }

    val baseCols = FoundrySchema.BASE_CHARGE_COLUMNS
    val lateCols = FoundrySchema.LATE_ADDITION_COLUMNS

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verify & Edit · ${draft.heatNo}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Furnace", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FoundrySchema.FURNACE_SPECS.forEach { spec ->
                        FilterChip(
                            selected = furnace == spec.id,
                            onClick = { furnace = spec.id },
                            label = { Text("${spec.id} (${spec.maxFillKg})") },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = heatNo,
                        onValueChange = { heatNo = it },
                        label = { Text("Heat No") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f),
                    )
                    OutlinedTextField(
                        value = grade,
                        onValueChange = { grade = it },
                        label = { Text("Grade") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f),
                    )
                }
                OutlinedTextField(
                    value = dateIso,
                    onValueChange = { dateIso = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTimeText,
                        onValueChange = { startTimeText = it },
                        label = { Text("Start HH:MM") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = offTimeText,
                        onValueChange = { offTimeText = it },
                        label = { Text("Off HH:MM") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tempText,
                        onValueChange = { tempText = it },
                        label = { Text("Temp °C") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = finalUnitText,
                        onValueChange = { finalUnitText = it },
                        label = { Text("Final Meter") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bathText,
                        onValueChange = { bathText = it },
                        label = { Text("Bath (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = holdMinText,
                        onValueChange = { holdMinText = it },
                        label = { Text("Hold (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = holdNote,
                    onValueChange = { holdNote = it },
                    label = { Text("Remarks / Hold Note") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Unmapped material quick-mapper
                if (unmappedList.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Unmapped Materials", style = MaterialTheme.typography.labelLarge, color = StatusWarning)
                    unmappedList.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${entry.rawLabel} (${formatPlain(entry.kg)} kg)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(onClick = { mappingTarget = entry }) {
                                Text("Map")
                            }
                            DropdownMenu(
                                expanded = mappingTarget == entry,
                                onDismissRequest = { mappingTarget = null },
                            ) {
                                baseCols.forEach { col ->
                                    DropdownMenuItem(
                                        text = { Text("${col.label} (Base)") },
                                        onClick = {
                                            val prev = baseWeights[col.key]?.toDoubleOrNull() ?: 0.0
                                            baseWeights[col.key] = formatPlain(prev + entry.kg)
                                            unmappedList = unmappedList.filterNot { it === entry }
                                            mappingTarget = null
                                        },
                                    )
                                }
                                lateCols.forEach { col ->
                                    DropdownMenuItem(
                                        text = { Text("+${col.label} (Late)") },
                                        onClick = {
                                            val prev = lateWeights[col.key]?.toDoubleOrNull() ?: 0.0
                                            lateWeights[col.key] = formatPlain(prev + entry.kg)
                                            unmappedList = unmappedList.filterNot { it === entry }
                                            mappingTarget = null
                                        },
                                    )
                                }
                            }
                            IconButton(onClick = { unmappedList = unmappedList.filterNot { it === entry } }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove ${entry.rawLabel}", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Editable Base Charge rows
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val sumBase = baseWeights.values.sumOf { it.toDoubleOrNull() ?: 0.0 }
                    Text("Base Charge (${MeltCalculations.formatWeight(sumBase)} kg)", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { showAddBaseMenu = true }) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                    DropdownMenu(expanded = showAddBaseMenu, onDismissRequest = { showAddBaseMenu = false }) {
                        baseCols.filter { it.key !in baseWeights }.forEach { col ->
                            DropdownMenuItem(
                                text = { Text(col.label) },
                                onClick = {
                                    baseWeights[col.key] = ""
                                    showAddBaseMenu = false
                                },
                            )
                        }
                    }
                }
                baseWeights.keys.toList().forEach { key ->
                    val label = baseCols.firstOrNull { it.key == key }?.label ?: key
                    MaterialWeightRow(
                        label = label,
                        value = baseWeights[key].orEmpty(),
                        onValueChange = { baseWeights[key] = it },
                        onRemove = { baseWeights.remove(key) },
                    )
                }

                // Editable Late Addition rows
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val sumLate = lateWeights.values.sumOf { it.toDoubleOrNull() ?: 0.0 }
                    Text("Late Additions (${MeltCalculations.formatWeight(sumLate)} kg)", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { showAddLateMenu = true }) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                    DropdownMenu(expanded = showAddLateMenu, onDismissRequest = { showAddLateMenu = false }) {
                        lateCols.filter { it.key !in lateWeights }.forEach { col ->
                            DropdownMenuItem(
                                text = { Text("+${col.label}") },
                                onClick = {
                                    lateWeights[col.key] = ""
                                    showAddLateMenu = false
                                },
                            )
                        }
                    }
                }
                lateWeights.keys.toList().forEach { key ->
                    val label = lateCols.firstOrNull { it.key == key }?.label ?: key
                    MaterialWeightRow(
                        label = "+$label",
                        value = lateWeights[key].orEmpty(),
                        onValueChange = { lateWeights[key] = it },
                        onRemove = { lateWeights.remove(key) },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedStart = parseClockOrFallback(startTimeText, draft.startTimeMinutes)
                    val parsedOff = ScanValidator.normalizeShiftRollover(
                        parsedStart,
                        parseClockOrFallback(offTimeText, draft.offTimeMinutes),
                    )
                    val newBase = baseWeights.mapNotNull { (k, v) ->
                        val kg = v.toDoubleOrNull() ?: 0.0
                        if (kg > 0.0) k to kg else null
                    }.toMap(linkedMapOf())
                    val newLate = lateWeights.mapNotNull { (k, v) ->
                        val kg = v.toDoubleOrNull() ?: 0.0
                        if (kg > 0.0) k to kg else null
                    }.toMap(linkedMapOf())
                    onSave(
                        draft.copy(
                            furnace = furnace,
                            heatNo = heatNo.trim().ifBlank { draft.heatNo },
                            grade = grade.trim().ifBlank { draft.grade },
                            dateIso = dateIso.trim().ifBlank { draft.dateIso },
                            startTimeMinutes = parsedStart,
                            offTimeMinutes = parsedOff,
                            measuredTempC = tempText.toDoubleOrNull() ?: 0.0,
                            finalUnit = finalUnitText.toDoubleOrNull() ?: 0.0,
                            bathMetalKg = bathText.toDoubleOrNull() ?: 0.0,
                            timeLossMinutes = holdMinText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                            holdNote = holdNote.trim(),
                            baseCharge = newBase,
                            lateAddition = newLate,
                            unmappedMaterials = unmappedList,
                            modelConfidence = ScanConfidence.HIGH,
                            warnings = draft.warnings.filterNot {
                                it.startsWith("Unmapped") && unmappedList.isEmpty()
                            },
                        )
                    )
                },
                modifier = Modifier.testTag("scan_edit_save_button"),
            ) {
                Text("Save & Re-check")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun MaterialWeightRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            suffix = { Text("kg", style = MaterialTheme.typography.labelSmall) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.width(120.dp),
        )
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove $label",
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun formatPlain(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString()
    else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')

private fun parseClockOrFallback(raw: String, fallback: Int): Int {
    val trimmed = raw.trim().replace('.', ':')
    if (trimmed.isBlank()) return 0
    val match = Regex("(\\d{1,2}):(\\d{2})").find(trimmed) ?: return fallback
    val h = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return fallback
    val m = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: return fallback
    return h * 60 + m
}
