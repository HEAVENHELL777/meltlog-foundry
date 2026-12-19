package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CastingItem
import com.example.data.model.HeatRecord
import com.example.data.model.Logsheet
import com.example.data.model.MeltCalculations
import com.example.data.model.ReferenceArchiveData
import com.example.data.model.SampleLogsheetData
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MeltLogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : MeltLogDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun logsheetsCol(uid: String) =
        db.collection("users").document(uid).collection("logsheets")

    private fun heatsCol(uid: String, logsheetId: String) =
        logsheetsCol(uid).document(logsheetId).collection("heats")

    override fun observeLogsheets(userId: String): Flow<List<Logsheet>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/logsheets"
        emitAll(
            logsheetsCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { doc -> doc.toLogsheetSafe() }
                        .sortedByDescending { it.date }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeHeats(userId: String, logsheetId: String): Flow<List<HeatRecord>> = flow {
        require(userId.isNotBlank() && logsheetId.isNotBlank()) { "IDs must not be blank" }
        val path = "users/$userId/logsheets/$logsheetId/heats"
        emitAll(
            heatsCol(userId, logsheetId)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { doc -> doc.toHeatSafe() }
                        .sortedBy { it.srNo }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createLogsheet(logsheet: Logsheet): Result<String> {
        val docId = logsheet.id.ifBlank { logsheet.date.replace(Regex("[^a-zA-Z0-9_-]"), "-") }
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/logsheets/$docId"
        return try {
            val uid = requireUserId()
            require(docId.matches(Regex("^[a-zA-Z0-9_-]{1,128}$"))) { "Invalid logsheet ID" }
            val ref = logsheetsCol(uid).document(docId)
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "date" to logsheet.date.trim().take(20),
                "formCode" to logsheet.formCode.trim().ifBlank { "F-MFG-001, Rev. 1" }.take(60),
                "liningHeatA" to logsheet.liningHeatA.trim().take(40),
                "liningHeatB" to logsheet.liningHeatB.trim().take(40),
                "liningHeatC" to logsheet.liningHeatC.trim().take(40),
                "liningHeatD" to logsheet.liningHeatD.trim().take(40),
                "liningHeatE" to logsheet.liningHeatE.trim().take(40),
                "priorCumulativeKg" to logsheet.priorCumulativeKg.coerceIn(0.0, 100_000_000.0),
                "preparedBy" to logsheet.preparedBy.trim().take(80),
                "checkedBy" to logsheet.checkedBy.trim().take(80),
                "approvedBy" to logsheet.approvedBy.trim().take(80),
                "notes" to logsheet.notes.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateLogsheet(logsheet: Logsheet): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/logsheets/${logsheet.id}"
        return try {
            val uid = requireUserId()
            require(logsheet.id.isNotBlank()) { "Logsheet ID must not be blank" }
            val ref = logsheetsCol(uid).document(logsheet.id)
            path = ref.path
            val payload = mapOf(
                "date" to logsheet.date.trim().take(20),
                "formCode" to logsheet.formCode.trim().ifBlank { "F-MFG-001, Rev. 1" }.take(60),
                "liningHeatA" to logsheet.liningHeatA.trim().take(40),
                "liningHeatB" to logsheet.liningHeatB.trim().take(40),
                "liningHeatC" to logsheet.liningHeatC.trim().take(40),
                "liningHeatD" to logsheet.liningHeatD.trim().take(40),
                "liningHeatE" to logsheet.liningHeatE.trim().take(40),
                "priorCumulativeKg" to logsheet.priorCumulativeKg.coerceIn(0.0, 100_000_000.0),
                "preparedBy" to logsheet.preparedBy.trim().take(80),
                "checkedBy" to logsheet.checkedBy.trim().take(80),
                "approvedBy" to logsheet.approvedBy.trim().take(80),
                "notes" to logsheet.notes.trim().take(1000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteLogsheet(logsheetId: String, heatIds: List<String>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/logsheets/$logsheetId"
        return try {
            val uid = requireUserId()
            val ref = logsheetsCol(uid).document(logsheetId)
            path = ref.path
            val batch = db.batch()
            heatIds.forEach { hId ->
                batch.delete(heatsCol(uid, logsheetId).document(hId))
            }
            batch.delete(ref)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveHeat(heat: HeatRecord, isNew: Boolean): Result<String> {
        val logsheetId = heat.logsheetId
        val heatId = heat.id.ifBlank { "heat_${System.currentTimeMillis()}" }
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/logsheets/$logsheetId/heats/$heatId"
        return try {
            val uid = requireUserId()
            require(logsheetId.matches(Regex("^[a-zA-Z0-9_-]{1,128}$"))) { "Invalid logsheet ID" }
            require(heatId.matches(Regex("^[a-zA-Z0-9_-]{1,128}$"))) { "Invalid heat ID" }
            val ref = heatsCol(uid, logsheetId).document(heatId)
            path = ref.path

            val sanitizedBase = heat.baseCharge.filterValues { it > 0.0 }.mapValues { it.value.coerceIn(0.0, 100_000.0) }
            val sanitizedLate = heat.lateAddition.filterValues { it > 0.0 }.mapValues { it.value.coerceIn(0.0, 100_000.0) }
            val totalCharge = MeltCalculations.computeTotalCharge(sanitizedBase, sanitizedLate)
            val duration = MeltCalculations.computeDurationMinutes(heat.initialTimeMinutes, heat.finalTimeMinutes)
            val kgHr = MeltCalculations.computeKgPerHr(totalCharge, duration)
            val unitDiff = MeltCalculations.computeUnitDiff(heat.initialUnit, heat.finalUnit)
            val unitsPerKg = MeltCalculations.computeUnitsPerKg(unitDiff, totalCharge)
            val furnaceSafe = heat.furnace.uppercase().takeIf { it in setOf("A", "B", "C", "D", "E") } ?: "B"
            val castingsMaps = heat.castings
                .filter { it.name.isNotBlank() }
                .take(50)
                .map { mapOf("name" to it.name.trim().take(120), "qty" to it.qty.trim().take(24)) }
            val chemSafe = heat.chemistry.filterValues { it > 0.0 }.mapValues { it.value.coerceIn(0.0, 100.0) }

            val mutableFields = mapOf(
                "srNo" to heat.srNo.coerceIn(1, 500),
                "furnace" to furnaceSafe,
                "grade" to heat.grade.trim().ifBlank { "HK" }.take(20),
                "heatNo" to heat.heatNo.trim().ifBlank { "$furnaceSafe-HEAT" }.take(40),
                "bathMetalKg" to heat.bathMetalKg.coerceIn(0.0, 100_000.0),
                "measuredTempC" to heat.measuredTempC.coerceIn(0.0, 2500.0),
                "baseCharge" to sanitizedBase,
                "lateAddition" to sanitizedLate,
                "totalChargeKg" to totalCharge.coerceIn(0.0, 10_000_000.0),
                "initialTimeMinutes" to ((heat.initialTimeMinutes % 1440) + 1440) % 1440,
                "finalTimeMinutes" to ((heat.finalTimeMinutes % 1440) + 1440) % 1440,
                "durationMinutes" to duration.coerceIn(0, 1440),
                "kgPerHr" to kgHr.coerceIn(0.0, 100_000.0),
                "initialUnit" to heat.initialUnit.coerceIn(0.0, 100_000_000.0),
                "finalUnit" to heat.finalUnit.coerceIn(0.0, 100_000_000.0),
                "unitDiff" to unitDiff.coerceIn(0.0, 100_000_000.0),
                "unitsPerKg" to unitsPerKg.coerceIn(0.0, 100.0),
                "timeLossMinutes" to heat.timeLossMinutes.coerceIn(0, 1440),
                "holdNote" to heat.holdNote.trim().take(100),
                "castings" to castingsMaps,
                "chemistry" to chemSafe,
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            if (isNew) {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "logsheetId" to logsheetId,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                ref.set(createPayload).await()
            } else {
                ref.update(mutableFields).await()
            }
            Result.success(heatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteHeat(logsheetId: String, heatId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/logsheets/$logsheetId/heats/$heatId"
        return try {
            val uid = requireUserId()
            val ref = heatsCol(uid, logsheetId).document(heatId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun seedSampleLogsheet(): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/logsheets/${SampleLogsheetData.SAMPLE_LOGSHEET_ID}"
        return try {
            val uid = requireUserId()
            val refs = ReferenceArchiveData.allReferenceDays(uid)
            val batch = db.batch()
            refs.forEach { (sheet, heats) ->
                val sheetRef = logsheetsCol(uid).document(sheet.id)
                path = sheetRef.path
                batch.set(
                    sheetRef,
                    mapOf(
                        "userId" to uid,
                        "date" to sheet.date,
                        "formCode" to sheet.formCode,
                        "liningHeatA" to sheet.liningHeatA,
                        "liningHeatB" to sheet.liningHeatB,
                        "liningHeatC" to sheet.liningHeatC,
                        "liningHeatD" to sheet.liningHeatD,
                        "liningHeatE" to sheet.liningHeatE,
                        "priorCumulativeKg" to sheet.priorCumulativeKg,
                        "preparedBy" to sheet.preparedBy,
                        "checkedBy" to sheet.checkedBy,
                        "approvedBy" to sheet.approvedBy,
                        "notes" to sheet.notes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                heats.forEach { h ->
                    val hRef = heatsCol(uid, sheet.id).document(h.id)
                    batch.set(
                        hRef,
                        mapOf(
                            "userId" to uid,
                            "logsheetId" to sheet.id,
                            "srNo" to h.srNo,
                            "furnace" to h.furnace,
                            "grade" to h.grade,
                            "heatNo" to h.heatNo,
                            "bathMetalKg" to h.bathMetalKg,
                            "measuredTempC" to h.measuredTempC,
                            "baseCharge" to h.baseCharge,
                            "lateAddition" to h.lateAddition,
                            "totalChargeKg" to h.totalChargeKg,
                            "initialTimeMinutes" to h.initialTimeMinutes,
                            "finalTimeMinutes" to h.finalTimeMinutes,
                            "durationMinutes" to h.durationMinutes,
                            "kgPerHr" to h.kgPerHr,
                            "initialUnit" to h.initialUnit,
                            "finalUnit" to h.finalUnit,
                            "unitDiff" to h.unitDiff,
                            "unitsPerKg" to h.unitsPerKg,
                            "timeLossMinutes" to h.timeLossMinutes,
                            "holdNote" to h.holdNote,
                            "castings" to h.castings.map { mapOf("name" to it.name, "qty" to it.qty) },
                            "chemistry" to h.chemistry,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(SampleLogsheetData.SAMPLE_LOGSHEET_ID)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // Safe manual numeric coercion so Firestore Long/Double never throws ClassCastException
    private fun DocumentSnapshot.toLogsheetSafe(): Logsheet {
        val data = this.data ?: return Logsheet(id = id)
        return Logsheet(
            id = id,
            userId = data["userId"] as? String ?: "",
            date = data["date"] as? String ?: "",
            formCode = data["formCode"] as? String ?: "F-MFG-001, Rev. 1",
            liningHeatA = data["liningHeatA"] as? String ?: "",
            liningHeatB = data["liningHeatB"] as? String ?: "",
            liningHeatC = data["liningHeatC"] as? String ?: "",
            liningHeatD = data["liningHeatD"] as? String ?: "",
            liningHeatE = data["liningHeatE"] as? String ?: "",
            priorCumulativeKg = (data["priorCumulativeKg"] as? Number)?.toDouble() ?: 0.0,
            preparedBy = data["preparedBy"] as? String ?: "",
            checkedBy = data["checkedBy"] as? String ?: "",
            approvedBy = data["approvedBy"] as? String ?: "",
            notes = data["notes"] as? String ?: "",
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        )
    }

    private fun DocumentSnapshot.toHeatSafe(): HeatRecord {
        val data = this.data ?: return HeatRecord(id = id)
        val rawBase = data["baseCharge"] as? Map<*, *>
        val baseMap = rawBase?.entries
            ?.mapNotNull { (k, v) -> (k as? String)?.let { key -> key to ((v as? Number)?.toDouble() ?: 0.0) } }
            ?.toMap() ?: emptyMap()

        val rawLate = data["lateAddition"] as? Map<*, *>
        val lateMap = rawLate?.entries
            ?.mapNotNull { (k, v) -> (k as? String)?.let { key -> key to ((v as? Number)?.toDouble() ?: 0.0) } }
            ?.toMap() ?: emptyMap()

        val rawChem = data["chemistry"] as? Map<*, *>
        val chemMap = rawChem?.entries
            ?.mapNotNull { (k, v) -> (k as? String)?.let { key -> key to ((v as? Number)?.toDouble() ?: 0.0) } }
            ?.toMap() ?: emptyMap()

        val rawCastings = data["castings"] as? List<*>
        val castingsList = rawCastings?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            CastingItem(
                name = m["name"] as? String ?: "",
                qty = m["qty"] as? String ?: "",
            )
        } ?: emptyList()

        return HeatRecord(
            id = id,
            userId = data["userId"] as? String ?: "",
            logsheetId = data["logsheetId"] as? String ?: "",
            srNo = (data["srNo"] as? Number)?.toInt() ?: 1,
            furnace = (data["furnace"] as? String)?.uppercase()?.takeIf { it in setOf("A", "B", "C", "D", "E") } ?: "B",
            grade = data["grade"] as? String ?: "HK",
            heatNo = data["heatNo"] as? String ?: "",
            bathMetalKg = (data["bathMetalKg"] as? Number)?.toDouble() ?: 0.0,
            measuredTempC = (data["measuredTempC"] as? Number)?.toDouble() ?: 0.0,
            baseCharge = baseMap,
            lateAddition = lateMap,
            totalChargeKg = (data["totalChargeKg"] as? Number)?.toDouble() ?: 0.0,
            initialTimeMinutes = (data["initialTimeMinutes"] as? Number)?.toInt() ?: 0,
            finalTimeMinutes = (data["finalTimeMinutes"] as? Number)?.toInt() ?: 0,
            durationMinutes = (data["durationMinutes"] as? Number)?.toInt() ?: 0,
            kgPerHr = (data["kgPerHr"] as? Number)?.toDouble() ?: 0.0,
            initialUnit = (data["initialUnit"] as? Number)?.toDouble() ?: 0.0,
            finalUnit = (data["finalUnit"] as? Number)?.toDouble() ?: 0.0,
            unitDiff = (data["unitDiff"] as? Number)?.toDouble() ?: 0.0,
            unitsPerKg = (data["unitsPerKg"] as? Number)?.toDouble() ?: 0.0,
            timeLossMinutes = (data["timeLossMinutes"] as? Number)?.toInt() ?: 0,
            holdNote = data["holdNote"] as? String ?: "",
            castings = castingsList,
            chemistry = chemMap,
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        )
    }
}
