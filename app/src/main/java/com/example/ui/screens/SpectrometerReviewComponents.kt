package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ExtractedChemistryDraft
import com.example.ai.ScanConfidence
import com.example.data.model.ChemStatus
import com.example.data.model.FoundrySchema
import com.example.data.model.HeatRecord
import com.example.data.model.MeltCalculations
import com.example.ui.components.FurnaceBadge
import com.example.ui.components.GradeBadge
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.StatusWarning
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpectrometerDraftCard(
    draft: ExtractedChemistryDraft,
    onToggleSelect: () -> Unit,
    onPickTargetHeat: () -> Unit,
    onEditValues: () -> Unit,
    onViewSource: () -> Unit,
) {
    val isMatched = draft.matchedHeatId != null
    val effectiveGrade = draft.matchedGrade ?: draft.grade.ifBlank { "HK" }
    val borderColor = when {
        !draft.selected -> MaterialTheme.colorScheme.outlineVariant
        !isMatched -> StatusWarning
        draft.confidence == ScanConfidence.VERIFY -> StatusCritical.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (draft.selected) 1.25.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("spectro_draft_card_${draft.rawHeatNo}"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header row: checkbox, heat no, grade badge, source pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Checkbox(
                    checked = draft.selected,
                    onCheckedChange = { onToggleSelect() },
                    enabled = isMatched,
                    modifier = Modifier.testTag("spectro_select_${draft.rawHeatNo}"),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = draft.rawHeatNo,
                            style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (draft.grade.isNotBlank()) {
                            GradeBadge(grade = draft.grade)
                        }
                    }
                    val meta = buildList {
                        if (draft.sampleType.isNotBlank()) add(draft.sampleType)
                        if (draft.checkedBy.isNotBlank()) add(draft.checkedBy)
                        if (draft.dateIso.isNotBlank()) add(MeltCalculations.formatDisplayDate(draft.dateIso))
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                ConfidenceBadge(draft.confidence)
            }

            // Target heat match strip (clickable to remap manually)
            Surface(
                color = if (isMatched) StatusOptimal.copy(alpha = 0.11f) else StatusWarning.copy(alpha = 0.13f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (isMatched) StatusOptimal.copy(alpha = 0.35f) else StatusWarning.copy(alpha = 0.45f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPickTargetHeat)
                    .testTag("spectro_match_button_${draft.rawHeatNo}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isMatched) Icons.Rounded.Link else Icons.Rounded.LinkOff,
                        contentDescription = null,
                        tint = if (isMatched) StatusOptimal else StatusWarning,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (isMatched) {
                            val suffix = if (draft.existingHasChemistry) " (updates existing)" else ""
                            "Matches ${draft.matchedHeatNo} · ${draft.matchedGrade}$suffix"
                        } else {
                            "No matching heat — tap to pick target heat"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isMatched) StatusOptimal else StatusWarning,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Change matched heat",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Confidence/warning note
            if (draft.confidenceReason.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = if (draft.confidence == ScanConfidence.VERIFY) StatusCritical else StatusWarning,
                        modifier = Modifier.size(14.dp).padding(top = 1.dp),
                    )
                    Text(
                        text = draft.confidenceReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 11-element chemistry chips color-coded vs grade spec
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FoundrySchema.CHEMISTRY_ELEMENTS.forEach { el ->
                    val v = draft.chemistry[el.key] ?: 0.0
                    val status = if (v > 0.0) {
                        MeltCalculations.checkChemistry(effectiveGrade, el.key, v)
                    } else ChemStatus.NO_SPEC
                    val chipBg = when (status) {
                        ChemStatus.IN_SPEC -> StatusOptimal.copy(alpha = 0.12f)
                        ChemStatus.LOW -> StatusWarning.copy(alpha = 0.15f)
                        ChemStatus.HIGH -> StatusCritical.copy(alpha = 0.14f)
                        ChemStatus.NO_SPEC -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    }
                    val chipFg = when (status) {
                        ChemStatus.IN_SPEC -> StatusOptimal
                        ChemStatus.LOW -> StatusWarning
                        ChemStatus.HIGH -> StatusCritical
                        ChemStatus.NO_SPEC -> if (v == 0.0) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    }
                    Surface(
                        color = chipBg,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = el.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = MeltCalculations.formatElement(v),
                                style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = chipFg,
                            )
                        }
                    }
                }
            }

            if (draft.extraNotes.isNotBlank()) {
                Text(
                    text = draft.extraNotes,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Action row
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (draft.isPdfSource) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = "${draft.sourceLabel}${if (draft.isPdfSource) " · p.${draft.sourcePageNumber}" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onViewSource) {
                        Icon(Icons.Rounded.Visibility, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Source")
                    }
                    TextButton(onClick = onEditValues) {
                        Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit")
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfidenceBadge(confidence: ScanConfidence) {
    val (bg, fg) = when (confidence) {
        ScanConfidence.HIGH -> StatusOptimal.copy(alpha = 0.14f) to StatusOptimal
        ScanConfidence.CHECK -> StatusWarning.copy(alpha = 0.16f) to StatusWarning
        ScanConfidence.VERIFY -> StatusCritical.copy(alpha = 0.15f) to StatusCritical
    }
    Surface(color = bg, shape = RoundedCornerShape(999.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (confidence == ScanConfidence.HIGH) {
                Icon(Icons.Rounded.CheckCircle, null, tint = fg, modifier = Modifier.size(12.dp))
            }
            Text(
                text = confidence.label.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                color = fg,
            )
        }
    }
}

@Composable
fun PickTargetHeatDialog(
    rawHeatNo: String,
    currentMatchId: String?,
    heats: List<HeatRecord>,
    onSelect: (HeatRecord) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Assign Target Heat", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "For spectrometer report $rawHeatNo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(heats.sortedBy { it.srNo }, key = { it.id }) { heat ->
                    val selected = heat.id == currentMatchId
                    val hasChem = heat.chemistry.values.any { it > 0.0 }
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        border = if (selected) BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(heat) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FurnaceBadge(furnace = heat.furnace)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${heat.srNo}. ${heat.heatNo}",
                                    style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "${heat.grade}${if (hasChem) " · has chemistry" else " · empty chemistry"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasChem) StatusOptimal else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (selected) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun EditChemistryDraftDialog(
    draft: ExtractedChemistryDraft,
    onDismiss: () -> Unit,
    onSave: (Map<String, Double>) -> Unit,
) {
    val fieldValues = remember(draft.id) {
        mutableStateMapOf<String, String>().apply {
            FoundrySchema.CHEMISTRY_ELEMENTS.forEach { el ->
                val v = draft.chemistry[el.key] ?: 0.0
                this[el.key] = if (v > 0.0) v.toString() else ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Edit Chemistry (%)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = draft.matchedHeatNo ?: draft.rawHeatNo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FoundrySchema.CHEMISTRY_ELEMENTS.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { el ->
                            OutlinedTextField(
                                value = fieldValues[el.key].orEmpty(),
                                onValueChange = { fieldValues[el.key] = it },
                                label = { Text("${el.label} (%)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val result = linkedMapOf<String, Double>()
                    FoundrySchema.CHEMISTRY_ELEMENTS.forEach { el ->
                        val parsed = fieldValues[el.key]?.trim()?.toDoubleOrNull() ?: 0.0
                        if (parsed > 0.0) result[el.key] = parsed
                    }
                    onSave(result)
                },
            ) {
                Text("Save Values")
            }
        },
    )
}
