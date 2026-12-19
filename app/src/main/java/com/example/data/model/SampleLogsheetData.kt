package com.example.data.model

/**
 * Exact production record digitized from the user's attached daily melting logsheet
 * Form F-MFG-001, Rev. 1 (Date: 16.12.2026, Lining Heat: B-20/99 & D-87/41).
 */
object SampleLogsheetData {
    const val SAMPLE_LOGSHEET_ID = "2026-12-16"

    fun sampleLogsheet(userId: String): Logsheet = Logsheet(
        id = SAMPLE_LOGSHEET_ID,
        userId = userId,
        date = "2026-12-16",
        formCode = "F-MFG-001, Rev. 1",
        liningHeatB = "B-20/99",
        liningHeatD = "D-87/41",
        // 82934.0 cumulative shown on sheet minus today's 6316.0 kg charge
        priorCumulativeKg = 76618.0,
        preparedBy = "PRATIK PATIL",
        checkedBy = "",
        approvedBy = "",
        notes = "Reference logsheet digitized from F-MFG-001, Rev. 1 (16.12.2026).",
    )

    private fun heat(
        id: String,
        userId: String,
        srNo: Int,
        furnace: String,
        grade: String,
        heatNo: String,
        bathMetalKg: Double,
        measuredTempC: Double,
        base: Map<String, Double>,
        late: Map<String, Double>,
        initH: Int,
        initM: Int,
        finalH: Int,
        finalM: Int,
        initUnit: Double,
        finalUnit: Double,
        timeLoss: Int,
        castings: List<CastingItem>,
        chem: Map<String, Double>,
    ): HeatRecord {
        val total = MeltCalculations.computeTotalCharge(base, late)
        val iMin = initH * 60 + initM
        val fMin = finalH * 60 + finalM
        val dur = MeltCalculations.computeDurationMinutes(iMin, fMin)
        val kgHr = MeltCalculations.computeKgPerHr(total, dur)
        val diff = MeltCalculations.computeUnitDiff(initUnit, finalUnit)
        val upk = MeltCalculations.computeUnitsPerKg(diff, total)
        return HeatRecord(
            id = id,
            userId = userId,
            logsheetId = SAMPLE_LOGSHEET_ID,
            srNo = srNo,
            furnace = furnace,
            grade = grade,
            heatNo = heatNo,
            bathMetalKg = bathMetalKg,
            measuredTempC = measuredTempC,
            baseCharge = base,
            lateAddition = late,
            totalChargeKg = total,
            initialTimeMinutes = iMin,
            finalTimeMinutes = fMin,
            durationMinutes = dur,
            kgPerHr = kgHr,
            initialUnit = initUnit,
            finalUnit = finalUnit,
            unitDiff = diff,
            unitsPerKg = upk,
            timeLossMinutes = timeLoss,
            holdNote = "",
            castings = castings,
            chemistry = chem,
        )
    }

