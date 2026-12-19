package com.example.pdf

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.DaySummary
import com.example.data.model.FoundrySchema
import com.example.data.model.HeatRecord
import com.example.data.model.Logsheet
import com.example.data.model.MaterialColumn
import com.example.data.model.MeltCalculations
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale

/**
 * Generates an A4 Landscape PDF reproducing Form F-MFG-001, Rev. 1 (Daily Melting Log-Sheet)
 * with vector text, charge & late-addition breakdown, timings/power/castings/11-element chemistry,
 * per-furnace energy summary boxes, and sign-off fields.
 *
 * Accepts an optional [PdfExportOptions] to customize title, filename, theme, section visibility,
 * furnace/heat filtering, rows per page, and optional banner/notes remarks.
 */
object MeltingLogPdfGenerator {

    private const val PAGE_W = 842 // A4 Landscape width in points
    private const val PAGE_H = 595 // A4 Landscape height in points
    private const val MARGIN_X = 18f
    private const val MARGIN_TOP = 16f
    private const val MARGIN_BOTTOM = 16f
    private const val CONTENT_W = PAGE_W - MARGIN_X * 2

    fun suggestedFileName(
        logsheet: Logsheet,
        options: PdfExportOptions = PdfExportOptions(),
    ): String = options.resolveFileName(logsheet)

