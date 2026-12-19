package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

data class FurnaceSpec(
    val id: String,
    val ratedKg: Int,
    val maxFillKg: Int,
    val defaultHeatPrefix: String,
) {
    val capacityLabel: String
        get() = "$ratedKg kg ($maxFillKg)"
}

data class MaterialColumn(
    val key: String,
    val label: String,
    val shortLabel: String = label,
)

data class ElementSpec(
    val key: String,
    val label: String,
)

data class RangeSpec(
    val min: Double,
    val max: Double,
)

object FoundrySchema {
    val FURNACE_SPECS: List<FurnaceSpec> = listOf(
        FurnaceSpec(id = "A", ratedKg = 200, maxFillKg = 230, defaultHeatPrefix = "A"),
        FurnaceSpec(id = "B", ratedKg = 300, maxFillKg = 400, defaultHeatPrefix = "B"),
        FurnaceSpec(id = "C", ratedKg = 300, maxFillKg = 400, defaultHeatPrefix = "C"),
        FurnaceSpec(id = "D", ratedKg = 500, maxFillKg = 600, defaultHeatPrefix = "D"),
        FurnaceSpec(id = "E", ratedKg = 1000, maxFillKg = 1100, defaultHeatPrefix = "E"),
    )

    val FURNACE_SPECS_BY_ID: Map<String, FurnaceSpec> = FURNACE_SPECS.associateBy { it.id }

    val FURNACES: List<String> = FURNACE_SPECS.map { it.id }

    fun specFor(furnace: String): FurnaceSpec =
        FURNACE_SPECS_BY_ID[furnace.uppercase()] ?: FURNACE_SPECS[1]

    val DEFAULT_BASE_CHARGE_COLUMNS = listOf(
        MaterialColumn("rkfl", "RKFL"),
        MaterialColumn("hn", "HN"),
        MaterialColumn("hk", "HK"),
        MaterialColumn("hu", "HU"),
        MaterialColumn("ingot2418", "INGOT 24/18", "24/18"),
        MaterialColumn("ss310", "SS310"),
        MaterialColumn("blackSs310", "BLACK SS310", "B-SS310"),
        MaterialColumn("ss304", "SS304"),
        MaterialColumn("din", "DIN"),
        MaterialColumn("htScrap", "HT SCRAP", "HT SCR"),
        MaterialColumn("turning", "TURNING", "TURN"),
        MaterialColumn("crLc", "CrLc"),
        MaterialColumn("crHc", "CrHc"),
        MaterialColumn("feSi", "FeSi"),
        MaterialColumn("mnLc", "MnLc"),
        MaterialColumn("feMnHc", "FeMn Hc", "FeMnHc"),
        MaterialColumn("mixFr", "MIX FR", "MIXFR"),
        MaterialColumn("fr", "FR"),
        MaterialColumn("ss430", "SS430"),
        MaterialColumn("jefIngot2604", "JEF INGOT 26/04", "26/04"),
        MaterialColumn("alloy7415", "74/15"),
        MaterialColumn("alloy74", "74"),
        MaterialColumn("alloy9406", "94/06"),
        MaterialColumn("alloy8020", "80/20"),
        MaterialColumn("ci", "CI / SCRAP", "CI"),
        MaterialColumn("carbon", "C."),
        MaterialColumn("nb", "NB"),
        MaterialColumn("w", "W"),
        MaterialColumn("mo", "MO"),
        MaterialColumn("v", "V"),
        MaterialColumn("htFr", "HT FR", "HTFR"),
        MaterialColumn("huFr", "HU FR", "HUFR"),
        MaterialColumn("dinColdMatel", "DIN COLD", "DINCOLD"),
        MaterialColumn("msFormer", "MS FORMER", "MSFRM"),
        MaterialColumn("lbGuide", "LB GUIDE", "LBGUIDE"),
        MaterialColumn("ms", "MS"),
        MaterialColumn("alloy601", "601"),
    )

    @Volatile
    var BASE_CHARGE_COLUMNS: List<MaterialColumn> = DEFAULT_BASE_CHARGE_COLUMNS

    val DEFAULT_LATE_ADDITION_COLUMNS = listOf(
        MaterialColumn("ss430", "SS430"),
        MaterialColumn("ss304", "SS304"),
        MaterialColumn("crLc", "CrLc"),
        MaterialColumn("alloy9406", "94/06"),
        MaterialColumn("crHc", "CrHc"),
        MaterialColumn("carbon", "C."),
        MaterialColumn("alloy74", "74"),
        MaterialColumn("huFr", "HU FR", "HUFR"),
        MaterialColumn("alloy8020", "80/20"),
        MaterialColumn("nb", "NB"),
        MaterialColumn("alloy601", "601"),
    )

    @Volatile
    var LATE_ADDITION_COLUMNS: List<MaterialColumn> = DEFAULT_LATE_ADDITION_COLUMNS

    val CHEMISTRY_ELEMENTS = listOf(
        ElementSpec("c", "C"),
        ElementSpec("si", "Si"),
        ElementSpec("mn", "Mn"),
        ElementSpec("cr", "Cr"),
        ElementSpec("ni", "Ni"),
        ElementSpec("nb", "Nb"),
        ElementSpec("s", "S"),
        ElementSpec("p", "P"),
        ElementSpec("mo", "MO"),
        ElementSpec("v", "V"),
        ElementSpec("w", "W"),
    )

    val ALLOY_GRADES = listOf("HK", "HK-NB", "HU", "HN", "HA", "HT", "HT/HU", "JFE", "CR34", "AS32", "DIN", "HH", "HP")

