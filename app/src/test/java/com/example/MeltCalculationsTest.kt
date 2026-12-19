package com.example

import com.example.data.model.MeltCalculations
import com.example.data.model.ReferenceArchiveData
import com.example.data.model.SampleLogsheetData
import org.junit.Assert.assertEquals
import org.junit.Test

class MeltCalculationsTest {

    @Test
    fun sampleLogsheetMatchesFormFMfg001Totals() {
        val sheet = SampleLogsheetData.sampleLogsheet("test_user")
        val heats = SampleLogsheetData.sampleHeats("test_user")
        val summary = MeltCalculations.summarizeDay(sheet, heats)

        assertEquals(12, summary.heatCount)
        assertEquals(170.0, summary.totalBathMetalKg, 0.1)
        assertEquals(6316.0, summary.totalChargeKg, 0.6)
        assertEquals(4508.0, summary.totalUnits, 0.1)
        assertEquals(0.714, summary.combinedUnitsPerKg, 0.002)
        assertEquals(333, summary.totalTimeLossMinutes)
        assertEquals(1202, summary.totalDurationMinutes)
        assertEquals(82934.0, summary.cumulativeMeltingKg, 0.6)

        assertEquals(1545.0, summary.furnaceB.totalUnits, 0.1)
        assertEquals(0.789, summary.furnaceB.unitsPerKg, 0.002)
        assertEquals(2963.0, summary.furnaceD.totalUnits, 0.1)
        assertEquals(0.680, summary.furnaceD.unitsPerKg, 0.002)
    }

    @Test
    fun dec17LogsheetMatchesPdfTotals() {
        val sheet = com.example.data.model.ReferenceDecLateData.logsheet17("test_user")
        val heats = com.example.data.model.ReferenceDecLateData.heats17("test_user")
        val summary = MeltCalculations.summarizeDay(sheet, heats)

        assertEquals(10, summary.heatCount)
        assertEquals(235.0, summary.totalBathMetalKg, 0.1)
        assertEquals(5633.2, summary.totalChargeKg, 0.2)
        assertEquals(3999.0, summary.totalUnits, 0.1)
        assertEquals(0.710, summary.combinedUnitsPerKg, 0.002)
        assertEquals(0, summary.totalTimeLossMinutes)
        assertEquals(1334, summary.totalDurationMinutes)
        assertEquals(88567.2, summary.cumulativeMeltingKg, 0.2)

        assertEquals(1262.0, summary.furnaceB.totalUnits, 0.1)
        assertEquals(0.736, summary.furnaceB.unitsPerKg, 0.002)
        assertEquals(2737.0, summary.furnaceD.totalUnits, 0.1)
        assertEquals(0.699, summary.furnaceD.unitsPerKg, 0.002)
    }

    @Test
    fun dec15LogsheetMatchesPdfTotals() {
        val sheet = ReferenceArchiveData.logsheet15("test_user")
        val heats = ReferenceArchiveData.heats15("test_user")
        val summary = MeltCalculations.summarizeDay(sheet, heats)

        assertEquals(13, summary.heatCount)
        assertEquals(340.0, summary.totalBathMetalKg, 0.1)
        assertEquals(6435.5, summary.totalChargeKg, 0.6)
        assertEquals(4735.0, summary.totalUnits, 0.1)
        assertEquals(0.736, summary.combinedUnitsPerKg, 0.002)
        assertEquals(313, summary.totalTimeLossMinutes)
        assertEquals(76617.5, summary.cumulativeMeltingKg, 0.6)

        assertEquals(1562.0, summary.furnaceB.totalUnits, 0.1)
        assertEquals(0.817, summary.furnaceB.unitsPerKg, 0.002)
        assertEquals(3173.0, summary.furnaceD.totalUnits, 0.1)
        assertEquals(0.701, summary.furnaceD.unitsPerKg, 0.002)
        assertEquals(520.0, summary.baseTotals["turning"] ?: 0.0, 0.1)
        assertEquals(940.0, summary.baseTotals["ms"] ?: 0.0, 0.1)
    }