    fun writePdfToStream(
        logsheet: Logsheet,
        heats: List<HeatRecord>,
        outputStream: OutputStream,
        options: PdfExportOptions = PdfExportOptions(),
    ): Result<Unit> = runCatching {
        val filtered = options.filterHeats(heats)
        val document = buildPdfDocument(logsheet, filtered, options)
        try {
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }

    fun createShareablePdfFile(
        context: Context,
        logsheet: Logsheet,
        heats: List<HeatRecord>,
        options: PdfExportOptions = PdfExportOptions(),
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        // Clean old temporary PDFs older than 24h to keep cache lean.
        val cutoff = System.currentTimeMillis() - 86_400_000L
        dir.listFiles()?.forEach { f -> if (f.lastModified() < cutoff) f.delete() }

        val outFile = File(dir, suggestedFileName(logsheet, options))
        FileOutputStream(outFile).use { fos ->
            writePdfToStream(logsheet, heats, fos, options).getOrThrow()
        }
        outFile
    }

    fun buildSharePdfIntent(
        context: Context,
        logsheet: Logsheet,
        pdfFile: File,
        heats: List<HeatRecord>,
        options: PdfExportOptions = PdfExportOptions(),
    ): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        val filtered = options.filterHeats(heats)
        val summary = MeltCalculations.summarizeDay(logsheet, filtered)
        val displayDate = MeltCalculations.formatDisplayDate(logsheet.date)
        val filterNote = if (options.selectedFurnaces.isNotEmpty()) {
            " (Furnaces: ${options.selectedFurnaces.sorted().joinToString(", ")})"
        } else ""
        val shareText = buildString {
            appendLine("${options.resolveTitle()} — $displayDate$filterNote (${logsheet.formCode})")
            appendLine("Linings: ${logsheet.liningSummary}")
            appendLine(
                "Heats: ${summary.heatCount} | Charge: ${MeltCalculations.formatWeight(summary.totalChargeKg)} kg | " +
                    "Power: ${summary.totalUnits.toLong()} kWh | " +
                    "KWH/Ton: ${MeltCalculations.formatUnitsPerKg(summary.combinedUnitsPerKg)}"
            )
            append("Cumulative Melting: ${MeltCalculations.formatWeight(summary.cumulativeMeltingKg)} kg")
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Melting Log Sheet $displayDate")
            putExtra(Intent.EXTRA_TEXT, shareText)
            clipData = ClipData.newRawUri("Melting Log Sheet PDF", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun buildPdfDocument(
        logsheet: Logsheet,
        heats: List<HeatRecord>,
        options: PdfExportOptions,
    ): PdfDocument {
        val document = PdfDocument()
        val theme = options.theme
        val summary = MeltCalculations.summarizeDay(logsheet, heats)

        // Choose active columns plus core columns so sheets look authentic without cramped text
        val activeBaseCols = FoundrySchema.BASE_CHARGE_COLUMNS.filter { col ->
            heats.any { (it.baseCharge[col.key] ?: 0.0) > 0.0 }
        }.ifEmpty {
            FoundrySchema.BASE_CHARGE_COLUMNS.take(10)
        }
        val activeLateCols = if (options.showLateAdditions) {
            FoundrySchema.LATE_ADDITION_COLUMNS.filter { col ->
                heats.any { (it.lateAddition[col.key] ?: 0.0) > 0.0 }
            }.ifEmpty {
                FoundrySchema.LATE_ADDITION_COLUMNS.take(4)
            }
        } else {
            emptyList()
        }

        val maxRowsPerPage = options.rowsPerPage.coerceIn(6, 20)
        val chunks = if (heats.isEmpty()) listOf(emptyList()) else heats.chunked(maxRowsPerPage)

        val hasAnyFooterContent = options.showFooterSummary ||
            options.showSignOffLine ||
            (options.showNotesFooter && logsheet.notes.isNotBlank())

        chunks.forEachIndexed { pageIndex, pageHeats ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageIndex + 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas
            val isFirstPage = pageIndex == 0
            val isLastPage = pageIndex == chunks.lastIndex

            var y = MARGIN_TOP
            y = drawBanner(canvas, logsheet, pageIndex + 1, chunks.size, y, options, theme)
            y += 4f

            // Top table: Charge Weights & (optional) Late Additions
            y = drawChargeTable(
                canvas = canvas,
                heats = pageHeats,
                allHeatsSummary = if (isLastPage) summary else null,
                baseCols = activeBaseCols,
                lateCols = activeLateCols,
                startY = y,
                isFirstChunk = isFirstPage,
                options = options,
                theme = theme,
            )
            y += 6f

            // Bottom table: Timings, Power, (optional) Castings & (optional) 11-Element Chemistry
            val reservedFooterH = when {
                !isLastPage -> 22f
                hasAnyFooterContent -> if (options.showNotesFooter && logsheet.notes.isNotBlank()) 80f else 68f
                else -> 20f
            }
            val availableBottomH = (PAGE_H - MARGIN_BOTTOM - reservedFooterH) - y
            y = drawProcessAndChemTable(
                canvas = canvas,
                heats = pageHeats,
                allHeatsSummary = if (isLastPage) summary else null,
                startY = y,
                maxHeight = availableBottomH,
                options = options,
                theme = theme,
            )

            if (isLastPage) {
                val footerH = if (options.showNotesFooter && logsheet.notes.isNotBlank()) 72f else 60f
                val footerY = (PAGE_H - MARGIN_BOTTOM - footerH).coerceAtLeast(y + 6f)
                drawFooter(canvas, logsheet, summary, footerY, options, theme)
            } else {
                drawContinuedNote(canvas, logsheet, pageIndex + 1, chunks.size, theme)
            }

            document.finishPage(page)
        }

        return document
    }

    private fun drawBanner(
        canvas: Canvas,
        logsheet: Logsheet,
        pageNo: Int,
        pageCount: Int,
        startY: Float,
        options: PdfExportOptions,
        theme: PdfAccentTheme,
    ): Float {
        val h = 24f
        val fill = Paint().apply { color = theme.bannerBg; style = Paint.Style.FILL }
        canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_W, startY + h, fill)
        if (theme.borderedBanner) {
            val border = Paint().apply {
                color = theme.border
                style = Paint.Style.STROKE
                strokeWidth = 1.0f
            }
            canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_W, startY + h, border)
        }

        val leftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.bannerText
            textSize = 7.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.bannerText
            textSize = 11.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val rightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.bannerText
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        val liningText = "LINING HEAT: ${logsheet.liningSummary.ifBlank { "—" }}"
        canvas.drawText(clipToWidth(liningText, 240f, leftPaint), MARGIN_X + 8f, startY + 15.5f, leftPaint)
        canvas.drawText(
            clipToWidth(options.resolveTitle(), 340f, titlePaint),
            MARGIN_X + CONTENT_W / 2f,
            startY + 16f,
            titlePaint,
        )

        val filterTag = if (options.selectedFurnaces.isNotEmpty()) {
            "  [${options.selectedFurnaces.sorted().joinToString(",")}]"
        } else ""
        val pageSuffix = if (pageCount > 1) "  (P$pageNo/$pageCount)" else ""
        val dateText = "DATE: ${MeltCalculations.formatDisplayDate(logsheet.date)}$filterTag$pageSuffix"
        canvas.drawText(dateText, MARGIN_X + CONTENT_W - 8f, startY + 15.5f, rightPaint)

        var nextY = startY + h
        val remark = options.headerNote.trim()
        if (remark.isNotEmpty()) {
            val stripH = 12f
            val stripFill = Paint().apply { color = theme.subheaderBg; style = Paint.Style.FILL }
            val stripBorder = Paint().apply {
                color = theme.gridLight
                style = Paint.Style.STROKE
                strokeWidth = 0.5f
            }
            val remarkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.textMuted
                textSize = 6.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
            }
            canvas.drawRect(MARGIN_X, nextY, MARGIN_X + CONTENT_W, nextY + stripH, stripFill)
            canvas.drawRect(MARGIN_X, nextY, MARGIN_X + CONTENT_W, nextY + stripH, stripBorder)
            canvas.drawText(
                clipToWidth(remark, CONTENT_W - 14f, remarkPaint),
                MARGIN_X + 7f,
                nextY + 8.5f,
                remarkPaint,
            )
            nextY += stripH
        }
        return nextY
    }