    val GRADE_CHEM_TARGETS: Map<String, Map<String, RangeSpec>> = mapOf(
        "HK" to mapOf(
            "c" to RangeSpec(0.20, 0.60),
            "si" to RangeSpec(0.50, 2.00),
            "mn" to RangeSpec(0.50, 2.00),
            "cr" to RangeSpec(24.0, 28.0),
            "ni" to RangeSpec(18.0, 22.0),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
        "HK-NB" to mapOf(
            "c" to RangeSpec(0.20, 0.50),
            "si" to RangeSpec(0.50, 2.00),
            "mn" to RangeSpec(0.50, 2.00),
            "cr" to RangeSpec(23.5, 27.0),
            "ni" to RangeSpec(18.0, 22.0),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
        "HU" to mapOf(
            "c" to RangeSpec(0.30, 0.75),
            "si" to RangeSpec(0.50, 2.50),
            "mn" to RangeSpec(0.50, 2.00),
            "cr" to RangeSpec(17.0, 21.0),
            "ni" to RangeSpec(37.0, 41.0),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
        "HN" to mapOf(
            "c" to RangeSpec(0.20, 0.50),
            "si" to RangeSpec(0.50, 2.00),
            "mn" to RangeSpec(0.50, 2.00),
            "cr" to RangeSpec(19.0, 23.0),
            "ni" to RangeSpec(23.0, 27.0),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
        "HA" to mapOf(
            "c" to RangeSpec(0.15, 0.55),
            "si" to RangeSpec(0.50, 2.00),
            "mn" to RangeSpec(0.30, 1.50),
            "cr" to RangeSpec(6.0, 10.0),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
        "HT" to mapOf(
            "c" to RangeSpec(0.20, 0.55),
            "si" to RangeSpec(0.50, 2.50),
            "mn" to RangeSpec(0.50, 2.00),
            "cr" to RangeSpec(15.0, 21.0),
            "ni" to RangeSpec(33.0, 37.0),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
        "HT/HU" to mapOf(
            "c" to RangeSpec(0.20, 0.55),
            "si" to RangeSpec(0.50, 2.50),
            "mn" to RangeSpec(0.50, 2.00),
            "cr" to RangeSpec(16.0, 20.5),
            "ni" to RangeSpec(32.5, 36.0),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
        "JFE" to mapOf(
            "c" to RangeSpec(0.35, 0.60),
            "si" to RangeSpec(0.80, 2.00),
            "mn" to RangeSpec(0.40, 1.50),
            "cr" to RangeSpec(24.0, 27.0),
            "ni" to RangeSpec(2.5, 5.0),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
        "CR34" to mapOf(
            "c" to RangeSpec(3.00, 3.60),
            "si" to RangeSpec(0.50, 1.60),
            "mn" to RangeSpec(0.40, 1.40),
            "cr" to RangeSpec(35.0, 40.0),
            "ni" to RangeSpec(4.5, 6.5),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
        "AS32" to mapOf(
            "c" to RangeSpec(1.75, 2.50),
            "si" to RangeSpec(0.80, 1.50),
            "mn" to RangeSpec(0.40, 0.90),
            "cr" to RangeSpec(13.5, 17.0),
            "ni" to RangeSpec(0.0, 2.0),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
        "DIN" to mapOf(
            "c" to RangeSpec(0.25, 0.45),
            "si" to RangeSpec(1.00, 2.00),
            "mn" to RangeSpec(0.60, 1.50),
            "cr" to RangeSpec(23.5, 26.5),
            "ni" to RangeSpec(32.5, 36.0),
            "s" to RangeSpec(0.0, 0.04),
            "p" to RangeSpec(0.0, 0.04),
        ),
    )

    const val TARGET_MAX_UNITS_PER_KG = 0.750
    const val TARGET_MAX_DURATION_MIN = 90
    const val DEFAULT_FORM_CODE = "F-MFG-001, Rev. 1"
}

@Keep
@IgnoreExtraProperties
data class Logsheet(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val formCode: String = FoundrySchema.DEFAULT_FORM_CODE,
    val liningHeatA: String = "",
    val liningHeatB: String = "",
    val liningHeatC: String = "",
    val liningHeatD: String = "",
    val liningHeatE: String = "",
    val priorCumulativeKg: Double = 0.0,
    val preparedBy: String = "",
    val checkedBy: String = "",
    val approvedBy: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun liningFor(furnace: String): String = when (furnace.uppercase()) {
        "A" -> liningHeatA
        "B" -> liningHeatB
        "C" -> liningHeatC
        "D" -> liningHeatD
        "E" -> liningHeatE
        else -> ""
    }

    val liningSummary: String
        get() = listOf(liningHeatA, liningHeatB, liningHeatC, liningHeatD, liningHeatE)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { "Not set" }
}

@Keep
@IgnoreExtraProperties
data class CastingItem(
    val name: String = "",
    val qty: String = "",
)

@Keep
@IgnoreExtraProperties
data class HeatRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val logsheetId: String = "",
    val srNo: Int = 1,
    val furnace: String = "B",
    val grade: String = "HK",
    val heatNo: String = "",
    val bathMetalKg: Double = 0.0,
    val measuredTempC: Double = 1650.0,
    val baseCharge: Map<String, Double> = emptyMap(),
    val lateAddition: Map<String, Double> = emptyMap(),
    val totalChargeKg: Double = 0.0,
    val initialTimeMinutes: Int = 0,
    val finalTimeMinutes: Int = 0,
    val durationMinutes: Int = 0,
    val kgPerHr: Double = 0.0,
    val initialUnit: Double = 0.0,
    val finalUnit: Double = 0.0,
    val unitDiff: Double = 0.0,
    val unitsPerKg: Double = 0.0,
    val timeLossMinutes: Int = 0,
    val holdNote: String = "",
    val castings: List<CastingItem> = emptyList(),
    val chemistry: Map<String, Double> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
