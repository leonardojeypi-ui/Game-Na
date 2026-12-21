package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val avatarId: String = "capy",
    val equippedSkinId: String = "neon_lime",
    val highScore: Long = 0L,
    val bestDailyScore: Long = 0L,
    val totalRuns: Long = 0L,
    val totalPipes: Long = 0L,
    val bestCombo: Long = 0L,
    val dailyStreak: Long = 0L,
    val lastDailyDate: String? = null,
    val arRunsCount: Long = 0L,
    val streamRunsCount: Long = 0L,
    val unlockedSkins: List<String> = listOf("neon_lime", "cyber_cyan"),
    val unlockedAchievements: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AllTimeLeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val avatarId: String = "capy",
    val skinId: String = "neon_lime",
    val score: Long = 0L,
    val bestCombo: Long = 0L,
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DailyLeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val avatarId: String = "capy",
    val skinId: String = "neon_lime",
    val score: Long = 0L,
    val challengeDate: String = "",
    val challengeModifier: String = "classic",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
