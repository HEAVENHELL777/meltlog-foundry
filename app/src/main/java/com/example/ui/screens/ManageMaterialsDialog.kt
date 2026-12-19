package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.MaterialColumn
import com.example.data.model.MaterialSection
import com.example.ui.theme.NumericTextStyle

@Composable
fun ManageMaterialsDialog(
    initialSection: MaterialSection,
    baseColumns: List<MaterialColumn>,
    lateColumns: List<MaterialColumn>,
    onAddMaterial: (MaterialSection, String, String) -> Result<MaterialColumn>,
    onUpdateMaterial: (MaterialSection, String, String, String) -> Result<Unit>,
    onMoveUp: (MaterialSection, String) -> Unit,
    onMoveDown: (MaterialSection, String) -> Unit,
    onDeleteMaterial: (MaterialSection, String) -> Result<Unit>,
    onResetSection: (MaterialSection) -> Unit,
    onDismiss: () -> Unit,
) {
    var activeSection by remember(initialSection) { mutableStateOf(initialSection) }
    var newName by remember { mutableStateOf("") }
    var newShort by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var editingColumn by remember { mutableStateOf<MaterialColumn?>(null) }
    var confirmDelete by remember { mutableStateOf<MaterialColumn?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    val activeColumns = if (activeSection == MaterialSection.BASE) baseColumns else lateColumns

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .heightIn(max = 700.dp)
                .imePadding(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Charge & Addition Materials",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Updates editor, charge matrix, CSV & PDF exports",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { confirmReset = true },
                        modifier = Modifier.testTag("reset_materials_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset ${activeSection.title} materials to defaults",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Base Charge / Late Addition Tabs
                PrimaryTabRow(
                    selectedTabIndex = if (activeSection == MaterialSection.BASE) 0 else 1,
                ) {
                    Tab(
                        selected = activeSection == MaterialSection.BASE,
                        onClick = {
                            activeSection = MaterialSection.BASE
                            errorMsg = null
                        },
                        text = { Text("Base (${baseColumns.size}/${MaterialSection.BASE.maxColumns})") },
                        modifier = Modifier.testTag("materials_tab_base"),
                    )
                    Tab(
                        selected = activeSection == MaterialSection.LATE,
                        onClick = {
                            activeSection = MaterialSection.LATE
                            errorMsg = null
                        },
                        text = { Text("Addition (${lateColumns.size}/${MaterialSection.LATE.maxColumns})") },
                        modifier = Modifier.testTag("materials_tab_late"),
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Add New Material Form
                Surface(
                    color = if (activeSection == MaterialSection.LATE) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (activeSection == MaterialSection.BASE) {
                                "Add Base Charge Material"
                            } else {
                                "Add Late Addition Material"
                            },
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = newName,
                                onValueChange = {
                                    newName = it
                                    errorMsg = null
                                },
                                label = { Text("Name (e.g. NI SHOT)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f).testTag("new_material_name_input"),
                            )
                            OutlinedTextField(
                                value = newShort,
                                onValueChange = {
                                    newShort = it
                                    errorMsg = null
                                },
                                label = { Text("Short") },
                                singleLine = true,
                                modifier = Modifier.weight(0.9f).testTag("new_material_short_input"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = errorMsg ?: "Short label shows in matrix & PDF headers",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (errorMsg != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val res = onAddMaterial(activeSection, newName, newShort)
                                    res.onSuccess {
                                        newName = ""
                                        newShort = ""
                                        errorMsg = null
                                    }.onFailure { err ->
                                        errorMsg = err.message ?: "Could not add material"
                                    }
                                },
                                enabled = activeColumns.size < activeSection.maxColumns,
                                modifier = Modifier.testTag("add_material_button"),
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Reorderable List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                ) {
                    itemsIndexed(activeColumns, key = { _, item -> "${activeSection.name}_${item.key}" }) { index, col ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                                Text(
                                    text = if (activeSection == MaterialSection.LATE) "+ ${col.label}" else col.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Header: ${col.shortLabel}" + if (col.key.contains("custom_")) " · Custom" else "",
                                    style = NumericTextStyle.copy(
                                        fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    maxLines = 1,
                                )
                            }
                            IconButton(
                                onClick = { onMoveUp(activeSection, col.key) },
                                enabled = index > 0,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Move ${col.label} up",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { onMoveDown(activeSection, col.key) },
                                enabled = index < activeColumns.lastIndex,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Move ${col.label} down",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { editingColumn = col },
                                modifier = Modifier.testTag("edit_material_${col.key}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Rename ${col.label}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { confirmDelete = col },
                                enabled = activeColumns.size > 1,
                                modifier = Modifier.testTag("delete_material_${col.key}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Remove ${col.label}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("materials_done_button"),
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }

    editingColumn?.let { target ->
        var editLabel by remember(target.key, activeSection) { mutableStateOf(target.label) }
        var editShort by remember(target.key, activeSection) { mutableStateOf(target.shortLabel) }
        var editErr by remember(target.key, activeSection) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingColumn = null },
            title = { Text("Edit ${activeSection.title} Material") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editLabel,
                        onValueChange = {
                            editLabel = it
                            editErr = null
                        },
                        label = { Text("Material Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editShort,
                        onValueChange = {
                            editShort = it
                            editErr = null
                        },
                        label = { Text("Short Header (Table / PDF)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (editErr != null) {
                        Text(
                            text = editErr.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val res = onUpdateMaterial(activeSection, target.key, editLabel, editShort)
                        res.onSuccess { editingColumn = null }
                            .onFailure { err -> editErr = err.message ?: "Invalid name" }
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingColumn = null }) { Text("Cancel") }
            },
        )
    }

    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Remove ${target.label}?") },
            text = {
                Text("This hides ${target.label} from the ${activeSection.title} editor and tables. Weights already saved on past heats remain intact in totals.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val res = onDeleteMaterial(activeSection, target.key)
                        res.onFailure { err -> errorMsg = err.message }
                        confirmDelete = null
                    },
                ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel") }
            },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset ${activeSection.title}?") },
            text = { Text("Restore the default Form F-MFG-001 ${activeSection.title.lowercase()} materials and column order?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetSection(activeSection)
                        confirmReset = false
                    },
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
            },
        )
    }
}
