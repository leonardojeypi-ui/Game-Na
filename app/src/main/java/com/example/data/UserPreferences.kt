package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.GameCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cloutDataStore by preferencesDataStore(name = "clout_flap_prefs")

data class LocalGamePrefs(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val creatorHandle: String = "@cloutplayer",
    val targetPlatform: String = "TikTok Live",
    val streamSafeGuides: Boolean = true,
)

class UserPreferences(private val context: Context) {
    private val soundKey = booleanPreferencesKey("sound_enabled")
    private val hapticsKey = booleanPreferencesKey("haptics_enabled")
    private val handleKey = stringPreferencesKey("creator_handle")
    private val platformKey = stringPreferencesKey("target_platform")
    private val safeGuidesKey = booleanPreferencesKey("stream_safe_guides")

    // Local guest profile keys (never requires sign-in)
    private val guestNameKey = stringPreferencesKey("guest_display_name")
    private val guestAvatarKey = stringPreferencesKey("guest_avatar_id")
    private val guestSkinKey = stringPreferencesKey("guest_skin_id")
    private val guestHighScoreKey = longPreferencesKey("guest_high_score")
    private val guestDailyBestKey = longPreferencesKey("guest_daily_best")
    private val guestTotalRunsKey = longPreferencesKey("guest_total_runs")
    private val guestTotalPipesKey = longPreferencesKey("guest_total_pipes")
    private val guestBestComboKey = longPreferencesKey("guest_best_combo")
    private val guestDailyStreakKey = longPreferencesKey("guest_daily_streak")
    private val guestLastDailyDateKey = stringPreferencesKey("guest_last_daily_date")
    private val guestArRunsKey = longPreferencesKey("guest_ar_runs")
    private val guestStreamRunsKey = longPreferencesKey("guest_stream_runs")
    private val guestUnlockedSkinsKey = stringSetPreferencesKey("guest_unlocked_skins")
    private val guestUnlockedAchKey = stringSetPreferencesKey("guest_unlocked_ach")

    val prefsFlow: Flow<LocalGamePrefs> = context.cloutDataStore.data.map { p ->
        LocalGamePrefs(
            soundEnabled = p[soundKey] ?: true,
            hapticsEnabled = p[hapticsKey] ?: true,
            creatorHandle = p[handleKey] ?: "@cloutplayer",
            targetPlatform = p[platformKey] ?: "TikTok Live",
            streamSafeGuides = p[safeGuidesKey] ?: true,
        )
    }

    val guestProfileFlow: Flow<UserProfile> = context.cloutDataStore.data.map { p ->
        val raw = UserProfile(
            id = "guest",
            userId = "guest",
            displayName = p[guestNameKey] ?: "GuestPilot",
            avatarId = p[guestAvatarKey] ?: "capy",
            equippedSkinId = p[guestSkinKey] ?: "neon_lime",
            highScore = p[guestHighScoreKey] ?: 0L,
            bestDailyScore = p[guestDailyBestKey] ?: 0L,
            totalRuns = p[guestTotalRunsKey] ?: 0L,
            totalPipes = p[guestTotalPipesKey] ?: 0L,
            bestCombo = p[guestBestComboKey] ?: 0L,
            dailyStreak = p[guestDailyStreakKey] ?: 0L,
            lastDailyDate = p[guestLastDailyDateKey]?.takeIf { it.length == 10 },
            arRunsCount = p[guestArRunsKey] ?: 0L,
            streamRunsCount = p[guestStreamRunsKey] ?: 0L,
            unlockedSkins = p[guestUnlockedSkinsKey]?.toList()?.ifEmpty { null }
                ?: listOf("neon_lime", "cyber_cyan"),
            unlockedAchievements = p[guestUnlockedAchKey]?.toList() ?: emptyList(),
        )
        val (skins, achs) = GameCatalog.evaluateUnlocks(raw)
        raw.copy(unlockedSkins = skins, unlockedAchievements = achs)
    }

    suspend fun saveGuestProfile(profile: UserProfile) {
        context.cloutDataStore.edit { p ->
            p[guestNameKey] = profile.displayName.trim().take(30).ifBlank { "GuestPilot" }
            p[guestAvatarKey] = profile.avatarId
            p[guestSkinKey] = profile.equippedSkinId
            p[guestHighScoreKey] = profile.highScore.coerceIn(0L, 100000L)
            p[guestDailyBestKey] = profile.bestDailyScore.coerceIn(0L, 100000L)
            p[guestTotalRunsKey] = profile.totalRuns.coerceAtLeast(0L)
            p[guestTotalPipesKey] = profile.totalPipes.coerceAtLeast(0L)
            p[guestBestComboKey] = profile.bestCombo.coerceAtLeast(0L)
            p[guestDailyStreakKey] = profile.dailyStreak.coerceAtLeast(0L)
            if (!profile.lastDailyDate.isNullOrBlank() && profile.lastDailyDate.length == 10) {
                p[guestLastDailyDateKey] = profile.lastDailyDate
            }
            p[guestArRunsKey] = profile.arRunsCount.coerceAtLeast(0L)
            p[guestStreamRunsKey] = profile.streamRunsCount.coerceAtLeast(0L)
            p[guestUnlockedSkinsKey] = profile.unlockedSkins.toSet()
            p[guestUnlockedAchKey] = profile.unlockedAchievements.toSet()
        }
    }

    suspend fun clearGuestProgress() {
        context.cloutDataStore.edit { p ->
            p.remove(guestNameKey)
            p.remove(guestAvatarKey)
            p.remove(guestSkinKey)
            p.remove(guestHighScoreKey)
            p.remove(guestDailyBestKey)
            p.remove(guestTotalRunsKey)
            p.remove(guestTotalPipesKey)
            p.remove(guestBestComboKey)
            p.remove(guestDailyStreakKey)
            p.remove(guestLastDailyDateKey)
            p.remove(guestArRunsKey)
            p.remove(guestStreamRunsKey)
            p.remove(guestUnlockedSkinsKey)
            p.remove(guestUnlockedAchKey)
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.cloutDataStore.edit { it[soundKey] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.cloutDataStore.edit { it[hapticsKey] = enabled }
    }

    suspend fun setCreatorHandle(handle: String) {
        val cleaned = handle.trim().take(28).ifBlank { "@cloutplayer" }
        context.cloutDataStore.edit { it[handleKey] = cleaned }
    }

    suspend fun setTargetPlatform(platform: String) {
        context.cloutDataStore.edit { it[platformKey] = platform }
    }

    suspend fun setStreamSafeGuides(enabled: Boolean) {
        context.cloutDataStore.edit { it[safeGuidesKey] = enabled }
    }
}