    @Test
    fun dec14LogsheetMatchesPdfTotals() {
        val sheet = ReferenceArchiveData.logsheet14("test_user")
        val heats = ReferenceArchiveData.heats14("test_user")
        val summary = MeltCalculations.summarizeDay(sheet, heats)

        assertEquals(11, summary.heatCount)
        assertEquals(720.0, summary.totalBathMetalKg, 0.1)
        assertEquals(7420.2, summary.totalChargeKg, 0.6)
        assertEquals(5717.0, summary.totalUnits, 0.1)
        assertEquals(0.770, summary.combinedUnitsPerKg, 0.002)
        assertEquals(154, summary.totalTimeLossMinutes)
        assertEquals(70182.2, summary.cumulativeMeltingKg, 0.6)

        assertEquals(1577.0, summary.furnaceB.totalUnits, 0.1)
        assertEquals(0.783, summary.furnaceB.unitsPerKg, 0.002)
        assertEquals(4140.0, summary.furnaceD.totalUnits, 0.1)
        assertEquals(0.766, summary.furnaceD.unitsPerKg, 0.002)
        assertEquals(600.0, summary.baseTotals["ms"] ?: 0.0, 0.1)
        assertEquals(183.0, summary.baseTotals["crLc"] ?: 0.0, 0.1)
    }

    @Test
    fun allElevenNewDecemberLogsheetsMatchPdfTotals() {
        data class Expect(
            val label: String,
            val sheet: com.example.data.model.Logsheet,
            val heats: List<com.example.data.model.HeatRecord>,
            val heatCount: Int,
            val bathKg: Double,
            val chargeKg: Double,
            val units: Double,
            val upk: Double,
            val cumulKg: Double,
            val f1: String,
            val f1Units: Double,
            val f1Upk: Double,
            val f2: String? = null,
            val f2Units: Double = 0.0,
            val f2Upk: Double = 0.0,
            val expectedLoss: Int? = null,
        )

        val cases = listOf(
            Expect("01.12", com.example.data.model.ReferenceDecEarlyData.logsheet01("u"), com.example.data.model.ReferenceDecEarlyData.heats01("u"),
                8, 990.0, 4467.0, 3048.0, 0.682, 4467.0, "D", 3048.0, 0.682, expectedLoss = 222),
            Expect("02.12", com.example.data.model.ReferenceDecEarlyData.logsheet02("u"), com.example.data.model.ReferenceDecEarlyData.heats02("u"),
                13, 180.0, 6723.1, 4691.0, 0.698, 11190.1, "B", 1614.0, 0.765, "D", 3077.0, 0.667, expectedLoss = 338),
            Expect("03.12", com.example.data.model.ReferenceDecEarlyData.logsheet03("u"), com.example.data.model.ReferenceDecEarlyData.heats03("u"),
                12, 600.0, 5840.2, 4052.0, 0.694, 17032.2, "B", 1447.0, 0.735, "D", 2605.0, 0.673, expectedLoss = 338),
            // PDF 05.12 B KWH/Ton cell displays 0.782; true row sum 1496 / 1865.5 kg = 0.802
            Expect("05.12", com.example.data.model.ReferenceDecEarlyData.logsheet05("u"), com.example.data.model.ReferenceDecEarlyData.heats05("u"),
                11, 570.0, 4939.0, 3638.0, 0.737, 21971.0, "B", 1496.0, 0.802, "D", 2142.0, 0.697),
            Expect("06.12", com.example.data.model.ReferenceDecMidData.logsheet06("u"), com.example.data.model.ReferenceDecMidData.heats06("u"),
                12, 340.0, 4427.0, 3298.0, 0.745, 26398.0, "B", 2287.0, 0.737, "C", 1011.0, 0.764, expectedLoss = 315),
            Expect("07.12", com.example.data.model.ReferenceDecMidData.logsheet07("u"), com.example.data.model.ReferenceDecMidData.heats07("u"),
                14, 530.0, 7068.0, 4859.0, 0.687, 33466.0, "B", 1262.0, 0.749, "D", 3597.0, 0.668, expectedLoss = 296),
            Expect("08.12", com.example.data.model.ReferenceDecMidData.logsheet08("u"), com.example.data.model.ReferenceDecMidData.heats08("u"),
                12, 630.0, 5873.0, 4079.0, 0.695, 39339.0, "B", 1190.0, 0.747, "D", 2889.0, 0.675, expectedLoss = 265),
            Expect("09.12", com.example.data.model.ReferenceDecMidData.logsheet09("u"), com.example.data.model.ReferenceDecMidData.heats09("u"),
                6, 190.0, 2894.0, 2029.0, 0.701, 42233.0, "B", 1069.0, 0.798, "D", 960.0, 0.618, expectedLoss = 107),
            // PDF 10.12 E-0002/02 Excel formula omitted 5 kg late Nb (true ingredient sum = 5811.0 kg vs 5806)
            Expect("10.12", com.example.data.model.ReferenceDecLateData.logsheet10("u"), com.example.data.model.ReferenceDecLateData.heats10("u"),
                8, 140.0, 5811.0, 4672.0, 0.804, 48044.0, "B", 1208.0, 0.746, "E", 3464.0, 0.826, expectedLoss = 600),
            // PDF 12.12 B-7379/79 left 32m gap (15:58 to 16:30) blank in time-loss cell (true sum = 171m vs 139m)
            Expect("12.12", com.example.data.model.ReferenceDecLateData.logsheet12("u"), com.example.data.model.ReferenceDecLateData.heats12("u"),
                15, 470.0, 7407.0, 5491.0, 0.741, 55446.0, "B", 1215.0, 0.751, "D", 4276.0, 0.739, expectedLoss = 171),
            // PDF 13.12 Bath Metal Total cell omitted D-8782/18's 10 kg (true sum = 490 vs 480)
            Expect("13.12", com.example.data.model.ReferenceDecLateData.logsheet13("u"), com.example.data.model.ReferenceDecLateData.heats13("u"),
                15, 490.0, 7316.0, 5079.0, 0.694, 62762.0, "B", 1519.0, 0.748, "D", 3560.0, 0.674, expectedLoss = 192),
        )

        val mismatches = mutableListOf<String>()
        cases.forEach { c ->
            val s = MeltCalculations.summarizeDay(c.sheet, c.heats)
            fun chk(field: String, exp: Double, act: Double, tol: Double) {
                if (kotlin.math.abs(exp - act) > tol) mismatches.add("${c.label} $field: exp=$exp act=$act")
            }
            fun chkInt(field: String, exp: Int, act: Int) {
                if (exp != act) mismatches.add("${c.label} $field: exp=$exp act=$act")
            }
            chkInt("heatCount", c.heatCount, s.heatCount)
            chk("bathKg", c.bathKg, s.totalBathMetalKg, 0.5)
            chk("chargeKg", c.chargeKg, s.totalChargeKg, 0.6)
            chk("units", c.units, s.totalUnits, 0.5)
            chk("upk", c.upk, s.combinedUnitsPerKg, 0.002)
            chk("cumulKg", c.cumulKg, s.cumulativeMeltingKg, 0.6)
            val s1 = s.furnaceSummaryFor(c.f1)
            chk("${c.f1}.units", c.f1Units, s1.totalUnits, 0.5)
            chk("${c.f1}.upk", c.f1Upk, s1.unitsPerKg, 0.002)
            if (c.f2 != null) {
                val s2 = s.furnaceSummaryFor(c.f2)
                chk("${c.f2}.units", c.f2Units, s2.totalUnits, 0.5)
                chk("${c.f2}.upk", c.f2Upk, s2.unitsPerKg, 0.002)
            }
            if (c.expectedLoss != null) {
                chkInt("timeLoss", c.expectedLoss, s.totalTimeLossMinutes)
            }
        }
        assertEquals("Mismatches found:\n${mismatches.joinToString("\n")}", emptyList<String>(), mismatches)
    }

