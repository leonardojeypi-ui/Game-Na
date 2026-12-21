package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalGamePrefs
import com.example.data.RunSubmissionResult
import com.example.data.UserPreferences
import com.example.data.UserProfile
import com.example.game.GameCatalog
import com.example.game.GameMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Purely local ViewModel used while playing without signing in.
 * Zero Firestore references — avoids any unauthenticated queries or PERMISSION_DENIED errors.
 */
class GuestViewModel(
    private val preferences: UserPreferences,
) : ViewModel() {

    private val todayKey: String = GameCatalog.utcDateKey()
    val todayChallenge = GameCatalog.todayChallenge(todayKey)

    private val _activeTab = MutableStateFlow(AppTab.PLAY)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _selectedMode = MutableStateFlow(GameMode.CLASSIC)
    val selectedMode: StateFlow<GameMode> = _selectedMode.asStateFlow()

    private val _arModeEnabled = MutableStateFlow(false)
    val arModeEnabled: StateFlow<Boolean> = _arModeEnabled.asStateFlow()

    private val _streamOverlayEnabled = MutableStateFlow(false)
    val streamOverlayEnabled: StateFlow<Boolean> = _streamOverlayEnabled.asStateFlow()

    private val _reactionCamEnabled = MutableStateFlow(false)
    val reactionCamEnabled: StateFlow<Boolean> = _reactionCamEnabled.asStateFlow()

    private val _lastSubmission = MutableStateFlow<RunSubmissionResult?>(null)
    val lastSubmission: StateFlow<RunSubmissionResult?> = _lastSubmission.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val localPrefs: StateFlow<LocalGamePrefs> = preferences.prefsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = LocalGamePrefs(),
        )

    val guestProfile: StateFlow<UserProfile> = preferences.guestProfileFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserProfile(
                id = "guest",
                userId = "guest",
                displayName = "GuestPilot",
                avatarId = "capy",
                equippedSkinId = "neon_lime",
                unlockedSkins = listOf("neon_lime", "cyber_cyan"),
            ),
        )

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun selectMode(mode: GameMode) {
        _selectedMode.value = mode
    }

    fun setArModeEnabled(enabled: Boolean) {
        _arModeEnabled.value = enabled
        if (enabled && _reactionCamEnabled.value) _reactionCamEnabled.value = false
    }

    fun setStreamOverlayEnabled(enabled: Boolean) {
        _streamOverlayEnabled.value = enabled
        if (!enabled) _reactionCamEnabled.value = false
    }

    fun setReactionCamEnabled(enabled: Boolean) {
        _reactionCamEnabled.value = enabled
        if (enabled && _arModeEnabled.value) _arModeEnabled.value = false
    }

    fun clearLastSubmission() {
        _lastSubmission.value = null
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun selectAvatar(avatarId: String) {
        val current = guestProfile.value
        if (current.avatarId == avatarId) return
        viewModelScope.launch {
            preferences.saveGuestProfile(current.copy(avatarId = avatarId))
            showToast("Equipped ${GameCatalog.avatarById(avatarId).name}")
        }
    }

    fun equipSkin(skinId: String) {
        val current = guestProfile.value
        val skin = GameCatalog.skinById(skinId)
        val unlocked = skinId in current.unlockedSkins || skin.isUnlockedBy(current)
        if (!unlocked) {
            showToast("Unlock: ${skin.unlockLabel}")
            return
        }
        viewModelScope.launch {
            preferences.saveGuestProfile(current.copy(equippedSkinId = skinId))
            showToast("Equipped ${skin.name} aura")
        }
    }

    fun updateDisplayName(newName: String) {
        val cleaned = newName.trim().replace(Regex("\\s+"), " ").take(30)
        if (cleaned.length < 2) {
            showToast("Tag must be 2–30 characters")
            return
        }
        viewModelScope.launch {
            preferences.saveGuestProfile(guestProfile.value.copy(displayName = cleaned))
            showToast("Gamer tag saved locally as $cleaned")
        }
    }

    fun recordGuestRun(
        score: Int,
        pipesCleared: Int,
        maxCombo: Int,
        mode: GameMode,
        arEnabled: Boolean,
        streamOverlayEnabled: Boolean,
    ) {
        val current = guestProfile.value
        val clampedScore = score.coerceIn(0, 100000).toLong()
        val clampedPipes = pipesCleared.coerceIn(0, 10000).toLong()
        val clampedCombo = maxCombo.coerceIn(0, 5000).toLong()
        val today = GameCatalog.utcDateKey(0)
        val yesterday = GameCatalog.utcDateKey(-1)

        val newHighScore = if (mode == GameMode.CLASSIC) maxOf(current.highScore, clampedScore) else current.highScore
        val newDailyBest = if (mode == GameMode.DAILY) maxOf(current.bestDailyScore, clampedScore) else current.bestDailyScore
        val newStreak = when {
            mode != GameMode.DAILY -> current.dailyStreak
            current.lastDailyDate == today -> current.dailyStreak.coerceAtLeast(1L)
            current.lastDailyDate == yesterday -> (current.dailyStreak + 1L).coerceAtMost(10_000L)
            else -> 1L
        }
        val tentative = current.copy(
            highScore = newHighScore,
            bestDailyScore = newDailyBest,
            totalRuns = (current.totalRuns + 1L).coerceAtMost(1_000_000L),
            totalPipes = (current.totalPipes + clampedPipes).coerceAtMost(10_000_000L),
            bestCombo = maxOf(current.bestCombo, clampedCombo),
            dailyStreak = newStreak,
            lastDailyDate = if (mode == GameMode.DAILY) today else current.lastDailyDate,
            arRunsCount = (current.arRunsCount + if (arEnabled) 1L else 0L).coerceAtMost(1_000_000L),
            streamRunsCount = (current.streamRunsCount + if (streamOverlayEnabled) 1L else 0L).coerceAtMost(1_000_000L),
        )
        val (skins, achs) = GameCatalog.evaluateUnlocks(tentative)
        val newlySkins = skins.filter { it !in current.unlockedSkins }
        val newlyAchs = achs.filter { it !in current.unlockedAchievements }
        val updated = tentative.copy(unlockedSkins = skins, unlockedAchievements = achs)

        viewModelScope.launch {
            preferences.saveGuestProfile(updated)
            _lastSubmission.value = RunSubmissionResult(
                isNewAllTimeBest = mode == GameMode.CLASSIC && clampedScore > current.highScore,
                isNewDailyBest = mode == GameMode.DAILY && clampedScore > current.bestDailyScore,
                newlyUnlockedSkins = newlySkins,
                newlyUnlockedAchievements = newlyAchs,
                syncedToCloud = false,
                updatedProfile = updated,
            )
            when {
                newlySkins.isNotEmpty() -> {
                    val name = GameCatalog.skinById(newlySkins.first()).name
                    showToast("Unlocked skin: $name (saved locally)")
                }
                newlyAchs.isNotEmpty() -> {
                    val title = GameCatalog.achievements.firstOrNull { it.id == newlyAchs.first() }?.title ?: "Achievement"
                    showToast("Unlocked: $title")
                }
            }
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setSoundEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setHapticsEnabled(enabled) }
    }

    fun setCreatorHandle(handle: String) {
        viewModelScope.launch { preferences.setCreatorHandle(handle) }
    }

    fun setTargetPlatform(platform: String) {
        viewModelScope.launch { preferences.setTargetPlatform(platform) }
    }

    fun setStreamSafeGuides(enabled: Boolean) {
        viewModelScope.launch { preferences.setStreamSafeGuides(enabled) }
    }
}
