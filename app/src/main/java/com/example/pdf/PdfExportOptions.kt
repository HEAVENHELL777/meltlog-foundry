package com.example.pdf

import com.example.data.model.HeatRecord
import com.example.data.model.Logsheet
import com.example.data.model.MeltCalculations

/**
 * Visual color presets for the generated A4 Landscape F-MFG-001 PDF.
 * [CLASSIC] matches the original foundry spreadsheet look.
 * [INK_SAVER] uses a crisp white header and soft monochrome tints for B&W laser printing.
 */
enum class PdfAccentTheme(
    val label: String,
    val bannerBg: Int,
    val bannerText: Int,
    val border: Int,
    val gridLight: Int,
    val headerBg: Int,
    val subheaderBg: Int,
    val totalBg: Int,
    val accentBg: Int,
    val zebraBg: Int,
    val textDark: Int,
    val textMuted: Int,
    val timeAlert: Int,
    val borderedBanner: Boolean = false,
) {
    CLASSIC(
        label = "Classic",
        bannerBg = 0xFF263238.toInt(),
        bannerText = 0xFFFFFFFF.toInt(),
        border = 0xFF263238.toInt(),
        gridLight = 0xFF78909C.toInt(),
        headerBg = 0xFFECEFF1.toInt(),
        subheaderBg = 0xFFF5F7F8.toInt(),
        totalBg = 0xFFFFF59D.toInt(),
        accentBg = 0xFFFFE082.toInt(),
        zebraBg = 0xFFFAFAFA.toInt(),
        textDark = 0xFF11181E.toInt(),
        textMuted = 0xFF455A64.toInt(),
        timeAlert = 0xFFC62828.toInt(),
    ),
    INK_SAVER(
        label = "Ink-Saver",
        bannerBg = 0xFFFFFFFF.toInt(),
        bannerText = 0xFF111111.toInt(),
        border = 0xFF212121.toInt(),
        gridLight = 0xFF9E9E9E.toInt(),
        headerBg = 0xFFF2F2F2.toInt(),
        subheaderBg = 0xFFF7F7F7.toInt(),
        totalBg = 0xFFEEEEEE.toInt(),
        accentBg = 0xFFE5E5E5.toInt(),
        zebraBg = 0xFFFCFCFC.toInt(),
        textDark = 0xFF111111.toInt(),
        textMuted = 0xFF555555.toInt(),
        timeAlert = 0xFF111111.toInt(),
        borderedBanner = true,
    ),
    STEEL_BLUE(
        label = "Steel Blue",
        bannerBg = 0xFF164273.toInt(),
        bannerText = 0xFFFFFFFF.toInt(),
        border = 0xFF164273.toInt(),
        gridLight = 0xFF7B98B8.toInt(),
        headerBg = 0xFFE7EFF7.toInt(),
        subheaderBg = 0xFFF2F6FA.toInt(),
        totalBg = 0xFFFFECB3.toInt(),
        accentBg = 0xFFBBDEFB.toInt(),
        zebraBg = 0xFFF8FAFC.toInt(),
        textDark = 0xFF0F1E2E.toInt(),
        textMuted = 0xFF3F5973.toInt(),
        timeAlert = 0xFFB71C1C.toInt(),
    ),
    GRAPHITE(
        label = "Graphite",
        bannerBg = 0xFF1F2937.toInt(),
        bannerText = 0xFFFFFFFF.toInt(),
        border = 0xFF1F2937.toInt(),
        gridLight = 0xFF9CA3AF.toInt(),
        headerBg = 0xFFF3F4F6.toInt(),
        subheaderBg = 0xFFF9FAFB.toInt(),
        totalBg = 0xFFFEF3C7.toInt(),
        accentBg = 0xFFE5E7EB.toInt(),
        zebraBg = 0xFFF9FAFB.toInt(),
        textDark = 0xFF111827.toInt(),
        textMuted = 0xFF4B5563.toInt(),
        timeAlert = 0xFFB91C1C.toInt(),
    ),
}

/**
 * Editable layout, content, and filtering configuration applied when rendering,
 * previewing, saving, or sharing a daily melting logsheet PDF.
 */
data class PdfExportOptions(
    val customTitle: String = DEFAULT_TITLE,
    val customFileName: String = "",
    val headerNote: String = "",
    val showLateAdditions: Boolean = true,
    val showCastingsColumn: Boolean = true,
    val showChemistrySection: Boolean = true,
    val showFooterSummary: Boolean = true,
    val showSignOffLine: Boolean = true,
    val showNotesFooter: Boolean = false,
    val showEmptyZeroAsDash: Boolean = false,
    val selectedFurnaces: Set<String> = emptySet(),
    val excludedHeatIds: Set<String> = emptySet(),
    val rowsPerPage: Int = DEFAULT_ROWS_PER_PAGE,
    val theme: PdfAccentTheme = PdfAccentTheme.CLASSIC,
) {
    val hasCustomizations: Boolean
        get() = this != PdfExportOptions()

    /**
     * Filters and sorts the heats to include in the generated PDF.
     */
    fun filterHeats(heats: List<HeatRecord>): List<HeatRecord> {
        return heats
            .asSequence()
            .filter { heat ->
                selectedFurnaces.isEmpty() || heat.furnace.uppercase() in selectedFurnaces
            }
            .filter { heat -> heat.id !in excludedHeatIds }
            .sortedBy { it.srNo }
            .toList()
    }

    /**
     * Resolves a safe PDF filename, falling back to `Melting_Log_Sheet_DD.MM.YYYY.pdf`.
     */
    fun resolveFileName(logsheet: Logsheet): String {
        val cleaned = customFileName
            .trim()
            .removeSuffix(".pdf")
            .removeSuffix(".PDF")
            .replace(Regex("[^A-Za-z0-9._\\- ]"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_', '.')
        if (cleaned.isNotBlank()) {
            return "$cleaned.pdf"
        }
        val displayDate = MeltCalculations.formatDisplayDate(logsheet.date)
        return "Melting_Log_Sheet_$displayDate.pdf"
    }

    /**
     * Effective document banner title, falling back to [DEFAULT_TITLE] when blank.
     */
    fun resolveTitle(): String = customTitle.trim().ifBlank { DEFAULT_TITLE }

    companion object {
        const val DEFAULT_TITLE = "DAILY - MELTING LOG-SHEET"
        const val DEFAULT_ROWS_PER_PAGE = 16
        val ROWS_PER_PAGE_OPTIONS = listOf(10, 12, 14, 16)
    }
}
