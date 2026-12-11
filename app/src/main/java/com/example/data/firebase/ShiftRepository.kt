package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CurrencyOption
import com.example.data.model.JOB_COLOR_PALETTE
import com.example.data.model.Job
import com.example.data.model.OcrExtractedShift
import com.example.data.model.Shift
import com.example.data.model.ShiftSource
import com.example.data.model.UserProfile
import com.example.util.ShiftTimeUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ShiftRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInUid(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário precisa estar autenticado com Google.")
        check(uid == expectedUserId) { "Sessão alterada; operação cancelada por segurança." }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireSignedInUid(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeJobs(userId: String): Flow<List<Job>> = flow {
        val uid = requireSignedInUid(userId)
        val path = "users/$uid/jobs"
        emitAll(
            db.collection("users").document(uid).collection("jobs")
                .orderBy("name", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Job::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeShifts(userId: String): Flow<List<Shift>> = flow {
        val uid = requireSignedInUid(userId)
        val path = "users/$uid/shifts"
        emitAll(
            db.collection("users").document(uid).collection("shifts")
                .orderBy("startMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Shift::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, fallbackDisplayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInUid(userId)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val cleanName = fallbackDisplayName.trim().take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "workerName" to cleanName,
                    "currencyCode" to "EUR",
                    "currencySymbol" to "€",
                    "language" to "pt",
                    "defaultJobId" to "",
                    "activeClockJobId" to "",
                    "activeClockStartMillis" to 0L,
                    "activeClockBreakMinutes" to 0L,
                    "activeBreakStartMillis" to 0L,
                    "profileSetupComplete" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeWorkerOnboarding(
        userId: String,
        workerName: String,
        currency: CurrencyOption,
        initialJobName: String?,
        initialHourlyRate: Double,
        initialBreakMinutes: Long,
        language: String = "pt"
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInUid(userId)
            val cleanWorkerName = workerName.trim().take(80)
            require(cleanWorkerName.isNotEmpty()) { "Informe seu nome para usar na leitura de escalas." }

            var createdJobId = ""
            if (!initialJobName.isNullOrBlank()) {
                val jobResult = addJob(
                    userId = uid,
                    name = initialJobName,
                    hourlyRate = initialHourlyRate,
                    defaultBreakMinutes = initialBreakMinutes,
                    unpaidBreak = true,
                    colorHex = JOB_COLOR_PALETTE.first()
                )
                createdJobId = jobResult.getOrThrow()
            }

            val updates = mutableMapOf<String, Any>(
                "workerName" to cleanWorkerName,
                "currencyCode" to currency.code,
                "currencySymbol" to currency.symbol,
                "language" to language.lowercase(),
                "profileSetupComplete" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (createdJobId.isNotEmpty()) {
                updates["defaultJobId"] = createdJobId
            }

            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLanguage(userId: String, languageCode: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInUid(userId)
            val clean = languageCode.trim().lowercase().take(5)
            db.collection("users").document(uid).update(
                mapOf(
                    "language" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkerName(userId: String, workerName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInUid(userId)
            val clean = workerName.trim().take(80)
            require(clean.isNotEmpty()) { "O nome não pode ficar vazio." }
            db.collection("users").document(uid).update(
                mapOf(
                    "workerName" to clean,
                    "profileSetupComplete" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCurrency(userId: String, currency: CurrencyOption): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInUid(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "currencyCode" to currency.code,
                    "currencySymbol" to currency.symbol,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDefaultJob(userId: String, jobId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInUid(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "defaultJobId" to jobId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateClockState(
        userId: String,
        activeClockJobId: String,
        activeClockStartMillis: Long,
        activeClockBreakMinutes: Long,
        activeBreakStartMillis: Long
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInUid(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "activeClockJobId" to activeClockJobId.take(128),
                    "activeClockStartMillis" to activeClockStartMillis.coerceAtLeast(0L),
                    "activeClockBreakMinutes" to activeClockBreakMinutes.coerceIn(0L, 1440L),
                    "activeBreakStartMillis" to activeBreakStartMillis.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addJob(
        userId: String,
        name: String,
        hourlyRate: Double,
        defaultBreakMinutes: Long,
        unpaidBreak: Boolean,
        colorHex: Long,
        dayRates: Map<String, Double> = emptyMap()
    ): Result<String> {
        var docPath = "users/$userId/jobs"
        return try {
            val uid = requireSignedInUid(userId)
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Informe o nome do local de trabalho." }
            val initials = ShiftTimeUtils.deriveInitials(cleanName).take(3)
            val docRef = db.collection("users").document(uid).collection("jobs").document()
            docPath = docRef.path

            val sanitizedDayRates = dayRates.mapNotNull { (day, rate) ->
                if (rate > 0.0) day.trim().uppercase() to rate.coerceIn(0.0, 10000.0) else null
            }.toMap()

            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "initials" to initials,
                "hourlyRate" to hourlyRate.coerceIn(0.0, 10000.0),
                "defaultBreakMinutes" to defaultBreakMinutes.coerceIn(0L, 240L),
                "unpaidBreak" to unpaidBreak,
                "colorHex" to colorHex,
                "dayRates" to sanitizedDayRates,
                "archived" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateJob(
        userId: String,
        jobId: String,
        name: String,
        hourlyRate: Double,
        defaultBreakMinutes: Long,
        unpaidBreak: Boolean,
        colorHex: Long,
        dayRates: Map<String, Double> = emptyMap()
    ): Result<Unit> {
        val docPath = "users/$userId/jobs/$jobId"
        return try {
            val uid = requireSignedInUid(userId)
            require(jobId.isNotBlank()) { "Job ID inválido." }
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Informe o nome do local de trabalho." }
            val initials = ShiftTimeUtils.deriveInitials(cleanName).take(3)

            val sanitizedDayRates = dayRates.mapNotNull { (day, rate) ->
                if (rate > 0.0) day.trim().uppercase() to rate.coerceIn(0.0, 10000.0) else null
            }.toMap()

            db.collection("users").document(uid).collection("jobs").document(jobId)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "initials" to initials,
                        "hourlyRate" to hourlyRate.coerceIn(0.0, 10000.0),
                        "defaultBreakMinutes" to defaultBreakMinutes.coerceIn(0L, 240L),
                        "unpaidBreak" to unpaidBreak,
                        "colorHex" to colorHex,
                        "dayRates" to sanitizedDayRates,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteJob(userId: String, jobId: String): Result<Unit> {
        val docPath = "users/$userId/jobs/$jobId"
        return try {
            val uid = requireSignedInUid(userId)
            require(jobId.isNotBlank()) { "Job ID inválido." }
            db.collection("users").document(uid).collection("jobs").document(jobId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addShift(
        userId: String,
        job: Job,
        dateIso: String,
        startTime: String,
        endTime: String,
        breakMinutes: Long,
        unpaidBreak: Boolean,
        hourlyRate: Double,
        tips: Double,
        notes: String,
        source: ShiftSource
    ): Result<Unit> {
        var docPath = "users/$userId/shifts"
        return try {
            val uid = requireSignedInUid(userId)
            val (startMillis, endMillis) = ShiftTimeUtils.computeShiftEpochRange(dateIso, startTime, endTime)
            val docRef = db.collection("users").document(uid).collection("shifts").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "jobId" to job.id.take(128),
                "jobName" to job.name.trim().take(60),
                "jobInitials" to job.initials.ifBlank { ShiftTimeUtils.deriveInitials(job.name) }.take(3),
                "dateIso" to dateIso,
                "startTime" to startTime,
                "endTime" to endTime,
                "startMillis" to startMillis.coerceAtLeast(1L),
                "endMillis" to endMillis.coerceAtLeast(startMillis),
                "breakMinutes" to breakMinutes.coerceIn(0L, 480L),
                "unpaidBreak" to unpaidBreak,
                "hourlyRate" to hourlyRate.coerceIn(0.0, 10000.0),
                "tips" to tips.coerceIn(0.0, 100000.0),
                "notes" to notes.trim().take(300),
                "source" to source.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addShiftsBatch(
        userId: String,
        job: Job,
        ocrShifts: List<OcrExtractedShift>
    ): Result<Int> {
        val path = "users/$userId/shifts"
        return try {
            val uid = requireSignedInUid(userId)
            val selected = ocrShifts.filter { it.selected }
            if (selected.isEmpty()) return Result.success(0)

            val batch = db.batch()
            val shiftsCollection = db.collection("users").document(uid).collection("shifts")
            selected.forEach { item ->
                val (startMillis, endMillis) = ShiftTimeUtils.computeShiftEpochRange(
                    item.dateIso,
                    item.startTime,
                    item.endTime
                )
                val docRef = shiftsCollection.document()
                val payload = mapOf(
                    "userId" to uid,
                    "jobId" to job.id.take(128),
                    "jobName" to job.name.trim().take(60),
                    "jobInitials" to job.initials.ifBlank { ShiftTimeUtils.deriveInitials(job.name) }.take(3),
                    "dateIso" to item.dateIso,
                    "startTime" to item.startTime,
                    "endTime" to item.endTime,
                    "startMillis" to startMillis.coerceAtLeast(1L),
                    "endMillis" to endMillis.coerceAtLeast(startMillis),
                    "breakMinutes" to item.breakMinutes.toLong().coerceIn(0L, 480L),
                    "unpaidBreak" to job.unpaidBreak,
                    "hourlyRate" to job.getRateForDate(item.dateIso).coerceIn(0.0, 10000.0),
                    "tips" to 0.0,
                    "notes" to item.notes.trim().take(300),
                    "source" to ShiftSource.OCR.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(selected.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateShift(
        userId: String,
        shiftId: String,
        job: Job,
        dateIso: String,
        startTime: String,
        endTime: String,
        breakMinutes: Long,
        unpaidBreak: Boolean,
        hourlyRate: Double,
        tips: Double,
        notes: String
    ): Result<Unit> {
        val docPath = "users/$userId/shifts/$shiftId"
        return try {
            val uid = requireSignedInUid(userId)
            require(shiftId.isNotBlank()) { "Shift ID inválido." }
            val (startMillis, endMillis) = ShiftTimeUtils.computeShiftEpochRange(dateIso, startTime, endTime)
            db.collection("users").document(uid).collection("shifts").document(shiftId)
                .update(
                    mapOf(
                        "jobId" to job.id.take(128),
                        "jobName" to job.name.trim().take(60),
                        "jobInitials" to job.initials.ifBlank { ShiftTimeUtils.deriveInitials(job.name) }.take(3),
                        "dateIso" to dateIso,
                        "startTime" to startTime,
                        "endTime" to endTime,
                        "startMillis" to startMillis.coerceAtLeast(1L),
                        "endMillis" to endMillis.coerceAtLeast(startMillis),
                        "breakMinutes" to breakMinutes.coerceIn(0L, 480L),
                        "unpaidBreak" to unpaidBreak,
                        "hourlyRate" to hourlyRate.coerceIn(0.0, 10000.0),
                        "tips" to tips.coerceIn(0.0, 100000.0),
                        "notes" to notes.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteShift(userId: String, shiftId: String): Result<Unit> {
        val docPath = "users/$userId/shifts/$shiftId"
        return try {
            val uid = requireSignedInUid(userId)
            require(shiftId.isNotBlank()) { "Shift ID inválido." }
            db.collection("users").document(uid).collection("shifts").document(shiftId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
