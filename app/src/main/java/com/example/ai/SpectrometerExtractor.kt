package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private const val SPECTRO_TAG = "SpectrometerExtractor"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 32_000L

private val SPECTRO_TRANSIENT_HTTP = Regex("\\b(?:429|503|504)\\b")
private val SPECTRO_NON_TRANSIENT_HTTP = Regex("\\b(?:400|401|403)\\b")
private val SPECTRO_TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

/**
 * Gemini multimodal extractor for metallurgical spectrometer chemical analysis reports.
 * Handles BOTH:
 * 1. Multi-heat summary tables (e.g., Grade | Heat No | C | Si | Mn | Cr | Ni | Nb | S | P | MO | V | W)
 * 2. Individual lab spectrometer PDF certificates (e.g., "AGGARWAL SOUNDCAST PVT. LTD. Chemical Analysis"
 *    with multiple horizontal element blocks and "AVG" rows).
 */
class SpectrometerExtractor {

    private val systemInstruction = content {
        text(
            """
            You are an expert metallurgical lab data parser for an Indian steel foundry.
            Extract chemical analysis percentages from spectrometer reports — either photos/screenshots of
            summary tables OR individual lab certificate PDFs.

            SUPPORTED FORMATS:
            1. MULTI-HEAT SUMMARY TABLE:
               Columns usually: Grade | Heat No | C | Si | Mn | Cr | Ni | Nb | S | P | MO | V | W.
               Return ONE entry in "results" per heat row. Keep exact numeric decimals (e.g. 0.008, 26.10, 3.220).
            2. INDIVIDUAL SPECTROMETER CERTIFICATE (e.g. "AGGARWAL SOUNDCAST PVT. LTD."):
               - Look at "HEAT NO." (e.g. "B.7600.II.JFE.F.17.12.026" — keep the full string in rawHeatNo!).
               - Note wrapped lines! A heat no sometimes wraps ".026" onto the next line; concatenate it cleanly.
               - Look at "GRADE" (e.g. "JFE", "HK", "HU", "HN", "CR34", "HA", "HT").
               - Look at "SAMPLE TYPE" (normalize "FINEL" / "FINAL" -> "FINAL", "PRELIM" / " bath" -> "PRELIM").
               - Look at "CHECKED BY" and "DATE OF ANALYSIS" (or trailing date in heat no like "17.12.026").
               - Read ONLY the "AVG" row across ALL element tables on the page for the 11 main elements:
                 c (C), si (Si), mn (Mn), cr (Cr), ni (Ni), nb (Nb), s (S), p (P), mo (Mo/MO), v (V), w (W).
               - Ignore secondary trace elements (B, N, Al, Ca, Ti, Co, Cu, Zn, As, Se, Zr, Sn, Sb, Pb, Bi, Fe)
                 for the 11 numeric fields, though you may mention key ones briefly in extraNotes if helpful.
               - If an element cell shows "<0.001" or ">0.02" or is blank/dash, output 0.0 (never crash or guess).

            ACCURACY RULES:
            - Double-check decimal point placement! Cr and Ni are usually 1.0–41.0%; C is 0.15–3.60%;
              Si and Mn are 0.30–2.50%; S and P are tiny (0.005–0.060%); Nb, Mo, V, W are usually 0.01–1.20%.
            - Watch carefully for OCR confusions like "0.00807" vs "0.0807" or "39.00" vs "3.90".
            - Skip completely blank rows or header-only pages.
            - Set confidence honestly:
              * "HIGH": crisp digital PDF/screenshot, all decimals unambiguous.
              * "CHECK": slight blur, wrapped text, or minor angle distortion.
              * "VERIFY": blurry photo, glare, cut-off columns, or missing main elements.
            """.trimIndent()
        )
    }

