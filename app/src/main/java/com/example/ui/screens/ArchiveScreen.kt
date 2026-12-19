package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Logsheet
import com.example.data.model.MeltCalculations
import com.example.ui.ActiveDayState
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.StatusOptimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ArchiveScreen(
    logsheets: List<Logsheet>,
    activeState: ActiveDayState,
    userEmail: String?,
    isLocalMode: Boolean,
    onSelectLogsheet: (String) -> Unit,
    onCreateLogsheet: (String, String, String, String, String, String, String, Double) -> Unit,
    onUpdateLogsheet: (Logsheet) -> Unit,
    onDeleteLogsheet: (String) -> Unit,
    onLoadSample: () -> Unit,
    onBuildCsv: () -> String?,
    onPreviewPdf: () -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingLogsheet by remember { mutableStateOf<Logsheet?>(null) }
    var confirmDelete by remember { mutableStateOf<Logsheet?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Logsheet Archive & Export", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Manage daily sheets, sign-offs, and CSV sharing",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Primary PDF Export & Share Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPreviewPdf,
                    enabled = activeState.logsheet != null,
                    modifier = Modifier.fillMaxWidth().testTag("preview_pdf_button"),
                ) {
                    Icon(Icons.Rounded.Visibility, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Preview PDF (F-MFG-001)")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onSavePdf,
                        enabled = activeState.logsheet != null,
                        modifier = Modifier.weight(1f).testTag("save_pdf_button"),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save PDF")
                    }
                    OutlinedButton(
                        onClick = onSharePdf,
                        enabled = activeState.logsheet != null,
                        modifier = Modifier.weight(1f).testTag("share_pdf_button"),
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share PDF")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.weight(1f).testTag("new_logsheet_button"),
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Day")
                    }
                    OutlinedButton(
                        onClick = {
                            val csv = onBuildCsv() ?: return@OutlinedButton
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "Melting Logsheet ${activeState.logsheet?.date ?: ""}")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export CSV Logsheet"))
                        },
                        enabled = activeState.logsheet != null,
                        modifier = Modifier.weight(1f).testTag("export_csv_button"),
                    ) {
                        Icon(Icons.Rounded.FileDownload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                }
            }
        }

        // Active Form Sign-Off Card
        activeState.logsheet?.let { active ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Active Sheet Sign-Off", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${active.formCode} · ${MeltCalculations.formatDisplayDate(active.date)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { editingLogsheet = active },
                                modifier = Modifier.testTag("edit_logsheet_button"),
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit logsheet metadata", modifier = Modifier.size(20.dp))
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SignOffField("Prepared By", active.preparedBy, Modifier.weight(1f))
                            SignOffField("Checked By", active.checkedBy, Modifier.weight(1f))
                            SignOffField("Approved By", active.approvedBy, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Linings: ${active.liningSummary}",
                                style = NumericTextStyle.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "Prior: ${MeltCalculations.formatWeight(active.priorCumulativeKg)} kg",
                                style = NumericTextStyle.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item {
            val dateRange = remember(logsheets) {
                if (logsheets.isEmpty()) "No dates"
                else {
                    val sorted = logsheets.map { it.date }.sorted()
                    val first = MeltCalculations.formatDisplayDate(sorted.first())
                    val last = MeltCalculations.formatDisplayDate(sorted.last())
                    if (first == last) first else "$first – $last"
                }
            }
            val furnacesSeen = remember(logsheets) {
                buildList {
                    if (logsheets.any { it.liningHeatA.isNotBlank() }) add("A")
                    if (logsheets.any { it.liningHeatB.isNotBlank() }) add("B")
                    if (logsheets.any { it.liningHeatC.isNotBlank() }) add("C")
                    if (logsheets.any { it.liningHeatD.isNotBlank() }) add("D")
                    if (logsheets.any { it.liningHeatE.isNotBlank() }) add("E")
                }.joinToString(", ").ifBlank { "—" }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Saved Logsheets (${logsheets.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
                if (logsheets.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Date Range", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(dateRange, style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Active Furnaces", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(furnacesSeen, style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
            }
        }

        items(logsheets, key = { it.id }) { sheet ->
            val isSelected = sheet.id == activeState.logsheet?.id
            Surface(
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectLogsheet(sheet.id) },
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (isSelected) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text(
                                text = MeltCalculations.formatDisplayDate(sheet.date),
                                style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Lining: ${sheet.liningSummary} · ${sheet.preparedBy.ifBlank { "No operator" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = { confirmDelete = sheet }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete logsheet ${sheet.date}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Load Reference Logsheet Utility
        item {
            OutlinedButton(
                onClick = onLoadSample,
                modifier = Modifier.fillMaxWidth().testTag("reload_sample_button"),
            ) {
                Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Reload 14 Reference Sheets (01.12–16.12.2026)")
            }
        }

        // Account & Sync Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (isLocalMode) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = if (isLocalMode) MaterialTheme.colorScheme.onSurfaceVariant else StatusOptimal,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                text = if (isLocalMode) "Local Mode (On-Device)" else "Cloud Backup Active",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = if (isLocalMode) "Saved on this device · Sign in for cloud sync" else (userEmail ?: "Signed in with Google"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (isLocalMode) {
                        TextButton(
                            onClick = onSignIn,
                            modifier = Modifier.testTag("sign_in_from_archive_button"),
                        ) {
                            Text("Sign In")
                        }
                    } else {
                        TextButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        val defaultDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        val prevSheet = activeState.logsheet
        CreateLogsheetDialog(
            defaultDate = defaultDate,
            defaultLiningA = prevSheet?.liningHeatA.orEmpty(),
            defaultLiningB = prevSheet?.liningHeatB.orEmpty(),
            defaultLiningC = prevSheet?.liningHeatC.orEmpty(),
            defaultLiningD = prevSheet?.liningHeatD.orEmpty(),
            defaultLiningE = prevSheet?.liningHeatE.orEmpty(),
            defaultPreparedBy = prevSheet?.preparedBy.orEmpty(),
            defaultPriorCumulative = activeState.summary.cumulativeMeltingKg,
            onDismiss = { showCreateDialog = false },
            onConfirm = { dateIso, la, lb, lc, ld, le, prep, prior ->
                showCreateDialog = false
                onCreateLogsheet(dateIso, la, lb, lc, ld, le, prep, prior)
            },
        )
    }

    editingLogsheet?.let { target ->
        EditLogsheetDialog(
            logsheet = target,
            onDismiss = { editingLogsheet = null },
            onSave = { updated ->
                editingLogsheet = null
                onUpdateLogsheet(updated)
            },
        )
    }

    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete logsheet?") },
            text = { Text("Remove ${MeltCalculations.formatDisplayDate(target.date)} and all its heats?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = null
                        onDeleteLogsheet(target.id)
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SignOffField(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value.ifBlank { "Pending" },
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun CreateLogsheetDialog(
    defaultDate: String,
    defaultLiningA: String,
    defaultLiningB: String,
    defaultLiningC: String,
    defaultLiningD: String,
    defaultLiningE: String,
    defaultPreparedBy: String,
    defaultPriorCumulative: Double,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, String, String, String, Double) -> Unit,
) {
    var dateIso by remember { mutableStateOf(defaultDate) }
    var liningA by remember { mutableStateOf(defaultLiningA) }
    var liningB by remember { mutableStateOf(defaultLiningB) }
    var liningC by remember { mutableStateOf(defaultLiningC) }
    var liningD by remember { mutableStateOf(defaultLiningD) }
    var liningE by remember { mutableStateOf(defaultLiningE) }
    var preparedBy by remember { mutableStateOf(defaultPreparedBy) }
    var priorText by remember { mutableStateOf(if (defaultPriorCumulative > 0) defaultPriorCumulative.toInt().toString() else "0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Daily Logsheet") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(value = liningA, onValueChange = { liningA = it }, label = { Text("Lining A · 200 (230 kg)") }, singleLine = true)
                OutlinedTextField(value = liningB, onValueChange = { liningB = it }, label = { Text("Lining B · 300 (400 kg)") }, singleLine = true)
                OutlinedTextField(value = liningC, onValueChange = { liningC = it }, label = { Text("Lining C · 300 (400 kg)") }, singleLine = true)
                OutlinedTextField(value = liningD, onValueChange = { liningD = it }, label = { Text("Lining D · 500 (600 kg)") }, singleLine = true)
                OutlinedTextField(value = liningE, onValueChange = { liningE = it }, label = { Text("Lining E · 1000 (1100 kg)") }, singleLine = true)
                OutlinedTextField(value = preparedBy, onValueChange = { preparedBy = it }, label = { Text("Prepared By") }, singleLine = true)
                OutlinedTextField(
                    value = priorText,
                    onValueChange = { priorText = it },
                    label = { Text("Prior Cumulative (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeDate = dateIso.trim().ifBlank { defaultDate }
                    onConfirm(safeDate, liningA, liningB, liningC, liningD, liningE, preparedBy, priorText.toDoubleOrNull() ?: 0.0)
                }
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun EditLogsheetDialog(
    logsheet: Logsheet,
    onDismiss: () -> Unit,
    onSave: (Logsheet) -> Unit,
) {
    var liningA by remember { mutableStateOf(logsheet.liningHeatA) }
    var liningB by remember { mutableStateOf(logsheet.liningHeatB) }
    var liningC by remember { mutableStateOf(logsheet.liningHeatC) }
    var liningD by remember { mutableStateOf(logsheet.liningHeatD) }
    var liningE by remember { mutableStateOf(logsheet.liningHeatE) }
    var preparedBy by remember { mutableStateOf(logsheet.preparedBy) }
    var checkedBy by remember { mutableStateOf(logsheet.checkedBy) }
    var approvedBy by remember { mutableStateOf(logsheet.approvedBy) }
    var priorText by remember { mutableStateOf(logsheet.priorCumulativeKg.toString()) }
    var notes by remember { mutableStateOf(logsheet.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Logsheet Details") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = liningA, onValueChange = { liningA = it }, label = { Text("Lining A · 200 (230 kg)") }, singleLine = true)
                OutlinedTextField(value = liningB, onValueChange = { liningB = it }, label = { Text("Lining B · 300 (400 kg)") }, singleLine = true)
                OutlinedTextField(value = liningC, onValueChange = { liningC = it }, label = { Text("Lining C · 300 (400 kg)") }, singleLine = true)
                OutlinedTextField(value = liningD, onValueChange = { liningD = it }, label = { Text("Lining D · 500 (600 kg)") }, singleLine = true)
                OutlinedTextField(value = liningE, onValueChange = { liningE = it }, label = { Text("Lining E · 1000 (1100 kg)") }, singleLine = true)
                OutlinedTextField(value = preparedBy, onValueChange = { preparedBy = it }, label = { Text("Prepared By") }, singleLine = true)
                OutlinedTextField(value = checkedBy, onValueChange = { checkedBy = it }, label = { Text("Checked By") }, singleLine = true)
                OutlinedTextField(value = approvedBy, onValueChange = { approvedBy = it }, label = { Text("Approved By") }, singleLine = true)
                OutlinedTextField(
                    value = priorText,
                    onValueChange = { priorText = it },
                    label = { Text("Prior Cumulative (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Shift Notes") }, maxLines = 3)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        logsheet.copy(
                            liningHeatA = liningA,
                            liningHeatB = liningB,
                            liningHeatC = liningC,
                            liningHeatD = liningD,
                            liningHeatE = liningE,
                            preparedBy = preparedBy,
                            checkedBy = checkedBy,
                            approvedBy = approvedBy,
                            priorCumulativeKg = priorText.toDoubleOrNull() ?: logsheet.priorCumulativeKg,
                            notes = notes,
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