    fun sampleHeats(userId: String): List<HeatRecord> = listOf(
        heat(
            id = "heat_01", userId = userId, srNo = 1, furnace = "B", grade = "HK", heatNo = "B-7595/95",
            bathMetalKg = 0.0, measuredTempC = 1650.0,
            base = mapOf("hk" to 140.0, "ingot2418" to 115.0, "crLc" to 6.0, "feSi" to 3.0, "feMnHc" to 2.0, "mixFr" to 20.0, "fr" to 110.0, "alloy8020" to 4.0),
            late = mapOf("alloy8020" to 2.0),
            initH = 10, initM = 30, finalH = 12, finalM = 0,
            initUnit = 814195.0, finalUnit = 814554.0, timeLoss = 0,
            castings = listOf(
                CastingItem("SANJEEV AUTO ISO BASKET", "2"),
                CastingItem("COMMON RAILS", "4"),
            ),
            chem = mapOf("c" to 0.377, "si" to 1.59, "mn" to 0.987, "cr" to 24.40, "ni" to 18.50, "nb" to 0.403, "s" to 0.015, "p" to 0.025, "mo" to 0.163, "v" to 0.064, "w" to 0.058),
        ),
        heat(
            id = "heat_02", userId = userId, srNo = 2, furnace = "B", grade = "HK", heatNo = "B-7596/96",
            bathMetalKg = 0.0, measuredTempC = 1650.0,
            base = mapOf("feSi" to 0.5, "mnLc" to 0.5, "fr" to 400.0),
            late = mapOf("ss304" to 10.0),
            initH = 12, initM = 20, finalH = 13, finalM = 42,
            initUnit = 814554.0, finalUnit = 814845.0, timeLoss = 20,
            castings = listOf(
                CastingItem("COMMON RAILS", "4"),
                CastingItem("ECHJAY SUPPORT P-1", "3"),
                CastingItem("C/B 45 L 620 FOR RKCL", "6"),
            ),
            chem = mapOf("c" to 0.325, "si" to 1.43, "mn" to 0.853, "cr" to 24.30, "ni" to 19.30, "nb" to 0.508, "s" to 0.013, "p" to 0.024, "mo" to 0.188, "v" to 0.062, "w" to 0.062),
        ),
        heat(
            id = "heat_03", userId = userId, srNo = 3, furnace = "B", grade = "HU", heatNo = "B-7597/97",
            bathMetalKg = 0.0, measuredTempC = 1630.0,
            base = mapOf("hu" to 80.0, "ingot2418" to 115.0, "feSi" to 1.0, "mnLc" to 1.0, "fr" to 110.0, "alloy9406" to 45.0),
            late = emptyMap(),
            initH = 15, initM = 0, finalH = 16, finalM = 43,
            initUnit = 814845.0, finalUnit = 815160.0, timeLoss = 78,
            castings = listOf(
                CastingItem("BHAVANI RAJKOT SMALL TRAY", "16"),
                CastingItem("FA-140009-2-P4", "1"),
                CastingItem("GEAR LINK 2 HOLE U-1300 X 900 D + 3 HOLE", "14+14"),
            ),
            chem = mapOf("c" to 0.302, "si" to 1.17, "mn" to 0.848, "cr" to 19.20, "ni" to 37.00, "nb" to 0.178, "s" to 0.009, "p" to 0.020, "mo" to 0.142, "v" to 0.044, "w" to 0.071),
        ),
        heat(
            id = "heat_04", userId = userId, srNo = 4, furnace = "B", grade = "HN", heatNo = "B-7598/98",
            bathMetalKg = 0.0, measuredTempC = 1650.0,
            base = mapOf("feSi" to 0.5, "mnLc" to 0.5, "fr" to 360.0),
            late = emptyMap(),
            initH = 16, initM = 44, finalH = 18, finalM = 30,
            initUnit = 815160.0, finalUnit = 815427.0, timeLoss = 1,
            castings = listOf(
                CastingItem("TKM 100 SEPARATOR FOR TIMKEN", "6"),
                CastingItem("ECHJAY GEAR LINK 840 CTC", "21"),
                CastingItem("SANGKAJ CROSS PLATE", "2"),
                CastingItem("TKM 100 S/P + TKM 100 F/P", "1+1"),
            ),
            chem = mapOf("c" to 0.345, "si" to 1.44, "mn" to 0.904, "cr" to 21.30, "ni" to 24.10, "nb" to 0.323, "s" to 0.013, "p" to 0.022, "mo" to 0.143, "v" to 0.057, "w" to 0.059),
        ),
        heat(
            id = "heat_05", userId = userId, srNo = 5, furnace = "B", grade = "HK", heatNo = "B-7599/99",
            bathMetalKg = 0.0, measuredTempC = 1645.0,
            base = mapOf("hk" to 130.0, "hu" to 15.0, "ingot2418" to 115.0, "crLc" to 8.0, "feSi" to 2.0, "feMnHc" to 2.0, "mixFr" to 30.0, "fr" to 130.0),
            late = emptyMap(),
            initH = 18, initM = 35, finalH = 19, finalM = 56,
            initUnit = 815427.0, finalUnit = 815740.0, timeLoss = 5,
            castings = listOf(
                CastingItem("COMMON RAILS", "8"),
                CastingItem("STD ROLLER", "48"),
            ),
            chem = mapOf("c" to 0.310, "si" to 1.56, "mn" to 1.070, "cr" to 24.60, "ni" to 19.10, "nb" to 0.285, "s" to 0.012, "p" to 0.023, "mo" to 0.161, "v" to 0.065, "w" to 0.063),
        ),
        heat(
            id = "heat_06", userId = userId, srNo = 6, furnace = "D", grade = "HK", heatNo = "D-8799/35",
            bathMetalKg = 0.0, measuredTempC = 1640.0,
            base = mapOf("hk" to 220.0, "hu" to 15.0, "ingot2418" to 115.0, "blackSs310" to 60.0, "crLc" to 14.0, "feSi" to 5.0, "mnLc" to 3.0, "mixFr" to 30.0, "fr" to 125.0),
            late = mapOf("crLc" to 10.0, "alloy9406" to 5.0, "nb" to 2.0),
            initH = 9, initM = 0, finalH = 10, finalM = 59,
            initUnit = 5096531.0, finalUnit = 5097036.0, timeLoss = 0,
            castings = listOf(
                CastingItem("LAXMI AGNI 200 MM BASKET - 39/40 41/42", "4"),
                CastingItem("RIJ 930 X 457 BASKET - 202/203", "2"),
            ),
            chem = mapOf("c" to 0.352, "si" to 1.42, "mn" to 0.94, "cr" to 24.60, "ni" to 19.00, "nb" to 0.567, "s" to 0.010, "p" to 0.024, "mo" to 0.164, "v" to 0.062, "w" to 0.061),
        ),
        heat(
            id = "heat_07", userId = userId, srNo = 7, furnace = "D", grade = "HK", heatNo = "D-8800/36",
            bathMetalKg = 50.0, measuredTempC = 1650.0,
            base = mapOf("rkfl" to 220.0, "hu" to 15.0, "ingot2418" to 115.0, "blackSs310" to 60.0, "crLc" to 14.0, "feSi" to 4.0, "mnLc" to 3.0, "mixFr" to 30.0, "fr" to 150.0),
            late = mapOf("crLc" to 12.0, "alloy9406" to 8.0, "crHc" to 4.0, "nb" to 1.0),
            initH = 11, initM = 14, finalH = 13, finalM = 4,
            initUnit = 5097036.0, finalUnit = 5097447.0, timeLoss = 15,
            castings = listOf(
                CastingItem("RIJ 930 X 457 BASKET - 204/205 206/207", "4"),
                CastingItem("HAPPY 2 TPH BASKET - 214", "1"),
            ),
            chem = mapOf("c" to 0.374, "si" to 1.42, "mn" to 0.91, "cr" to 24.60, "ni" to 18.90, "nb" to 0.654, "s" to 0.010, "p" to 0.023, "mo" to 0.182, "v" to 0.063, "w" to 0.062),
        ),
        heat(
            id = "heat_08", userId = userId, srNo = 8, furnace = "D", grade = "HK", heatNo = "D-8801/37",
            bathMetalKg = 20.0, measuredTempC = 1650.0,
            base = mapOf("rkfl" to 220.0, "hu" to 15.0, "ingot2418" to 115.0, "blackSs310" to 60.0, "crLc" to 20.0, "feSi" to 4.0, "mnLc" to 3.0, "mixFr" to 30.0, "fr" to 150.0),
            late = mapOf("crLc" to 7.0, "alloy9406" to 7.0),
            initH = 14, initM = 9, finalH = 15, finalM = 46,
            initUnit = 5097447.0, finalUnit = 5097839.0, timeLoss = 65,
            castings = listOf(
                CastingItem("HAPPY 2 TPH BASKET - 215/216/217", "3"),
            ),
            chem = mapOf("c" to 0.381, "si" to 1.39, "mn" to 0.92, "cr" to 24.40, "ni" to 18.90, "nb" to 0.622, "s" to 0.010, "p" to 0.023, "mo" to 0.160, "v" to 0.064, "w" to 0.062),
        ),
        heat(
            id = "heat_09", userId = userId, srNo = 9, furnace = "D", grade = "HK", heatNo = "D-8802/38",
            bathMetalKg = 20.0, measuredTempC = 1659.0,
            base = mapOf("hk" to 220.0, "hu" to 15.0, "ingot2418" to 115.0, "blackSs310" to 60.0, "crLc" to 20.0, "feSi" to 4.0, "feMnHc" to 3.0, "mixFr" to 30.0, "fr" to 150.0),
            late = mapOf("crHc" to 2.0, "huFr" to 20.0),
            initH = 17, initM = 28, finalH = 19, finalM = 47,
            initUnit = 5097839.0, finalUnit = 5098329.0, timeLoss = 102,
            castings = listOf(
                CastingItem("HAPPY 2 TPH BASKET - 218", "1"),
                CastingItem("COMMON TRAY WITH GUIDE - 990/991 992/993", "4"),
            ),
            chem = mapOf("c" to 0.386, "si" to 1.34, "mn" to 0.867, "cr" to 24.89, "ni" to 18.80, "nb" to 0.533, "s" to 0.015, "p" to 0.022, "mo" to 0.164, "v" to 0.061, "w" to 0.068),
        ),
        heat(
            id = "heat_10", userId = userId, srNo = 10, furnace = "D", grade = "HK", heatNo = "D-8803/39",
            bathMetalKg = 80.0, measuredTempC = 1654.0,
            base = mapOf("rkfl" to 220.0, "ingot2418" to 115.0, "blackSs310" to 60.0, "crLc" to 22.0, "feSi" to 4.0, "mnLc" to 4.0, "mixFr" to 30.0, "fr" to 50.0, "huFr" to 15.0),
            late = mapOf("ss304" to 20.0),
            initH = 20, initM = 14, finalH = 21, finalM = 39,
            initUnit = 5098329.0, finalUnit = 5098697.0, timeLoss = 27,
            castings = listOf(
                CastingItem("COMMON TRAY WITH GUIDE - 994/995 996/997 998/999", "6"),
            ),
            chem = mapOf("c" to 0.353, "si" to 1.37, "mn" to 0.99, "cr" to 24.10, "ni" to 18.98, "nb" to 0.482, "s" to 0.010, "p" to 0.023, "mo" to 0.164, "v" to 0.062, "w" to 0.069),
        ),
        heat(
            id = "heat_11", userId = userId, srNo = 11, furnace = "D", grade = "HK", heatNo = "D-8804/40",
            bathMetalKg = 0.0, measuredTempC = 1653.0,
            base = mapOf("rkfl" to 220.0, "ingot2418" to 115.0, "blackSs310" to 60.0, "crLc" to 15.0, "feSi" to 4.5, "mnLc" to 4.0, "mixFr" to 30.0, "fr" to 200.0, "huFr" to 15.0),
            late = mapOf("huFr" to 10.0),
            initH = 21, initM = 53, finalH = 23, finalM = 33,
            initUnit = 5098697.0, finalUnit = 5099109.0, timeLoss = 14,
            castings = listOf(
                CastingItem("COMMON TRAY WITH GUIDE - 1000/1001 1002/1003 1004/1005", "6"),
            ),
            chem = mapOf("c" to 0.384, "si" to 1.23, "mn" to 0.94, "cr" to 24.98, "ni" to 18.50, "nb" to 0.320, "s" to 0.010, "p" to 0.021, "mo" to 0.151, "v" to 0.062, "w" to 0.064),
        ),
        heat(
            id = "heat_12", userId = userId, srNo = 12, furnace = "D", grade = "HA", heatNo = "D-8805/41",
            bathMetalKg = 0.0, measuredTempC = 1575.0,
            base = mapOf("htScrap" to 260.0, "feSi" to 3.0, "feMnHc" to 3.0, "fr" to 50.0, "alloy9406" to 6.0, "lbGuide" to 300.0),
            late = mapOf("crHc" to 12.0),
            initH = 23, initM = 39, finalH = 1, finalM = 9,
            initUnit = 5099109.0, finalUnit = 5099494.0, timeLoss = 6,
            castings = listOf(
                CastingItem("SKID 1125 L - 360/361", "2"),
            ),
            chem = mapOf("c" to 0.477, "si" to 1.37, "mn" to 0.98, "cr" to 6.82, "ni" to 1.90, "nb" to 0.080, "s" to 0.010, "p" to 0.009, "mo" to 0.078, "v" to 0.026, "w" to 0.003),
        ),
    )
}
