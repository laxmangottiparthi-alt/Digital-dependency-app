package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AppCategory
import com.example.data.model.AppCategoryOverride
import com.example.data.model.AppUsageRecord
import com.example.data.model.AssessmentRecord
import com.example.data.model.DailyRecord
import com.example.data.model.FeedbackItem
import com.example.data.model.FeedbackType
import com.example.data.model.HabitLog
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.data.model.WeeklyReportSnapshot
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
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
import java.security.MessageDigest
import java.util.UUID

class FirestoreRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Signed-in user changed; refusing cross-user operation." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun safeId(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
        return "id_$hex"
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, operation: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, operation, path)
            }
            throw error
        }

    // --- Observers ---

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        requireUserId(uid)
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeDailyRecords(uid: String): Flow<List<DailyRecord>> = flow {
        requireUserId(uid)
        val path = "users/$uid/dailyRecords"
        emitAll(
            userDoc(uid).collection("dailyRecords")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(DailyRecord::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAppUsage(uid: String): Flow<List<AppUsageRecord>> = flow {
        requireUserId(uid)
        val path = "users/$uid/appUsage"
        emitAll(
            userDoc(uid).collection("appUsage")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(AppUsageRecord::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeCategoryOverrides(uid: String): Flow<List<AppCategoryOverride>> = flow {
        requireUserId(uid)
        val path = "users/$uid/appCategories"
        emitAll(
            userDoc(uid).collection("appCategories")
                .snapshots()
                .map { it.toObjects(AppCategoryOverride::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeFeedbackItems(uid: String): Flow<List<FeedbackItem>> = flow {
        requireUserId(uid)
        val path = "users/$uid/feedbackItems"
        emitAll(
            userDoc(uid).collection("feedbackItems")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(FeedbackItem::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeWeeklyReports(uid: String): Flow<List<WeeklyReportSnapshot>> = flow {
        requireUserId(uid)
        val path = "users/$uid/weeklyReports"
        emitAll(
            userDoc(uid).collection("weeklyReports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(WeeklyReportSnapshot::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeHabits(uid: String): Flow<List<HabitLog>> = flow {
        requireUserId(uid)
        val path = "users/$uid/habits"
        emitAll(
            userDoc(uid).collection("habits")
                .snapshots()
                .map { it.toObjects(HabitLog::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAssessments(uid: String): Flow<List<AssessmentRecord>> = flow {
        requireUserId(uid)
        val path = "users/$uid/assessments"
        emitAll(
            userDoc(uid).collection("assessments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(5)
                .snapshots()
                .map { it.toObjects(AssessmentRecord::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    // --- Mutations (all return Result<Unit>, rethrow CancellationException, log via handleFirestoreError) ---

    suspend fun ensureProfileExists(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId(uid)
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "dailyGoalHours" to 4L,
                    "focusStartHour" to 9L,
                    "focusEndHour" to 17L,
                    "bedtimeHour" to 22L,
                    "themeMode" to ThemeMode.SYSTEM.name,
                    "notifyFocus" to false,
                    "notifyBreaks" to false,
                    "notifyGoals" to false,
                    "notifyBedtime" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDoc(uid).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        uid: String,
        dailyGoalHours: Int,
        focusStartHour: Int,
        focusEndHour: Int,
        bedtimeHour: Int,
        themeMode: ThemeMode,
        notifyFocus: Boolean,
        notifyBreaks: Boolean,
        notifyGoals: Boolean,
        notifyBedtime: Boolean
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId(uid)
            val clampedGoal = dailyGoalHours.coerceIn(1, 16).toLong()
            val clampedStart = focusStartHour.coerceIn(0, 23).toLong()
            val clampedEnd = focusEndHour.coerceIn(0, 23).toLong()
            val clampedBedtime = bedtimeHour.coerceIn(18, 23).toLong()
            val existing = userDoc(uid).get().await()
            if (existing.exists()) {
                userDoc(uid).update(
                    mapOf(
                        "dailyGoalHours" to clampedGoal,
                        "focusStartHour" to clampedStart,
                        "focusEndHour" to clampedEnd,
                        "bedtimeHour" to clampedBedtime,
                        "themeMode" to themeMode.name,
                        "notifyFocus" to notifyFocus,
                        "notifyBreaks" to notifyBreaks,
                        "notifyGoals" to notifyGoals,
                        "notifyBedtime" to notifyBedtime,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userDoc(uid).set(
                    mapOf(
                        "userId" to uid,
                        "dailyGoalHours" to clampedGoal,
                        "focusStartHour" to clampedStart,
                        "focusEndHour" to clampedEnd,
                        "bedtimeHour" to clampedBedtime,
                        "themeMode" to themeMode.name,
                        "notifyFocus" to notifyFocus,
                        "notifyBreaks" to notifyBreaks,
                        "notifyGoals" to notifyGoals,
                        "notifyBedtime" to notifyBedtime,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertDailyRecord(uid: String, record: DailyRecord): Result<Unit> {
        val path = "users/$uid/dailyRecords/${record.dateKey}"
        return try {
            requireUserId(uid)
            val ref = userDoc(uid).collection("dailyRecords").document(record.dateKey)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "totalMinutes" to record.totalMinutes.coerceIn(0, 2880),
                        "appCount" to record.appCount.coerceIn(0, 500),
                        "educationalMinutes" to record.educationalMinutes.coerceIn(0, 2880),
                        "productivityMinutes" to record.productivityMinutes.coerceIn(0, 2880),
                        "socialMediaMinutes" to record.socialMediaMinutes.coerceIn(0, 2880),
                        "entertainmentMinutes" to record.entertainmentMinutes.coerceIn(0, 2880),
                        "gamingMinutes" to record.gamingMinutes.coerceIn(0, 2880),
                        "otherMinutes" to record.otherMinutes.coerceIn(0, 2880),
                        "wellnessScore" to record.wellnessScore.coerceIn(0, 100),
                        "longSessions" to record.longSessions.coerceIn(0, 200),
                        "rapidReopens" to record.rapidReopens.coerceIn(0, 1000),
                        "focusWindowMinutes" to record.focusWindowMinutes.coerceIn(0, 1440),
                        "lateNightMinutes" to record.lateNightMinutes.coerceIn(0, 720),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "dateKey" to record.dateKey,
                        "totalMinutes" to record.totalMinutes.coerceIn(0, 2880),
                        "appCount" to record.appCount.coerceIn(0, 500),
                        "educationalMinutes" to record.educationalMinutes.coerceIn(0, 2880),
                        "productivityMinutes" to record.productivityMinutes.coerceIn(0, 2880),
                        "socialMediaMinutes" to record.socialMediaMinutes.coerceIn(0, 2880),
                        "entertainmentMinutes" to record.entertainmentMinutes.coerceIn(0, 2880),
                        "gamingMinutes" to record.gamingMinutes.coerceIn(0, 2880),
                        "otherMinutes" to record.otherMinutes.coerceIn(0, 2880),
                        "wellnessScore" to record.wellnessScore.coerceIn(0, 100),
                        "longSessions" to record.longSessions.coerceIn(0, 200),
                        "rapidReopens" to record.rapidReopens.coerceIn(0, 1000),
                        "focusWindowMinutes" to record.focusWindowMinutes.coerceIn(0, 1440),
                        "lateNightMinutes" to record.lateNightMinutes.coerceIn(0, 720),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertAppUsage(uid: String, record: AppUsageRecord): Result<Unit> {
        val docId = if (record.id.isNotBlank() && record.id.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
            record.id
        } else {
            safeId("${record.dateKey}_${record.packageName}")
        }
        val path = "users/$uid/appUsage/$docId"
        return try {
            requireUserId(uid)
            val safePackage = record.packageName.trim().ifBlank { "manual.entry" }.take(160)
            val safeAppName = record.appName.trim().ifBlank { "App" }.take(80)
            val ref = userDoc(uid).collection("appUsage").document(docId)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "appName" to safeAppName,
                        "dateKey" to record.dateKey,
                        "minutes" to record.minutes.coerceIn(0, 1440),
                        "launchCount" to record.launchCount.coerceIn(0, 5000),
                        "longestSessionMinutes" to record.longestSessionMinutes.coerceIn(0, 1440),
                        "category" to record.resolvedCategory().name,
                        "manual" to record.manual,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "packageName" to safePackage,
                        "appName" to safeAppName,
                        "dateKey" to record.dateKey,
                        "minutes" to record.minutes.coerceIn(0, 1440),
                        "launchCount" to record.launchCount.coerceIn(0, 5000),
                        "longestSessionMinutes" to record.longestSessionMinutes.coerceIn(0, 1440),
                        "category" to record.resolvedCategory().name,
                        "manual" to record.manual,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAppUsage(uid: String, entryId: String): Result<Unit> {
        val path = "users/$uid/appUsage/$entryId"
        return try {
            requireUserId(uid)
            userDoc(uid).collection("appUsage").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setAppCategoryOverride(
        uid: String,
        packageName: String,
        appName: String,
        category: AppCategory
    ): Result<Unit> {
        val docId = safeId(packageName)
        val path = "users/$uid/appCategories/$docId"
        return try {
            requireUserId(uid)
            val ref = userDoc(uid).collection("appCategories").document(docId)
            val safePkg = packageName.trim().take(160)
            val safeName = appName.trim().ifBlank { safePkg }.take(80)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "appName" to safeName,
                        "category" to category.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "packageName" to safePkg,
                        "appName" to safeName,
                        "category" to category.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addFeedbackItem(
        uid: String,
        title: String,
        body: String,
        type: FeedbackType,
        dateKey: String
    ): Result<Unit> {
        val docId = "fb_${UUID.randomUUID().toString().replace("-", "")}"
        val path = "users/$uid/feedbackItems/$docId"
        return try {
            requireUserId(uid)
            userDoc(uid).collection("feedbackItems").document(docId).set(
                mapOf(
                    "title" to title.trim().ifBlank { "Suggestion" }.take(120),
                    "body" to body.trim().ifBlank { "Stay mindful of your screen habits." }.take(1000),
                    "feedbackType" to type.name,
                    "dateKey" to dateKey,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveReportSnapshot(
        uid: String,
        startDate: String,
        endDate: String,
        totalMinutes: Int,
        dailyAverageMinutes: Int,
        topAppName: String,
        topCategory: String,
        wellnessScore: Int,
        trendPercent: Int
    ): Result<Unit> {
        val docId = "rep_${UUID.randomUUID().toString().replace("-", "")}"
        val path = "users/$uid/weeklyReports/$docId"
        return try {
            requireUserId(uid)
            userDoc(uid).collection("weeklyReports").document(docId).set(
                mapOf(
                    "startDate" to startDate,
                    "endDate" to endDate,
                    "totalMinutes" to totalMinutes.coerceIn(0, 200000).toLong(),
                    "dailyAverageMinutes" to dailyAverageMinutes.coerceIn(0, 2880).toLong(),
                    "topAppName" to topAppName.trim().ifBlank { "None" }.take(80),
                    "topCategory" to topCategory.trim().ifBlank { "Other" }.take(40),
                    "wellnessScore" to wellnessScore.coerceIn(0, 100).toLong(),
                    "trendPercent" to trendPercent.coerceIn(-100, 1000).toLong(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveHabitLog(uid: String, dateKey: String, completedIndices: Set<Int>): Result<Unit> {
        val path = "users/$uid/habits/$dateKey"
        return try {
            requireUserId(uid)
            val indicesList = completedIndices.sorted().take(10).map { it.toLong() }
            val ref = userDoc(uid).collection("habits").document(dateKey)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "completedIndices" to indicesList,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "dateKey" to dateKey,
                        "completedIndices" to indicesList,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAssessment(uid: String, score: Int, level: String, dateKey: String): Result<Unit> {
        val docId = "quiz_${UUID.randomUUID().toString().replace("-", "")}"
        val path = "users/$uid/assessments/$docId"
        return try {
            requireUserId(uid)
            userDoc(uid).collection("assessments").document(docId).set(
                mapOf(
                    "score" to score.coerceIn(0, 45).toLong(),
                    "level" to if (level in listOf("Low", "Moderate", "High")) level else "Low",
                    "dateKey" to dateKey,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(uid: String): Result<Unit> {
        val subcollections = listOf(
            "dailyRecords",
            "appUsage",
            "appCategories",
            "feedbackItems",
            "weeklyReports",
            "habits",
            "assessments"
        )
        return try {
            requireUserId(uid)
            subcollections.forEach { name ->
                val docs = userDoc(uid).collection(name).get().await().documents
                docs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
