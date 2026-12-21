package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AllTimeLeaderboardEntry
import com.example.data.CloutRepository
import com.example.data.DailyLeaderboardEntry
import com.example.data.LocalGamePrefs
import com.example.data.RunSubmissionResult
import com.example.data.UiState
import com.example.data.UserPreferences
import com.example.data.UserProfile
import com.example.game.GameCatalog
import com.example.game.GameMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab {
    PLAY,
    RANKS,
    SKINS,
    LIVE,
}

class CloutViewModel(
    private val repository: CloutRepository,
    private val preferences: UserPreferences,
    private val currentUserId: String,
    private val initialDisplayName: String,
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
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LocalGamePrefs(),
        )

    private val fallbackProfile = UserProfile(
        id = currentUserId,
        userId = currentUserId,
        displayName = initialDisplayName.trim().take(30).ifBlank { "CloutPilot" },
        avatarId = "capy",
        equippedSkinId = "neon_lime",
        unlockedSkins = listOf("neon_lime", "cyber_cyan"),
    )

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            UiState.Success(profile ?: fallbackProfile)
        }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(fallbackProfile),
        )

    val allTimeBoardState: StateFlow<UiState<List<AllTimeLeaderboardEntry>>> =
        repository.observeAllTimeLeaderboard(currentUserId)
            .map<List<AllTimeLeaderboardEntry>, UiState<List<AllTimeLeaderboardEntry>>> {
                UiState.Success(it)
            }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing all-time leaderboard", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load global leaderboard"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val dailyBoardState: StateFlow<UiState<List<DailyLeaderboardEntry>>> =
        repository.observeDailyLeaderboard(currentUserId, todayKey)
            .map<List<DailyLeaderboardEntry>, UiState<List<DailyLeaderboardEntry>>> {
                UiState.Success(it)
            }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing daily leaderboard", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load daily leaderboard"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(currentUserId, initialDisplayName)
                .onSuccess {
                    val guest = preferences.guestProfileFlow.first()
                    if (guest.totalRuns > 0L || guest.highScore > 0L || guest.bestDailyScore > 0L) {
                        repository.mergeGuestProgress(currentUserId, guest)
                            .onSuccess { merged ->
                                if (merged) {
                                    preferences.clearGuestProgress()
                                    showToast("Guest progress synced to cloud!")
                                }
                            }
                    }
                }
                .onFailure { error ->
                    Log.w(TAG, "Initial profile ensure failed: ${error.message}")
                }
        }
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun selectMode(mode: GameMode) {
        _selectedMode.value = mode
    }

    fun setArModeEnabled(enabled: Boolean) {
        _arModeEnabled.value = enabled
        if (enabled && _reactionCamEnabled.value) {
            _reactionCamEnabled.value = false
        }
    }

    fun setStreamOverlayEnabled(enabled: Boolean) {
        _streamOverlayEnabled.value = enabled
        if (!enabled) {
            _reactionCamEnabled.value = false
        }
    }

    fun setReactionCamEnabled(enabled: Boolean) {
        _reactionCamEnabled.value = enabled
        if (enabled && _arModeEnabled.value) {
            _arModeEnabled.value = false
        }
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

    fun currentProfile(): UserProfile {
        return (profileState.value as? UiState.Success)?.data ?: fallbackProfile
    }

    fun selectAvatar(avatarId: String) {
        val profile = currentProfile()
        if (profile.avatarId == avatarId) return
        viewModelScope.launch {
            val res = repository.updateLoadout(
                userId = currentUserId,
                displayName = profile.displayName,
                avatarId = avatarId,
                equippedSkinId = profile.equippedSkinId,
            )
            res.onSuccess {
                showToast("Equipped ${GameCatalog.avatarById(avatarId).name}")
            }.onFailure {
                showToast("Could not update avatar right now")
            }
        }
    }

    fun equipSkin(skinId: String) {
        val profile = currentProfile()
        val skin = GameCatalog.skinById(skinId)
        val unlocked = skinId in profile.unlockedSkins || skin.isUnlockedBy(profile)
        if (!unlocked) {
            showToast("Unlock: ${skin.unlockLabel}")
            return
        }
        viewModelScope.launch {
            val res = repository.updateLoadout(
                userId = currentUserId,
                displayName = profile.displayName,
                avatarId = profile.avatarId,
                equippedSkinId = skinId,
            )
            res.onSuccess {
                showToast("Equipped ${skin.name} aura")
            }.onFailure {
                showToast("Could not save skin")
            }
        }
    }

    fun updateDisplayName(newName: String) {
        val cleaned = newName.trim().replace(Regex("\\s+"), " ").take(30)
        if (cleaned.length < 2) {
            showToast("Tag must be 2–30 characters")
            return
        }
        val profile = currentProfile()
        viewModelScope.launch {
            val res = repository.updateLoadout(
                userId = currentUserId,
                displayName = cleaned,
                avatarId = profile.avatarId,
                equippedSkinId = profile.equippedSkinId,
            )
            res.onSuccess {
                showToast("Gamer tag updated to $cleaned")
            }.onFailure {
                showToast("Could not update gamer tag")
            }
        }
    }

    fun submitRun(
        score: Int,
        pipesCleared: Int,
        maxCombo: Int,
        mode: GameMode,
        arEnabled: Boolean,
        streamOverlayEnabled: Boolean,
    ) {
        val profile = currentProfile()
        viewModelScope.launch {
            val result = repository.recordRunAndSync(
                currentProfile = profile,
                score = score,
                pipesCleared = pipesCleared,
                maxCombo = maxCombo,
                mode = mode,
                arEnabled = arEnabled,
                streamOverlayEnabled = streamOverlayEnabled,
            )
            result.onSuccess { submission ->
                _lastSubmission.value = submission
                when {
                    submission.newlyUnlockedSkins.isNotEmpty() -> {
                        val name = GameCatalog.skinById(submission.newlyUnlockedSkins.first()).name
                        showToast("Unlocked skin: $name")
                    }
                    submission.newlyUnlockedAchievements.isNotEmpty() -> {
                        val title = GameCatalog.achievements.firstOrNull {
                            it.id == submission.newlyUnlockedAchievements.first()
                        }?.title ?: "Achievement"
                        showToast("Unlocked: $title")
                    }
                }
            }.onFailure {
                showToast("Score finished locally (cloud sync unavailable)")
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

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    private companion object {
        const val TAG = "CloutVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
