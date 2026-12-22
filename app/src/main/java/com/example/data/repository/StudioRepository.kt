package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ConnectedAccount
import com.example.data.model.CreatorPreferences
import com.example.data.model.ProjectStatus
import com.example.data.model.ScheduledPost
import com.example.data.model.SourceType
import com.example.data.model.VideoProject
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Authenticated user changed; refusing cross-user access." }
        return uid
    }

    fun observeProjects(userId: String): Flow<List<VideoProject>> =
        db.collection("users").document(userId).collection("projects")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(VideoProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeSchedules(userId: String): Flow<List<ScheduledPost>> =
        db.collection("users").document(userId).collection("schedules")
            .orderBy("scheduledForEpochMs", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ScheduledPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeAccounts(userId: String): Flow<List<ConnectedAccount>> =
        db.collection("users").document(userId).collection("accounts")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ConnectedAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observePreferences(userId: String): Flow<CreatorPreferences?> =
        db.collection("users").document(userId).collection("settings").document("preferences")
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(CreatorPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }

    suspend fun createProject(
        userId: String,
        title: String,
        sourceType: SourceType,
        sourceUriOrUrl: String,
        durationMs: Long,
        sourceWidth: Long,
        sourceHeight: Long
    ): Result<String> {
        val docId = "proj_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/projects/$docId"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().ifBlank { "Untitled Creator Clip" }.take(140)
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "sourceType" to sourceType.name,
                "sourceUriOrUrl" to sourceUriOrUrl.take(1000),
                "durationMs" to durationMs.coerceIn(0L, 86_400_000L),
                "sourceWidth" to sourceWidth.coerceIn(0L, 16384L),
                "sourceHeight" to sourceHeight.coerceIn(0L, 16384L),
                "status" to ProjectStatus.IMPORTED.name,
                "editSummary" to "",
                "colorPreset" to "CINEMATIC_CYAN",
                "musicMood" to "AMBIENT_TECH",
                "removePauses" to true,
                "enableSubtitles" to true,
                "enableIntroOutro" to true,
                "enableAudioBoost" to true,
                "introTitle" to "",
                "outroCallToAction" to "",
                "export16x9Path" to "",
                "export9x16Path" to "",
                "export1x1Path" to "",
                "thumbnailPath" to "",
                "reelCoverPath" to "",
                "ytTitle" to "",
                "ytDescription" to "",
                "ytTags" to emptyList<String>(),
                "ytHashtags" to emptyList<String>(),
                "ytChapters" to "",
                "ytPinnedComment" to "",
                "igCaption" to "",
                "igHashtags" to emptyList<String>(),
                "igShortDesc" to "",
                "igCoverText" to "",
                "igEngagementCaption" to "",
                "subtitlesJson" to "[]",
                "trimSegmentsJson" to "[]",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("projects").document(docId)
                .set(payload)
                .await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProjectFields(
        userId: String,
        projectId: String,
        updates: Map<String, Any>
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId(userId)
            require(projectId.isNotBlank()) { "Project ID cannot be blank" }
            val sanitized = sanitizeProjectUpdates(updates).toMutableMap()
            sanitized["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("users").document(uid).collection("projects").document(projectId)
                .update(sanitized)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId(userId)
            require(projectId.isNotBlank()) { "Project ID cannot be blank" }
            db.collection("users").document(uid).collection("projects").document(projectId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createSchedule(
        userId: String,
        schedule: ScheduledPost
    ): Result<String> {
        val docId = "sched_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/schedules/$docId"
        return try {
            val uid = requireUserId(userId)
            require(schedule.projectId.isNotBlank()) { "Schedule must reference an existing project" }
            val payload = mapOf(
                "userId" to uid,
                "projectId" to schedule.projectId.take(128),
                "projectTitle" to schedule.projectTitle.ifBlank { "Untitled" }.take(140),
                "platform" to schedule.platform,
                "privacyStatus" to schedule.privacyStatus,
                "scheduledForEpochMs" to schedule.scheduledForEpochMs.coerceAtLeast(0L),
                "publishStatus" to schedule.publishStatus,
                "remoteMediaId" to schedule.remoteMediaId.take(200),
                "remoteUrl" to schedule.remoteUrl.take(500),
                "statusDetail" to schedule.statusDetail.take(500),
                "approvedByCreator" to schedule.approvedByCreator,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("schedules").document(docId)
                .set(payload)
                .await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSchedule(
        userId: String,
        scheduleId: String,
        updates: Map<String, Any>
    ): Result<Unit> {
        val path = "users/$userId/schedules/$scheduleId"
        return try {
            val uid = requireUserId(userId)
            require(scheduleId.isNotBlank()) { "Schedule ID cannot be blank" }
            val allowed = setOf(
                "projectTitle", "privacyStatus", "scheduledForEpochMs",
                "publishStatus", "remoteMediaId", "remoteUrl", "statusDetail", "approvedByCreator"
            )
            val filtered = updates.filterKeys { it in allowed }.toMutableMap()
            filtered["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("users").document(uid).collection("schedules").document(scheduleId)
                .update(filtered)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertAccount(
        userId: String,
        accountId: String,
        account: ConnectedAccount
    ): Result<Unit> {
        val path = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("accounts").document(accountId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "handle" to account.handle.ifBlank { "Account" }.take(100),
                        "accountType" to account.accountType,
                        "connectionState" to account.connectionState,
                        "capabilityNote" to account.capabilityNote.take(400),
                        "subscribersOrFollowers" to account.subscribersOrFollowers.coerceAtLeast(0L),
                        "totalViews" to account.totalViews.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "platform" to account.platform,
                        "handle" to account.handle.ifBlank { "Account" }.take(100),
                        "accountType" to account.accountType,
                        "connectionState" to account.connectionState,
                        "capabilityNote" to account.capabilityNote.take(400),
                        "subscribersOrFollowers" to account.subscribersOrFollowers.coerceAtLeast(0L),
                        "totalViews" to account.totalViews.coerceAtLeast(0L),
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

    suspend fun savePreferences(
        userId: String,
        prefs: CreatorPreferences
    ): Result<Unit> {
        val path = "users/$userId/settings/preferences"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("settings").document("preferences")
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "defaultExportResolution" to prefs.defaultExportResolution,
                        "defaultMusicMood" to prefs.defaultMusicMood,
                        "autoGenerateSubtitles" to prefs.autoGenerateSubtitles,
                        "autoGenerateThumbnails" to prefs.autoGenerateThumbnails,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "defaultExportResolution" to prefs.defaultExportResolution,
                        "defaultMusicMood" to prefs.defaultMusicMood,
                        "autoGenerateSubtitles" to prefs.autoGenerateSubtitles,
                        "autoGenerateThumbnails" to prefs.autoGenerateThumbnails,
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

    private fun sanitizeProjectUpdates(updates: Map<String, Any>): Map<String, Any> {
        val out = mutableMapOf<String, Any>()
        updates.forEach { (k, v) ->
            when (k) {
                "title" -> out[k] = (v as? String).orEmpty().ifBlank { "Untitled" }.take(140)
                "sourceUriOrUrl" -> out[k] = (v as? String).orEmpty().take(1000)
                "editSummary" -> out[k] = (v as? String).orEmpty().take(2000)
                "introTitle", "outroCallToAction", "ytTitle" ->
                    out[k] = (v as? String).orEmpty().take(120)
                "export16x9Path", "export9x16Path", "export1x1Path", "thumbnailPath", "reelCoverPath" ->
                    out[k] = (v as? String).orEmpty().take(500)
                "ytDescription" -> out[k] = (v as? String).orEmpty().take(5000)
                "ytChapters" -> out[k] = (v as? String).orEmpty().take(3000)
                "ytPinnedComment" -> out[k] = (v as? String).orEmpty().take(1000)
                "igCaption" -> out[k] = (v as? String).orEmpty().take(2200)
                "igShortDesc", "igEngagementCaption" -> out[k] = (v as? String).orEmpty().take(500)
                "igCoverText" -> out[k] = (v as? String).orEmpty().take(100)
                "subtitlesJson" -> out[k] = (v as? String).orEmpty().take(12000)
                "trimSegmentsJson" -> out[k] = (v as? String).orEmpty().take(8000)
                "ytTags" -> out[k] = (v as? List<*>)?.mapNotNull { it as? String }?.take(25) ?: emptyList<String>()
                "ytHashtags" -> out[k] = (v as? List<*>)?.mapNotNull { it as? String }?.take(20) ?: emptyList<String>()
                "igHashtags" -> out[k] = (v as? List<*>)?.mapNotNull { it as? String }?.take(30) ?: emptyList<String>()
                "sourceType", "status", "colorPreset", "musicMood",
                "durationMs", "sourceWidth", "sourceHeight",
                "removePauses", "enableSubtitles", "enableIntroOutro", "enableAudioBoost" -> out[k] = v
            }
        }
        return out
    }
}
