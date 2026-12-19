package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.model.HeatRecord
import com.example.data.model.MaterialSchemaStore
import com.example.data.model.MaterialSection
import com.example.data.repository.LocalMeltLogRepository
import com.example.data.repository.MeltLogRepository
import com.example.ui.ActiveDayState
import com.example.ui.MeltLogViewModel
import com.example.ui.UiState
import com.example.ui.screens.AboutMeltLogDialog
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.ChargeSheetScreen
import com.example.ui.screens.HeatEditorScreen
import com.example.ui.screens.ManageMaterialsDialog
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PdfPreviewScreen
import com.example.ui.screens.ScanRegisterScreen
import com.example.ui.screens.SpectrometerScanScreen
import com.example.ui.theme.MeltLogTheme
import com.example.pdf.MeltingLogPdfGenerator
import com.example.pdf.PdfExportOptions
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class MeltTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    OVERVIEW(R.string.nav_overview, Icons.Rounded.LocalFireDepartment, Icons.Outlined.LocalFireDepartment, "nav_overview"),
    CHARGE(R.string.nav_charge, Icons.Rounded.TableChart, Icons.Outlined.TableChart, "nav_charge"),
    ANALYTICS(R.string.nav_analytics, Icons.Rounded.Analytics, Icons.Outlined.Analytics, "nav_analytics"),
    ARCHIVE(R.string.nav_archive, Icons.Rounded.FolderCopy, Icons.Outlined.FolderCopy, "nav_archive"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must execute before setContent, ViewModels, or any Firebase AI/Firestore operation.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            MeltLogTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showSignInSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                showSignInSheet = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (showSignInSheet && user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                showSignInSheet = false
            },
            onSkip = { showSignInSheet = false },
        )
    } else {
        val isLocalMode = user == null
        val scopeKey = user?.uid ?: LocalMeltLogRepository.LOCAL_USER_ID
        key(scopeKey) {
            MeltLogMainScaffold(
                currentUserId = scopeKey,
                userEmail = user?.email,
                isLocalMode = isLocalMode,
                onRequestSignIn = { showSignInSheet = true },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeltLogMainScaffold(
    currentUserId: String,
    userEmail: String?,
    isLocalMode: Boolean,
    onRequestSignIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MeltLogViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource = if (isLocalMode) {
                    LocalMeltLogRepository(app)
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    MeltLogRepository(FirebaseFirestore.getInstance(databaseId))
                }
                MeltLogViewModel(
                    repository = dataSource,
                    currentUserId = currentUserId,
                )
            }
        },
    )

    val activeDayUi by viewModel.activeDayState.collectAsStateWithLifecycle()
    val logsheetsUi by viewModel.logsheetsState.collectAsStateWithLifecycle()
    val trendSummary by viewModel.trendSummary.collectAsStateWithLifecycle()
    val furnaceFilter by viewModel.furnaceFilter.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val materialStore = remember(context) { MaterialSchemaStore(context) }
    val baseColumns by materialStore.baseColumns.collectAsStateWithLifecycle()
    val lateColumns by materialStore.lateColumns.collectAsStateWithLifecycle()
    var materialsDialogSection by remember { mutableStateOf<MaterialSection?>(null) }

    var currentTab by remember { mutableStateOf(MeltTab.OVERVIEW) }
    var editingHeat by remember { mutableStateOf<Pair<HeatRecord, Boolean>?>(null) }
    var showScanScreen by remember { mutableStateOf(false) }
    var showSpectroScanScreen by remember { mutableStateOf(false) }
    var showScanMenu by remember { mutableStateOf(false) }
    var showPdfPreview by remember { mutableStateOf(false) }
    var openPdfEditorInitially by remember { mutableStateOf(false) }
    var returnToPdfPreviewAfterEdit by remember { mutableStateOf(false) }
    var pdfExportOptions by remember { mutableStateOf(PdfExportOptions()) }
    var showPdfMenu by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }

    val activeLogsheetId = (activeDayUi as? UiState.Success)?.data?.logsheet?.id
    LaunchedEffect(activeLogsheetId) {
        pdfExportOptions = PdfExportOptions()
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        val active = (activeDayUi as? UiState.Success)?.data
        val sheet = active?.logsheet
        if (uri == null || sheet == null) return@rememberLauncherForActivityResult
        val currentOptions = pdfExportOptions
        scope.launch {
            isExportingPdf = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("Could not open destination file")
                    out.use { stream ->
                        MeltingLogPdfGenerator.writePdfToStream(sheet, active.heats, stream, currentOptions).getOrThrow()
                    }
                }
            }
            isExportingPdf = false
            result.onSuccess {
                viewModel.showMessage("Saved ${MeltingLogPdfGenerator.suggestedFileName(sheet, currentOptions)}")
            }.onFailure { err ->
                viewModel.showMessage("PDF save failed: ${err.localizedMessage ?: "error"}")
            }
        }
    }

    val triggerSavePdf: () -> Unit = {
        val active = (activeDayUi as? UiState.Success)?.data
        val sheet = active?.logsheet
        if (sheet != null && !isExportingPdf) {
            savePdfLauncher.launch(MeltingLogPdfGenerator.suggestedFileName(sheet, pdfExportOptions))
        }
    }

    val triggerSharePdf: () -> Unit = {
        val active = (activeDayUi as? UiState.Success)?.data
        val sheet = active?.logsheet
        if (sheet != null && !isExportingPdf) {
            val currentOptions = pdfExportOptions
            scope.launch {
                isExportingPdf = true
                val fileRes = withContext(Dispatchers.IO) {
                    MeltingLogPdfGenerator.createShareablePdfFile(context, sheet, active.heats, currentOptions)
                }
                isExportingPdf = false
                fileRes.onSuccess { file ->
                    val shareIntent = MeltingLogPdfGenerator.buildSharePdfIntent(context, sheet, file, active.heats, currentOptions)
                    context.startActivity(Intent.createChooser(shareIntent, "Share Melting Log Sheet PDF"))
                }.onFailure { err ->
                    viewModel.showMessage("PDF share failed: ${err.localizedMessage ?: "error"}")
                }
            }
        }
    }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    if (showScanScreen) {
        val activeDateIso = (activeDayUi as? UiState.Success)?.data?.logsheet?.date ?: "2026-12-15"
        ScanRegisterScreen(
            activeDateIso = activeDateIso,
            isImporting = isBusy,
            onBack = { showScanScreen = false },
            onImportDrafts = { drafts, createDateSheet, onSuccess ->
                viewModel.importScannedDrafts(
                    drafts = drafts,
                    createSheetForDetectedDate = createDateSheet,
                ) {
                    onSuccess()
                    showScanScreen = false
                    currentTab = MeltTab.OVERVIEW
                }
            },
        )
        return
    }

    if (showSpectroScanScreen) {
        val active = (activeDayUi as? UiState.Success)?.data
        val activeDateIso = active?.logsheet?.date ?: "2026-12-17"
        val activeHeats = active?.heats ?: emptyList()
        SpectrometerScanScreen(
            activeDateIso = activeDateIso,
            activeHeats = activeHeats,
            isApplying = isBusy,
            onBack = { showSpectroScanScreen = false },
            onApplyDrafts = { drafts, onSuccess ->
                viewModel.applySpectrometerChemistry(drafts) {
                    onSuccess()
                    showSpectroScanScreen = false
                    currentTab = MeltTab.ANALYTICS
                }
            },
        )
        return
    }

    if (showPdfPreview) {
        val active = (activeDayUi as? UiState.Success)?.data
        val sheet = active?.logsheet
        if (sheet != null) {
            PdfPreviewScreen(
                logsheet = sheet,
                heats = active.heats,
                options = pdfExportOptions,
                openEditorInitially = openPdfEditorInitially,
                isSavingPdf = isExportingPdf,
                onOptionsChange = { pdfExportOptions = it },
                onUpdateLogsheet = viewModel::updateLogsheetMetadata,
                onEditHeat = { heat ->
                    openPdfEditorInitially = false
                    returnToPdfPreviewAfterEdit = true
                    showPdfPreview = false
                    editingHeat = heat to false
                },
                onBack = {
                    openPdfEditorInitially = false
                    showPdfPreview = false
                },
                onSavePdf = triggerSavePdf,
                onShareFile = { file ->
                    val shareIntent = MeltingLogPdfGenerator.buildSharePdfIntent(context, sheet, file, active.heats, pdfExportOptions)
                    context.startActivity(Intent.createChooser(shareIntent, "Share Melting Log Sheet PDF"))
                },
            )
            return
        } else {
            openPdfEditorInitially = false
            showPdfPreview = false
        }
    }

    val editorState = editingHeat
    if (editorState != null) {
        val (heat, isNew) = editorState
        val finishHeatEditor: () -> Unit = {
            editingHeat = null
            if (returnToPdfPreviewAfterEdit) {
                returnToPdfPreviewAfterEdit = false
                openPdfEditorInitially = false
                showPdfPreview = true
            }
        }
        HeatEditorScreen(
            initialHeat = heat,
            isNew = isNew,
            isBusy = isBusy,
            baseColumns = baseColumns,
            lateColumns = lateColumns,
            onEditMaterials = { section -> materialsDialogSection = section },
            onBack = finishHeatEditor,
            onSave = { updated ->
                viewModel.saveHeat(updated, isNew) {
                    finishHeatEditor()
                }
            },
            onDelete = if (!isNew) {
                {
                    viewModel.deleteHeat(heat.logsheetId, heat) {
                        finishHeatEditor()
                    }
                }
            } else null,
        )
        materialsDialogSection?.let { section ->
            ManageMaterialsDialog(
                initialSection = section,
                baseColumns = baseColumns,
                lateColumns = lateColumns,
                onAddMaterial = materialStore::addMaterial,
                onUpdateMaterial = materialStore::updateMaterial,
                onMoveUp = materialStore::moveUp,
                onMoveDown = materialStore::moveDown,
                onDeleteMaterial = materialStore::deleteMaterial,
                onResetSection = { target ->
                    materialStore.resetSection(target)
                    viewModel.showMessage("Restored default ${target.title.lowercase()} materials")
                },
                onDismiss = { materialsDialogSection = null },
            )
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    },
                    actions = {
                        val hasSheet = (activeDayUi as? UiState.Success)?.data?.logsheet != null
                        if (hasSheet) {
                            Box {
                                IconButton(
                                    onClick = { showPdfMenu = true },
                                    enabled = !isExportingPdf,
                                    modifier = Modifier.testTag("top_bar_pdf_button"),
                                ) {
                                    if (isExportingPdf) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureAsPdf,
                                            contentDescription = stringResource(R.string.cd_export_pdf_menu),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showPdfMenu,
                                    onDismissRequest = { showPdfMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_preview_pdf)) },
                                        leadingIcon = { Icon(Icons.Rounded.Visibility, null) },
                                        onClick = {
                                            showPdfMenu = false
                                            openPdfEditorInitially = false
                                            showPdfPreview = true
                                        },
                                        modifier = Modifier.testTag("menu_preview_pdf"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_edit_pdf)) },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                        onClick = {
                                            showPdfMenu = false
                                            openPdfEditorInitially = true
                                            showPdfPreview = true
                                        },
                                        modifier = Modifier.testTag("menu_edit_pdf"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_save_pdf)) },
                                        leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
                                        onClick = {
                                            showPdfMenu = false
                                            triggerSavePdf()
                                        },
                                        modifier = Modifier.testTag("menu_save_pdf"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_share_pdf)) },
                                        leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                        onClick = {
                                            showPdfMenu = false
                                            triggerSharePdf()
                                        },
                                        modifier = Modifier.testTag("menu_share_pdf"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_share_csv)) },
                                        leadingIcon = { Icon(Icons.Rounded.FileDownload, null) },
                                        onClick = {
                                            showPdfMenu = false
                                            val csv = viewModel.buildCsvText() ?: return@DropdownMenuItem
                                            val dateStr = (activeDayUi as? UiState.Success)?.data?.logsheet?.date.orEmpty()
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/csv"
                                                putExtra(Intent.EXTRA_SUBJECT, "Melting Logsheet $dateStr")
                                                putExtra(Intent.EXTRA_TEXT, csv)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "Export CSV Logsheet"))
                                        },
                                        modifier = Modifier.testTag("menu_share_csv"),
                                    )
                                }
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showScanMenu = true },
                                modifier = Modifier.testTag("top_bar_scan_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DocumentScanner,
                                    contentDescription = stringResource(R.string.cd_scan_register),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            DropdownMenu(
                                expanded = showScanMenu,
                                onDismissRequest = { showScanMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_scan_charge_register)) },
                                    leadingIcon = { Icon(Icons.Rounded.DocumentScanner, null) },
                                    onClick = {
                                        showScanMenu = false
                                        showScanScreen = true
                                    },
                                    modifier = Modifier.testTag("menu_scan_register"),
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_scan_spectrometer)) },
                                    leadingIcon = { Icon(Icons.Rounded.Science, null) },
                                    onClick = {
                                        showScanMenu = false
                                        showSpectroScanScreen = true
                                    },
                                    modifier = Modifier.testTag("menu_scan_spectrometer"),
                                )
                            }
                        }
                        IconButton(
                            onClick = { showAboutDialog = true },
                            modifier = Modifier.testTag("top_bar_about_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = stringResource(R.string.cd_about_app),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isLocalMode) {
                            IconButton(
                                onClick = onRequestSignIn,
                                modifier = Modifier.testTag("top_bar_sign_in_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudOff,
                                    contentDescription = "Local mode — tap to sign in for cloud sync",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                )
            },
            floatingActionButton = {
                val hasActiveSheet = (activeDayUi as? UiState.Success)?.data?.logsheet != null
                if (hasActiveSheet && (currentTab == MeltTab.OVERVIEW || currentTab == MeltTab.CHARGE)) {
                    FloatingActionButton(
                        onClick = {
                            val defaultFurnace = if (furnaceFilter != "ALL") furnaceFilter else "B"
                            editingHeat = viewModel.buildDefaultNewHeat(defaultFurnace) to true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_heat_fab"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_add_heat))
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        MeltTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        MeltTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    when (val ui = activeDayUi) {
                        is UiState.Loading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator()
                                    Spacer(Modifier.size(12.dp))
                                    Text("Loading foundry logsheet…", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        is UiState.Error -> {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Sync error: ${ui.message}",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }

                        is UiState.Success -> {
                            val activeState: ActiveDayState = ui.data
                            val allSheets = (logsheetsUi as? UiState.Success)?.data ?: emptyList()
                            val contentModifier = if (currentTab == MeltTab.CHARGE || currentTab == MeltTab.ANALYTICS) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier.fillMaxSize().widthIn(max = 720.dp)
                            }
                            val openDateSheet: (String) -> Unit = { dateIso ->
                                allSheets.firstOrNull { it.date == dateIso }?.let { sheet ->
                                    viewModel.selectLogsheet(sheet.id)
                                    currentTab = MeltTab.OVERVIEW
                                }
                            }
                            when (currentTab) {
                                MeltTab.OVERVIEW -> OverviewScreen(
                                    state = activeState,
                                    trendSummary = trendSummary,
                                    furnaceFilter = furnaceFilter,
                                    onFurnaceFilterChange = viewModel::setFurnaceFilter,
                                    onTrendPeriodChange = viewModel::setTrendPeriod,
                                    onTrendMetricChange = viewModel::setTrendMetric,
                                    onTrendFurnaceFilterChange = viewModel::setTrendFurnaceFilter,
                                    onOpenDate = openDateSheet,
                                    onOpenHeat = { heat -> editingHeat = heat to false },
                                    onAddHeat = { editingHeat = viewModel.buildDefaultNewHeat("B") to true },
                                    onScanRegister = { showScanScreen = true },
                                    onSwitchDay = { currentTab = MeltTab.ARCHIVE },
                                    onLoadSample = { viewModel.seedSampleData(silent = false) },
                                    modifier = contentModifier,
                                )

                                MeltTab.CHARGE -> ChargeSheetScreen(
                                    state = activeState,
                                    baseColumns = baseColumns,
                                    lateColumns = lateColumns,
                                    onOpenHeat = { heat -> editingHeat = heat to false },
                                    onEditMaterials = { materialsDialogSection = MaterialSection.BASE },
                                    modifier = contentModifier,
                                )

                                MeltTab.ANALYTICS -> AnalyticsScreen(
                                    state = activeState,
                                    trendSummary = trendSummary,
                                    onTrendPeriodChange = viewModel::setTrendPeriod,
                                    onTrendMetricChange = viewModel::setTrendMetric,
                                    onTrendFurnaceFilterChange = viewModel::setTrendFurnaceFilter,
                                    onOpenDate = openDateSheet,
                                    onOpenHeat = { heat -> editingHeat = heat to false },
                                    onScanSpectrometer = { showSpectroScanScreen = true },
                                    modifier = contentModifier,
                                )

                                MeltTab.ARCHIVE -> ArchiveScreen(
                                    logsheets = allSheets,
                                    activeState = activeState,
                                    userEmail = userEmail,
                                    isLocalMode = isLocalMode,
                                    onSelectLogsheet = { id ->
                                        viewModel.selectLogsheet(id)
                                        currentTab = MeltTab.OVERVIEW
                                    },
                                    onCreateLogsheet = { dateIso, la, lb, lc, ld, le, prep, prior ->
                                        viewModel.createNewLogsheet(dateIso, la, lb, lc, ld, le, prep, prior) {
                                            currentTab = MeltTab.OVERVIEW
                                        }
                                    },
                                    onUpdateLogsheet = viewModel::updateLogsheetMetadata,
                                    onDeleteLogsheet = { id ->
                                        viewModel.deleteLogsheet(id, activeState.heats)
                                    },
                                    onLoadSample = { viewModel.seedSampleData(silent = false) },
                                    onBuildCsv = viewModel::buildCsvText,
                                    onPreviewPdf = {
                                        openPdfEditorInitially = false
                                        showPdfPreview = true
                                    },
                                    onSavePdf = triggerSavePdf,
                                    onSharePdf = triggerSharePdf,
                                    onSignIn = onRequestSignIn,
                                    onSignOut = {
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    },
                                    modifier = contentModifier,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    materialsDialogSection?.let { section ->
        ManageMaterialsDialog(
            initialSection = section,
            baseColumns = baseColumns,
            lateColumns = lateColumns,
            onAddMaterial = materialStore::addMaterial,
            onUpdateMaterial = materialStore::updateMaterial,
            onMoveUp = materialStore::moveUp,
            onMoveDown = materialStore::moveDown,
            onDeleteMaterial = materialStore::deleteMaterial,
            onResetSection = { target ->
                materialStore.resetSection(target)
                viewModel.showMessage("Restored default ${target.title.lowercase()} materials")
            },
            onDismiss = { materialsDialogSection = null },
        )
    }

    if (showAboutDialog) {
        AboutMeltLogDialog(onDismiss = { showAboutDialog = false })
    }
}