    @Test
    fun allNineteenNovemberLogsheetsMatchPdfTotals() {
        data class Expect(
            val label: String,
            val sheet: com.example.data.model.Logsheet,
            val heats: List<com.example.data.model.HeatRecord>,
            val heatCount: Int,
            val bathKg: Double,
            val chargeKg: Double,
            val units: Double,
            val upk: Double,
            val cumulKg: Double,
            val f1: String,
            val f1Units: Double,
            val f1Upk: Double,
            val f2: String? = null,
            val f2Units: Double = 0.0,
            val f2Upk: Double = 0.0,
            val expectedLoss: Int? = null,
        )

        val cases = listOf(
            Expect("01.11", com.example.data.model.ReferenceNovEarlyData.logsheet01("u"), com.example.data.model.ReferenceNovEarlyData.heats01("u"),
                9, 50.0, 4020.0, 3000.0, 0.746, 4020.0, "B", 1250.0, 0.766, "C", 1750.0, 0.733, expectedLoss = 508),
            Expect("02.11", com.example.data.model.ReferenceNovEarlyData.logsheet02("u"), com.example.data.model.ReferenceNovEarlyData.heats02("u"),
                12, 580.0, 4403.0, 3255.0, 0.739, 8423.0, "B", 1036.0, 0.769, "C", 2219.0, 0.726, expectedLoss = 304),
            // PDF 03.11 Bath Total cell says 1730 (true sum 1660), TimeLoss cell says 368 (true sum 230),
            // and row 3 (B-7272/103) printed 373 vs true row sum 399.5 (day total 6943.0 vs 6914).
            Expect("03.11", com.example.data.model.ReferenceNovEarlyData.logsheet03("u"), com.example.data.model.ReferenceNovEarlyData.heats03("u"),
                22, 1660.0, 6943.0, 4601.0, 0.663, 15366.0, "B", 1938.0, 0.711, "C", 2663.0, 0.632, expectedLoss = 230),
            // PDF 04.11 Bath Total cell says 820 (omitted one 50 kg row; true sum = 870).
            Expect("04.11", com.example.data.model.ReferenceNovEarlyData.logsheet04("u"), com.example.data.model.ReferenceNovEarlyData.heats04("u"),
                16, 870.0, 5781.0, 3989.0, 0.690, 21118.0, "B", 1332.0, 0.688, "C", 2657.0, 0.691, expectedLoss = 230),
            // PDF 05.11 Bath Total cell says 130 (omitted B's two 150 kg rows; true sum = 430);
            // rounding across .5 rows gives 6379.0 vs printed 6378.
            Expect("05.11", com.example.data.model.ReferenceNovEarlyData.logsheet05("u"), com.example.data.model.ReferenceNovEarlyData.heats05("u"),
                15, 430.0, 6379.0, 4602.0, 0.722, 27497.0, "B", 1625.0, 0.779, "C", 2977.0, 0.694, expectedLoss = 326),
            Expect("15.11", com.example.data.model.ReferenceNovMidData.logsheet15("u"), com.example.data.model.ReferenceNovMidData.heats15("u"),
                6, 370.0, 1975.0, 1471.0, 0.745, 29471.0, "B", 1471.0, 0.745, expectedLoss = 23),
            // PDF 16.11 Bath Total cell says 40 (omitted one 10 kg row; true sum = 50).
            Expect("16.11", com.example.data.model.ReferenceNovMidData.logsheet16("u"), com.example.data.model.ReferenceNovMidData.heats16("u"),
                12, 50.0, 5459.0, 3910.0, 0.716, 34930.0, "B", 1259.0, 0.764, "C", 2651.0, 0.696, expectedLoss = 211),
            Expect("17.11", com.example.data.model.ReferenceNovMidData.logsheet17("u"), com.example.data.model.ReferenceNovMidData.heats17("u"),
                12, 800.0, 5710.0, 4456.0, 0.780, 40640.0, "B", 968.0, 0.771, "D", 3488.0, 0.783, expectedLoss = 251),
            // PDF 18.11 Bath Total cell says 750 (true row sum 340); row 8 (A-2438/34) Excel formula
            // included 90 kg Bath in Total Charge (true ingredient sum 6069.6 vs 6164).
            Expect("18.11", com.example.data.model.ReferenceNovMidData.logsheet18("u"), com.example.data.model.ReferenceNovMidData.heats18("u"),
                15, 340.0, 6069.6, 4503.0, 0.742, 46709.6, "A", 1271.0, 0.762, "D", 3232.0, 0.734, expectedLoss = 277),
            // PDF 19.11 Bath Total cell says 560 (true row sum 270); Excel charge cells differ by +11.9 kg total.
            Expect("19.11", com.example.data.model.ReferenceNovMidData.logsheet19("u"), com.example.data.model.ReferenceNovMidData.heats19("u"),
                16, 270.0, 5612.1, 4136.0, 0.737, 52416.1, "A", 1822.0, 0.747, "D", 2314.0, 0.729, expectedLoss = 704),
            // PDF 21.11 Bath Total cell says 480 (true row sum 470); row 10 (D-8667/28) Excel included 10 kg Bath (6501.4 vs 6515).
            Expect("21.11", com.example.data.model.ReferenceNovMidData.logsheet21("u"), com.example.data.model.ReferenceNovMidData.heats21("u"),
                13, 470.0, 6501.4, 4897.0, 0.753, 58929.4, "B", 1920.0, 0.906, "D", 2977.0, 0.679, expectedLoss = 247),
            // PDF 22.11 Bath Total cell says 480 (omitted row 12's 100 kg; true sum = 580); charge sum 5746.7 vs 5744.
            Expect("22.11", com.example.data.model.ReferenceNovLateData.logsheet22("u"), com.example.data.model.ReferenceNovLateData.heats22("u"),
                12, 580.0, 5746.7, 4384.0, 0.763, 70433.7, "B", 1640.0, 0.782, "D", 2744.0, 0.753, expectedLoss = 300),
            Expect("23.11", com.example.data.model.ReferenceNovLateData.logsheet23("u"), com.example.data.model.ReferenceNovLateData.heats23("u"),
                8, 230.0, 4050.0, 3191.0, 0.788, 74481.0, "B", 1175.0, 0.831, "D", 2016.0, 0.765, expectedLoss = 468),
            Expect("24.11", com.example.data.model.ReferenceNovLateData.logsheet24("u"), com.example.data.model.ReferenceNovLateData.heats24("u"),
                8, 60.0, 4124.0, 3090.0, 0.749, 78605.0, "B", 1325.0, 0.798, "D", 1765.0, 0.716, expectedLoss = 373),
            Expect("25.11", com.example.data.model.ReferenceNovLateData.logsheet25("u"), com.example.data.model.ReferenceNovLateData.heats25("u"),
                10, 220.0, 5844.0, 4397.0, 0.752, 84449.0, "B", 1430.0, 0.783, "D", 2967.0, 0.739, expectedLoss = 346),
            Expect("26.11", com.example.data.model.ReferenceNovLateData.logsheet26("u"), com.example.data.model.ReferenceNovLateData.heats26("u"),
                7, 460.0, 4080.0, 2826.0, 0.693, 88529.0, "D", 2826.0, 0.693, expectedLoss = 265),
            // PDF 28.11 row 2 (B-7325/25) printed 401 vs true row sum 393.5 (day total 5690.0 vs 5697).
            Expect("28.11", com.example.data.model.ReferenceNovLateData.logsheet28("u"), com.example.data.model.ReferenceNovLateData.heats28("u"),
                10, 320.0, 5690.0, 4124.0, 0.725, 94219.0, "B", 1057.0, 0.797, "D", 3067.0, 0.703, expectedLoss = 429),
            // PDF 29.11 row 7 (C-5568/90) included 20 kg Bath (398 vs 378) and row 10 printed 356 vs 341.5 (day total 5084.6 vs 5119).
            Expect("29.11", com.example.data.model.ReferenceNovLateData.logsheet29("u"), com.example.data.model.ReferenceNovLateData.heats29("u"),
                13, 700.0, 5084.6, 3892.0, 0.765, 99310.6, "A", 1415.0, 0.797, "C", 2477.0, 0.749, expectedLoss = 349),
            // PDF 30.11 row 1 (B-7331/31) Total Charge printed 428, omitting FR=200 (true sum 627.5; day total 7008.9 vs 6810).
            Expect("30.11", com.example.data.model.ReferenceNovLateData.logsheet30("u"), com.example.data.model.ReferenceNovLateData.heats30("u"),
                12, 220.0, 7008.9, 4743.0, 0.677, 106353.9, "B", 1189.0, 0.659, "D", 3554.0, 0.683, expectedLoss = 117),
        )

        val mismatches = mutableListOf<String>()
        cases.forEach { c ->
            val s = MeltCalculations.summarizeDay(c.sheet, c.heats)
            fun chk(field: String, exp: Double, act: Double, tol: Double) {
                if (kotlin.math.abs(exp - act) > tol) mismatches.add("${c.label} $field: exp=$exp act=$act")
            }
            fun chkInt(field: String, exp: Int, act: Int) {
                if (exp != act) mismatches.add("${c.label} $field: exp=$exp act=$act")
            }
            chkInt("heatCount", c.heatCount, s.heatCount)
            chk("bathKg", c.bathKg, s.totalBathMetalKg, 0.5)
            chk("chargeKg", c.chargeKg, s.totalChargeKg, 0.6)
            chk("units", c.units, s.totalUnits, 0.5)
            chk("upk", c.upk, s.combinedUnitsPerKg, 0.002)
            chk("cumulKg", c.cumulKg, s.cumulativeMeltingKg, 0.6)
            val s1 = s.furnaceSummaryFor(c.f1)
            chk("${c.f1}.units", c.f1Units, s1.totalUnits, 0.5)
            chk("${c.f1}.upk", c.f1Upk, s1.unitsPerKg, 0.002)
            if (c.f2 != null) {
                val s2 = s.furnaceSummaryFor(c.f2)
                chk("${c.f2}.units", c.f2Units, s2.totalUnits, 0.5)
                chk("${c.f2}.upk", c.f2Upk, s2.unitsPerKg, 0.002)
            }
            if (c.expectedLoss != null) {
                chkInt("timeLoss", c.expectedLoss, s.totalTimeLossMinutes)
            }
        }
        assertEquals("Mismatches found:\n${mismatches.joinToString("\n")}", emptyList<String>(), mismatches)
    }

