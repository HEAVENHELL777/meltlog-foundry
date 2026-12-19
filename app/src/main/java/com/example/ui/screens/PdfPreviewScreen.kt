package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.shadow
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
import com.example.R
import com.example.data.model.HeatRecord
import com.example.data.model.Logsheet
import com.example.data.model.MeltCalculations
import com.example.pdf.MeltingLogPdfGenerator
import com.example.pdf.PdfExportOptions
import com.example.ui.theme.StatusCritical
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Full-screen interactive preview & live editor for the Form F-MFG-001 A4 Landscape PDF.
 * Renders crisp high-DPI page bitmaps using Android's built-in [PdfRenderer] with
 * pinch-to-zoom, pan, double-tap zoom reset, multi-page switching, Edit PDF sheet, Save, and Share.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfPreviewScreen(
    logsheet: Logsheet,
    heats: List<HeatRecord>,
    options: PdfExportOptions = PdfExportOptions(),
    openEditorInitially: Boolean = false,
    isSavingPdf: Boolean,
    onOptionsChange: (PdfExportOptions) -> Unit = {},
    onUpdateLogsheet: (Logsheet) -> Unit = {},
    onEditHeat: (HeatRecord) -> Unit = {},
    onBack: () -> Unit,
    onSavePdf: () -> Unit,
    onShareFile: (File) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val displayDate = remember(logsheet.date) { MeltCalculations.formatDisplayDate(logsheet.date) }
    val fileName = remember(logsheet, options) { MeltingLogPdfGenerator.suggestedFileName(logsheet, options) }
    val filteredCount = remember(heats, options) { options.filterHeats(heats).size }

    var showEditorSheet by remember(openEditorInitially) { mutableStateOf(openEditorInitially) }

    var pdfFile by remember(logsheet.id) { mutableStateOf<File?>(null) }
    var pageBitmaps by remember(logsheet.id) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var currentPage by remember(logsheet.id) { mutableIntStateOf(0) }
    var isLoading by remember(logsheet.id) { mutableStateOf(true) }
    var errorMessage by remember(logsheet.id) { mutableStateOf<String?>(null) }

    var scale by remember(currentPage) { mutableFloatStateOf(1f) }
    var offset by remember(currentPage) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(logsheet, heats, options) {
        isLoading = true
        errorMessage = null
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val file = MeltingLogPdfGenerator.createShareablePdfFile(
                    context = context,
                    logsheet = logsheet,
                    heats = heats,
                    options = options,
                ).getOrThrow()
                val rendered = renderPdfPages(file, renderScale = 2.5f)
                file to rendered
            }
        }
        result.onSuccess { (file, bitmaps) ->
            pdfFile = file
            pageBitmaps = bitmaps
            currentPage = currentPage.coerceIn(0, (bitmaps.size - 1).coerceAtLeast(0))
        }.onFailure { err ->
            errorMessage = err.localizedMessage ?: "Failed to render PDF preview."
        }
        isLoading = false
    }

    DisposableEffect(pageBitmaps) {
        val current = pageBitmaps
        onDispose {
            current.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "PDF Preview",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "$fileName · ${logsheet.formCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("pdf_preview_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { showEditorSheet = true },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("pdf_preview_edit_button"),
                    ) {
                        Icon(
                            imageVector = if (options.hasCustomizations) Icons.Rounded.Tune else Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(stringResource(R.string.action_edit_pdf))
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (pageBitmaps.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { currentPage = (currentPage - 1).coerceAtLeast(0) },
                                enabled = currentPage > 0,
                                modifier = Modifier.testTag("pdf_prev_page_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                                    contentDescription = "Previous page",
                                )
                            }
                            Text(
                                text = "Page ${currentPage + 1} of ${pageBitmaps.size}",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                            IconButton(
                                onClick = { currentPage = (currentPage + 1).coerceAtMost(pageBitmaps.lastIndex) },
                                enabled = currentPage < pageBitmaps.lastIndex,
                                modifier = Modifier.testTag("pdf_next_page_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                                    contentDescription = "Next page",
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { pdfFile?.let(onShareFile) },
                            enabled = pdfFile != null && !isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pdf_preview_share_button"),
                        ) {
                            Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_share_pdf))
                        }
                        Button(
                            onClick = onSavePdf,
                            enabled = pdfFile != null && !isLoading && !isSavingPdf,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pdf_preview_save_button"),
                        ) {
                            if (isSavingPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Saving…")
                            } else {
                                Icon(Icons.Rounded.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save PDF")
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isLoading -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Rendering $displayDate PDF…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                errorMessage != null -> {
                    Surface(
                        color = StatusCritical.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.4f)),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusCritical)
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                pageBitmaps.isNotEmpty() -> {
                    val bmp = pageBitmaps[currentPage.coerceIn(0, pageBitmaps.lastIndex)]
                    val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.5f, 2.5f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(currentPage) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2.6f
                                        }
                                    }
                                )
                            }
                            .pointerInput(currentPage) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                                    scale = newScale
                                    offset = if (newScale > 1.05f) {
                                        val maxPanX = (newScale - 1f) * 900f
                                        val maxPanY = (newScale - 1f) * 650f
                                        Offset(
                                            x = (offset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                            y = (offset.y + pan.y).coerceIn(-maxPanY, maxPanY),
                                        )
                                    } else {
                                        Offset.Zero
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF page ${currentPage + 1} preview of $displayDate logsheet",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 16.dp)
                                .aspectRatio(aspect)
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y,
                                )
                                .shadow(6.dp, RoundedCornerShape(6.dp))
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White),
                        )

                        // Floating top status pill (page count + active edits)
                        Surface(
                            color = Color(0xCC11181E),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp),
                        ) {
                            val parts = buildList {
                                add("A4 · ${currentPage + 1}/${pageBitmaps.size}")
                                if (options.selectedFurnaces.isNotEmpty()) {
                                    add("Fce ${options.selectedFurnaces.sorted().joinToString(",")}")
                                }
                                if (filteredCount != heats.size) {
                                    add("$filteredCount/${heats.size} heats")
                                }
                                if (options.theme != com.example.pdf.PdfAccentTheme.CLASSIC) {
                                    add(options.theme.label)
                                }
                            }
                            Text(
                                text = parts.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.94f),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }

                        // Floating zoom hint chip
                        Surface(
                            color = Color(0xCC11181E),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ZoomIn,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = if (scale > 1.05f) {
                                        "${"%.1f".format(scale)}× · Double-tap to reset"
                                    } else {
                                        "Pinch or double-tap to zoom"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        PdfEditorSheet(
            logsheet = logsheet,
            heats = heats,
            initialOptions = options,
            onDismiss = { showEditorSheet = false },
            onApply = { newOptions, updatedLogsheet ->
                onOptionsChange(newOptions)
                if (updatedLogsheet != null) {
                    onUpdateLogsheet(updatedLogsheet)
                }
                showEditorSheet = false
            },
            onEditHeat = { heat ->
                showEditorSheet = false
                onEditHeat(heat)
            },
        )
    }
}

private fun renderPdfPages(file: File, renderScale: Float): List<Bitmap> {
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    val bitmaps = mutableListOf<Bitmap>()
    pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            for (index in 0 until renderer.pageCount) {
                renderer.openPage(index).use { page ->
                    val width = (page.width * renderScale).roundToInt().coerceAtLeast(1)
                    val height = (page.height * renderScale).roundToInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(AndroidColor.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmaps.add(bmp)
                }
            }
        }
    }
    return bitmaps
}
