package com.example.data.model

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class MaterialSection(val title: String, val maxColumns: Int) {
    BASE("Base Charge", 50),
    LATE("Late Addition", 30),
}

/**
 * On-device persistent store for editable Base Charge and Late Addition material columns.
 * Syncs immediately with [FoundrySchema.BASE_CHARGE_COLUMNS] and
 * [FoundrySchema.LATE_ADDITION_COLUMNS] so Editor, Charge Matrix, CSV, and PDF exports
 * all stay aligned. Caps match Firestore security rules (baseCharge <= 50, lateAddition <= 30).
 */
class MaterialSchemaStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _baseColumns = MutableStateFlow(
        loadColumns(KEY_BASE_COLUMNS, FoundrySchema.DEFAULT_BASE_CHARGE_COLUMNS, MaterialSection.BASE.maxColumns)
    )
    val baseColumns: StateFlow<List<MaterialColumn>> = _baseColumns.asStateFlow()

    private val _lateColumns = MutableStateFlow(
        loadColumns(KEY_LATE_COLUMNS, FoundrySchema.DEFAULT_LATE_ADDITION_COLUMNS, MaterialSection.LATE.maxColumns)
    )
    val lateColumns: StateFlow<List<MaterialColumn>> = _lateColumns.asStateFlow()

    init {
        FoundrySchema.BASE_CHARGE_COLUMNS = _baseColumns.value
        FoundrySchema.LATE_ADDITION_COLUMNS = _lateColumns.value
    }

    fun addMaterial(section: MaterialSection, label: String, shortLabel: String): Result<MaterialColumn> {
        val cleanLabel = label.trim().uppercase(Locale.US)
        if (cleanLabel.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a material name"))
        }
        val current = currentList(section)
        if (current.size >= section.maxColumns) {
            return Result.failure(IllegalArgumentException("Maximum of ${section.maxColumns} ${section.title.lowercase(Locale.US)} materials reached"))
        }
        if (current.any { it.label.equals(cleanLabel, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("\"$cleanLabel\" already exists"))
        }
        val cleanShort = shortLabel.trim().uppercase(Locale.US)
            .ifBlank { cleanLabel.replace(Regex("\\s+"), "").take(8) }
        val prefix = if (section == MaterialSection.BASE) "custom_" else "late_custom_"
        val baseKey = prefix + cleanLabel.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "mat" }
        var key = baseKey
        var suffix = 2
        val existingKeys = current.map { it.key }.toSet()
        while (key in existingKeys) {
            key = "${baseKey}_$suffix"
            suffix++
        }
        val newCol = MaterialColumn(key = key, label = cleanLabel, shortLabel = cleanShort)
        saveAndPublish(section, current + newCol)
        return Result.success(newCol)
    }

    fun updateMaterial(
        section: MaterialSection,
        key: String,
        newLabel: String,
        newShortLabel: String,
    ): Result<Unit> {
        val cleanLabel = newLabel.trim().uppercase(Locale.US)
        if (cleanLabel.isBlank()) {
            return Result.failure(IllegalArgumentException("Material name cannot be empty"))
        }
        val current = currentList(section)
        if (current.any { it.key != key && it.label.equals(cleanLabel, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("\"$cleanLabel\" already exists"))
        }
        val cleanShort = newShortLabel.trim().uppercase(Locale.US)
            .ifBlank { cleanLabel.replace(Regex("\\s+"), "").take(8) }
        val updated = current.map { col ->
            if (col.key == key) col.copy(label = cleanLabel, shortLabel = cleanShort) else col
        }
        saveAndPublish(section, updated)
        return Result.success(Unit)
    }

    fun moveUp(section: MaterialSection, key: String) {
        val current = currentList(section).toMutableList()
        val idx = current.indexOfFirst { it.key == key }
        if (idx > 0) {
            val item = current.removeAt(idx)
            current.add(idx - 1, item)
            saveAndPublish(section, current)
        }
    }

    fun moveDown(section: MaterialSection, key: String) {
        val current = currentList(section).toMutableList()
        val idx = current.indexOfFirst { it.key == key }
        if (idx in 0 until current.lastIndex) {
            val item = current.removeAt(idx)
            current.add(idx + 1, item)
            saveAndPublish(section, current)
        }
    }

    fun deleteMaterial(section: MaterialSection, key: String): Result<Unit> {
        val current = currentList(section)
        if (current.size <= 1) {
            return Result.failure(IllegalArgumentException("Keep at least one material"))
        }
        saveAndPublish(section, current.filterNot { it.key == key })
        return Result.success(Unit)
    }

    fun resetSection(section: MaterialSection) {
        val defaults = when (section) {
            MaterialSection.BASE -> FoundrySchema.DEFAULT_BASE_CHARGE_COLUMNS
            MaterialSection.LATE -> FoundrySchema.DEFAULT_LATE_ADDITION_COLUMNS
        }
        saveAndPublish(section, defaults)
    }

    private fun currentList(section: MaterialSection): List<MaterialColumn> = when (section) {
        MaterialSection.BASE -> _baseColumns.value
        MaterialSection.LATE -> _lateColumns.value
    }

    private fun saveAndPublish(section: MaterialSection, list: List<MaterialColumn>) {
        when (section) {
            MaterialSection.BASE -> {
                _baseColumns.value = list
                FoundrySchema.BASE_CHARGE_COLUMNS = list
                persistJson(KEY_BASE_COLUMNS, list)
            }
            MaterialSection.LATE -> {
                _lateColumns.value = list
                FoundrySchema.LATE_ADDITION_COLUMNS = list
                persistJson(KEY_LATE_COLUMNS, list)
            }
        }
    }

    private fun persistJson(prefKey: String, list: List<MaterialColumn>) {
        val arr = JSONArray()
        list.forEach { col ->
            arr.put(
                JSONObject().apply {
                    put("key", col.key)
                    put("label", col.label)
                    put("shortLabel", col.shortLabel)
                }
            )
        }
        prefs.edit().putString(prefKey, arr.toString()).apply()
    }

    private fun loadColumns(
        prefKey: String,
        defaults: List<MaterialColumn>,
        maxCount: Int,
    ): List<MaterialColumn> {
        val raw = prefs.getString(prefKey, null) ?: return defaults
        return try {
            val arr = JSONArray(raw)
            val parsed = mutableListOf<MaterialColumn>()
            val seen = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val key = obj.optString("key").trim()
                val label = obj.optString("label").trim()
                val shortLabel = obj.optString("shortLabel").trim().ifBlank { label.take(8) }
                if (key.isNotEmpty() && label.isNotEmpty() && seen.add(key)) {
                    parsed.add(MaterialColumn(key, label, shortLabel))
                }
            }
            if (parsed.isEmpty()) defaults else parsed.take(maxCount)
        } catch (_: Exception) {
            defaults
        }
    }

    companion object {
        private const val PREFS_NAME = "meltlog_material_schema"
        private const val KEY_BASE_COLUMNS = "base_charge_columns_json"
        private const val KEY_LATE_COLUMNS = "late_addition_columns_json"
    }
}