    @Test
    fun allFifteenDecemberDaysGrandTotalAndFurnaceCoverage() {
        val days = ReferenceArchiveData.allReferenceDays("u").filter { it.first.date.startsWith("2026-12") }
        assertEquals(15, days.size)
        val allHeats = days.flatMap { it.second }
        val totalCharge = allHeats.sumOf { it.totalChargeKg }
        val totalUnits = allHeats.sumOf { it.unitDiff }
        val furnaces = allHeats.map { it.furnace }.toSet()

        assertEquals(172, allHeats.size)
        assertEquals(88568.7, totalCharge, 2.0)
        assertEquals(63895.0, totalUnits, 1.0)
        assertEquals(0.721, totalUnits / totalCharge, 0.002)
        assertEquals(setOf("B", "C", "D", "E"), furnaces)
    }

    @Test
    fun allThirtyFourDaysGrandTotalAndAllFiveFurnaces() {
        val days = ReferenceArchiveData.allReferenceDays("u")
        assertEquals(34, days.size)
        val allHeats = days.flatMap { it.second }
        val totalCharge = allHeats.sumOf { it.totalChargeKg }
        val totalUnits = allHeats.sumOf { it.unitDiff }
        val furnaces = allHeats.map { it.furnace }.toSet()

        assertEquals(400, allHeats.size)
        assertEquals(189047.75, totalCharge, 2.0)
        assertEquals(137362.0, totalUnits, 1.0)
        assertEquals(0.727, totalUnits / totalCharge, 0.002)
        assertEquals(setOf("A", "B", "C", "D", "E"), furnaces)
    }

