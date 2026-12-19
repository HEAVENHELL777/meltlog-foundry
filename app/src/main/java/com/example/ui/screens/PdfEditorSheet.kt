package com.example.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.HeatRecord
import com.example.data.model.Logsheet
import com.example.data.model.MeltCalculations
import com.example.pdf.PdfAccentTheme
import com.example.pdf.PdfExportOptions

private enum class PdfEditorTab(val label: String) {
    HEADER("Header"),
    LAYOUT("Layout"),
    HEATS("Heats"),
}

/**
 * In-app PDF customization & quick-edit sheet displayed from [PdfPreviewScreen].
 * Lets users edit banner/header metadata, sign-offs, visual theme, section visibility,
 * furnace/heat inclusion, and jump directly into editing any heat row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfEditorSheet(
    logsheet: Logsheet,
    heats: List<HeatRecord>,
    initialOptions: PdfExportOptions,
    onDismiss: () -> Unit,
    onApply: (PdfExportOptions, Logsheet?) -> Unit,
    onEditHeat: (HeatRecord) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    // Draft PDF export options
    var draftOptions by remember(initialOptions) { mutableStateOf(initialOptions) }

    // Draft Logsheet header & sign-off fields
    var formCode by remember(logsheet) { mutableStateOf(logsheet.formCode) }
    var liningA by remember(logsheet) { mutableStateOf(logsheet.liningHeatA) }
    var liningB by remember(logsheet) { mutableStateOf(logsheet.liningHeatB) }
    var liningC by remember(logsheet) { mutableStateOf(logsheet.liningHeatC) }
    var liningD by remember(logsheet) { mutableStateOf(logsheet.liningHeatD) }
    var liningE by remember(logsheet) { mutableStateOf(logsheet.liningHeatE) }
    var priorCumText by remember(logsheet) {
        mutableStateOf(
            if (logsheet.priorCumulativeKg > 0.0) {
                val asLong = logsheet.priorCumulativeKg.toLong()
                if (logsheet.priorCumulativeKg == asLong.toDouble()) asLong.toString()
                else logsheet.priorCumulativeKg.toString()
            } else ""
        )
    }
    var preparedBy by remember(logsheet) { mutableStateOf(logsheet.preparedBy) }
    var checkedBy by remember(logsheet) { mutableStateOf(logsheet.checkedBy) }
    var approvedBy by remember(logsheet) { mutableStateOf(logsheet.approvedBy) }
    var notes by remember(logsheet) { mutableStateOf(logsheet.notes) }

    val availableFurnaces = remember(heats) {
        heats.map { it.furnace.uppercase() }.distinct().sorted()
    }
    val sortedHeats = remember(heats) { heats.sortedBy { it.srNo } }
    val includedCount = remember(draftOptions, sortedHeats) {
        draftOptions.filterHeats(sortedHeats).size
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Edit PDF",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${MeltCalculations.formatDisplayDate(logsheet.date)} · $includedCount/${sortedHeats.size} heats · ${draftOptions.theme.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("pdf_editor_close_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close PDF editor")
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                PdfEditorTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = tab.label,
                                fontWeight = if (selectedTab == index) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                        modifier = Modifier.testTag("pdf_editor_tab_${tab.name.lowercase()}"),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when (PdfEditorTab.entries[selectedTab]) {
                    PdfEditorTab.HEADER -> HeaderTabContent(
                        logsheet = logsheet,
                        options = draftOptions,
                        onOptionsChange = { draftOptions = it },
                        formCode = formCode,
                        onFormCodeChange = { formCode = it },
                        liningA = liningA,
                        onLiningAChange = { liningA = it },
                        liningB = liningB,
                        onLiningBChange = { liningB = it },
                        liningC = liningC,
                        onLiningCChange = { liningC = it },
                        liningD = liningD,
                        onLiningDChange = { liningD = it },
                        liningE = liningE,
                        onLiningEChange = { liningE = it },
                        priorCumText = priorCumText,
                        onPriorCumChange = { priorCumText = it },
                        preparedBy = preparedBy,
                        onPreparedByChange = { preparedBy = it },
                        checkedBy = checkedBy,
                        onCheckedByChange = { checkedBy = it },
                        approvedBy = approvedBy,
                        onApprovedByChange = { approvedBy = it },
                        notes = notes,
                        onNotesChange = { notes = it },
                    )

                    PdfEditorTab.LAYOUT -> LayoutTabContent(
                        options = draftOptions,
                        onOptionsChange = { draftOptions = it },
                    )

                    PdfEditorTab.HEATS -> HeatsTabContent(
                        availableFurnaces = availableFurnaces,
                        heats = sortedHeats,
                        options = draftOptions,
                        onOptionsChange = { draftOptions = it },
                        onEditHeat = onEditHeat,
                    )
                }
            }

            HorizontalDivider()

            // Sticky action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { draftOptions = PdfExportOptions() },
                    enabled = draftOptions.hasCustomizations,
                    modifier = Modifier.testTag("pdf_editor_reset_button"),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset")
                }
                Button(
                    onClick = {
                        val parsedPrior = priorCumText.trim().replace(",", "").toDoubleOrNull()
                            ?: logsheet.priorCumulativeKg
                        val updatedSheet = logsheet.copy(
                            formCode = formCode.trim().ifBlank { logsheet.formCode },
                            liningHeatA = liningA.trim(),
                            liningHeatB = liningB.trim(),
                            liningHeatC = liningC.trim(),
                            liningHeatD = liningD.trim(),
                            liningHeatE = liningE.trim(),
                            priorCumulativeKg = parsedPrior,
                            preparedBy = preparedBy.trim(),
                            checkedBy = checkedBy.trim(),
                            approvedBy = approvedBy.trim(),
                            notes = notes.trim(),
                        )
                        val sheetChanged = updatedSheet != logsheet
                        onApply(draftOptions, if (sheetChanged) updatedSheet else null)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pdf_editor_apply_button"),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Apply & Preview")
                }
            }
        }
    }
}

@Composable
private fun HeaderTabContent(
    logsheet: Logsheet,
    options: PdfExportOptions,
    onOptionsChange: (PdfExportOptions) -> Unit,
    formCode: String,
    onFormCodeChange: (String) -> Unit,
    liningA: String,
    onLiningAChange: (String) -> Unit,
    liningB: String,
    onLiningBChange: (String) -> Unit,
    liningC: String,
    onLiningCChange: (String) -> Unit,
    liningD: String,
    onLiningDChange: (String) -> Unit,
    liningE: String,
    onLiningEChange: (String) -> Unit,
    priorCumText: String,
    onPriorCumChange: (String) -> Unit,
    preparedBy: String,
    onPreparedByChange: (String) -> Unit,
    checkedBy: String,
    onCheckedByChange: (String) -> Unit,
    approvedBy: String,
    onApprovedByChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCaption("DOCUMENT")
        OutlinedTextField(
            value = options.customTitle,
            onValueChange = { onOptionsChange(options.copy(customTitle = it)) },
            label = { Text("PDF Banner Title") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pdf_editor_title_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = options.customFileName,
                onValueChange = { onOptionsChange(options.copy(customFileName = it)) },
                label = { Text("File Name (.pdf)") },
                placeholder = { Text(PdfExportOptions().resolveFileName(logsheet), maxLines = 1) },
                singleLine = true,
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("pdf_editor_filename_input"),
            )
            OutlinedTextField(
                value = formCode,
                onValueChange = onFormCodeChange,
                label = { Text("Form Code") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
        }
        OutlinedTextField(
            value = options.headerNote,
            onValueChange = { onOptionsChange(options.copy(headerNote = it)) },
            label = { Text("Banner Remark (optional)") },
            placeholder = { Text("e.g. Shift A · Customer Audit Copy") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        SectionCaption("LINING HEATS & CUMULATIVE")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = liningA,
                onValueChange = onLiningAChange,
                label = { Text("Fce A") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = liningB,
                onValueChange = onLiningBChange,
                label = { Text("Fce B") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = liningC,
                onValueChange = onLiningCChange,
                label = { Text("Fce C") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = liningD,
                onValueChange = onLiningDChange,
                label = { Text("Fce D") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = liningE,
                onValueChange = onLiningEChange,
                label = { Text("Fce E") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = priorCumText,
            onValueChange = onPriorCumChange,
            label = { Text("Prior Cumulative Melting (kg)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        SectionCaption("SIGN-OFFS & NOTES")
        OutlinedTextField(
            value = preparedBy,
            onValueChange = onPreparedByChange,
            label = { Text("Prepared By") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = checkedBy,
                onValueChange = onCheckedByChange,
                label = { Text("Checked By") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = approvedBy,
                onValueChange = onApprovedByChange,
                label = { Text("Approved By") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            label = { Text("Logsheet Notes") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Changes to form code, lining heats, cumulative kg, sign-offs, and notes save back to this logsheet when applied.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun LayoutTabContent(
    options: PdfExportOptions,
    onOptionsChange: (PdfExportOptions) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionCaption("COLOR THEME")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PdfAccentTheme.entries.forEach { theme ->
                val selected = options.theme == theme
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                    modifier = Modifier
                        .clickable { onOptionsChange(options.copy(theme = theme)) }
                        .testTag("pdf_theme_${theme.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(theme.bannerBg)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.BottomEnd)
                                    .clip(CircleShape)
                                    .background(Color(theme.totalBg)),
                            )
                        }
                        Text(
                            text = theme.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        SectionCaption("ROWS PER PAGE")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PdfExportOptions.ROWS_PER_PAGE_OPTIONS.forEach { count ->
                FilterChip(
                    selected = options.rowsPerPage == count,
                    onClick = { onOptionsChange(options.copy(rowsPerPage = count)) },
                    label = { Text("$count rows") },
                    modifier = Modifier.testTag("pdf_rows_$count"),
                )
            }
        }

        SectionCaption("VISIBLE SECTIONS")
        PdfToggleRow(
            title = "Late Addition Columns",
            subtitle = "Include alloy & scrap late additions group",
            checked = options.showLateAdditions,
            onCheckedChange = { onOptionsChange(options.copy(showLateAdditions = it)) },
        )
        PdfToggleRow(
            title = "Castings Poured (Item & Qty)",
            subtitle = "Turn off to widen timing & chemistry columns",
            checked = options.showCastingsColumn,
            onCheckedChange = { onOptionsChange(options.copy(showCastingsColumn = it)) },
        )
        PdfToggleRow(
            title = "Chemical Analysis (11 Elements)",
            subtitle = "Turn off to maximize casting description space",
            checked = options.showChemistrySection,
            onCheckedChange = { onOptionsChange(options.copy(showChemistrySection = it)) },
        )
        PdfToggleRow(
            title = "Furnace Power Summary Box",
            subtitle = "Bottom-right meter totals & KWH/Ton box",
            checked = options.showFooterSummary,
            onCheckedChange = { onOptionsChange(options.copy(showFooterSummary = it)) },
        )
        PdfToggleRow(
            title = "Sign-Off Lines",
            subtitle = "Prepared By, Checked By & Approved By",
            checked = options.showSignOffLine,
            onCheckedChange = { onOptionsChange(options.copy(showSignOffLine = it)) },
        )
        PdfToggleRow(
            title = "Print Sheet Notes in Footer",
            subtitle = "Show logsheet notes above the form stamp",
            checked = options.showNotesFooter,
            onCheckedChange = { onOptionsChange(options.copy(showNotesFooter = it)) },
        )
        PdfToggleRow(
            title = "Show Empty Cells as Dash (—)",
            subtitle = "Easier visual scanning when printing",
            checked = options.showEmptyZeroAsDash,
            onCheckedChange = { onOptionsChange(options.copy(showEmptyZeroAsDash = it)) },
        )
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun HeatsTabContent(
    availableFurnaces: List<String>,
    heats: List<HeatRecord>,
    options: PdfExportOptions,
    onOptionsChange: (PdfExportOptions) -> Unit,
    onEditHeat: (HeatRecord) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Furnace filter chips + include all action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = options.selectedFurnaces.isEmpty(),
                onClick = { onOptionsChange(options.copy(selectedFurnaces = emptySet())) },
                label = { Text("All") },
            )
            availableFurnaces.forEach { furnace ->
                val isSelected = furnace in options.selectedFurnaces
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        val next = if (isSelected) {
                            options.selectedFurnaces - furnace
                        } else {
                            options.selectedFurnaces + furnace
                        }
                        onOptionsChange(options.copy(selectedFurnaces = next))
                    },
                    label = { Text("Fce $furnace") },
                )
            }
            if (options.excludedHeatIds.isNotEmpty()) {
                TextButton(
                    onClick = { onOptionsChange(options.copy(excludedHeatIds = emptySet())) },
                ) {
                    Text("Include all")
                }
            }
        }
        HorizontalDivider()

        if (heats.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No heats logged on this sheet yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(heats, key = { it.id }) { heat ->
                    val matchesFurnace = options.selectedFurnaces.isEmpty() ||
                        heat.furnace.uppercase() in options.selectedFurnaces
                    val included = matchesFurnace && heat.id !in options.excludedHeatIds

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = matchesFurnace) {
                                val nextExcluded = if (heat.id in options.excludedHeatIds) {
                                    options.excludedHeatIds - heat.id
                                } else {
                                    options.excludedHeatIds + heat.id
                                }
                                onOptionsChange(options.copy(excludedHeatIds = nextExcluded))
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = included,
                            enabled = matchesFurnace,
                            onCheckedChange = { checked ->
                                val nextExcluded = if (checked) {
                                    options.excludedHeatIds - heat.id
                                } else {
                                    options.excludedHeatIds + heat.id
                                }
                                onOptionsChange(options.copy(excludedHeatIds = nextExcluded))
                            },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${heat.srNo} · ${heat.heatNo} (${heat.grade})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (included) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${MeltCalculations.formatWeight(heat.totalChargeKg)} kg · ${heat.unitDiff.toLong()} kWh · ${heat.castings.size} casting(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        IconButton(
                            onClick = { onEditHeat(heat) },
                            modifier = Modifier.testTag("pdf_editor_edit_heat_${heat.srNo}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit heat ${heat.heatNo}",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun PdfToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}
