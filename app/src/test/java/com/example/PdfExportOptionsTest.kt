package com.example

import com.example.data.model.HeatRecord
import com.example.data.model.Logsheet
import com.example.pdf.PdfAccentTheme
import com.example.pdf.PdfExportOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfExportOptionsTest {

    private val sampleSheet = Logsheet(id = "2026-12-17", date = "2026-12-17")

    private val sampleHeats = listOf(
        HeatRecord(id = "h2", srNo = 2, furnace = "D", heatNo = "D-8806/42"),
        HeatRecord(id = "h1", srNo = 1, furnace = "B", heatNo = "B-7600/100"),
        HeatRecord(id = "h3", srNo = 3, furnace = "B", heatNo = "B-7601/101"),
    )

    @Test
    fun defaultsHaveNoCustomizationsAndStandardFileName() {
        val opts = PdfExportOptions()
        assertFalse(opts.hasCustomizations)
        assertEquals("Melting_Log_Sheet_17.12.2026.pdf", opts.resolveFileName(sampleSheet))
        assertEquals("DAILY - MELTING LOG-SHEET", opts.resolveTitle())
        assertEquals(listOf("h1", "h2", "h3"), opts.filterHeats(sampleHeats).map { it.id })
    }

    @Test
    fun customFileNameSanitizesAndEnsuresPdfExtension() {
        val opts = PdfExportOptions(customFileName = "Audit Copy: Dec 17/26")
        assertTrue(opts.hasCustomizations)
        assertEquals("Audit_Copy__Dec_17_26.pdf", opts.resolveFileName(sampleSheet))

        val withExt = PdfExportOptions(customFileName = "Shift_A.PDF")
        assertEquals("Shift_A.pdf", withExt.resolveFileName(sampleSheet))
    }

    @Test
    fun filtersByFurnaceAndExcludedHeatIds() {
        val opts = PdfExportOptions(
            selectedFurnaces = setOf("B"),
            excludedHeatIds = setOf("h3"),
            theme = PdfAccentTheme.INK_SAVER,
        )
        assertEquals(listOf("h1"), opts.filterHeats(sampleHeats).map { it.id })
        assertTrue(opts.hasCustomizations)
    }

    @Test
    fun blankTitleFallsBackToDefaultTitle() {
        val opts = PdfExportOptions(customTitle = "   ")
        assertEquals(PdfExportOptions.DEFAULT_TITLE, opts.resolveTitle())
    }
}
