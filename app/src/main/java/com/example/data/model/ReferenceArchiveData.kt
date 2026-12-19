package com.example.data.model

/**
 * Exact historical production records digitized from the user's attached daily melting logsheets
 * Form F-MFG-001, Rev. 1:
 *  - 15.12.2026 (Lining Heat: B-20/94 & D-87/34, Prepared By: PRATIK PATIL)
 *  - 14.12.2026 (Lining Heat: B-20/89 & D-87/26, Prepared By: SHUBHAM PATIL)
 */
object ReferenceArchiveData {
    const val SHEET_15_ID = "2026-12-15"
    const val SHEET_14_ID = "2026-12-14"

    private fun buildHeat(
        logsheetId: String,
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
        holdNote: String = "",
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
            logsheetId = logsheetId,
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
            holdNote = holdNote,
            castings = castings,
            chemistry = chem,
        )
    }

    fun logsheet15(userId: String): Logsheet = Logsheet(
        id = SHEET_15_ID,
        userId = userId,
        date = "2026-12-15",
        formCode = "F-MFG-001, Rev. 1",
        liningHeatB = "B-20/94",
        liningHeatD = "D-87/34",
        // 76618.0 cumulative shown on sheet minus today's 6435.5 (~6436) charge
        priorCumulativeKg = 70182.0,
        preparedBy = "PRATIK PATIL",
        notes = "Reference logsheet digitized from F-MFG-001, Rev. 1 (15.12.2026).",
    )

    fun heats15(userId: String): List<HeatRecord> = listOf(
        buildHeat(
            SHEET_15_ID, "h15_01", userId, 1, "B", "HK", "B-7590/90", 0.0, 1650.0,
            mapOf("hk" to 140.0, "ingot2418" to 115.0, "crLc" to 6.0, "feSi" to 2.0, "feMnHc" to 2.0, "mixFr" to 20.0, "fr" to 110.0, "alloy8020" to 4.0),
            emptyMap(), 9, 30, 11, 10, 812633.0, 813015.0, 0,
            listOf(CastingItem("SANJEEV AUTO ISO GASKET", "2"), CastingItem("RING PLUS AQUA - 850 X 550 X 36", "2")),
            mapOf("c" to 0.319, "si" to 1.360, "mn" to 0.915, "cr" to 24.70, "ni" to 18.60, "nb" to 0.590, "s" to 0.013, "p" to 0.025, "mo" to 0.167, "v" to 0.063, "w" to 0.063),
        ),
        buildHeat(
            SHEET_15_ID, "h15_02", userId, 2, "B", "HK", "B-7591/91", 0.0, 1650.0,
            mapOf("hk" to 140.0, "ingot2418" to 115.0, "crLc" to 6.0, "feSi" to 3.0, "feMnHc" to 2.0, "mixFr" to 20.0, "fr" to 110.0, "alloy8020" to 4.0),
            mapOf("crLc" to 5.0, "alloy8020" to 2.0, "nb" to 2.0),
            11, 20, 12, 44, 813015.0, 813321.0, 10,
            listOf(CastingItem("ECHJAY P-1 SUPPORT", "3"), CastingItem("COMMON RAILS", "4"), CastingItem("C/B 45-L-620 FOR RKCL", "12")),
            mapOf("c" to 0.308, "si" to 1.510, "mn" to 0.908, "cr" to 24.50, "ni" to 18.70, "nb" to 0.504, "s" to 0.016, "p" to 0.025, "mo" to 0.175, "v" to 0.062, "w" to 0.059),
        ),
        buildHeat(
            SHEET_15_ID, "h15_03", userId, 3, "B", "JFE", "B-7592/92", 0.0, 1630.0,
            mapOf("crLc" to 15.0, "crHc" to 15.0, "feSi" to 2.5, "feMnHc" to 2.5, "fr" to 100.0, "jefIngot2604" to 230.0, "ms" to 40.0),
            emptyMap(), 15, 0, 16, 47, 813321.0, 813647.0, 136,
            listOf(CastingItem("AMP/BN2012/044/TE 03", "9"), CastingItem("AMP/BN2012/046/TE 03", "5")),
            mapOf("c" to 0.503, "si" to 1.390, "mn" to 0.862, "cr" to 25.70, "ni" to 3.33, "nb" to 0.063, "s" to 0.009, "p" to 0.020, "mo" to 0.148, "v" to 0.064, "w" to 0.055),
        ),
        buildHeat(
            SHEET_15_ID, "h15_04", userId, 4, "B", "HN", "B-7593/93", 0.0, 1640.0,
            mapOf("hn" to 100.0, "ss304" to 60.0, "crLc" to 8.0, "mixFr" to 30.0, "fr" to 100.0),
            emptyMap(), 16, 56, 18, 32, 813647.0, 813906.0, 9,
            listOf(CastingItem("TIMKEN TKM 100 SEPERTOR", "7"), CastingItem("TKM 100 S/P + TKM 100 F/P", "4+4"), CastingItem("COLOR-105 HOLE GRID", "1"), CastingItem("PUSHER HEAD", "1")),
            mapOf("c" to 0.352, "si" to 1.460, "mn" to 0.840, "cr" to 21.20, "ni" to 24.30, "nb" to 0.339, "s" to 0.012, "p" to 0.019, "mo" to 0.142, "v" to 0.056, "w" to 0.064),
        ),
        buildHeat(
            SHEET_15_ID, "h15_05", userId, 5, "B", "CR34", "B-7594/94", 0.0, 1530.0,
            mapOf("fr" to 100.0, "ms" to 300.0),
            emptyMap(), 18, 40, 19, 55, 813906.0, 814195.0, 8,
            listOf(CastingItem("LB - 100/330", "24"), CastingItem("LB-60/280 + RP-60/270", "6+6")),
            mapOf("c" to 3.270, "si" to 1.02, "mn" to 0.846, "cr" to 37.20, "ni" to 5.53, "nb" to 0.055, "s" to 0.014, "p" to 0.030, "mo" to 0.583, "v" to 0.421, "w" to 0.242),
        ),
        buildHeat(
            SHEET_15_ID, "h15_06", userId, 6, "D", "HK", "D-8791/27", 0.0, 1650.0,
            mapOf("hk" to 280.0, "ingot2418" to 115.0, "blackSs310" to 30.0, "crLc" to 20.0, "feSi" to 5.0, "feMnHc" to 3.5, "mixFr" to 30.0, "fr" to 130.0, "alloy8020" to 7.0),
            emptyMap(), 9, 20, 11, 28, 5093358.0, 5093894.0, 0,
            listOf(CastingItem("HAPPY 4 TPH BASKET - 464", "1"), CastingItem("KADVANI 150 MM BASKET -712/713", "2")),
            mapOf("c" to 0.364, "si" to 1.44, "mn" to 0.92, "cr" to 24.70, "ni" to 18.40, "nb" to 0.404, "s" to 0.02, "p" to 0.024, "mo" to 0.167, "v" to 0.066, "w" to 0.060),
        ),
        buildHeat(
            SHEET_15_ID, "h15_07", userId, 7, "D", "HK", "D-8792/28", 0.0, 1657.0,
            mapOf("hk" to 280.0, "ingot2418" to 115.0, "blackSs310" to 30.0, "crLc" to 10.0, "feSi" to 4.0, "feMnHc" to 3.0, "mixFr" to 30.0, "fr" to 130.0, "alloy8020" to 4.0),
            mapOf("crLc" to 2.0, "alloy8020" to 3.0),
            11, 37, 13, 15, 5093894.0, 5094318.0, 9,
            listOf(CastingItem("KADVANI 150 MM BASKET -714/715 716/717 718/719", "6")),
            mapOf("c" to 0.354, "si" to 1.51, "mn" to 0.99, "cr" to 25.00, "ni" to 18.30, "nb" to 0.427, "s" to 0.02, "p" to 0.025, "mo" to 0.182, "v" to 0.066, "w" to 0.062),
            holdNote = "Second tap temp: 1661°C",
        ),
        buildHeat(
            SHEET_15_ID, "h15_08", userId, 8, "D", "HK", "D-8793/29", 20.0, 1650.0,
            mapOf("hk" to 280.0, "ingot2418" to 115.0, "blackSs310" to 30.0, "crLc" to 10.0, "feSi" to 2.0, "feMnHc" to 3.0, "mixFr" to 30.0, "fr" to 130.0, "alloy8020" to 4.0),
            mapOf("crLc" to 2.0),
            13, 35, 15, 10, 5094318.0, 5094736.0, 20,
            listOf(CastingItem("KADVANI 150 MM BASKET -720/721 722/723 724/725", "6")),
            mapOf("c" to 0.365, "si" to 1.38, "mn" to 0.98, "cr" to 24.80, "ni" to 18.30, "nb" to 0.732, "s" to 0.02, "p" to 0.027, "mo" to 0.187, "v" to 0.064, "w" to 0.063),
        ),
        buildHeat(
            SHEET_15_ID, "h15_09", userId, 9, "D", "HK", "D-8794/30", 0.0, 1652.0,
            mapOf("hk" to 280.0, "ingot2418" to 115.0, "blackSs310" to 30.0, "crLc" to 10.0, "feSi" to 3.0, "mnLc" to 1.0, "mixFr" to 30.0, "fr" to 130.0, "alloy8020" to 4.0),
            emptyMap(), 15, 51, 17, 42, 5094736.0, 5095140.0, 41,
            listOf(CastingItem("CAPARO BASKET - 238/239 240/241", "4")),
            mapOf("c" to 0.325, "si" to 1.410, "mn" to 0.745, "cr" to 24.70, "ni" to 18.40, "nb" to 0.597, "s" to 0.013, "p" to 0.025, "mo" to 0.176, "v" to 0.064, "w" to 0.061),
            holdNote = "HOLD mould not ready 5:05 to 5:38",
        ),
        buildHeat(
            SHEET_15_ID, "h15_10", userId, 10, "D", "HK", "D-8795/31", 20.0, 1653.0,
            mapOf("hk" to 280.0, "ingot2418" to 115.0, "blackSs310" to 30.0, "crLc" to 10.0, "feSi" to 3.0, "feMnHc" to 3.0, "mixFr" to 30.0, "fr" to 130.0, "alloy8020" to 4.0),
            mapOf("crLc" to 5.0),
            18, 4, 19, 40, 5095140.0, 5095542.0, 22,
            listOf(CastingItem("CAPARO BASKET - 242/243", "2")),
            mapOf("c" to 0.369, "si" to 1.38, "mn" to 0.85, "cr" to 24.60, "ni" to 18.70, "nb" to 0.435, "s" to 0.01, "p" to 0.023, "mo" to 0.166, "v" to 0.064, "w" to 0.058),
            holdNote = "Running power 150 KAV, mould not ready",
        ),
        buildHeat(
            SHEET_15_ID, "h15_11", userId, 11, "D", "HK", "D-8796/32", 300.0, 1650.0,
            mapOf("fr" to 250.0),
            emptyMap(), 19, 45, 20, 57, 5095542.0, 5095731.0, 5,
            listOf(CastingItem("CAPARO BASKET - 244/245 246/247", "4")),
            mapOf("c" to 0.368, "si" to 1.36, "mn" to 0.85, "cr" to 24.60, "ni" to 18.70, "nb" to 0.425, "s" to 0.01, "p" to 0.022, "mo" to 0.164, "v" to 0.063, "w" to 0.059),
            holdNote = "Mould not ready 7:45 to 8:49; power 150+130",
        ),
        buildHeat(
            SHEET_15_ID, "h15_12", userId, 12, "D", "HA", "D-8797/33", 0.0, 1570.0,
            mapOf("turning" to 260.0, "crLc" to 8.0, "feSi" to 5.0, "feMnHc" to 3.0, "fr" to 20.0, "alloy9406" to 6.0, "ms" to 300.0),
            emptyMap(), 21, 46, 23, 30, 5095731.0, 5096125.0, 49,
            listOf(CastingItem("SKID 1125 L - 357", "1")),
            mapOf("c" to 0.431, "si" to 1.52, "mn" to 0.98, "cr" to 7.20, "ni" to 1.92, "nb" to 0.074, "s" to 0.01, "p" to 0.009, "mo" to 0.084, "v" to 0.028, "w" to 0.003),
            holdNote = "HOLD mould not ready 11:00 to 11:26",
        ),
        buildHeat(
            SHEET_15_ID, "h15_13", userId, 13, "D", "HA", "D-8798/34", 0.0, 1573.0,
            mapOf("turning" to 260.0, "crLc" to 8.0, "feSi" to 5.0, "feMnHc" to 4.0, "fr" to 20.0, "alloy9406" to 6.0, "ms" to 300.0),
            mapOf("crLc" to 14.0, "alloy9406" to 5.0),
            23, 34, 1, 26, 5096125.0, 5096531.0, 4,
            listOf(CastingItem("SKID 1125 L - 358/359", "2")),
            mapOf("c" to 0.422, "si" to 1.56, "mn" to 1.00, "cr" to 6.56, "ni" to 2.23, "nb" to 0.07, "s" to 0.01, "p" to 0.016, "mo" to 0.080, "v" to 0.011, "w" to 0.003),
            holdNote = "HOLD mould not ready 12:45 to 1:22",
        ),
    )

    fun logsheet14(userId: String): Logsheet = Logsheet(
        id = SHEET_14_ID,
        userId = userId,
        date = "2026-12-14",
        formCode = "F-MFG-001, Rev. 1",
        liningHeatB = "B-20/89",
        liningHeatD = "D-87/26",
        // 70182.0 cumulative shown on sheet minus today's 7420.2 (~7420) charge
        priorCumulativeKg = 62762.0,
        preparedBy = "SHUBHAM PATIL",
        notes = "Reference logsheet digitized from F-MFG-001, Rev. 1 (14.12.2026).",
    )

    fun heats14(userId: String): List<HeatRecord> = listOf(
        buildHeat(
            SHEET_14_ID, "h14_01", userId, 1, "B", "HK", "B-7585/85", 0.0, 1650.0,
            mapOf("rkfl" to 150.0, "ingot2418" to 115.0, "crLc" to 13.0, "feSi" to 2.5, "mnLc" to 1.5, "mixFr" to 30.0, "fr" to 80.0, "alloy8020" to 2.0),
            mapOf("ss304" to 3.0, "alloy8020" to 1.0, "nb" to 2.7),
            9, 23, 11, 24, 811056.0, 811428.0, 0,
            listOf(CastingItem("RING PLUS AQUA 850X550X36", "2"), CastingItem("SHELL STD ROLLER", "162")),
            mapOf("c" to 0.338, "si" to 1.440, "mn" to 0.815, "cr" to 24.40, "ni" to 18.80, "nb" to 0.439, "s" to 0.014, "p" to 0.026, "mo" to 0.180, "v" to 0.063, "w" to 0.063),
        ),
        buildHeat(
            SHEET_14_ID, "h14_02", userId, 2, "B", "HK", "B-7586/86", 0.0, 1649.0,
            mapOf("rkfl" to 150.0, "ingot2418" to 115.0, "crLc" to 24.0, "feSi" to 2.5, "mnLc" to 2.5, "mixFr" to 30.0, "fr" to 80.0, "alloy8020" to 2.0),
            mapOf("alloy8020" to 5.0, "nb" to 4.5),
            11, 30, 13, 16, 811428.0, 811739.0, 6,
            listOf(CastingItem("C/B DIA 45/620 FOR RKCL", "36"), CastingItem("SHELL STD ROLLER", "84")),
            mapOf("c" to 0.312, "si" to 1.470, "mn" to 0.822, "cr" to 24.50, "ni" to 18.50, "nb" to 1.110, "s" to 0.012, "p" to 0.025, "mo" to 0.168, "v" to 0.066, "w" to 0.064),
        ),
        buildHeat(
            SHEET_14_ID, "h14_03", userId, 3, "B", "CR34", "B-7587/87", 0.0, 1530.0,
            mapOf("fr" to 100.0, "ms" to 300.0),
            emptyMap(), 14, 20, 15, 50, 811739.0, 812043.0, 64,
            listOf(CastingItem("LB-75/280 + SLC-70/280", "27+27")),
            mapOf("c" to 3.410, "si" to 1.010, "mn" to 0.886, "cr" to 37.90, "ni" to 5.59, "nb" to 0.058, "s" to 0.013, "p" to 0.028, "mo" to 0.573, "v" to 0.417, "w" to 0.233),
        ),
        buildHeat(
            SHEET_14_ID, "h14_04", userId, 4, "B", "CR34", "B-7588/88", 0.0, 1530.0,
            mapOf("fr" to 100.0, "ms" to 300.0),
            emptyMap(), 15, 55, 17, 56, 812043.0, 812340.0, 5,
            listOf(CastingItem("LB-100/330", "30")),
            mapOf("c" to 3.220, "si" to 1.070, "mn" to 0.880, "cr" to 37.60, "ni" to 5.58, "nb" to 0.064, "s" to 0.015, "p" to 0.033, "mo" to 0.590, "v" to 0.428, "w" to 0.269),
        ),
        buildHeat(
            SHEET_14_ID, "h14_05", userId, 5, "B", "HN", "B-7589/89", 0.0, 1650.0,
            mapOf("hu" to 10.0, "crHc" to 0.5, "feSi" to 1.5, "mixFr" to 20.0, "fr" to 350.0),
            mapOf("ss304" to 15.0),
            18, 0, 19, 38, 812340.0, 812633.0, 4,
            listOf(CastingItem("SHELL STD ROLLER", "12"), CastingItem("C/B DIA 280/570/580 LG", "18"), CastingItem("TIMKEN TKM 100 S/P + F/P", "2+2"), CastingItem("TKM 100 SEPARATOR", "2"), CastingItem("CALOR-105 HOLE GRID", "4"), CastingItem("TOP LINK 3 HOLE 525 CTC", "10+9")),
            mapOf("c" to 0.318, "si" to 1.43, "mn" to 1.120, "cr" to 21.10, "ni" to 23.80, "nb" to 0.450, "s" to 0.013, "p" to 0.022, "mo" to 0.143, "v" to 0.057, "w" to 0.059),
        ),
        buildHeat(
            SHEET_14_ID, "h14_06", userId, 6, "D", "HK", "D-8783/21", 0.0, 1650.0,
            mapOf("hk" to 350.0, "ingot2418" to 230.0, "blackSs310" to 100.0, "crLc" to 22.0, "feSi" to 8.0, "feMnHc" to 5.0, "mixFr" to 50.0, "fr" to 250.0),
            mapOf("alloy9406" to 7.0),
            8, 35, 11, 56, 5089218.0, 5090122.0, 0,
            listOf(CastingItem("HAPPY 4 TPH BASKET-445/446/447", "3")),
            mapOf("c" to 0.359, "si" to 1.43, "mn" to 1.03, "cr" to 24.90, "ni" to 19.30, "nb" to 0.329, "s" to 0.02, "p" to 0.022, "mo" to 0.157, "v" to 0.062, "w" to 0.063),
        ),
        buildHeat(
            SHEET_14_ID, "h14_07", userId, 7, "D", "HK", "D-8784/22", 160.0, 1655.0,
            mapOf("hk" to 350.0, "ingot2418" to 230.0, "blackSs310" to 100.0, "crLc" to 20.0, "feSi" to 7.0, "feMnHc" to 6.0, "mixFr" to 50.0, "fr" to 60.0, "alloy8020" to 8.0),
            mapOf("crLc" to 5.0, "alloy9406" to 10.0),
            12, 10, 14, 31, 5090122.0, 5090726.0, 14,
            listOf(CastingItem("HAPPY 4 TPH BASKET-448/449/450", "3")),
            mapOf("c" to 0.344, "si" to 1.46, "mn" to 1.02, "cr" to 24.70, "ni" to 18.90, "nb" to 0.459, "s" to 0.01, "p" to 0.023, "mo" to 0.165, "v" to 0.061, "w" to 0.064),
        ),
        buildHeat(
            SHEET_14_ID, "h14_08", userId, 8, "D", "HK", "D-8785/23", 150.0, 1652.0,
            mapOf("hk" to 350.0, "ingot2418" to 230.0, "blackSs310" to 100.0, "crLc" to 25.0, "feSi" to 6.0, "feMnHc" to 5.0, "mixFr" to 50.0, "fr" to 70.0, "alloy8020" to 7.0),
            mapOf("alloy9406" to 8.0),
            14, 46, 17, 7, 5090726.0, 5091361.0, 15,
            listOf(CastingItem("HAPPY 4 TPH BASKET-451/452/453", "3")),
            mapOf("c" to 0.380, "si" to 1.43, "mn" to 1.06, "cr" to 24.70, "ni" to 19.00, "nb" to 0.291, "s" to 0.02, "p" to 0.022, "mo" to 0.157, "v" to 0.062, "w" to 0.064),
        ),
        buildHeat(
            SHEET_14_ID, "h14_09", userId, 9, "D", "HK", "D-8786/24", 150.0, 1656.0,
            mapOf("hk" to 350.0, "ingot2418" to 230.0, "blackSs310" to 100.0, "crLc" to 29.0, "feSi" to 9.0, "feMnHc" to 6.0, "mixFr" to 50.0, "fr" to 50.0, "alloy8020" to 7.0),
            mapOf("alloy9406" to 8.0),
            17, 20, 19, 55, 5091361.0, 5091976.0, 13,
            listOf(CastingItem("HAPPY 4 TPH BASKET-454/455/456", "3")),
            mapOf("c" to 0.363, "si" to 1.380, "mn" to 0.967, "cr" to 24.70, "ni" to 18.90, "nb" to 0.348, "s" to 0.015, "p" to 0.023, "mo" to 0.165, "v" to 0.061, "w" to 0.063),
        ),
        buildHeat(
            SHEET_14_ID, "h14_10", userId, 10, "D", "HK", "D-8787/25", 130.0, 1652.0,
            mapOf("hk" to 350.0, "ingot2418" to 230.0, "blackSs310" to 100.0, "crLc" to 30.0, "feSi" to 8.0, "feMnHc" to 4.0, "mixFr" to 50.0, "fr" to 70.0, "alloy8020" to 7.0),
            mapOf("alloy9406" to 8.0),
            20, 5, 22, 19, 5091976.0, 5092589.0, 10,
            listOf(CastingItem("HAPPY 4 TPH BASKET-457/458/459", "3")),
            mapOf("c" to 0.372, "si" to 1.50, "mn" to 0.86, "cr" to 24.90, "ni" to 18.90, "nb" to 0.290, "s" to 0.02, "p" to 0.022, "mo" to 0.163, "v" to 0.065, "w" to 0.062),
        ),
        buildHeat(
            SHEET_14_ID, "h14_11", userId, 11, "D", "HK", "D-8788/26", 130.0, 1651.0,
            mapOf("hk" to 350.0, "ingot2418" to 230.0, "blackSs310" to 100.0, "crLc" to 20.0, "feSi" to 3.0, "feMnHc" to 4.0, "mixFr" to 50.0, "fr" to 220.0, "alloy8020" to 7.0),
            mapOf("alloy9406" to 8.0),
            22, 42, 1, 20, 5092589.0, 5093358.0, 23,
            listOf(CastingItem("HAPPY 4 TPH BASKET-460/461/462/463", "4")),
            mapOf("c" to 0.365, "si" to 1.53, "mn" to 0.98, "cr" to 24.60, "ni" to 19.10, "nb" to 0.347, "s" to 0.01, "p" to 0.022, "mo" to 0.175, "v" to 0.062, "w" to 0.063),
            holdNote = "Second tap temp: 1652°C",
        ),
    )

    fun allReferenceDays(userId: String): List<Pair<Logsheet, List<HeatRecord>>> = listOf(
        ReferenceDecLateData.logsheet17(userId) to ReferenceDecLateData.heats17(userId),
        SampleLogsheetData.sampleLogsheet(userId) to SampleLogsheetData.sampleHeats(userId),
        logsheet15(userId) to heats15(userId),
        logsheet14(userId) to heats14(userId),
        ReferenceDecLateData.logsheet13(userId) to ReferenceDecLateData.heats13(userId),
        ReferenceDecLateData.logsheet12(userId) to ReferenceDecLateData.heats12(userId),
        ReferenceDecLateData.logsheet10(userId) to ReferenceDecLateData.heats10(userId),
        ReferenceDecMidData.logsheet09(userId) to ReferenceDecMidData.heats09(userId),
        ReferenceDecMidData.logsheet08(userId) to ReferenceDecMidData.heats08(userId),
        ReferenceDecMidData.logsheet07(userId) to ReferenceDecMidData.heats07(userId),
        ReferenceDecMidData.logsheet06(userId) to ReferenceDecMidData.heats06(userId),
        ReferenceDecEarlyData.logsheet05(userId) to ReferenceDecEarlyData.heats05(userId),
        ReferenceDecEarlyData.logsheet03(userId) to ReferenceDecEarlyData.heats03(userId),
        ReferenceDecEarlyData.logsheet02(userId) to ReferenceDecEarlyData.heats02(userId),
        ReferenceDecEarlyData.logsheet01(userId) to ReferenceDecEarlyData.heats01(userId),
        ReferenceNovLateData.logsheet30(userId) to ReferenceNovLateData.heats30(userId),
        ReferenceNovLateData.logsheet29(userId) to ReferenceNovLateData.heats29(userId),
        ReferenceNovLateData.logsheet28(userId) to ReferenceNovLateData.heats28(userId),
        ReferenceNovLateData.logsheet26(userId) to ReferenceNovLateData.heats26(userId),
        ReferenceNovLateData.logsheet25(userId) to ReferenceNovLateData.heats25(userId),
        ReferenceNovLateData.logsheet24(userId) to ReferenceNovLateData.heats24(userId),
        ReferenceNovLateData.logsheet23(userId) to ReferenceNovLateData.heats23(userId),
        ReferenceNovLateData.logsheet22(userId) to ReferenceNovLateData.heats22(userId),
        ReferenceNovMidData.logsheet21(userId) to ReferenceNovMidData.heats21(userId),
        ReferenceNovMidData.logsheet19(userId) to ReferenceNovMidData.heats19(userId),
        ReferenceNovMidData.logsheet18(userId) to ReferenceNovMidData.heats18(userId),
        ReferenceNovMidData.logsheet17(userId) to ReferenceNovMidData.heats17(userId),
        ReferenceNovMidData.logsheet16(userId) to ReferenceNovMidData.heats16(userId),
        ReferenceNovMidData.logsheet15(userId) to ReferenceNovMidData.heats15(userId),
        ReferenceNovEarlyData.logsheet05(userId) to ReferenceNovEarlyData.heats05(userId),
        ReferenceNovEarlyData.logsheet04(userId) to ReferenceNovEarlyData.heats04(userId),
        ReferenceNovEarlyData.logsheet03(userId) to ReferenceNovEarlyData.heats03(userId),
        ReferenceNovEarlyData.logsheet02(userId) to ReferenceNovEarlyData.heats02(userId),
        ReferenceNovEarlyData.logsheet01(userId) to ReferenceNovEarlyData.heats01(userId),
    )
}
