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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ai.ExtractedChemistryDraft
import com.example.ai.ImagePreprocessor
import com.example.ai.PdfPageRenderer
import com.example.ai.ScanPageStatus
import com.example.ai.SelectedSpectroSource
import com.example.ai.SpectroScanUiState
import com.example.data.model.HeatRecord
import com.example.data.model.MeltCalculations
import com.example.ui.SpectrometerScanViewModel
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpectrometerScanScreen(
    activeDateIso: String,
    activeHeats: List<HeatRecord>,
    isApplying: Boolean,
    onBack: () -> Unit,
    onApplyDrafts: (drafts: List<ExtractedChemistryDraft>, onSuccess: () -> Unit) -> Unit,
    spectroViewModel: SpectrometerScanViewModel = viewModel(),
) {
    BackHandler {
        if (!isApplying) onBack()
    }

    val context = LocalContext.current
    val sources by spectroViewModel.sources.collectAsStateWithLifecycle()
    val uiState by spectroViewModel.uiState.collectAsStateWithLifecycle()
    val enhanceContrast by spectroViewModel.enhanceContrast.collectAsStateWithLifecycle()

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pickingHeatForDraft by remember { mutableStateOf<ExtractedChemistryDraft?>(null) }
    var editingDraft by remember { mutableStateOf<ExtractedChemistryDraft?>(null) }
    var viewingSource by remember { mutableStateOf<Pair<SelectedSpectroSource, Int>?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            spectroViewModel.addImages(listOf(uri), context)
        }
        pendingCameraUri = null
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(SpectrometerScanViewModel.MAX_SOURCES),
    ) { uris ->
        if (uris.isNotEmpty()) {
            spectroViewModel.addImages(uris, context)
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            spectroViewModel.addPdfs(uris, context)
        }
    }

    // Re-match drafts automatically if active heats changed
    LaunchedEffect(activeHeats) {
        spectroViewModel.rematchAll(activeHeats)
    }

    pickingHeatForDraft?.let { draft ->
        PickTargetHeatDialog(
            rawHeatNo = draft.rawHeatNo,
            currentMatchId = draft.matchedHeatId,
            heats = activeHeats,
            onSelect = { heat ->
                spectroViewModel.assignTargetHeat(draft.id, heat)
                pickingHeatForDraft = null
            },
            onDismiss = { pickingHeatForDraft = null },
        )
    }

    editingDraft?.let { draft ->
        EditChemistryDraftDialog(
            draft = draft,
            onDismiss = { editingDraft = null },
            onSave = { updatedMap ->
                spectroViewModel.updateDraftChemistry(draft.id, updatedMap, activeHeats)
                editingDraft = null
            },
        )
    }

    viewingSource?.let { (source, initialPage) ->
        if (source.isPdf) {
            PdfSourceViewerDialog(
                source = source,
                initialPage = initialPage,
                onDismiss = { viewingSource = null },
            )
        } else {
            ScanPhotoViewerDialog(
                uri = source.uri,
                title = source.label,
                subtitle = "Spectrometer report photo",
                rotationDegrees = source.rotationDegrees,
                onDismiss = { viewingSource = null },
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.spectro_scan_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Target sheet: ${MeltCalculations.formatDisplayDate(activeDateIso)} (${activeHeats.size} heats)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        enabled = !isApplying,
                        modifier = Modifier.testTag("spectro_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    if (sources.isNotEmpty() && uiState !is SpectroScanUiState.Scanning) {
                        TextButton(
                            onClick = { spectroViewModel.clearAll() },
                            enabled = !isApplying,
                            modifier = Modifier.testTag("spectro_clear_button"),
                        ) {
                            Text("Clear")
                        }
                    }
                },
            )
        },
        bottomBar = {
            val review = uiState as? SpectroScanUiState.Review
            if (review != null) {
                val readyDrafts = review.drafts.filter { it.selected && it.matchedHeatId != null }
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
                            onClick = { spectroViewModel.resetToPicker() },
                            enabled = !isApplying,
                            modifier = Modifier.testTag("spectro_sources_button"),
                        ) {
                            Text("Reports")
                        }
                        Button(
                            onClick = {
                                onApplyDrafts(readyDrafts) {
                                    pickingHeatForDraft = null
                                    editingDraft = null
                                    viewingSource = null
                                    spectroViewModel.clearAll()
                                }
                            },
                            enabled = readyDrafts.isNotEmpty() && !isApplying,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("spectro_apply_button"),
                        ) {
                            if (isApplying) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Applying…")
                            } else {
                                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Apply Chemistry (${readyDrafts.size})")
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        when (val state = uiState) {
            is SpectroScanUiState.Idle, is SpectroScanUiState.Error -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Science,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Supports PDFs & Summary Tables",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "Upload lab spectrometer PDF certificates (e.g. Aggarwal Soundcast) or snap multi-heat chemical analysis tables.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // 3 input buttons: Camera, Photo, PDF
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SpectroSourceActionTile(
                                icon = Icons.Rounded.CameraAlt,
                                label = stringResource(R.string.scan_take_photo),
                                onClick = {
                                    val uri = createTempSpectroPhotoUri(context)
                                    pendingCameraUri = uri
                                    takePictureLauncher.launch(uri)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("spectro_take_photo_button"),
                            )
                            SpectroSourceActionTile(
                                icon = Icons.Rounded.PhotoLibrary,
                                label = "Upload Photo",
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("spectro_upload_photo_button"),
                            )
                            SpectroSourceActionTile(
                                icon = Icons.Rounded.PictureAsPdf,
                                label = "Upload PDF",
                                onClick = {
                                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("spectro_upload_pdf_button"),
                            )
                        }
                    }

                    if (state is SpectroScanUiState.Error) {
                        item {
                            Surface(
                                color = StatusCritical.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.ErrorOutline, null, tint = StatusCritical, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusCritical,
                                    )
                                }
                            }
                        }
                    }

                    if (sources.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Selected Reports (${sources.size}/${SpectrometerScanViewModel.MAX_SOURCES})",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(sources, key = { it.id }) { src ->
                                        SpectroSourceThumbnailCard(
                                            source = src,
                                            onPreview = { viewingSource = src to 0 },
                                            onRotate = { spectroViewModel.rotateSource90(src.id) },
                                            onRemove = { spectroViewModel.removeSource(src.id) },
                                        )
                                    }
                                }
                            }
                        }

                        if (sources.any { !it.isPdf }) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Boost photo contrast", style = MaterialTheme.typography.labelLarge)
                                            Text(
                                                "Enable for dim photos of printed paper reports (leave off for crisp screenshots).",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Switch(
                                            checked = enhanceContrast,
                                            onCheckedChange = spectroViewModel::setEnhanceContrast,
                                            modifier = Modifier.testTag("spectro_contrast_switch"),
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Button(
                                onClick = { spectroViewModel.startExtraction(context, activeHeats) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("spectro_extract_button"),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Extract Chemical Analysis", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    } else {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Science,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(48.dp),
                                    )
                                    Text(
                                        text = "Add a photo or PDF report above to auto-fill C, Si, Mn, Cr, Ni, Nb, S, P, Mo, V, W.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            is SpectroScanUiState.Scanning -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(44.dp))
                        Text(
                            text = "Reading Spectrometer Report…",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${state.currentStep} of ${state.totalSteps} · ${state.currentLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        LinearProgressIndicator(
                            progress = {
                                if (state.totalSteps > 0) state.currentStep.toFloat() / state.totalSteps else 0f
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        )
                        if (state.foundSoFar > 0) {
                            Text(
                                text = "Extracted ${state.foundSoFar} heat result${if (state.foundSoFar == 1) "" else "s"} so far",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusOptimal,
                            )
                        }
                    }
                }
            }

            is SpectroScanUiState.Review -> {
                val matchedCount = state.drafts.count { it.matchedHeatId != null }
                val unmatchedCount = state.drafts.size - matchedCount

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = "${state.drafts.size} result${if (state.drafts.size == 1) "" else "s"} extracted",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "$matchedCount matched" +
                                            if (unmatchedCount > 0) " · $unmatchedCount unmatched" else " · ready to apply",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (unmatchedCount > 0) StatusWarning else StatusOptimal,
                                    )
                                }
                                TextButton(onClick = { spectroViewModel.selectAllMatched() }) {
                                    Text("Select Matched")
                                }
                            }
                        }
                    }

                    if (state.warnings.isNotEmpty()) {
                        item {
                            Surface(
                                color = StatusWarning.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    state.warnings.forEach { w ->
                                        Text(
                                            text = "• $w",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusWarning,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(state.drafts, key = { it.id }) { draft ->
                        SpectrometerDraftCard(
                            draft = draft,
                            onToggleSelect = { spectroViewModel.toggleDraftSelected(draft.id) },
                            onPickTargetHeat = { pickingHeatForDraft = draft },
                            onEditValues = { editingDraft = draft },
                            onViewSource = {
                                sources.getOrNull(draft.sourceIndex)?.let { src ->
                                    viewingSource = src to (draft.sourcePageNumber - 1).coerceAtLeast(0)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpectroSourceActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .height(92.dp)
            .clickable(onClick = onClick),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SpectroSourceThumbnailCard(
    source: SelectedSpectroSource,
    onPreview: () -> Unit,
    onRotate: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    var thumb by remember(source.uri, source.rotationDegrees) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(source.uri, source.rotationDegrees) {
        thumb = withContext(Dispatchers.IO) {
            if (source.isPdf) {
                PdfPageRenderer.renderThumbnail(context, source.uri)
            } else {
                ImagePreprocessor.loadThumbnailBitmap(context, source.uri, 300, source.rotationDegrees)
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.width(128.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onPreview),
            ) {
                val bmp = thumb
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = source.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = if (source.isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center).size(30.dp),
                    )
                }
                Surface(
                    color = Color(0xCC111827),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = if (source.isPdf) "PDF · ${source.pageCount}p" else "PHOTO",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xAA000000))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove report", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = source.label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!source.isPdf) {
                    IconButton(onClick = onRotate, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                            contentDescription = "Rotate photo 90 degrees",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfSourceViewerDialog(
    source: SelectedSpectroSource,
    initialPage: Int,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var pageIdx by remember(source.uri, initialPage) { mutableIntStateOf(initialPage.coerceIn(0, (source.pageCount - 1).coerceAtLeast(0))) }
    var bitmap by remember(source.uri, pageIdx) { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(source.uri, pageIdx) {
        scale = 1f
        offset = Offset.Zero
        bitmap = withContext(Dispatchers.IO) {
            PdfPageRenderer.renderPage(context, source.uri, pageIdx, 2048)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF50B1014)),
        ) {
            val bmp = bitmap
            if (bmp == null) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
            } else {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = source.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else scale = 2.4f
                            })
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val next = (scale * zoom).coerceIn(1f, 5f)
                                scale = next
                                offset = if (next > 1.05f) {
                                    val maxPan = (next - 1f) * 900f
                                    Offset((offset.x + pan.x).coerceIn(-maxPan, maxPan), (offset.y + pan.y).coerceIn(-maxPan, maxPan))
                                } else Offset.Zero
                            }
                        }
                        .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
                )
            }
            Surface(
                color = Color(0xCC0D1318),
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(source.label, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Page ${pageIdx + 1} of ${source.pageCount}", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close PDF viewer", tint = Color.White)
                    }
                }
            }
            Surface(
                color = Color(0xCC0D1318),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (source.pageCount > 1) {
                        TextButton(onClick = { if (pageIdx > 0) pageIdx-- }, enabled = pageIdx > 0) {
                            Text("Prev", color = if (pageIdx > 0) Color.White else Color.Gray)
                        }
                        Text("${pageIdx + 1}/${source.pageCount}", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = { if (pageIdx < source.pageCount - 1) pageIdx++ }, enabled = pageIdx < source.pageCount - 1) {
                            Text("Next", color = if (pageIdx < source.pageCount - 1) Color.White else Color.Gray)
                        }
                    } else {
                        Icon(Icons.Rounded.ZoomIn, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                        Text("Pinch or double-tap to zoom", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(vertical = 6.dp))
                    }
                }
            }
        }
    }
}

private fun createTempSpectroPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "scans").apply { mkdirs() }
    val file = File(dir, "spectro_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