    private fun drawChargeTable(
        canvas: Canvas,
        heats: List<HeatRecord>,
        allHeatsSummary: DaySummary?,
        baseCols: List<MaterialColumn>,
        lateCols: List<MaterialColumn>,
        startY: Float,
        isFirstChunk: Boolean,
        options: PdfExportOptions,
        theme: PdfAccentTheme,
    ): Float {
        // Fixed leading + trailing widths
        val srW = 19f
        val gradeW = 28f
        val heatNoW = 46f
        val bathW = 26f
        val totalW = 33f
        val tempW = 34f
        val fixedW = srW + gradeW + heatNoW + bathW + totalW + tempW
        val matCount = (baseCols.size + lateCols.size).coerceAtLeast(1)
        val matW = (CONTENT_W - fixedW) / matCount

        val groupHeaderH = 10f
        val colHeaderH = 18f
        val rowH = when {
            heats.size <= 12 -> 11.2f
            heats.size <= 15 -> 10.2f
            else -> 9.4f
        }
        val totalRowH = 12f

        val fillPaint = Paint()
        val strokeThin = Paint().apply { color = theme.gridLight; style = Paint.Style.STROKE; strokeWidth = 0.4f }
        val strokeBold = Paint().apply { color = theme.border; style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val headerText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textDark
            textSize = if (matW < 23f) 4.8f else 5.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val groupText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textDark
            textSize = 5.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cellText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textDark
            textSize = if (matW < 23f) 5.0f else 5.6f
            textAlign = Paint.Align.CENTER
        }
        val cellBold = TextPaint(cellText).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Background fills for headers
        fillPaint.color = theme.subheaderBg
        canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_W, startY + groupHeaderH + colHeaderH, fillPaint)

        val baseStartX = MARGIN_X + srW + gradeW + heatNoW + bathW
        val baseGroupW = baseCols.size * matW
        canvas.drawText(
            "BASE CHARGE (kg)",
            baseStartX + baseGroupW / 2f,
            startY + 7.5f,
            groupText,
        )

