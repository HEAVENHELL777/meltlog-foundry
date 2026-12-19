package com.example

import com.example.ai.ExtractedChemistryDraft
import com.example.ai.SpectrometerMatcher
import com.example.data.model.ReferenceDecLateData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpectrometerMatcherTest {

    @Test
    fun parsesBothTableAndLabCertificateHeatNumbers() {
        val tableKey = SpectrometerMatcher.parseHeatKey("B-7600/100")
        assertNotNull(tableKey)
        assertEquals("B", tableKey?.furnace)
        assertEquals("7600", tableKey?.heatNumber)
        assertEquals("100", tableKey?.liningSeq)

        val certKey = SpectrometerMatcher.parseHeatKey("B.7600.II.JFE.F.17.12.026")
        assertNotNull(certKey)
        assertEquals("B", certKey?.furnace)
        assertEquals("7600", certKey?.heatNumber)
        assertEquals(null, certKey?.liningSeq)

        val dCertKey = SpectrometerMatcher.parseHeatKey("D.8806.I.HK.F.17.12.26")
        assertEquals("D", dCertKey?.furnace)
        assertEquals("8806", dCertKey?.heatNumber)
    }

    @Test
    fun normalizesCertificateDatesIncludingThreeDigitYear() {
        assertEquals("2026-12-17", SpectrometerMatcher.normalizeReportDateIso("B.7600.II.JFE.F.17.12.026"))
        assertEquals("2026-12-18", SpectrometerMatcher.normalizeReportDateIso("18-Dec-26 1:38 AM"))
        assertEquals("2026-12-17", SpectrometerMatcher.normalizeReportDateIso("17.12.2026"))
    }

    @Test
    fun matchesLabCertificateToDec17HeatRecord() {
        val heats = ReferenceDecLateData.heats17("u")
        val draft = ExtractedChemistryDraft(
            id = "d1",
            sourceIndex = 0,
            rawHeatNo = "B.7600.II.JFE.F.17.12.026",
            grade = "JFE",
            dateIso = "2026-12-17",
            sampleType = "FINAL",
            checkedBy = "KIRAN",
            chemistry = mapOf(
                "c" to 0.350, "si" to 1.33, "mn" to 0.867, "cr" to 26.1,
                "ni" to 4.03, "nb" to 0.081, "s" to 0.00807, "p" to 0.025,
                "mo" to 0.174, "v" to 0.0655, "w" to 0.0605,
            ),
        )
        val matched = SpectrometerMatcher.matchAndValidate(draft, heats)
        assertEquals("h17_01", matched.matchedHeatId)
        assertEquals("B-7600/100", matched.matchedHeatNo)
        assertTrue(matched.selected)
        assertTrue(matched.existingHasChemistry)
    }

    @Test
    fun allTenDec17HeatsHaveCompleteChemistryPopulated() {
        val heats = ReferenceDecLateData.heats17("u")
        assertEquals(10, heats.size)
        heats.forEach { h ->
            assertEquals("Expected 11 elements for ${h.heatNo}", 11, h.chemistry.size)
            assertTrue("Expected positive Cr for ${h.heatNo}", (h.chemistry["cr"] ?: 0.0) > 10.0)
        }
        assertEquals(0.350, heats.first().chemistry["c"] ?: 0.0, 0.0001)
        assertEquals(0.513, heats.last().chemistry["nb"] ?: 0.0, 0.0001)
    }

    @Test
    fun mergeChemistryPreservesUnreportedElements() {
        val existing = mapOf("c" to 0.350, "nb" to 0.081, "w" to 0.061)
        val incoming = mapOf("c" to 0.352, "cr" to 26.10)
        val merged = SpectrometerMatcher.mergeChemistry(existing, incoming)
        assertEquals(0.352, merged["c"] ?: 0.0, 0.0001)
        assertEquals(26.10, merged["cr"] ?: 0.0, 0.0001)
        assertEquals(0.081, merged["nb"] ?: 0.0, 0.0001)
        assertEquals(0.061, merged["w"] ?: 0.0, 0.0001)
    }
}
