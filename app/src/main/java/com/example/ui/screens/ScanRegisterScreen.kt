package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ai.ExtractedHeatDraft
import com.example.ai.RegisterSheetExtractor
import com.example.ai.ScanAccuracyMode
import com.example.ai.ScanConfidence
import com.example.ai.ScanPageStatus
import com.example.ai.ScanUiState
import com.example.ai.SelectedScanPage
import com.example.data.model.FoundrySchema
import com.example.data.model.MeltCalculations
import com.example.ui.ScanRegisterViewModel
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanRegisterScreen(
    activeDateIso: String,
    isImporting: Boolean,
    onBack: () -> Unit,
    onImportDrafts: (
        drafts: List<ExtractedHeatDraft>,
        createSheetForDetectedDate: Boolean,
        onSuccess: () -> Unit,
    ) -> Unit,
    scanViewModel: ScanRegisterViewModel = viewModel(),
) {
    BackHandler {
        if (!isImporting) onBack()
    }

    val context = LocalContext.current
    val pages by scanViewModel.pages.collectAsStateWithLifecycle()
    val uiState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val createSheetForDetectedDate by scanViewModel.createSheetForDetectedDate.collectAsStateWithLifecycle()
    val enhanceContrast by scanViewModel.enhanceContrast.collectAsStateWithLifecycle()
    val accuracyMode by scanViewModel.accuracyMode.collectAsStateWithLifecycle()

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var editingDraft by remember { mutableStateOf<ExtractedHeatDraft?>(null) }
    var viewingPhotoForDraft by remember { mutableStateOf<ExtractedHeatDraft?>(null) }
    var viewingStandalonePage by remember { mutableStateOf<SelectedScanPage?>(null) }
    var showOnlyNeedsCheck by remember { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scanViewModel.addImages(listOf(uri))
        }
        pendingCameraUri = null
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(ScanRegisterViewModel.MAX_PAGES),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scanViewModel.addImages(uris)
        }
    }

    fun launchCamera() {
        val uri = createTempScanUri(context)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    fun launchGallery() {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    editingDraft?.let { draft ->
        EditScannedDraftDialog(
            draft = draft,
            onDismiss = { editingDraft = null },
            onSave = { updated ->
                scanViewModel.updateDraft(updated)
                editingDraft = null
            },
        )
    }

    viewingPhotoForDraft?.let { draft ->
        val page = pages.getOrNull(draft.sourcePageIndex)
        if (page != null) {
            ScanPhotoViewerDialog(
                uri = page.uri,
                title = "${draft.heatNo} · ${draft.grade}",
                subtitle = "Sheet ${draft.sourcePageIndex + 1} · ${MeltCalculations.formatDisplayDate(draft.dateIso)}",
                rotationDegrees = page.rotationDegrees,
                onDismiss = { viewingPhotoForDraft = null },
            )
        }
    }

    viewingStandalonePage?.let { page ->
        ScanPhotoViewerDialog(
            uri = page.uri,
            title = page.label,
            subtitle = "Verify orientation before scanning",
            rotationDegrees = page.rotationDegrees,
            onDismiss = { viewingStandalonePage = null },
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.scan_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Heat wise Charge Calculation Register",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        enabled = !isImporting,
                        modifier = Modifier.testTag("scan_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    if (pages.isNotEmpty() && uiState !is ScanUiState.Scanning) {
                        TextButton(
                            onClick = { scanViewModel.clearAll() },
                            enabled = !isImporting,
                            modifier = Modifier.testTag("scan_clear_button"),
                        ) {
                            Text("Clear")
                        }
                    }
                },
            )
        },
        bottomBar = {
            val review = uiState as? ScanUiState.Review
            if (review != null) {
                val selectedDrafts = review.drafts.filter { it.selected }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { scanViewModel.resetToPicker() },
                            enabled = !isImporting,
                            modifier = Modifier.testTag("scan_rescan_button"),
                        ) {
                            Text("Sheets")
                        }
                        Button(
                            onClick = {
                                onImportDrafts(selectedDrafts, createSheetForDetectedDate) {
                                    editingDraft = null
                                    viewingPhotoForDraft = null
                                    viewingStandalonePage = null
                                    showOnlyNeedsCheck = false
                                    scanViewModel.clearAll()
                                }
                            },
                            enabled = selectedDrafts.isNotEmpty() && !isImporting,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scan_import_button"),
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Importing…")
                            } else {
                                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Auto-Feed ${selectedDrafts.size} Heat${if (selectedDrafts.size == 1) "" else "s"}")
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        when (val state = uiState) {
            is ScanUiState.Scanning -> {
                ScanningProgressView(
                    pages = pages,
                    state = state,
                    onCancel = { scanViewModel.cancelExtraction() },
                    modifier = Modifier.padding(innerPadding),
                )
            }

            is ScanUiState.Review -> {
                ReviewExtractedList(
                    drafts = state.drafts,
                    pageWarnings = state.pageWarnings,
                    activeDateIso = activeDateIso,
                    createSheetForDetectedDate = createSheetForDetectedDate,
                    showOnlyNeedsCheck = showOnlyNeedsCheck,
                    onFilterToggle = { showOnlyNeedsCheck = it },
                    onCreateSheetToggle = scanViewModel::setCreateSheetForDetectedDate,
                    onToggleSelect = scanViewModel::toggleDraftSelected,
                    onSelectAll = scanViewModel::setAllDraftsSelected,
                    onEditDraft = { editingDraft = it },
                    onViewPhoto = { viewingPhotoForDraft = it },
                    onDeepRescanPage = { pageIdx ->
                        scanViewModel.rescanPageInDeepRead(context, pageIdx, activeDateIso)
                    },
                    modifier = Modifier.padding(innerPadding),
                )
            }

            is ScanUiState.Idle,
            is ScanUiState.Error,
            -> {
                PickerView(
                    pages = pages,
                    enhanceContrast = enhanceContrast,
                    accuracyMode = accuracyMode,
                    errorMessage = (state as? ScanUiState.Error)?.message,
                    onEnhanceToggle = scanViewModel::setEnhanceContrast,
                    onAccuracyModeSelect = scanViewModel::setAccuracyMode,
                    onTakePhoto = ::launchCamera,
                    onUploadPhotos = ::launchGallery,
                    onRotatePage = scanViewModel::rotatePage,
                    onPreviewPage = { viewingStandalonePage = it },
                    onRemovePage = scanViewModel::removePage,
                    onStartScan = { scanViewModel.startExtraction(context, activeDateIso) },
                    modifier = Modifier.padding(innerPadding),
                )
            }
        }
    }
}

@Composable
private fun PickerView(
    pages: List<SelectedScanPage>,
    enhanceContrast: Boolean,
    accuracyMode: ScanAccuracyMode,
    errorMessage: String?,
    onEnhanceToggle: (Boolean) -> Unit,
    onAccuracyModeSelect: (ScanAccuracyMode) -> Unit,
    onTakePhoto: () -> Unit,
    onUploadPhotos: () -> Unit,
    onRotatePage: (String) -> Unit,
    onPreviewPage: (SelectedScanPage) -> Unit,
    onRemovePage: (String) -> Unit,
    onStartScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp).size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "High-precision handwriting OCR",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Reads at 2400px with blue-ink enhancement, distinguishes struck-out replacements from late additions, and cross-checks meter sequences.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (errorMessage != null) {
            item {
                Surface(
                    color = StatusCritical.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = StatusCritical,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Could not extract data",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusCritical,
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Dual Action Cards: Camera + Upload
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SourceActionCard(
                    icon = Icons.Rounded.CameraAlt,
                    title = stringResource(R.string.scan_take_photo),
                    subtitle = "Capture register page",
                    onClick = onTakePhoto,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scan_take_photo_button"),
                )
                SourceActionCard(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = stringResource(R.string.scan_upload_photos),
                    subtitle = "Pick up to ${ScanRegisterViewModel.MAX_PAGES} photos",
                    onClick = onUploadPhotos,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scan_upload_photos_button"),
                )
            }
        }

        // Handwriting scan settings
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enhance Ink Contrast",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Sharpens faint blue pen & clears paper shadows",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = enhanceContrast,
                            onCheckedChange = onEnhanceToggle,
                            modifier = Modifier.testTag("scan_enhance_ink_switch"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ScanAccuracyMode.entries.forEach { mode ->
                            FilterChip(
                                selected = accuracyMode == mode,
                                onClick = { onAccuracyModeSelect(mode) },
                                label = {
                                    Text(
                                        text = if (mode == ScanAccuracyMode.DEEP_READ) "Deep Read" else "Standard (Fast)",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                modifier = Modifier.testTag("scan_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }
                    Text(
                        text = accuracyMode.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (pages.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Selected Sheets (${pages.size}/${ScanRegisterViewModel.MAX_PAGES})",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Tap photo to zoom · ↻ rotate",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(pages, key = { it.id }) { page ->
                            ScanThumbnailTile(
                                page = page,
                                onRotate = { onRotatePage(page.id) },
                                onPreview = { onPreviewPage(page) },
                                onRemove = { onRemovePage(page.id) },
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onStartScan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("scan_extract_button"),
                    ) {
                        Icon(
                            imageVector = if (errorMessage != null) Icons.Rounded.Refresh else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                errorMessage != null -> "Retry Extraction (${pages.size})"
                                accuracyMode == ScanAccuracyMode.DEEP_READ -> "Deep Read ${pages.size} Sheet${if (pages.size == 1) "" else "s"}"
                                else -> "Extract Heats from ${pages.size} Sheet${if (pages.size == 1) "" else "s"}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Furnace Fleet Capacity Checks",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = FoundrySchema.FURNACE_SPECS.joinToString(" · ") {
                            "${it.id} ${it.ratedKg}(${it.maxFillKg})"
                        } + " kg",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Also syncs automatically with any custom Base Charge or Late Addition materials you added.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(12.dp).size(26.dp),
                )
            }
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScanThumbnailTile(
    page: SelectedScanPage,
    onRotate: () -> Unit,
    onPreview: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    var bitmap by remember(page.uri, page.rotationDegrees) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page.uri, page.rotationDegrees) {
        bitmap = withContext(Dispatchers.IO) {
            RegisterSheetExtractor.loadThumbnailBitmap(context, page.uri, 300, page.rotationDegrees)
        }
    }

    Box(
        modifier = Modifier
            .width(120.dp)
            .height(158.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onPreview),
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "${page.label}, tap to zoom",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }
        Surface(
            color = Color(0xCC11181E),
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        ) {
            Text(
                text = if (page.rotationDegrees != 0) "${page.label} · ${page.rotationDegrees}°" else page.label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        // Rotate 90° button (top-start)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .minimumInteractiveComponentSize()
                .size(28.dp)
                .padding(4.dp)
                .clip(CircleShape)
                .background(Color(0xCC11181E))
                .clickable(onClick = onRotate)
                .testTag("scan_rotate_${page.label}"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                contentDescription = "Rotate ${page.label} 90 degrees",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
        // Remove button (top-end)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .minimumInteractiveComponentSize()
                .size(28.dp)
                .padding(4.dp)
                .clip(CircleShape)
                .background(Color(0xCC11181E))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove ${page.label}",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ScanningProgressView(
    pages: List<SelectedScanPage>,
    state: ScanUiState.Scanning,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = (state.currentPage - 1).toFloat() / state.totalPages.coerceAtLeast(1).toFloat()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        CircularProgressIndicator(
            modifier = Modifier.size(56.dp),
            strokeWidth = 4.dp,
        )
        Text(
            text = if (state.accuracyMode == ScanAccuracyMode.DEEP_READ) {
                "Deep Reading Sheet ${state.currentPage} of ${state.totalPages}…"
            } else {
                "Reading Sheet ${state.currentPage} of ${state.totalPages}…"
            },
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = "${state.foundSoFar} heat${if (state.foundSoFar == 1) "" else "s"} extracted so far",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(
            progress = { progress.coerceIn(0.05f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(pages, key = { it.id }) { page ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(page.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        val (label, color) = when (page.status) {
                            ScanPageStatus.PENDING -> "Waiting" to MaterialTheme.colorScheme.onSurfaceVariant
                            ScanPageStatus.SCANNING -> "Scanning…" to MaterialTheme.colorScheme.primary
                            ScanPageStatus.DONE -> "${page.extractedCount} heat(s)" to StatusOptimal
                            ScanPageStatus.EMPTY -> "Blank skipped" to MaterialTheme.colorScheme.onSurfaceVariant
                            ScanPageStatus.ERROR -> "Error" to StatusCritical
                        }
                        Text(text = label, style = MaterialTheme.typography.labelMedium, color = color)
                    }
                }
            }
        }
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.testTag("scan_cancel_button"),
        ) {
            Text(stringResource(R.string.scan_cancel))
        }
    }
}

@Composable
private fun ReviewExtractedList(
    drafts: List<ExtractedHeatDraft>,
    pageWarnings: List<String>,
    activeDateIso: String,
    createSheetForDetectedDate: Boolean,
    showOnlyNeedsCheck: Boolean,
    onFilterToggle: (Boolean) -> Unit,
    onCreateSheetToggle: (Boolean) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onEditDraft: (ExtractedHeatDraft) -> Unit,
    onViewPhoto: (ExtractedHeatDraft) -> Unit,
    onDeepRescanPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedCount = drafts.count { it.selected }
    val highCount = drafts.count { it.confidence == ScanConfidence.HIGH }
    val checkCount = drafts.count { it.confidence != ScanConfidence.HIGH }
    val visibleDrafts = if (showOnlyNeedsCheck) {
        drafts.filter { it.confidence != ScanConfidence.HIGH }
    } else {
        drafts
    }
    val detectedDates = drafts.map { it.dateIso }.distinct().sorted()
    val primaryDetectedDate = detectedDates.firstOrNull() ?: activeDateIso

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Extracted ${drafts.size} Heat${if (drafts.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = "Detected date: ${MeltCalculations.formatDisplayDate(primaryDetectedDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = { onSelectAll(selectedCount < drafts.size) },
                            modifier = Modifier.testTag("scan_toggle_all_button"),
                        ) {
                            Text(if (selectedCount < drafts.size) "Select All" else "Deselect All")
                        }
                    }

                    // Batch quality summary + filter chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = !showOnlyNeedsCheck,
                            onClick = { onFilterToggle(false) },
                            label = { Text("All (${drafts.size})") },
                            modifier = Modifier.testTag("scan_filter_all"),
                        )
                        if (checkCount > 0) {
                            FilterChip(
                                selected = showOnlyNeedsCheck,
                                onClick = { onFilterToggle(true) },
                                label = { Text("Needs Check ($checkCount)") },
                                modifier = Modifier.testTag("scan_filter_check"),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "$highCount high",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusOptimal,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (createSheetForDetectedDate) {
                                    "Import into ${MeltCalculations.formatDisplayDate(primaryDetectedDate)} sheet"
                                } else {
                                    "Append to active ${MeltCalculations.formatDisplayDate(activeDateIso)} sheet"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Auto-creates the date logsheet if missing",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = createSheetForDetectedDate,
                            onCheckedChange = onCreateSheetToggle,
                            modifier = Modifier.testTag("scan_date_route_switch"),
                        )
                    }
                }
            }
        }

        if (pageWarnings.isNotEmpty()) {
            item {
                Surface(
                    color = StatusWarning.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(Icons.Rounded.Warning, null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                        Text(
                            text = pageWarnings.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        items(visibleDrafts, key = { it.id }) { draft ->
            ScanReviewCard(
                draft = draft,
                onToggleSelected = { onToggleSelect(draft.id) },
                onEdit = { onEditDraft(draft) },
                onViewPhoto = { onViewPhoto(draft) },
                onDeepRescanPage = { onDeepRescanPage(draft.sourcePageIndex) },
            )
        }
    }
}

private fun createTempScanUri(context: Context): Uri {
    val dir = File(context.cacheDir, "scans").apply { mkdirs() }
    val file = File(dir, "register_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