        if (lateCols.isNotEmpty()) {
            val lateStartX = baseStartX + baseGroupW
            val lateGroupW = lateCols.size * matW
            fillPaint.color = theme.accentBg
            canvas.drawRect(lateStartX, startY, lateStartX + lateGroupW, startY + groupHeaderH, fillPaint)
            canvas.drawText(
                "LATE ADDITION (kg)",
                lateStartX + lateGroupW / 2f,
                startY + 7.5f,
                groupText,
            )
        }
        canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_W, startY + groupHeaderH, strokeThin)

        val hY = startY + groupHeaderH
        var x = MARGIN_X
        fun drawHdrCell(w: Float, label: String) {
            drawCenteredTwoLineText(canvas, label, x + w / 2f, hY, colHeaderH, w - 1.5f, headerText)
            canvas.drawLine(x, hY, x, hY + colHeaderH, strokeThin)
            x += w
        }
        drawHdrCell(srW, "Sr\nNo")
        drawHdrCell(gradeW, "Grade")
        drawHdrCell(heatNoW, "Heat No")
        drawHdrCell(bathW, "Bath\nMetal")
        baseCols.forEach { drawHdrCell(matW, it.shortLabel) }
        lateCols.forEach { drawHdrCell(matW, it.shortLabel) }
        drawHdrCell(totalW, "Total\nCharge")
        drawHdrCell(tempW, "Temp\n°C")

        var y = hY + colHeaderH
        canvas.drawLine(MARGIN_X, y, MARGIN_X + CONTENT_W, y, strokeBold)

        val zeroDash = options.showEmptyZeroAsDash
        heats.forEachIndexed { idx, heat ->
            if (idx % 2 == 1) {
                fillPaint.color = theme.zebraBg
                canvas.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_W, y + rowH, fillPaint)
            }
            val textY = y + rowH * 0.72f
            x = MARGIN_X
            fun drawVal(w: Float, v: String, bold: Boolean = false) {
                if (v.isNotEmpty()) {
                    canvas.drawText(v, x + w / 2f, textY, if (bold) cellBold else cellText)
                }
                canvas.drawLine(x, y, x, y + rowH, strokeThin)
                x += w
            }
            drawVal(srW, heat.srNo.toString())
            drawVal(gradeW, heat.grade, bold = true)
            drawVal(heatNoW, heat.heatNo, bold = true)
            drawVal(bathW, formatCompactNum(heat.bathMetalKg, zeroDash))
            baseCols.forEach { drawVal(matW, formatCompactNum(heat.baseCharge[it.key] ?: 0.0, zeroDash)) }
            lateCols.forEach { drawVal(matW, formatCompactNum(heat.lateAddition[it.key] ?: 0.0, zeroDash)) }
            drawVal(totalW, formatCompactNum(heat.totalChargeKg, zeroDash), bold = true)
            drawVal(tempW, if (heat.measuredTempC > 0) formatCompactNum(heat.measuredTempC) else if (zeroDash) "—" else "")
            y += rowH
            canvas.drawLine(MARGIN_X, y, MARGIN_X + CONTENT_W, y, strokeThin)
        }

        if (isFirstChunk && heats.isEmpty()) {
            val emptyPaint = TextPaint(cellText).apply { color = theme.textMuted }
            canvas.drawText("No heats included for this PDF.", MARGIN_X + CONTENT_W / 2f, y + 12f, emptyPaint)
            y += 18f
        }

        // Totals row (on last page)
        if (allHeatsSummary != null) {
            fillPaint.color = theme.totalBg
            canvas.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_W, y + totalRowH, fillPaint)
            val textY = y + totalRowH * 0.72f
            x = MARGIN_X
            fun drawTot(w: Float, v: String) {
                if (v.isNotEmpty()) {
                    canvas.drawText(v, x + w / 2f, textY, cellBold)
                }
                canvas.drawLine(x, y, x, y + totalRowH, strokeThin)
                x += w
            }
            drawTot(srW, "")
            drawTot(gradeW, "TOTAL")
            drawTot(heatNoW, "${allHeatsSummary.heatCount} heats")
            drawTot(bathW, formatCompactNum(allHeatsSummary.totalBathMetalKg, zeroDash))
            baseCols.forEach { drawTot(matW, formatCompactNum(allHeatsSummary.baseTotals[it.key] ?: 0.0, zeroDash)) }
            lateCols.forEach { drawTot(matW, formatCompactNum(allHeatsSummary.lateTotals[it.key] ?: 0.0, zeroDash)) }
            drawTot(totalW, formatCompactNum(allHeatsSummary.totalChargeKg, zeroDash))
            drawTot(tempW, if (allHeatsSummary.avgTempC > 0) "${allHeatsSummary.avgTempC.toInt()}" else "")
            y += totalRowH
        }

        canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_W, y, strokeBold)
        return y
    }

    private fun drawProcessAndChemTable(
        canvas: Canvas,
        heats: List<HeatRecord>,
        allHeatsSummary: DaySummary?,
        startY: Float,
        maxHeight: Float,
        options: PdfExportOptions,
        theme: PdfAccentTheme,
    ): Float {
        val showCast = options.showCastingsColumn
        val showChem = options.showChemistrySection

        var srW = 19f
        var initTW = 28f
        var finTW = 28f
        var diffTW = 24f
        var kgHrW = 24f
        var initUW = 36f
        var finUW = 36f
        var diffUW = 26f
        var holdW = 26f
        var upkW = 28f
        var lossW = 22f
        var gradeW = 26f
        var heatNoW = 42f
        var grade2W = if (showChem) 25f else 0f
        var chemElemW = if (showChem) 22f else 0f
        var castQtyW = if (showCast) 28f else 0f

        val baseFixed = srW + initTW + finTW + diffTW + kgHrW + initUW + finUW + diffUW + holdW + upkW + lossW + gradeW + heatNoW + castQtyW + grade2W
        val chemCount = FoundrySchema.CHEMISTRY_ELEMENTS.size

        val castItemW: Float
        if (showCast) {
            val chemTotal = chemCount * chemElemW
            castItemW = (CONTENT_W - baseFixed - chemTotal).coerceAtLeast(120f)
        } else if (showChem) {
            // Re-distribute freed castings width generously to chemistry + core columns
            val baseChemW = chemCount * chemElemW
            val leftover = (CONTENT_W - (baseFixed + baseChemW)).coerceAtLeast(0f)
            val chemBoost = (leftover * 0.65f) / chemCount
            chemElemW += chemBoost
            val coreBoost = (leftover * 0.35f) / 10f
            initTW += coreBoost
            finTW += coreBoost
            diffTW += coreBoost
            kgHrW += coreBoost
            initUW += coreBoost
            finUW += coreBoost
            diffUW += coreBoost
            holdW += coreBoost
            upkW += coreBoost
            heatNoW += coreBoost
            castItemW = 0f
        } else {
            // Neither castings nor chemistry: stretch process columns evenly across full A4 width
            val scale = CONTENT_W / (baseFixed.coerceAtLeast(1f))
            srW *= scale
            initTW *= scale
            finTW *= scale
            diffTW *= scale
            kgHrW *= scale
            initUW *= scale
            finUW *= scale
            diffUW *= scale
            holdW *= scale
            upkW *= scale
            lossW *= scale
            gradeW *= scale
            heatNoW *= scale
            castItemW = 0f
        }

        val castingsTotalW = castItemW + castQtyW
        val chemTotalW = if (showChem) chemCount * chemElemW else 0f

        val groupHeaderH = 10f
        val colHeaderH = 17f
        val totalRowH = 13f
        val minRowH = 12.5f
        val maxRowH = 30f
        val perItemSubH = 7.2f
        val availForRows = maxHeight - groupHeaderH - colHeaderH - (if (allHeatsSummary != null) totalRowH else 0f)
        val rowHeights: List<Float> = if (heats.isEmpty()) {
            emptyList()
        } else {
            val desired = heats.map { h ->
                val itemCount = if (showCast) h.castings.size.coerceAtLeast(1) else 1
                (itemCount * perItemSubH + 2.5f).coerceIn(minRowH, maxRowH)
            }
            val desiredSum = desired.sum()
            when {
                desiredSum <= availForRows -> {
                    val extraPerRow = ((availForRows - desiredSum) / heats.size).coerceAtMost(8f)
                    desired.map { (it + extraPerRow).coerceAtMost(maxRowH) }
                }
                else -> {
                    val scale = (availForRows / desiredSum).coerceAtMost(1f)
                    desired.map { (it * scale).coerceAtLeast(9.5f) }
                }
            }
        }

        val fillPaint = Paint()
        val strokeThin = Paint().apply { color = theme.gridLight; style = Paint.Style.STROKE; strokeWidth = 0.4f }
        val strokeBold = Paint().apply { color = theme.border; style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val groupText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textDark
            textSize = 5.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val headerText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textDark
            textSize = if (!showCast && !showChem) 6.4f else 5.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cellText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textDark
            textSize = if (!showCast && !showChem) 6.2f else 5.2f
            textAlign = Paint.Align.CENTER
        }
        val cellBold = TextPaint(cellText).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellRed = TextPaint(cellBold).apply {
            color = theme.timeAlert
        }
        val castingText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textDark
            textSize = 4.6f
            textAlign = Paint.Align.LEFT
        }
        val castingQtyText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textDark
            textSize = 4.7f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        // Top group header strip
        fillPaint.color = theme.headerBg
        canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_W, startY + groupHeaderH + colHeaderH, fillPaint)
        val timingW = initTW + finTW + diffTW
        canvas.drawText("TIMING", MARGIN_X + srW + timingW / 2f, startY + 7.5f, groupText)
        val unitStart = MARGIN_X + srW + timingW + kgHrW
        canvas.drawText("POWER METER", unitStart + (initUW + finUW + diffUW) / 2f, startY + 7.5f, groupText)
        val castStart = MARGIN_X + srW + timingW + kgHrW + initUW + finUW + diffUW + holdW + upkW + lossW + gradeW + heatNoW
        if (showCast) {
            canvas.drawText("CASTINGS POURED", castStart + castingsTotalW / 2f, startY + 7.5f, groupText)
        }
        val chemStart = castStart + castingsTotalW + grade2W
        if (showChem) {
            canvas.drawText("CHEMICAL ANALYSIS (%)", chemStart + chemTotalW / 2f, startY + 7.5f, groupText)
        }
        canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_W, startY + groupHeaderH, strokeThin)

        val hY = startY + groupHeaderH
        var x = MARGIN_X
        fun hdr(w: Float, label: String) {
            drawCenteredTwoLineText(canvas, label, x + w / 2f, hY, colHeaderH, w - 1f, headerText)
            canvas.drawLine(x, hY, x, hY + colHeaderH, strokeThin)
            x += w
        }
        hdr(srW, "Sr\nNo")
        hdr(initTW, "Initial")
        hdr(finTW, "Final")
        hdr(diffTW, "Diff")
        hdr(kgHrW, "Kg/hr")
        hdr(initUW, "Initial\nUnit")
        hdr(finUW, "Final\nUnit")
        hdr(diffUW, "Diff")
        hdr(holdW, "HOLD")
        hdr(upkW, "Units\n/Kg")
        hdr(lossW, "Time\nloss")
        hdr(gradeW, "Grade")
        hdr(heatNoW, "Heat No")
        if (showCast) {
            hdr(castItemW, "Item")
            hdr(castQtyW, "Qty")
        }
        if (showChem) {
            hdr(grade2W, "Grade")
            FoundrySchema.CHEMISTRY_ELEMENTS.forEach { hdr(chemElemW, it.label) }
        }

        var y = hY + colHeaderH
        canvas.drawLine(MARGIN_X, y, MARGIN_X + CONTENT_W, y, strokeBold)

        val zeroDash = options.showEmptyZeroAsDash
        heats.forEachIndexed { idx, heat ->
            val rowH = rowHeights[idx]
            if (idx % 2 == 1) {
                fillPaint.color = theme.zebraBg
                canvas.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_W, y + rowH, fillPaint)
            }
            val textY = y + rowH * 0.5f + cellText.textSize * 0.35f
            x = MARGIN_X
            fun v(w: Float, s: String, paint: TextPaint = cellText) {
                if (s.isNotEmpty()) {
                    canvas.drawText(s, x + w / 2f, textY, paint)
                }
                canvas.drawLine(x, y, x, y + rowH, strokeThin)
                x += w
            }
            v(srW, heat.srNo.toString())
            v(initTW, MeltCalculations.formatClock(heat.initialTimeMinutes))
            v(finTW, MeltCalculations.formatClock(heat.finalTimeMinutes))
            v(diffTW, MeltCalculations.formatDuration(heat.durationMinutes), cellRed)
            v(kgHrW, if (heat.kgPerHr > 0) heat.kgPerHr.toInt().toString() else if (zeroDash) "—" else "")
            v(initUW, formatCompactNum(heat.initialUnit, zeroDash))
            v(finUW, formatCompactNum(heat.finalUnit, zeroDash))
            v(diffUW, formatCompactNum(heat.unitDiff, zeroDash), cellBold)
            v(holdW, heat.holdNote.take(8).ifBlank { if (zeroDash) "—" else "" })
            v(upkW, if (heat.unitsPerKg > 0) String.format(Locale.US, "%.3f", heat.unitsPerKg) else if (zeroDash) "—" else "", cellBold)
            v(lossW, if (heat.timeLossMinutes > 0) heat.timeLossMinutes.toString() else if (zeroDash) "—" else "0")
            v(gradeW, heat.grade, cellBold)
            v(heatNoW, heat.heatNo, cellBold)

            if (showCast) {
                val itemColX = x
                val qtyColX = x + castItemW
                canvas.drawLine(itemColX, y, itemColX, y + rowH, strokeThin)
                canvas.drawLine(qtyColX, y, qtyColX, y + rowH, strokeThin)

                if (heat.castings.isNotEmpty()) {
                    val subCount = heat.castings.size
                    val subH = rowH / subCount
                    heat.castings.forEachIndexed { cIdx, item ->
                        val subTop = y + cIdx * subH
                        if (cIdx > 0) {
                            canvas.drawLine(itemColX, subTop, qtyColX + castQtyW, subTop, strokeThin)
                        }
                        if (subCount == 1 && subH >= 11f) {
                            drawWrappedClipped(
                                canvas,
                                item.name,
                                itemColX + 2.5f,
                                subTop + 1.5f,
                                castItemW - 5f,
                                subH - 2f,
                                castingText,
                            )
                        } else {
                            val baseline = subTop + subH * 0.5f + castingText.textSize * 0.35f
                            canvas.drawText(
                                clipToWidth(item.name, castItemW - 5f, castingText),
                                itemColX + 2.5f,
                                baseline,
                                castingText,
                            )
                        }
                        if (item.qty.isNotBlank()) {
                            val qtyBaseline = subTop + subH * 0.5f + castingQtyText.textSize * 0.35f
                            canvas.drawText(
                                clipToWidth(item.qty, castQtyW - 3f, castingQtyText),
                                qtyColX + castQtyW / 2f,
                                qtyBaseline,
                                castingQtyText,
                            )
                        }
                    }
                }
                x += castingsTotalW
            }

            if (showChem) {
                v(grade2W, heat.grade, cellBold)
                FoundrySchema.CHEMISTRY_ELEMENTS.forEach { el ->
                    val cv = heat.chemistry[el.key]
                    val s = when {
                        cv == null || cv <= 0.0 -> if (zeroDash) "—" else ""
                        el.key == "c" || el.key == "si" || el.key == "mn" || el.key == "nb" ||
                            el.key == "s" || el.key == "p" || el.key == "mo" || el.key == "v" || el.key == "w" ->
                            String.format(Locale.US, "%.3f", cv)
                        else -> String.format(Locale.US, "%.2f", cv)
                    }
                    v(chemElemW, s)
                }
            }
            y += rowH
            canvas.drawLine(MARGIN_X, y, MARGIN_X + CONTENT_W, y, strokeThin)
        }

        if (allHeatsSummary != null) {
            fillPaint.color = theme.totalBg
            canvas.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_W, y + totalRowH, fillPaint)
            val textY = y + totalRowH * 0.72f
            x = MARGIN_X
            fun tot(w: Float, s: String) {
                if (s.isNotEmpty()) {
                    canvas.drawText(s, x + w / 2f, textY, cellBold)
                }
                canvas.drawLine(x, y, x, y + totalRowH, strokeThin)
                x += w
            }
            tot(srW + initTW + finTW, "MELTING Kg/Hrs")
            tot(diffTW, MeltCalculations.formatDuration(allHeatsSummary.totalDurationMinutes))
            tot(kgHrW, allHeatsSummary.avgKgPerHr.toInt().toString())
            tot(initUW + finUW, "")
            tot(diffUW, formatCompactNum(allHeatsSummary.totalUnits, zeroDash))
            tot(holdW, "")
            tot(upkW, String.format(Locale.US, "%.3f", allHeatsSummary.combinedUnitsPerKg))
            tot(lossW, allHeatsSummary.totalTimeLossMinutes.toString())
            val trailingW = gradeW + heatNoW + castingsTotalW + grade2W + chemTotalW
            if (trailingW > 0f) {
                tot(trailingW, "")
            }
            y += totalRowH
        }

        canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_W, y, strokeBold)
        return y
    }

    private fun drawFooter(
        canvas: Canvas,
        logsheet: Logsheet,
        summary: DaySummary,
        startY: Float,
        options: PdfExportOptions,
        theme: PdfAccentTheme,
    ) {
        val boxH = 52f
        val fillPaint = Paint()
        val strokeBold = Paint().apply { color = theme.border; style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val strokeThin = Paint().apply { color = theme.gridLight; style = Paint.Style.STROKE; strokeWidth = 0.4f }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textMuted
            textSize = 6.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textDark
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val centerVal = TextPaint(valPaint).apply { textAlign = Paint.Align.CENTER; textSize = 6.8f }
        val centerLabel = TextPaint(labelPaint).apply { textAlign = Paint.Align.CENTER; textSize = 5.8f }

        // Left: Cumulative Melting + Sign-offs
        val leftW = 265f
        if (options.showFooterSummary || options.showSignOffLine) {
            val cumRect = RectF(MARGIN_X, startY, MARGIN_X + 185f, startY + 20f)
            fillPaint.color = theme.headerBg
            canvas.drawRect(cumRect, fillPaint)
            canvas.drawRect(cumRect, strokeBold)
            canvas.drawText("Cumulative Melting:", MARGIN_X + 6f, startY + 13f, labelPaint)
            fillPaint.color = theme.totalBg
            val cumValRect = RectF(MARGIN_X + 95f, startY, MARGIN_X + 185f, startY + 20f)
            canvas.drawRect(cumValRect, fillPaint)
            canvas.drawRect(cumValRect, strokeBold)
            canvas.drawText(
                "${MeltCalculations.formatWeight(summary.cumulativeMeltingKg)} kg",
                cumValRect.centerX(),
                startY + 13.5f,
                centerVal,
            )
        }

        if (options.showSignOffLine) {
            val prepY = startY + 26f
            canvas.drawText("Prepared By: ${logsheet.preparedBy.ifBlank { "—" }}", MARGIN_X + 4f, prepY + 8f, labelPaint)
            canvas.drawText("Checked By: ${logsheet.checkedBy.ifBlank { "_______________" }}", MARGIN_X + 4f, prepY + 21f, labelPaint)
            canvas.drawText("Approved By: ${logsheet.approvedBy.ifBlank { "_______________" }}", MARGIN_X + 132f, prepY + 21f, labelPaint)
        }

        // Right: Dynamic Per-Furnace Power Summary Box
        if (options.showFooterSummary) {
            val activeFurnaces = summary.activeFurnaces.ifEmpty { listOf(summary.furnaceB, summary.furnaceD) }
            val pBoxX = MARGIN_X + leftW + 10f
            val pBoxW = CONTENT_W - leftW - 10f
            val rowCount = activeFurnaces.size.coerceAtMost(5) + 1 // +1 for TOTAL row
            val headerH = 13f
            val rowH = ((boxH - headerH) / rowCount).coerceAtLeast(10f)

            val fColW = 58f
            val initColW = (pBoxW - fColW) * 0.24f
            val finColW = (pBoxW - fColW) * 0.24f
            val diffColW = (pBoxW - fColW) * 0.26f
            val upkColW = pBoxW - fColW - initColW - finColW - diffColW

            fillPaint.color = theme.headerBg
            canvas.drawRect(pBoxX, startY, pBoxX + pBoxW, startY + headerH, fillPaint)
            var px = pBoxX
            fun pHdr(w: Float, t: String) {
                canvas.drawText(t, px + w / 2f, startY + 9.2f, centerLabel)
                canvas.drawLine(px, startY, px, startY + headerH + rowH * rowCount, strokeThin)
                px += w
            }
            pHdr(fColW, "Furnace")
            pHdr(initColW, "Initial Unit")
            pHdr(finColW, "Final Unit")
            pHdr(diffColW, "Difference Unit")
            pHdr(upkColW, "KWH/Ton")

            var py = startY + headerH
            activeFurnaces.take(5).forEach { fs ->
                val ty = py + rowH * 0.72f
                px = pBoxX
                canvas.drawText("${fs.furnace} (${fs.heatCount}h)", px + fColW / 2f, ty, centerVal)
                px += fColW
                canvas.drawText(fs.initialUnit?.let { formatCompactNum(it) } ?: "—", px + initColW / 2f, ty, centerVal)
                px += initColW
                canvas.drawText(fs.finalUnit?.let { formatCompactNum(it) } ?: "—", px + finColW / 2f, ty, centerVal)
                px += finColW
                fillPaint.color = theme.totalBg
                canvas.drawRect(px, py, px + diffColW, py + rowH, fillPaint)
                canvas.drawText(formatCompactNum(fs.totalUnits), px + diffColW / 2f, ty, centerVal)
                px += diffColW
                fillPaint.color = theme.accentBg
                canvas.drawRect(px, py, px + upkColW, py + rowH, fillPaint)
                canvas.drawText(String.format(Locale.US, "%.3f", fs.unitsPerKg), px + upkColW / 2f, ty, centerVal)
                py += rowH
                canvas.drawLine(pBoxX, py, pBoxX + pBoxW, py, strokeThin)
            }

            // Combined TOTAL row
            val ty = py + rowH * 0.72f
            fillPaint.color = theme.totalBg
            canvas.drawRect(pBoxX, py, pBoxX + pBoxW, py + rowH, fillPaint)
            canvas.drawText("TOTAL UNITS", pBoxX + (fColW + initColW + finColW) / 2f, ty, centerVal)
            canvas.drawText(formatCompactNum(summary.totalUnits), pBoxX + fColW + initColW + finColW + diffColW / 2f, ty, centerVal)
            canvas.drawText(String.format(Locale.US, "%.3f", summary.combinedUnitsPerKg), pBoxX + pBoxW - upkColW / 2f, ty, centerVal)
            py += rowH

            canvas.drawRect(pBoxX, startY, pBoxX + pBoxW, py, strokeBold)
        }

        // Optional notes line above stamp
        if (options.showNotesFooter && logsheet.notes.isNotBlank()) {
            val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.textMuted
                textSize = 5.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
            val noteY = (startY + boxH + 10f).coerceAtMost(PAGE_H - 12f)
            canvas.drawText(
                clipToWidth("Notes: ${logsheet.notes.replace('\n', ' ')}", CONTENT_W - 110f, notePaint),
                MARGIN_X + 2f,
                noteY,
                notePaint,
            )
        }

        // Form code stamp at bottom right
        val stampPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textMuted
            textSize = 6.2f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(logsheet.formCode, MARGIN_X + CONTENT_W, PAGE_H - 6f, stampPaint)
    }

    private fun drawContinuedNote(
        canvas: Canvas,
        logsheet: Logsheet,
        pageNo: Int,
        pageCount: Int,
        theme: PdfAccentTheme,
    ) {
        val note = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textMuted
            textSize = 6.5f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "${logsheet.formCode} · Page $pageNo of $pageCount (continued)",
            MARGIN_X + CONTENT_W,
            PAGE_H - 8f,
            note,
        )
    }

    private fun drawCenteredTwoLineText(
        canvas: Canvas,
        text: String,
        cx: Float,
        topY: Float,
        boxH: Float,
        maxW: Float,
        paint: TextPaint,
    ) {
        val lines = text.split("\n")
        if (lines.size == 1) {
            val clipped = clipToWidth(lines[0], maxW, paint)
            canvas.drawText(clipped, cx, topY + boxH * 0.62f, paint)
        } else {
            val lineH = paint.textSize + 1.2f
            val totalH = lineH * lines.size
            var y = topY + (boxH - totalH) / 2f + paint.textSize * 0.85f
            lines.forEach { line ->
                canvas.drawText(clipToWidth(line, maxW, paint), cx, y, paint)
                y += lineH
            }
        }
    }

    private fun drawWrappedClipped(
        canvas: Canvas,
        text: String,
        leftX: Float,
        topY: Float,
        maxW: Float,
        maxH: Float,
        paint: TextPaint,
    ) {
        if (text.isBlank()) return
        val lineH = paint.textSize + 1.1f
        val maxLines = (maxH / lineH).toInt().coerceAtLeast(1)
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxW) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
                if (lines.size == maxLines - 1) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(clipToWidth(current.toString(), maxW, paint))
        }
        val totalH = lines.size * lineH
        var y = topY + ((maxH - totalH) / 2f).coerceAtLeast(0f) + paint.textSize * 0.88f
        lines.forEach { line ->
            canvas.drawText(line, leftX, y, paint)
            y += lineH
        }
    }

    private fun clipToWidth(text: String, maxW: Float, paint: TextPaint): String {
        if (paint.measureText(text) <= maxW) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxW) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    private fun formatCompactNum(value: Double, zeroAsDash: Boolean = false): String {
        if (value == 0.0) return if (zeroAsDash) "—" else ""
        val asLong = value.toLong()
        return if (value == asLong.toDouble()) asLong.toString()
        else String.format(Locale.US, "%.1f", value)
    }
}
