package com.example.data

import android.content.Context
import com.example.R
import com.example.game.GameCatalog
import com.example.game.GameMode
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

data class RunSubmissionResult(
    val isNewAllTimeBest: Boolean,
    val isNewDailyBest: Boolean,
    val newlyUnlockedSkins: List<String>,
    val newlyUnlockedAchievements: List<String>,
    val syncedToCloud: Boolean,
    val updatedProfile: UserProfile,
)

class CloutRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun sanitizeDisplayName(raw: String?): String {
        val trimmed = raw?.trim().orEmpty().replace(Regex("\\s+"), " ")
        return trimmed.take(30).ifBlank { "CloutPilot" }
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    fun observeAllTimeLeaderboard(currentUserId: String): Flow<List<AllTimeLeaderboardEntry>> = flow {
        val query = db.collection("leaderboard_alltime")
            .whereEqualTo("visibility", "public")
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AllTimeLeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<AllTimeLeaderboardEntry> { it.score }
                            .thenByDescending { it.bestCombo }
                    ).take(50)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, currentUserId, OperationType.LIST, "leaderboard_alltime")
                    throw error
                }
        )
    }

    fun observeDailyLeaderboard(currentUserId: String, dateKey: String): Flow<List<DailyLeaderboardEntry>> = flow {
        val query = db.collection("leaderboard_daily")
            .whereEqualTo("visibility", "public")
            .whereEqualTo("challengeDate", dateKey)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyLeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.score }.take(50)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, currentUserId, OperationType.LIST, "leaderboard_daily")
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(userId: String, suggestedName: String?): Result<UserProfile> {
        val docRef = db.collection("users").document(userId)
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val parsed = existingSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                if (parsed != null) return Result.success(parsed)
            }
            val safeName = sanitizeDisplayName(suggestedName)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "avatarId" to "capy",
                "equippedSkinId" to "neon_lime",
                "highScore" to 0L,
                "bestDailyScore" to 0L,
                "totalRuns" to 0L,
                "totalPipes" to 0L,
                "bestCombo" to 0L,
                "dailyStreak" to 0L,
                "arRunsCount" to 0L,
                "streamRunsCount" to 0L,
                "unlockedSkins" to listOf("neon_lime", "cyber_cyan"),
                "unlockedAchievements" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            val fresh = UserProfile(
                id = uid,
                userId = uid,
                displayName = safeName,
                avatarId = "capy",
                equippedSkinId = "neon_lime",
                unlockedSkins = listOf("neon_lime", "cyber_cyan"),
            )
            Result.success(fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateLoadout(
        userId: String,
        displayName: String,
        avatarId: String,
        equippedSkinId: String,
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId)
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val safeName = sanitizeDisplayName(displayName)
            val safeAvatar = avatarId.trim().take(40).ifBlank { "capy" }
            val safeSkin = equippedSkinId.trim().take(40).ifBlank { "neon_lime" }
            docRef.update(
                mapOf(
                    "displayName" to safeName,
                    "avatarId" to safeAvatar,
                    "equippedSkinId" to safeSkin,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun mergeGuestProgress(
        userId: String,
        guestProfile: UserProfile,
    ): Result<Boolean> {
        if (guestProfile.totalRuns <= 0L && guestProfile.highScore <= 0L && guestProfile.bestDailyScore <= 0L) {
            return Result.success(false)
        }
        val docRef = db.collection("users").document(userId)
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val existingSnap = docRef.get().await()
            val cloud = existingSnap.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.success(false)

            val mergedHigh = maxOf(cloud.highScore, guestProfile.highScore).coerceIn(0L, 100000L)
            val mergedDaily = maxOf(cloud.bestDailyScore, guestProfile.bestDailyScore).coerceIn(0L, 100000L)
            val mergedRuns = (cloud.totalRuns + guestProfile.totalRuns).coerceAtMost(1_000_000L)
            val mergedPipes = (cloud.totalPipes + guestProfile.totalPipes).coerceAtMost(10_000_000L)
            val mergedCombo = maxOf(cloud.bestCombo, guestProfile.bestCombo).coerceIn(0L, 5000L)
            val mergedAr = (cloud.arRunsCount + guestProfile.arRunsCount).coerceAtMost(1_000_000L)
            val mergedStream = (cloud.streamRunsCount + guestProfile.streamRunsCount).coerceAtMost(1_000_000L)
            val mergedStreak = maxOf(cloud.dailyStreak, guestProfile.dailyStreak).coerceAtMost(10_000L)
            val mergedLastDate = guestProfile.lastDailyDate?.takeIf {
                it.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")) && (cloud.lastDailyDate == null || it > cloud.lastDailyDate)
            } ?: cloud.lastDailyDate

            val tentative = cloud.copy(
                avatarId = if (cloud.totalRuns == 0L) guestProfile.avatarId else cloud.avatarId,
                equippedSkinId = if (cloud.totalRuns == 0L) guestProfile.equippedSkinId else cloud.equippedSkinId,
                highScore = mergedHigh,
                bestDailyScore = mergedDaily,
                totalRuns = mergedRuns,
                totalPipes = mergedPipes,
                bestCombo = mergedCombo,
                dailyStreak = mergedStreak,
                lastDailyDate = mergedLastDate,
                arRunsCount = mergedAr,
                streamRunsCount = mergedStream,
                unlockedSkins = (cloud.unlockedSkins + guestProfile.unlockedSkins).distinct().take(20),
                unlockedAchievements = (cloud.unlockedAchievements + guestProfile.unlockedAchievements).distinct().take(20),
            )
            val (skins, achs) = GameCatalog.evaluateUnlocks(tentative)

            val payload = mutableMapOf<String, Any?>(
                "avatarId" to tentative.avatarId,
                "equippedSkinId" to tentative.equippedSkinId,
                "highScore" to mergedHigh,
                "bestDailyScore" to mergedDaily,
                "totalRuns" to mergedRuns,
                "totalPipes" to mergedPipes,
                "bestCombo" to mergedCombo,
                "dailyStreak" to mergedStreak,
                "lastDailyDate" to mergedLastDate,
                "arRunsCount" to mergedAr,
                "streamRunsCount" to mergedStream,
                "unlockedSkins" to skins,
                "unlockedAchievements" to achs,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>

            docRef.update(payload).await()

            // Also publish merged high score to global all-time leaderboard if > 0
            if (mergedHigh > 0L) {
                val lbRef = db.collection("leaderboard_alltime").document(uid)
                val existingLb = lbRef.get().await()
                if (!existingLb.exists()) {
                    lbRef.set(
                        mapOf(
                            "userId" to uid,
                            "displayName" to sanitizeDisplayName(cloud.displayName),
                            "avatarId" to tentative.avatarId,
                            "skinId" to tentative.equippedSkinId,
                            "score" to mergedHigh,
                            "bestCombo" to mergedCombo,
                            "visibility" to "public",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    val prev = existingLb.getLong("score") ?: 0L
                    if (mergedHigh > prev) {
                        lbRef.update(
                            mapOf(
                                "displayName" to sanitizeDisplayName(cloud.displayName),
                                "avatarId" to tentative.avatarId,
                                "skinId" to tentative.equippedSkinId,
                                "score" to mergedHigh,
                                "bestCombo" to mergedCombo,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
            }

            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordRunAndSync(
        currentProfile: UserProfile,
        score: Int,
        pipesCleared: Int,
        maxCombo: Int,
        mode: GameMode,
        arEnabled: Boolean,
        streamOverlayEnabled: Boolean,
    ): Result<RunSubmissionResult> {
        val clampedScore = score.coerceIn(0, 100000).toLong()
        val clampedPipes = pipesCleared.coerceIn(0, 10000).toLong()
        val clampedCombo = maxCombo.coerceIn(0, 5000).toLong()
        val today = GameCatalog.utcDateKey(0)
        val yesterday = GameCatalog.utcDateKey(-1)

        val newHighScore = if (mode == GameMode.CLASSIC) maxOf(currentProfile.highScore, clampedScore) else currentProfile.highScore
        val newDailyBest = if (mode == GameMode.DAILY) maxOf(currentProfile.bestDailyScore, clampedScore) else currentProfile.bestDailyScore
        val newTotalRuns = (currentProfile.totalRuns + 1L).coerceAtMost(1_000_000L)
        val newTotalPipes = (currentProfile.totalPipes + clampedPipes).coerceAtMost(10_000_000L)
        val newBestCombo = maxOf(currentProfile.bestCombo, clampedCombo)
        val newArRuns = (currentProfile.arRunsCount + if (arEnabled) 1L else 0L).coerceAtMost(1_000_000L)
        val newStreamRuns = (currentProfile.streamRunsCount + if (streamOverlayEnabled) 1L else 0L).coerceAtMost(1_000_000L)

        val newStreak = when {
            mode != GameMode.DAILY -> currentProfile.dailyStreak
            currentProfile.lastDailyDate == today -> currentProfile.dailyStreak.coerceAtLeast(1L)
            currentProfile.lastDailyDate == yesterday -> (currentProfile.dailyStreak + 1L).coerceAtMost(10_000L)
            else -> 1L
        }
        val newLastDailyDate = if (mode == GameMode.DAILY) today else currentProfile.lastDailyDate

        val tentative = currentProfile.copy(
            highScore = newHighScore,
            bestDailyScore = newDailyBest,
            totalRuns = newTotalRuns,
            totalPipes = newTotalPipes,
            bestCombo = newBestCombo,
            dailyStreak = newStreak,
            lastDailyDate = newLastDailyDate,
            arRunsCount = newArRuns,
            streamRunsCount = newStreamRuns,
        )
        val (unlockedSkins, unlockedAchievements) = GameCatalog.evaluateUnlocks(tentative)
        val newlySkins = unlockedSkins.filter { it !in currentProfile.unlockedSkins }
        val newlyAch = unlockedAchievements.filter { it !in currentProfile.unlockedAchievements }
        val updatedProfile = tentative.copy(
            unlockedSkins = unlockedSkins,
            unlockedAchievements = unlockedAchievements,
        )

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("users").document(uid)
            docPath = profileRef.path

            val updatePayload = mutableMapOf<String, Any?>(
                "highScore" to newHighScore,
                "bestDailyScore" to newDailyBest,
                "totalRuns" to newTotalRuns,
                "totalPipes" to newTotalPipes,
                "bestCombo" to newBestCombo,
                "dailyStreak" to newStreak,
                "lastDailyDate" to newLastDailyDate,
                "arRunsCount" to newArRuns,
                "streamRunsCount" to newStreamRuns,
                "unlockedSkins" to unlockedSkins,
                "unlockedAchievements" to unlockedAchievements,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>

            profileRef.update(updatePayload).await()

            var isNewAllTime = false
            var isNewDaily = false

            if (mode == GameMode.CLASSIC && clampedScore > 0L) {
                val lbRef = db.collection("leaderboard_alltime").document(uid)
                docPath = lbRef.path
                val existingLb = lbRef.get().await()
                if (!existingLb.exists()) {
                    isNewAllTime = true
                    lbRef.set(
                        mapOf(
                            "userId" to uid,
                            "displayName" to sanitizeDisplayName(updatedProfile.displayName),
                            "avatarId" to updatedProfile.avatarId,
                            "skinId" to updatedProfile.equippedSkinId,
                            "score" to clampedScore,
                            "bestCombo" to newBestCombo,
                            "visibility" to "public",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    val prevScore = existingLb.getLong("score") ?: 0L
                    if (clampedScore > prevScore) {
                        isNewAllTime = true
                        lbRef.update(
                            mapOf(
                                "displayName" to sanitizeDisplayName(updatedProfile.displayName),
                                "avatarId" to updatedProfile.avatarId,
                                "skinId" to updatedProfile.equippedSkinId,
                                "score" to clampedScore,
                                "bestCombo" to newBestCombo,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
            }

            if (mode == GameMode.DAILY && clampedScore > 0L) {
                val challenge = GameCatalog.todayChallenge(today)
                val entryId = "${uid}_${today}"
                val dailyRef = db.collection("leaderboard_daily").document(entryId)
                docPath = dailyRef.path
                val existingDaily = dailyRef.get().await()
                if (!existingDaily.exists()) {
                    isNewDaily = true
                    dailyRef.set(
                        mapOf(
                            "userId" to uid,
                            "displayName" to sanitizeDisplayName(updatedProfile.displayName),
                            "avatarId" to updatedProfile.avatarId,
                            "skinId" to updatedProfile.equippedSkinId,
                            "score" to clampedScore,
                            "challengeDate" to today,
                            "challengeModifier" to challenge.modifierId,
                            "visibility" to "public",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    val prevDaily = existingDaily.getLong("score") ?: 0L
                    if (clampedScore > prevDaily) {
                        isNewDaily = true
                        dailyRef.update(
                            mapOf(
                                "displayName" to sanitizeDisplayName(updatedProfile.displayName),
                                "avatarId" to updatedProfile.avatarId,
                                "skinId" to updatedProfile.equippedSkinId,
                                "score" to clampedScore,
                                "challengeModifier" to challenge.modifierId,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
            }

            Result.success(
                RunSubmissionResult(
                    isNewAllTimeBest = isNewAllTime || (mode == GameMode.CLASSIC && clampedScore > currentProfile.highScore),
                    isNewDailyBest = isNewDaily || (mode == GameMode.DAILY && clampedScore > currentProfile.bestDailyScore),
                    newlyUnlockedSkins = newlySkins,
                    newlyUnlockedAchievements = newlyAch,
                    syncedToCloud = true,
                    updatedProfile = updatedProfile,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        expectedUid: String,
        operationType: OperationType,
        path: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: error
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