    private val elementObjSchema = Schema.obj(
        properties = mapOf(
            "c" to Schema.double(description = "Carbon % (0 if absent)"),
            "si" to Schema.double(description = "Silicon % (0 if absent)"),
            "mn" to Schema.double(description = "Manganese % (0 if absent)"),
            "cr" to Schema.double(description = "Chromium % (0 if absent)"),
            "ni" to Schema.double(description = "Nickel % (0 if absent)"),
            "nb" to Schema.double(description = "Niobium % (0 if absent)"),
            "s" to Schema.double(description = "Sulfur % (0 if absent)"),
            "p" to Schema.double(description = "Phosphorus % (0 if absent)"),
            "mo" to Schema.double(description = "Molybdenum % (0 if absent)"),
            "v" to Schema.double(description = "Vanadium % (0 if absent)"),
            "w" to Schema.double(description = "Tungsten % (0 if absent)"),
        ),
    )

    private val resultSchema = Schema.obj(
        properties = mapOf(
            "rawHeatNo" to Schema.string(description = "Full heat number exactly as printed (e.g. B-7600/100 or B.7600.II.JFE.F.17.12.026)"),
            "grade" to Schema.string(description = "Normalized alloy grade e.g. HK, HU, HN, HA, CR34, JFE"),
            "reportDate" to Schema.string(description = "Date of analysis or heat date string if shown, else empty"),
            "sampleType" to Schema.string(description = "FINAL, PRELIM, or empty"),
            "checkedBy" to Schema.string(description = "Lab technician name if shown, else empty"),
            "elements" to elementObjSchema,
            "extraNotes" to Schema.string(description = "Optional brief note (e.g. Programme Name, key trace elements like Cu/N)"),
            "confidence" to Schema.enumeration(
                values = listOf("HIGH", "CHECK", "VERIFY"),
                description = "Extraction confidence for this row/report",
            ),
            "confidenceReason" to Schema.string(description = "Short reason if CHECK or VERIFY"),
        ),
        optionalProperties = listOf("reportDate", "sampleType", "checkedBy", "extraNotes", "confidence", "confidenceReason"),
    )

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "results" to Schema.array(
                items = resultSchema,
                description = "All spectrometer heat analysis records visible on this page/photo",
            ),
        ),
    )

    private val primaryModel: GenerativeModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@SpectrometerExtractor.responseSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || SPECTRO_NON_TRANSIENT_HTTP.containsMatchIn(msg)) return false
            return SPECTRO_TRANSIENT_HTTP.containsMatchIn(msg) ||
                SPECTRO_TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(SPECTRO_TAG, "Primary model timed out; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(SPECTRO_TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun extractFromImage(
        context: Context,
        uri: Uri,
        sourceIndex: Int,
        sourceLabel: String,
        rotationDegrees: Int,
        enhanceContrast: Boolean,
    ): List<ExtractedChemistryDraft> {
        val bitmap: Bitmap = withContext(Dispatchers.IO) {
            ImagePreprocessor.prepareForExtraction(
                context = context,
                uri = uri,
                rotationDegrees = rotationDegrees,
                enhanceContrast = enhanceContrast,
                maxEdgePx = 2400,
            )
        } ?: throw IllegalStateException("Could not decode image: $sourceLabel")

        return try {
            extractFromBitmap(
                bitmap = bitmap,
                sourceIndex = sourceIndex,
                sourcePageNumber = 1,
                sourceLabel = sourceLabel,
                isPdf = false,
            )
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    suspend fun extractFromPdfPage(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        sourceIndex: Int,
        sourceLabel: String,
    ): List<ExtractedChemistryDraft> {
        val bitmap: Bitmap = withContext(Dispatchers.IO) {
            PdfPageRenderer.renderPage(
                context = context,
                uri = uri,
                pageIndex = pageIndex,
                maxEdge = PdfPageRenderer.DEFAULT_MAX_EDGE_PX,
            )
        } ?: throw IllegalStateException("Could not render page ${pageIndex + 1} of $sourceLabel")

        return try {
            extractFromBitmap(
                bitmap = bitmap,
                sourceIndex = sourceIndex,
                sourcePageNumber = pageIndex + 1,
                sourceLabel = sourceLabel,
                isPdf = true,
            )
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private suspend fun extractFromBitmap(
        bitmap: Bitmap,
        sourceIndex: Int,
        sourcePageNumber: Int,
        sourceLabel: String,
        isPdf: Boolean,
    ): List<ExtractedChemistryDraft> {
        val promptContent = content {
            image(bitmap)
            text(
                "Extract every heat's spectrometer chemical analysis (C, Si, Mn, Cr, Ni, Nb, S, P, Mo, V, W) " +
                    "from this report. Preserve exact Heat No (joining wrapped lines), Grade, Sample Type, " +
                    "Checked By, and Date. Double-check every decimal place."
            )
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Empty AI response for $sourceLabel (p.$sourcePageNumber)")
        }

        return parseResultsJson(jsonText, sourceIndex, sourcePageNumber, sourceLabel, isPdf)
    }

    private fun parseResultsJson(
        jsonString: String,
        sourceIndex: Int,
        sourcePageNumber: Int,
        sourceLabel: String,
        isPdf: Boolean,
    ): List<ExtractedChemistryDraft> {
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("results") ?: JSONArray()
        val list = mutableListOf<ExtractedChemistryDraft>()
        val keys = listOf("c", "si", "mn", "cr", "ni", "nb", "s", "p", "mo", "v", "w")

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawHeatNo = obj.optString("rawHeatNo", "").replace("\n", "").replace(" ", "").trim()
            val grade = obj.optString("grade", "").trim().uppercase(Locale.US)
            val reportDateRaw = obj.optString("reportDate", "").trim()
            val normalizedDate = SpectrometerMatcher.normalizeReportDateIso(reportDateRaw)
                .ifBlank { SpectrometerMatcher.normalizeReportDateIso(rawHeatNo) }
            val sampleTypeRaw = obj.optString("sampleType", "").trim().uppercase(Locale.US)
            val sampleType = when {
                sampleTypeRaw.contains("FIN") -> "FINAL"
                sampleTypeRaw.contains("PRE") || sampleTypeRaw.contains("BATH") -> "PRELIM"
                else -> sampleTypeRaw
            }
            val checkedBy = obj.optString("checkedBy", "").trim()
            val extraNotes = obj.optString("extraNotes", "").trim()

            val elObj = obj.optJSONObject("elements") ?: JSONObject()
            val chem = linkedMapOf<String, Double>()
            keys.forEach { k ->
                val v = elObj.optDouble(k, 0.0)
                if (!v.isNaN() && !v.isInfinite() && v > 0.0) {
                    chem[k] = v
                }
            }
            if (chem.isEmpty()) continue

            val rawConf = obj.optString("confidence", "HIGH").uppercase(Locale.US)
            val modelConf = when (rawConf) {
                "VERIFY", "LOW" -> ScanConfidence.VERIFY
                "CHECK", "MEDIUM" -> ScanConfidence.CHECK
                else -> ScanConfidence.HIGH
            }
            val reason = obj.optString("confidenceReason", "").trim()

            list.add(
                ExtractedChemistryDraft(
                    id = "spec_s${sourceIndex}_p${sourcePageNumber}_r${i}_${System.nanoTime()}",
                    sourceIndex = sourceIndex,
                    sourcePageNumber = sourcePageNumber,
                    sourceLabel = sourceLabel,
                    isPdfSource = isPdf,
                    selected = true,
                    rawHeatNo = rawHeatNo.ifBlank { "Row ${i + 1}" },
                    grade = grade,
                    dateIso = normalizedDate,
                    sampleType = sampleType,
                    checkedBy = checkedBy,
                    chemistry = chem,
                    extraNotes = extraNotes,
                    modelConfidence = modelConf,
                    confidence = modelConf,
                    confidenceReason = reason,
                )
            )
        }
        return list
    }
}
