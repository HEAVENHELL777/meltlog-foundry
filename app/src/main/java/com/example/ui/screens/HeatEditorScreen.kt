package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.data.model.CastingItem
import com.example.data.model.ChemStatus
import com.example.data.model.FoundrySchema
import com.example.data.model.HeatRecord
import com.example.data.model.MaterialColumn
import com.example.data.model.MaterialSection
import com.example.data.model.MeltCalculations
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.StatusWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeatEditorScreen(
    initialHeat: HeatRecord,
    isNew: Boolean,
    isBusy: Boolean,
    baseColumns: List<MaterialColumn>,
    lateColumns: List<MaterialColumn>,
    onEditMaterials: (MaterialSection) -> Unit,
    onBack: () -> Unit,
    onSave: (HeatRecord) -> Unit,
    onDelete: (() -> Unit)?,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    var furnace by remember { mutableStateOf(initialHeat.furnace) }
    var grade by remember { mutableStateOf(initialHeat.grade) }
    var heatNo by remember { mutableStateOf(initialHeat.heatNo) }
    var srNoText by remember { mutableStateOf(initialHeat.srNo.toString()) }
    var bathMetalText by remember { mutableStateOf(if (initialHeat.bathMetalKg > 0) trimNum(initialHeat.bathMetalKg) else "") }
    var tempText by remember { mutableStateOf(trimNum(initialHeat.measuredTempC)) }

    var initialTimeMin by remember { mutableIntStateOf(initialHeat.initialTimeMinutes) }
    var finalTimeMin by remember { mutableIntStateOf(initialHeat.finalTimeMinutes) }
    var timeLossText by remember { mutableStateOf(if (initialHeat.timeLossMinutes > 0) initialHeat.timeLossMinutes.toString() else "0") }
    var holdNote by remember { mutableStateOf(initialHeat.holdNote) }
    var initUnitText by remember { mutableStateOf(if (initialHeat.initialUnit > 0) trimNum(initialHeat.initialUnit) else "") }
    var finalUnitText by remember { mutableStateOf(if (initialHeat.finalUnit > 0) trimNum(initialHeat.finalUnit) else "") }

    val baseChargeInputs = remember {
        mutableStateMapOf<String, String>().apply {
            initialHeat.baseCharge.forEach { (k, v) ->
                if (v > 0) put(k, trimNum(v))
            }
        }
    }
    val lateInputs = remember {
        mutableStateMapOf<String, String>().apply {
            initialHeat.lateAddition.forEach { (k, v) ->
                if (v > 0) put(k, trimNum(v))
            }
        }
    }
    val chemInputs = remember {
        mutableStateMapOf<String, String>().apply {
            FoundrySchema.CHEMISTRY_ELEMENTS.forEach { el ->
                val v = initialHeat.chemistry[el.key] ?: 0.0
                if (v > 0) put(el.key, v.toString())
            }
        }
    }

    var castings by remember { mutableStateOf(initialHeat.castings) }
    var newCastingName by remember { mutableStateOf("") }
    var newCastingQty by remember { mutableStateOf("1") }

    // Live computed values
    val baseMap = baseChargeInputs.mapNotNull { (k, v) -> v.toDoubleOrNull()?.takeIf { it > 0 }?.let { k to it } }.toMap()
    val lateMap = lateInputs.mapNotNull { (k, v) -> v.toDoubleOrNull()?.takeIf { it > 0 }?.let { k to it } }.toMap()
    val totalCharge = MeltCalculations.computeTotalCharge(baseMap, lateMap)
    val duration = MeltCalculations.computeDurationMinutes(initialTimeMin, finalTimeMin)
    val kgPerHr = MeltCalculations.computeKgPerHr(totalCharge, duration)
    val initUnit = initUnitText.toDoubleOrNull() ?: 0.0
    val finalUnit = finalUnitText.toDoubleOrNull() ?: 0.0
    val unitDiff = MeltCalculations.computeUnitDiff(initUnit, finalUnit)
    val unitsPerKg = MeltCalculations.computeUnitsPerKg(unitDiff, totalCharge)
    val measuredTemp = tempText.toDoubleOrNull() ?: 0.0
    val furnaceSpec = FoundrySchema.specFor(furnace)
    val fillPct = MeltCalculations.computeFillPercent(furnace, totalCharge)
    val overfilled = totalCharge > furnaceSpec.maxFillKg

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isNew) "New Heat Entry" else "Edit ${initialHeat.heatNo}",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "F-$furnace (${furnaceSpec.ratedKg}/${furnaceSpec.maxFillKg} kg) · $grade · ${MeltCalculations.formatWeight(totalCharge)} kg (${fillPct.toInt()}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (overfilled) StatusCritical else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (!isNew && onDelete != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("editor_delete_button"),
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete heat", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("TOTAL / UNITS·KG", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${MeltCalculations.formatWeight(totalCharge)} kg  ·  ${MeltCalculations.formatUnitsPerKg(unitsPerKg)}",
                            style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = if (unitsPerKg > FoundrySchema.TARGET_MAX_UNITS_PER_KG) StatusCritical else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Button(
                        onClick = {
                            val chemMap = chemInputs.mapNotNull { (k, v) -> v.toDoubleOrNull()?.takeIf { it > 0 }?.let { k to it } }.toMap()
                            onSave(
                                initialHeat.copy(
                                    srNo = srNoText.toIntOrNull()?.coerceIn(1, 500) ?: initialHeat.srNo,
                                    furnace = furnace,
                                    grade = grade.trim().ifBlank { "HK" },
                                    heatNo = heatNo.trim().ifBlank { "$furnace-HEAT" },
                                    bathMetalKg = bathMetalText.toDoubleOrNull() ?: 0.0,
                                    measuredTempC = measuredTemp.coerceIn(0.0, 2500.0),
                                    baseCharge = baseMap,
                                    lateAddition = lateMap,
                                    totalChargeKg = totalCharge,
                                    initialTimeMinutes = initialTimeMin,
                                    finalTimeMinutes = finalTimeMin,
                                    durationMinutes = duration,
                                    kgPerHr = kgPerHr,
                                    initialUnit = initUnit,
                                    finalUnit = finalUnit,
                                    unitDiff = unitDiff,
                                    unitsPerKg = unitsPerKg,
                                    timeLossMinutes = timeLossText.toIntOrNull()?.coerceIn(0, 1440) ?: 0,
                                    holdNote = holdNote,
                                    castings = castings,
                                    chemistry = chemMap,
                                )
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("save_heat_button"),
                    ) {
                        Text(if (isBusy) "Saving…" else "Save Heat")
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val tabs = listOf("Basics", "Charge", "Power", "Chem/Cast")
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.testTag("editor_tab_$idx"),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            Text("Furnace (Rated / Actual Max Fill)", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FoundrySchema.FURNACE_SPECS.forEach { spec ->
                                    FilterChip(
                                        selected = furnace == spec.id,
                                        onClick = { furnace = spec.id },
                                        label = { Text("${spec.id} · ${spec.ratedKg} (${spec.maxFillKg})") },
                                        modifier = Modifier.testTag("select_furnace_${spec.id.lowercase()}"),
                                    )
                                }
                            }
                            if (overfilled) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Charge ${MeltCalculations.formatWeight(totalCharge)} kg exceeds F-$furnace actual max fill (${furnaceSpec.maxFillKg} kg).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusCritical,
                                )
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = srNoText,
                                    onValueChange = { srNoText = it },
                                    label = { Text("Sr. No") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.width(92.dp),
                                )
                                OutlinedTextField(
                                    value = heatNo,
                                    onValueChange = { heatNo = it },
                                    label = { Text("Heat No") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("heat_no_input"),
                                )
                            }
                        }
                        item {
                            Text("Alloy Grade", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FoundrySchema.ALLOY_GRADES.take(5).forEach { g ->
                                    FilterChip(
                                        selected = grade.equals(g, ignoreCase = true),
                                        onClick = { grade = g },
                                        label = { Text(g) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = grade,
                                onValueChange = { grade = it.uppercase() },
                                label = { Text("Grade Code") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            )
                        }
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.LocalFireDepartment, null, tint = MaterialTheme.colorScheme.primary)
                                        Text("Measured Furnace Temperature (°C)", style = MaterialTheme.typography.titleSmall)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        IconButton(
                                            onClick = { tempText = trimNum((measuredTemp - 5).coerceAtLeast(0.0)) },
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease temperature by 5°C")
                                        }
                                        OutlinedTextField(
                                            value = tempText,
                                            onValueChange = { tempText = it },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            suffix = { Text("°C") },
                                            modifier = Modifier.weight(1f).testTag("temp_input"),
                                        )
                                        IconButton(
                                            onClick = { tempText = trimNum((measuredTemp + 5).coerceAtMost(2500.0)) },
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase temperature by 5°C")
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = bathMetalText,
                                onValueChange = { bathMetalText = it },
                                label = { Text("Bath Metal / Liquid Heel (kg)") },
                                supportingText = { Text("Tracked separately (excluded from Total Charge, per F-MFG-001)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    1 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Base Charge (kg) · ${MeltCalculations.formatWeight(baseMap.values.sum())}",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { onEditMaterials(MaterialSection.BASE) },
                                    modifier = Modifier.testTag("editor_edit_base_materials_button"),
                                ) {
                                    Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                        }
                        val basePairs = baseColumns.chunked(2)
                        items(basePairs.size) { rowIdx ->
                            val pair = basePairs[rowIdx]
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { col ->
                                    OutlinedTextField(
                                        value = baseChargeInputs[col.key] ?: "",
                                        onValueChange = { v -> baseChargeInputs[col.key] = v },
                                        label = { Text(col.label, maxLines = 1) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        item {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "LATE ADDITION (kg) · ${MeltCalculations.formatWeight(lateMap.values.sum())}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = { onEditMaterials(MaterialSection.LATE) },
                                        modifier = Modifier.testTag("editor_edit_late_materials_button"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit", color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    }
                                }
                            }
                        }
                        val latePairs = lateColumns.chunked(2)
                        items(latePairs.size) { rowIdx ->
                            val pair = latePairs[rowIdx]
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { col ->
                                    OutlinedTextField(
                                        value = lateInputs[col.key] ?: "",
                                        onValueChange = { v -> lateInputs[col.key] = v },
                                        label = { Text("+ ${col.label}", maxLines = 1) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    2 -> {
                        item {
                            Text("Melting Time", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        TimePickerDialog(
                                            context,
                                            { _, h, m -> initialTimeMin = h * 60 + m },
                                            initialTimeMin / 60,
                                            initialTimeMin % 60,
                                            true,
                                        ).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Schedule, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Start: ${MeltCalculations.formatClock(initialTimeMin)}")
                                }
                                OutlinedButton(
                                    onClick = {
                                        TimePickerDialog(
                                            context,
                                            { _, h, m -> finalTimeMin = h * 60 + m },
                                            finalTimeMin / 60,
                                            finalTimeMin % 60,
                                            true,
                                        ).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Schedule, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("End: ${MeltCalculations.formatClock(finalTimeMin)}")
                                }
                            }
                        }
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text("DURATION", style = MaterialTheme.typography.labelSmall)
                                        Text(MeltCalculations.formatDuration(duration), style = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold))
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("MELT RATE", style = MaterialTheme.typography.labelSmall)
                                        Text("${MeltCalculations.formatWeight(kgPerHr)} kg/hr", style = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = initUnitText,
                                    onValueChange = { initUnitText = it },
                                    label = { Text("Initial Unit (kWh)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = finalUnitText,
                                    onValueChange = { finalUnitText = it },
                                    label = { Text("Final Unit (kWh)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("UNIT DIFF", style = MaterialTheme.typography.labelSmall)
                                        Text("${MeltCalculations.formatWeight(unitDiff)} kWh", style = NumericTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold))
                                    }
                                }
                                Surface(
                                    color = if (unitsPerKg > FoundrySchema.TARGET_MAX_UNITS_PER_KG) StatusCritical.copy(alpha = 0.12f) else StatusOptimal.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("UNITS / KG", style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            MeltCalculations.formatUnitsPerKg(unitsPerKg),
                                            style = NumericTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                            color = if (unitsPerKg > FoundrySchema.TARGET_MAX_UNITS_PER_KG) StatusCritical else StatusOptimal,
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = timeLossText,
                                    onValueChange = { timeLossText = it },
                                    label = { Text("Time Loss (min)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.width(140.dp),
                                )
                                OutlinedTextField(
                                    value = holdNote,
                                    onValueChange = { holdNote = it },
                                    label = { Text("Hold Remark") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    3 -> {
                        item {
                            Text("Castings Poured", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newCastingName,
                                    onValueChange = { newCastingName = it },
                                    label = { Text("Casting / Job Name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = newCastingQty,
                                    onValueChange = { newCastingQty = it },
                                    label = { Text("Qty") },
                                    singleLine = true,
                                    modifier = Modifier.width(72.dp),
                                )
                                IconButton(
                                    onClick = {
                                        if (newCastingName.isNotBlank()) {
                                            castings = castings + CastingItem(newCastingName.trim(), newCastingQty.trim().ifBlank { "1" })
                                            newCastingName = ""
                                            newCastingQty = "1"
                                        }
                                    },
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add casting", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        items(castings.size) { idx ->
                            val item = castings[idx]
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.bodyMedium)
                                        Text("Qty: ${item.qty}", style = NumericTextStyle.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { castings = castings.toMutableList().also { it.removeAt(idx) } }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove casting", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(Modifier.height(6.dp))
                            Text("Spectrometer Chemical Analysis (wt% for $grade)", style = MaterialTheme.typography.titleSmall)
                        }
                        val chemPairs = FoundrySchema.CHEMISTRY_ELEMENTS.chunked(2)
                        items(chemPairs.size) { rIdx ->
                            val pair = chemPairs[rIdx]
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { el ->
                                    val raw = chemInputs[el.key] ?: ""
                                    val status = MeltCalculations.checkChemistry(grade, el.key, raw.toDoubleOrNull())
                                    val hint = FoundrySchema.GRADE_CHEM_TARGETS[grade.uppercase()]?.get(el.key)
                                    val statusLabel = when (status) {
                                        ChemStatus.IN_SPEC -> "OK"
                                        ChemStatus.LOW -> "LOW"
                                        ChemStatus.HIGH -> "HIGH"
                                        ChemStatus.NO_SPEC -> null
                                    }
                                    val statusColor = when (status) {
                                        ChemStatus.IN_SPEC -> StatusOptimal
                                        ChemStatus.LOW -> StatusWarning
                                        ChemStatus.HIGH -> StatusCritical
                                        ChemStatus.NO_SPEC -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    OutlinedTextField(
                                        value = raw,
                                        onValueChange = { v -> chemInputs[el.key] = v },
                                        label = { Text(el.label) },
                                        supportingText = if (hint != null || statusLabel != null) {
                                            {
                                                Text(
                                                    text = buildString {
                                                        if (hint != null) append("${hint.min}–${hint.max}")
                                                        if (statusLabel != null) {
                                                            if (isNotEmpty()) append(" · ")
                                                            append(statusLabel)
                                                        }
                                                    },
                                                    color = statusColor,
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                        } else null,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete heat ${initialHeat.heatNo}?") },
            text = { Text("This heat record will be permanently removed from the logsheet.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
        )
    }
}

private fun trimNum(v: Double): String {
    return if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
}
