package com.example

import com.example.ai.ExtractedHeatDraft
import com.example.ai.ScanConfidence
import com.example.ai.ScanValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanValidatorTest {

    private fun draft(
        id: String,
        page: Int = 0,
        dateIso: String = "2026-12-15",
        furnace: String = "D",
        heatNo: String,
        charge: Map<String, Double> = mapOf("hk" to 280.0, "ingot2418" to 115.0, "fr" to 130.0),
        tempC: Double = 1650.0,
        startMin: Int = 560,
        offMin: Int = 688,
        finalUnit: Double = 0.0,
        paperTotal: Double = 0.0,
    ) = ExtractedHeatDraft(
        id = id,
        sourcePageIndex = page,
        selected = true,
        dateIso = dateIso,
        furnace = furnace,
        heatNo = heatNo,
        grade = "HK",
        bathMetalKg = 0.0,
        baseCharge = charge,
        lateAddition = emptyMap(),
        unmappedMaterials = emptyList(),
        paperTotalChargeKg = paperTotal,
        measuredTempC = tempC,
        startTimeMinutes = startMin,
        offTimeMinutes = offMin,
        finalUnit = finalUnit,
        timeLossMinutes = 0,
        holdNote = "",
        castings = emptyList(),
        warnings = emptyList(),
    )

    @Test
    fun catchesNonMonotonicMeterReadingMisread() {
        // Real photo quirk: D-8791/27 5093894 easily misread as 5096894 before D-8792/28 (5094318).
        val d1 = draft("1", heatNo = "D-8791/27", finalUnit = 5096894.0)
        val d2 = draft("2", heatNo = "D-8792/28", finalUnit = 5094318.0)

        val validated = ScanValidator.validateBatch(listOf(d1, d2))

        assertEquals(ScanConfidence.VERIFY, validated[0].confidence)
        assertEquals(ScanConfidence.VERIFY, validated[1].confidence)
        assertTrue(validated[0].warnings.any { it.contains("verify digits") })
        assertTrue(validated[1].warnings.any { it.contains("verify digits") })

        // After user fixes 5096894 -> 5093894 and re-validates, warnings clear and Δ kWh computes!
        val fixed = ScanValidator.validateBatch(listOf(validated[0].copy(finalUnit = 5093894.0), validated[1]))
        assertEquals(ScanConfidence.HIGH, fixed[0].confidence)
        assertEquals(ScanConfidence.HIGH, fixed[1].confidence)
        assertEquals(424.0, fixed[1].estimatedUnitDiff, 0.01)
        assertTrue(fixed[1].estimatedUnitsPerKg > 0.7 && fixed[1].estimatedUnitsPerKg < 0.9)
    }

    @Test
    fun flagsAndAutoDeselectsDuplicateHeatAcrossPages() {
        val first = draft("1", page = 0, heatNo = "B-7591/91", finalUnit = 813321.0)
        val duplicate = draft("2", page = 1, heatNo = "B 7591/91", finalUnit = 813321.0)

        val validated = ScanValidator.validateBatch(listOf(first, duplicate))

        assertTrue(validated[0].selected)
        assertFalse(validated[0].isDuplicate)
        assertFalse(validated[1].selected)
        assertTrue(validated[1].isDuplicate)
        assertEquals(ScanConfidence.VERIFY, validated[1].confidence)
    }

    @Test
    fun flagsUnusualTemperatureAndSheetTotalDiff() {
        val badTemp = draft("1", heatNo = "B-7590/90", furnace = "B", charge = mapOf("hk" to 200.0, "fr" to 150.0), tempC = 1050.0, paperTotal = 399.0)
        val validated = ScanValidator.validateBatch(listOf(badTemp))

        assertEquals(ScanConfidence.VERIFY, validated[0].confidence)
        assertTrue(validated[0].warnings.any { it.contains("Check temp") })
        assertTrue(validated[0].warnings.any { it.contains("Diff vs sheet total") })
    }

    @Test
    fun normalizesMorningAndAfternoonShiftRollovers() {
        // 11:34 -> 1:26 => 13:26 (806)
        assertEquals(13 * 60 + 26, ScanValidator.normalizeShiftRollover(11 * 60 + 34, 1 * 60 + 26))
        // 15:00 -> 4:47 => 16:47 (1007)
        assertEquals(16 * 60 + 47, ScanValidator.normalizeShiftRollover(15 * 60, 4 * 60 + 47))
        // 09:20 -> 11:28 stays 11:28 (688)
        assertEquals(11 * 60 + 28, ScanValidator.normalizeShiftRollover(9 * 60 + 20, 11 * 60 + 28))
    }
}
