package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.example.data.model.FoundrySchema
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
import kotlin.math.roundToInt

private const val TAG = "RegisterSheetExtractor"
private const val STANDARD_PRIMARY_TIMEOUT_MS = 28_000L
private const val STANDARD_FALLBACK_TIMEOUT_MS = 32_000L
private const val DEEP_PRIMARY_TIMEOUT_MS = 40_000L
private const val DEEP_FALLBACK_TIMEOUT_MS = 20_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class RegisterSheetExtractor {

    private fun buildSystemPrompt(
        baseColumns: List<com.example.data.model.MaterialColumn>,
        lateColumns: List<com.example.data.model.MaterialColumn>,
    ) = content {
        val defaultBaseKeys = FoundrySchema.DEFAULT_BASE_CHARGE_COLUMNS.map { it.key }.toSet()
        val defaultLateKeys = FoundrySchema.DEFAULT_LATE_ADDITION_COLUMNS.map { it.key }.toSet()
        val customBaseLines = baseColumns.filter { it.key !in defaultBaseKeys }
            .joinToString("\n") { "- \"${it.label}\" / \"${it.shortLabel}\" -> \"${it.key}\" (custom base material)" }
        val customLateLines = lateColumns.filter { it.key !in defaultLateKeys }
            .joinToString("\n") { "- \"${it.label}\" / \"${it.shortLabel}\" -> \"${it.key}\" (custom late addition material)" }
        val customSection = listOf(customBaseLines, customLateLines)
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .let { if (it.isNotBlank()) "\nUSER CUSTOM MATERIAL COLUMNS:\n$it\n" else "" }

        text(
            """
            You are an expert metallurgical data-entry vision parser for an Indian steel foundry.
            Read handwritten "Heat wise Charge Calculation Register" pages (a page usually contains 1 or 2 stacked heat forms).
            Return ONLY heats that actually have charge, timing, meter, or casting data filled in.
            Completely SKIP blank template blocks — even if Heat No, Grade, and Date are pre-written in the header.

            === CRITICAL: REPLACEMENT vs. LATE ADDITION RULE ===
            Look carefully at every material row that has a number in BOTH "Qty (In Kgs)" and "Addition (+)/Reduction (-) in Kgs":
            1. IF the "Qty (In Kgs)" number on that row IS CROSSED OUT / struck through with a line or scribble:
               -> The value in "Addition (+)/Reduction (-) in Kgs" is a REPLACEMENT for that base charge row!
               -> Put ONLY the new replacement value in baseChargeItems. Do NOT put the crossed-out old value anywhere, and do NOT put the replacement in lateAdditionItems.
               Example: Row "CrLc | 10.00 (struck through) | 20.00" => baseChargeItems: [{crLc, 20.0}], lateAdditionItems: [].
               Example: Row "Si | 03.00 (struck through) | 2.500" => baseChargeItems: [{feSi, 2.5}], lateAdditionItems: [].
            2. IF the "Qty (In Kgs)" number IS NOT crossed out, AND there is an uncrossed number in "Addition (+)/Reduction (-) in Kgs" (often prefixed with "+", or written in an adjacent cell when scribbled):
               -> Keep the "Qty (In Kgs)" value in baseChargeItems AND put the Addition value in lateAdditionItems!
               Example: Row "CrLc | 06.00 | 05.00" => baseChargeItems: [{crLc, 6.0}], lateAdditionItems: [{crLc, 5.0}].
               Example: Row "94/06 | 6.00 | 5.00" (even if scribbled and rewritten as 5.00 beside it) => baseChargeItems: [{alloy9406, 6.0}], lateAdditionItems: [{alloy9406, 5.0}].
            3. IF "Qty (In Kgs)" is BLANK and only "Addition (+)/Reduction (-) in Kgs" has a number:
               -> Put it in lateAdditionItems!
               Example: Row "CrHc | (blank) | 02.00" => lateAdditionItems: [{crHc, 2.0}].
            4. IF a whole group of rows is circled and/or crossed out with a large X:
               -> Ignore ALL struck/circled rows completely! Keep ONLY uncrossed rows (e.g., an uncrossed "Bath" row above and a replacement "HK FR" row below).
            5. IF a number inside "Addition (+)/Reduction (-) in Kgs" itself is crossed out and replaced next to it (e.g. "250.00" struck out, or "02.00" struck out):
               -> Ignore the struck-out number.
            6. Remember: "FeMn Hc", "FeSi", "MnLc" are typically base-only materials — if written with "+" next to an active base Qty (e.g. "MnHc | 3.00 | +1.00"), put the addition in lateAdditionItems or note clearly; the app merges base-only additions safely.

            === HANDWRITING & DIGIT DISAMBIGUATION ===
            - Heat No corrections: If the printed box has a scribbled number and a corrected number written ABOVE it (e.g. "8792" crossed out, "8793" written above), read the corrected number ("D-8793/29").
            - Furnace ID is the letter prefix of Heat No: "A", "B", "C", "D", or "E".
            - Format heatNo cleanly with hyphen and slash: "B-7594/94", "D-8798/34".
            - Slashes often look like the digit "1":
              * "80120" -> "80/20" (alloy8020)
              * "94106" -> "94/06" (alloy9406)
              * "24118" -> "24/18" (ingot2418)
              * "151121026" -> "15/12/2026" -> "2026-12-15"
              * "15/12/026" or "15.12.26" -> "2026-12-15"
            - Decimal weights often have trailing ".00" written like "03.00" or "2.500" or "04.00" (leading zero, watch out for "04" vs "06" or "02" vs "04"!). Read the exact integer before the dot.
            - 7-digit / 6-digit Final Reading (electricity meter):
              * Furnace B/C meters are ~6 digits (e.g. 795560, 813015, 814155).
              * Furnace D/E meters are ~7 digits (e.g. 5093894, 5094318, 5096531).
              * Watch out for handwritten "3" looking like "6" or "8", and "5" looking like "S" or "6".
              * If a Final Reading box is crossed out and rewritten below the box, read ONLY the rewritten value below!
            - Tapping temperature:
              * Usually 1520–1680 °C (CR34 is ~1530 °C; HA ~1570–1585 °C; HK/HN/HU/HT ~1620–1665 °C).
              * Watch out for scribbled-over "1650" where "6" looks like "5" or "8" or "0".
              * If two temps appear like "1657/1661", put the final/higher value (1661) in measuredTempC and note both in warnings.
            - Timings (24-hour "HH:MM"):
              * Watch for 12-hour shift rollovers: Start "11:34" and Off "1:26" means "13:26". Start "11:37" and Off "01:15" means "13:15".
              * Remarks spellings in this foundry: "mould not Reday" / "Redy" / "HOLD mould not Ready 5:05 to 5:38" -> timeLossMinutes = 33, holdNote = "HOLD mould not Ready 5:05 to 5:38".
              * "Raning Pouer" / "Running Power KAV 150+130 7:45 to 8:52" means running on reduced power: preserve verbatim in holdNote, do NOT add it to timeLossMinutes unless "HOLD" or a delay is explicitly noted.
            - Castings table:
              * Merge multi-line "Sl No." cells cleanly with slashes or commas (e.g. "714/715/716/717/718/719").
              * Keep split quantities like "06+06" verbatim for combined castings ("LB-60/280 + RP-60/270").
              * Ignore trailing "-" in Sl No.

            === EXACT RAW MATERIAL KEY MAPPING ===
            - "Bath" / "Bath - +" / "Bath +" -> put in bathMetalKg (NOT in baseChargeItems!)
            - "RKFL" -> "rkfl"
            - "HN" / "HN scrap" -> "hn"
            - "HK" / "HK scrap" -> "hk"
            - "HU" / "HU scrap" -> "hu"
            - "Ingot 24/18" / "Ingot 24118" / "24/18" -> "ingot2418"
            - "SS310" -> "ss310"
            - "Black SS310" / "B SS310" -> "blackSs310"
            - "SS304" -> "ss304"
            - "SS430" -> "ss430" (base & late)
            - "DIN" -> "din"
            - "DIN Cold" / "DIN Cold Matel" -> "dinColdMatel"
            - "HT scrap" / "HT" -> "htScrap"
            - "HT FR" / "HTFR" -> "htFr"
            - "Turning" / "Turnings" -> "turning"
            - "CrLc" / "CrLC" / "Crlc" / "Cr LC" / cursive "Crle" / "un" -> "crLc" (base & late)
            - "CrHc" / "CrHC" / "Crhc" / "Cr HC" / cursive "cme" / "crHc" -> "crHc" (base & late)
            - "Si" / "FeSi" / "Fe-Si" -> "feSi"
            - "MnLc" / "MnLC" / "Mnlc" -> "mnLc"
            - "MnHc" / "MnHC" / "FeMnHc" / "FeMn Hc" / "Mnhc" -> "feMnHc"
            - "Mix" / "Mix Fr" / "Mix FR" / "mix f" -> "mixFr"
            - "FR" / "Fr" / "HK FR" / "SR" (when used as return scrap on charge sheet) -> "fr"
            - "JFE Ingot" / "JEF Ingot" / "26/04" -> "jefIngot2604"
            - "74/15" -> "alloy7415"
            - "74" -> "alloy74" (base & late)
            - "94/06" / "94-06" / "94106" -> "alloy9406" (base & late)
            - "80/20" / "80-20" / "80120" -> "alloy8020" (base & late)
            - "CI" / "CI Scrap" -> "ci"
            - "C" / "C." / "Carbon" -> "carbon" (base & late)
            - "Nb" / "NB" -> "nb" (base & late)
            - "W" -> "w"
            - "MO" / "Mo" -> "mo"
            - "V" -> "v"
            - "HU FR" / "HUFR" -> "huFr"
            - "MS Former" -> "msFormer"
            - "LB Guide" -> "lbGuide"
            - "MS" / "MS scrap" / "Lal Baba scrap" / "LB scrap" -> "ms"
            - "601" -> "alloy601" (base & late)
            $customSection- Any other unrecognized material (such as "72%" if not listed above) -> use materialKey "unmapped" and preserve the exact handwritten label and kg!

            === GRADE NORMALIZATION ===
            - "JFE-1.4823" / "JFE 1.4823" -> "JFE"
            - "CR34" / "CR 34" -> "CR34"
            - "AS32" / "AS-32" -> "AS32"
            - "DIN" / "DIN 1.4852" -> "DIN"
            - "HT/HU" -> "HT/HU"
            - "HK-NB" -> "HK-NB"
            - Watch handwritten "HN" (often has tight cursive loop resembling "HH" — look at charge: HN uses HN scrap + ~8 CrLc + SS304 + 94/06).
            - Keep standard codes: "HK", "HU", "HN", "HA", "HH", "HT", "HP".

            === CONFIDENCE RATING ===
            For each heat, return:
            - "HIGH": handwriting is crisp, no major scribbles, every number is unambiguous.
            - "CHECK": 1–2 mild ambiguities (tight cursive, overwritten single digit, multiple temps, hold time wording).
            - "VERIFY": heavy scribbles, faint/blurry digits, crossed-out blocks, or uncertain meter reading/weight.
            Put a short plain-English explanation in confidenceReason when confidence is CHECK or VERIFY.
            """.trimIndent()
        )
    }

    private val materialItemSchema = Schema.obj(
        properties = mapOf(
            "materialKey" to Schema.string(description = "Mapped FoundrySchema key or 'unmapped'"),
            "label" to Schema.string(description = "Exact handwritten raw material name"),
            "kg" to Schema.double(description = "Weight in kg"),
        ),
    )

    private val castingItemSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Casting item poured description"),
            "serialNo" to Schema.string(description = "Merged Sl No. values e.g. 714/715/716 or empty if '-'"),
            "qty" to Schema.string(description = "Quantity poured, e.g. '04', '06+06', '24'"),
        ),
    )

    private val heatSchema = Schema.obj(
        properties = mapOf(
            "dateIso" to Schema.string(description = "Normalized ISO date YYYY-MM-DD, e.g. 2026-12-15"),
            "furnace" to Schema.enumeration(
                values = listOf("A", "B", "C", "D", "E"),
                description = "Furnace letter prefix from Heat No",
            ),
            "heatNo" to Schema.string(description = "Corrected full Heat No e.g. B-7594/94 or D-8793/29"),
            "grade" to Schema.string(description = "Normalized alloy grade e.g. HK, HU, HN, HA, CR34, JFE"),
            "bathMetalKg" to Schema.double(description = "Uncrossed Bath / molten heel metal in kg (0 if none)"),
            "baseChargeItems" to Schema.array(
                items = materialItemSchema,
                description = "Active base charge rows (excluding Bath, and using Replacement value if Qty cell was crossed out)",
            ),
            "lateAdditionItems" to Schema.array(
                items = materialItemSchema,
                description = "True late additions only (blank Qty OR uncrossed Qty + addition value)",
            ),
            "paperTotalChargeKg" to Schema.double(description = "Written Total Charge Weight if present, else 0"),
            "measuredTempC" to Schema.double(description = "Tapping temperature in Celsius (0 if blank)"),
            "startTimeHHMM" to Schema.string(description = "Heat Start time in 24h HH:MM, or empty"),
            "offTimeHHMM" to Schema.string(description = "Heat off time in 24h HH:MM, or empty"),
            "finalUnit" to Schema.double(description = "Final electricity meter reading (0 if blank)"),
            "timeLossMinutes" to Schema.integer(description = "Explicit HOLD delay minutes from remarks, 0 if none"),
            "holdNote" to Schema.string(description = "Remarks or hold reason verbatim, empty if blank"),
            "castings" to Schema.array(
                items = castingItemSchema,
                description = "Items Poured rows",
            ),
            "confidence" to Schema.enumeration(
                values = listOf("HIGH", "CHECK", "VERIFY"),
                description = "OCR confidence for this heat based on handwriting clarity and scribbles",
            ),
            "confidenceReason" to Schema.string(description = "Short note describing any ambiguous digit or scribble"),
            "warnings" to Schema.array(
                items = Schema.string(),
                description = "Uncertainties, crossed-out corrections, replacement substitutions, multiple temps",
            ),
        ),
        optionalProperties = listOf(
            "paperTotalChargeKg",
            "measuredTempC",
            "startTimeHHMM",
            "offTimeHHMM",
            "finalUnit",
            "timeLossMinutes",
            "holdNote",
            "confidence",
            "confidenceReason",
            "warnings",
        ),
    )

    private val pageSchema = Schema.obj(
        properties = mapOf(
            "heats" to Schema.array(
                items = heatSchema,
                description = "All non-blank completed heats visible on this page",
            ),
            "pageNotes" to Schema.string(description = "Optional note if page was blurry, rotated, or skipped blank forms"),
        ),
        optionalProperties = listOf("pageNotes"),
    )

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: com.google.firebase.ai.type.Content,
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = pageSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long,
        fallbackTimeoutMs: Long,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }

    suspend fun extractHeatsFromPage(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        fallbackDateIso: String,
        rotationDegrees: Int = 0,
        enhanceContrast: Boolean = true,
        accuracyMode: ScanAccuracyMode = ScanAccuracyMode.STANDARD,
    ): List<ExtractedHeatDraft> {
        val preparedBitmap: Bitmap = withContext(Dispatchers.IO) {
            ImagePreprocessor.prepareForExtraction(
                context = context,
                uri = uri,
                rotationDegrees = rotationDegrees,
                enhanceContrast = enhanceContrast,
            )
        } ?: throw IllegalStateException("Could not read image from device.")

        // Snapshot dynamic columns right at scan time so user custom materials are always included.
        val baseColumns = FoundrySchema.BASE_CHARGE_COLUMNS
        val lateColumns = FoundrySchema.LATE_ADDITION_COLUMNS
        val baseKeys = baseColumns.map { it.key }.toSet()
        val lateKeys = lateColumns.map { it.key }.toSet()
        val promptContent = content {
            image(preparedBitmap)
            text(
                "Extract every filled Heat wise Charge Calculation Register block on this photo. " +
                    "Skip completely blank templates. " +
                    "Pay close attention to struck-through Qty cells (where Addition column is a base replacement, NOT a late addition), " +
                    "corrected Heat Nos written above the box, rewritten Final Readings below the box, " +
                    "and slashes written like '1' (80/20, 94/06, 24/18). " +
                    "Rate your OCR confidence honestly for every heat."
            )
        }

        val systemInstruction = buildSystemPrompt(baseColumns, lateColumns)
        val (primaryLevel, fallbackLevel, primaryTimeout, fallbackTimeout) = when (accuracyMode) {
            ScanAccuracyMode.STANDARD -> Quad(
                ThinkingLevel.LOW,
                ThinkingLevel.MINIMAL,
                STANDARD_PRIMARY_TIMEOUT_MS,
                STANDARD_FALLBACK_TIMEOUT_MS,
            )
            ScanAccuracyMode.DEEP_READ -> Quad(
                ThinkingLevel.MEDIUM,
                ThinkingLevel.LOW,
                DEEP_PRIMARY_TIMEOUT_MS,
                DEEP_FALLBACK_TIMEOUT_MS,
            )
        }

        // gemini-4-hydrogen rejects ThinkingLevel.MINIMAL with HTTP 400; only LOW / MEDIUM / HIGH are used.
        val primaryModel = buildModel("gemini-4-hydrogen", primaryLevel, systemInstruction)
        val fallbackModel = buildModel("gemini-3.5-flash-lite", fallbackLevel, systemInstruction)

        val jsonText = try {
            runWithFallback(
                primary = primaryModel,
                fallback = fallbackModel,
                primaryTimeoutMs = primaryTimeout,
                fallbackTimeoutMs = fallbackTimeout,
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
        } finally {
            if (!preparedBitmap.isRecycled) {
                preparedBitmap.recycle()
            }
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned an empty response for page ${pageIndex + 1}.")
        }

        return parsePageJson(jsonText, pageIndex, fallbackDateIso, baseKeys, lateKeys)
    }

    private fun parsePageJson(
        jsonString: String,
        pageIndex: Int,
        fallbackDateIso: String,
        baseKeys: Set<String>,
        lateKeys: Set<String>,
    ): List<ExtractedHeatDraft> {
        val root = JSONObject(jsonString)
        val heatsArray = root.optJSONArray("heats") ?: JSONArray()
        val result = mutableListOf<ExtractedHeatDraft>()

        for (i in 0 until heatsArray.length()) {
            val obj = heatsArray.optJSONObject(i) ?: continue
            val rawFurnace = obj.optString("furnace", "B").uppercase(Locale.US)
            val furnace = rawFurnace.takeIf { it in FoundrySchema.FURNACES } ?: "B"
            val heatNo = obj.optString("heatNo", "").trim()
            val grade = obj.optString("grade", "").trim().ifBlank { "HK" }
            val dateIso = normalizeDateIso(obj.optString("dateIso", ""), fallbackDateIso)
            val bathKg = obj.optDouble("bathMetalKg", 0.0).takeIf { !it.isNaN() } ?: 0.0
            val paperTotal = obj.optDouble("paperTotalChargeKg", 0.0).takeIf { !it.isNaN() } ?: 0.0
            val tempC = obj.optDouble("measuredTempC", 0.0).takeIf { !it.isNaN() } ?: 0.0
            val finalUnit = obj.optDouble("finalUnit", 0.0).takeIf { !it.isNaN() } ?: 0.0
            val timeLoss = obj.optInt("timeLossMinutes", 0).coerceAtLeast(0)
            val holdNote = obj.optString("holdNote", "").trim()

            val startMin = parseHHMM(obj.optString("startTimeHHMM", ""))
            val rawOffMin = parseHHMM(obj.optString("offTimeHHMM", ""))
            val offMin = ScanValidator.normalizeShiftRollover(startMin, rawOffMin)

            val rawConfidence = obj.optString("confidence", "HIGH").uppercase(Locale.US)
            val modelConfidence = when (rawConfidence) {
                "VERIFY", "LOW" -> ScanConfidence.VERIFY
                "CHECK", "MEDIUM" -> ScanConfidence.CHECK
                else -> ScanConfidence.HIGH
            }
            val confidenceReason = obj.optString("confidenceReason", "").trim()

            val baseMap = linkedMapOf<String, Double>()
            val lateMap = linkedMapOf<String, Double>()
            val unmapped = mutableListOf<ExtractedMaterialEntry>()
            val warnings = mutableListOf<String>()

            if (confidenceReason.isNotBlank() && modelConfidence != ScanConfidence.HIGH) {
                warnings.add(confidenceReason)
            }

            val baseArr = obj.optJSONArray("baseChargeItems") ?: JSONArray()
            for (j in 0 until baseArr.length()) {
                val item = baseArr.optJSONObject(j) ?: continue
                val key = item.optString("materialKey", "unmapped").trim()
                val label = item.optString("label", key).trim()
                val kg = item.optDouble("kg", 0.0).takeIf { !it.isNaN() } ?: 0.0
                if (kg <= 0.0) continue
                when {
                    key in baseKeys -> baseMap[key] = (baseMap[key] ?: 0.0) + kg
                    label.lowercase(Locale.US).contains("bath") -> {
                        warnings.add("Verify Bath metal (${formatCompact(kg)} kg)")
                    }
                    else -> {
                        unmapped.add(ExtractedMaterialEntry(key, label, kg))
                        warnings.add("Unmapped RM: $label (${formatCompact(kg)} kg)")
                    }
                }
            }

            val lateArr = obj.optJSONArray("lateAdditionItems") ?: JSONArray()
            for (j in 0 until lateArr.length()) {
                val item = lateArr.optJSONObject(j) ?: continue
                val key = item.optString("materialKey", "unmapped").trim()
                val label = item.optString("label", key).trim()
                val kg = item.optDouble("kg", 0.0).takeIf { !it.isNaN() } ?: 0.0
                if (kg == 0.0) continue
                when {
                    key in lateKeys && kg > 0.0 -> {
                        lateMap[key] = (lateMap[key] ?: 0.0) + kg
                    }
                    key in baseKeys && kg > 0.0 -> {
                        baseMap[key] = (baseMap[key] ?: 0.0) + kg
                        warnings.add("Late +$label (${formatCompact(kg)} kg) added to base")
                    }
                    kg < 0.0 -> {
                        warnings.add("Reduction noted: $label (${formatCompact(kg)} kg)")
                    }
                    else -> {
                        unmapped.add(ExtractedMaterialEntry(key, "+$label", kg))
                        warnings.add("Unmapped add: $label (${formatCompact(kg)} kg)")
                    }
                }
            }

            val castingsList = mutableListOf<ExtractedCastingEntry>()
            val castArr = obj.optJSONArray("castings") ?: JSONArray()
            for (j in 0 until castArr.length()) {
                val cObj = castArr.optJSONObject(j) ?: continue
                val name = cObj.optString("name", "").trim()
                val serial = cObj.optString("serialNo", "").trim()
                val qty = cObj.optString("qty", "").trim()
                if (name.isNotBlank()) {
                    castingsList.add(ExtractedCastingEntry(name, serial, qty))
                }
            }

            val warnArr = obj.optJSONArray("warnings") ?: JSONArray()
            for (j in 0 until warnArr.length()) {
                val w = warnArr.optString(j, "").trim()
                if (w.isNotBlank() && w !in warnings) {
                    warnings.add(w)
                }
            }

            val hasAnyData = baseMap.isNotEmpty() || lateMap.isNotEmpty() || castingsList.isNotEmpty() ||
                tempC > 0.0 || finalUnit > 0.0
            if (!hasAnyData) continue

            result.add(
                ExtractedHeatDraft(
                    id = "draft_p${pageIndex}_h${i}_${System.nanoTime()}",
                    sourcePageIndex = pageIndex,
                    selected = true,
                    dateIso = dateIso,
                    furnace = furnace,
                    heatNo = heatNo.ifBlank { "$furnace-${i + 1}" },
                    grade = grade,
                    bathMetalKg = bathKg,
                    baseCharge = baseMap,
                    lateAddition = lateMap,
                    unmappedMaterials = unmapped,
                    paperTotalChargeKg = paperTotal,
                    measuredTempC = tempC,
                    startTimeMinutes = startMin,
                    offTimeMinutes = offMin,
                    finalUnit = finalUnit,
                    timeLossMinutes = timeLoss,
                    holdNote = holdNote,
                    castings = castingsList,
                    warnings = warnings,
                    modelConfidence = modelConfidence,
                    confidence = modelConfidence,
                    confidenceReason = confidenceReason,
                )
            )
        }

        return result
    }

    private fun parseHHMM(raw: String): Int {
        val cleaned = raw.trim().replace('.', ':')
        val match = Regex("(\\d{1,2}):(\\d{2})").find(cleaned) ?: return 0
        val h = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return 0
        val m = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: return 0
        return h * 60 + m
    }

    private fun normalizeDateIso(raw: String, fallback: String): String {
        val trimmed = raw.trim()
        if (Regex("\\d{4}-\\d{2}-\\d{2}").matches(trimmed)) return trimmed
        val dmy = Regex("(\\d{1,2})[./-](\\d{1,2})[./-](\\d{2,4})").find(trimmed)
        if (dmy != null) {
            val d = dmy.groupValues[1].toIntOrNull() ?: return fallback
            val m = dmy.groupValues[2].toIntOrNull() ?: return fallback
            var y = dmy.groupValues[3].toIntOrNull() ?: return fallback
            if (y < 100) y += 2000
            if (y in 2000..2100 && m in 1..12 && d in 1..31) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
            }
        }
        return fallback
    }

    private fun formatCompact(v: Double): String =
        if (v == v.roundToInt().toDouble()) v.roundToInt().toString()
        else String.format(Locale.US, "%.1f", v)

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        fun loadThumbnailBitmap(
            context: Context,
            uri: Uri,
            maxEdge: Int = 280,
            rotationDegrees: Int = 0,
        ): Bitmap? = ImagePreprocessor.loadThumbnailBitmap(context, uri, maxEdge, rotationDegrees)

        fun loadPreviewBitmap(
            context: Context,
            uri: Uri,
            rotationDegrees: Int = 0,
        ): Bitmap? = ImagePreprocessor.loadPreviewBitmap(context, uri, rotationDegrees)
    }
}