    @Test
    fun productionTrendAggregatorGroupsDailyMonthlyYearlyCorrectly() {
        val days = ReferenceArchiveData.allReferenceDays("u")
        val sheets = days.map { it.first }
        val heatsBySheet = days.associate { it.first.id to it.second }

        val daily = com.example.data.model.ProductionTrendAggregator.aggregate(
            logsheets = sheets,
            heatsBySheet = heatsBySheet,
            period = com.example.data.model.TrendPeriod.DAILY,
            metric = com.example.data.model.TrendMetric.TOTAL_CHARGE,
        )
        assertEquals(34, daily.buckets.size)
        assertEquals(400, daily.totalHeats)
        assertEquals(189047.75, daily.headlineValue, 2.0)

        val monthly = com.example.data.model.ProductionTrendAggregator.aggregate(
            logsheets = sheets,
            heatsBySheet = heatsBySheet,
            period = com.example.data.model.TrendPeriod.MONTHLY,
            metric = com.example.data.model.TrendMetric.TOTAL_UNITS,
        )
        assertEquals(2, monthly.buckets.size)
        assertEquals("Nov 2026", monthly.buckets[0].fullLabel)
        assertEquals("Dec 2026", monthly.buckets[1].fullLabel)
        assertEquals(73467.0, monthly.buckets[0].totalUnits, 1.0)
        assertEquals(63895.0, monthly.buckets[1].totalUnits, 1.0)
        assertEquals(137362.0, monthly.headlineValue, 1.0)

        val yearly = com.example.data.model.ProductionTrendAggregator.aggregate(
            logsheets = sheets,
            heatsBySheet = heatsBySheet,
            period = com.example.data.model.TrendPeriod.YEARLY,
            metric = com.example.data.model.TrendMetric.KWH_PER_TON,
        )
        assertEquals(1, yearly.buckets.size)
        assertEquals("2026", yearly.buckets.first().key)
        assertEquals(0.727, yearly.headlineValue, 0.002)

        val furnaceBOnly = com.example.data.model.ProductionTrendAggregator.aggregate(
            logsheets = sheets,
            heatsBySheet = heatsBySheet,
            period = com.example.data.model.TrendPeriod.YEARLY,
            metric = com.example.data.model.TrendMetric.HEAT_COUNT,
            furnaceFilter = "B",
        )
        val expectedBHeats = days.flatMap { it.second }.count { it.furnace == "B" }
        assertEquals(expectedBHeats, furnaceBOnly.totalHeats)
    }
}
