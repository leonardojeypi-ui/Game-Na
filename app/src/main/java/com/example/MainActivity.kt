package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.CloutRepository
import com.example.data.UiState
import com.example.data.UserPreferences
import com.example.data.UserProfile
import com.example.game.GameMode
import com.example.ui.AppTab
import com.example.ui.AuthScreen
import com.example.ui.CloudSaveSignInCard
import com.example.ui.CloutViewModel
import com.example.ui.GuestViewModel
import com.example.ui.LeaderboardScreen
import com.example.ui.LiveHubScreen
import com.example.ui.PlayScreen
import com.example.ui.SkinsScreen
import com.example.ui.theme.CloutFlapTheme
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DeepMidnight
import com.example.ui.theme.NeonLime
import com.example.ui.theme.SurfaceCardHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.VoidObsidian
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            CloutFlapTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var guestMode by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                guestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            val uid = user.uid
            val displayName = user.displayName ?: "CloutPilot"
            key(uid) {
                AuthenticatedAppShell(
                    currentUserId = uid,
                    initialDisplayName = displayName,
                )
            }
        }

        guestMode -> {
            GuestAppShell(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    guestMode = false
                },
            )
        }

        else -> {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    guestMode = false
                },
                onPlayAsGuest = {
                    guestMode = true
                },
            )
        }
    }
}

@Composable
private fun GuestAppShell(
    onAuthSuccess: () -> Unit,
) {
    val viewModel: GuestViewModel = viewModel(
        key = "guest_session",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                GuestViewModel(preferences = UserPreferences(app))
            }
        },
    )

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val arModeEnabled by viewModel.arModeEnabled.collectAsStateWithLifecycle()
    val streamOverlayEnabled by viewModel.streamOverlayEnabled.collectAsStateWithLifecycle()
    val reactionCamEnabled by viewModel.reactionCamEnabled.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val profile by viewModel.guestProfile.collectAsStateWithLifecycle()
    val lastSubmission by viewModel.lastSubmission.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    BackHandler(enabled = activeTab != AppTab.PLAY) {
        viewModel.selectTab(AppTab.PLAY)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = VoidObsidian,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            CloutBottomBar(activeTab = activeTab, onSelectTab = viewModel::selectTab)
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            when (activeTab) {
                AppTab.PLAY -> PlayScreen(
                    profile = profile,
                    selectedMode = selectedMode,
                    todayChallenge = viewModel.todayChallenge,
                    arModeEnabled = arModeEnabled,
                    streamOverlayEnabled = streamOverlayEnabled,
                    reactionCamEnabled = reactionCamEnabled,
                    localPrefs = localPrefs,
                    lastSubmission = lastSubmission,
                    onSelectMode = viewModel::selectMode,
                    onSetArMode = viewModel::setArModeEnabled,
                    onSetStreamOverlay = viewModel::setStreamOverlayEnabled,
                    onSelectAvatar = viewModel::selectAvatar,
                    onToggleSound = { viewModel.setSoundEnabled(!localPrefs.soundEnabled) },
                    onRunFinished = viewModel::recordGuestRun,
                    onClearLastSubmission = viewModel::clearLastSubmission,
                    isGuest = true,
                    onOpenCloudSave = { viewModel.selectTab(AppTab.RANKS) },
                )

                AppTab.RANKS -> LeaderboardScreen(
                    currentUserId = "guest",
                    profile = profile,
                    todayChallenge = viewModel.todayChallenge,
                    allTimeState = UiState.Success(emptyList()),
                    dailyState = UiState.Success(emptyList()),
                    creatorHandle = localPrefs.creatorHandle,
                    onPlayDaily = {
                        viewModel.selectMode(GameMode.DAILY)
                        viewModel.selectTab(AppTab.PLAY)
                    },
                    isGuest = true,
                    onSignInSuccess = onAuthSuccess,
                    onSignInError = viewModel::showToast,
                )

                AppTab.SKINS -> SkinsScreen(
                    profile = profile,
                    onSelectAvatar = viewModel::selectAvatar,
                    onEquipSkin = viewModel::equipSkin,
                    onSaveDisplayName = viewModel::updateDisplayName,
                    topBanner = {
                        CloudSaveSignInCard(
                            title = "Playing as Guest",
                            subtitle = "Avatars and unlocks save locally. Sign in with Google to sync to the cloud.",
                            accent = CyberCyan,
                            onAuthSuccess = onAuthSuccess,
                            onAuthError = viewModel::showToast,
                        )
                    },
                )

                AppTab.LIVE -> LiveHubScreen(
                    profile = profile,
                    localPrefs = localPrefs,
                    streamOverlayEnabled = streamOverlayEnabled,
                    reactionCamEnabled = reactionCamEnabled,
                    onSetStreamOverlay = viewModel::setStreamOverlayEnabled,
                    onSetReactionCam = viewModel::setReactionCamEnabled,
                    onSetSoundEnabled = viewModel::setSoundEnabled,
                    onSetHapticsEnabled = viewModel::setHapticsEnabled,
                    onSetStreamSafeGuides = viewModel::setStreamSafeGuides,
                    onSetTargetPlatform = viewModel::setTargetPlatform,
                    onSaveHandle = viewModel::setCreatorHandle,
                    onLaunchLiveGame = { viewModel.selectTab(AppTab.PLAY) },
                    onShowMessage = viewModel::showToast,
                    onSignOut = {},
                    isGuest = true,
                    onSignInSuccess = onAuthSuccess,
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    initialDisplayName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: CloutViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CloutViewModel(
                    repository = CloutRepository(db),
                    preferences = UserPreferences(app),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName,
                )
            }
        },
    )

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val arModeEnabled by viewModel.arModeEnabled.collectAsStateWithLifecycle()
    val streamOverlayEnabled by viewModel.streamOverlayEnabled.collectAsStateWithLifecycle()
    val reactionCamEnabled by viewModel.reactionCamEnabled.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val allTimeBoardState by viewModel.allTimeBoardState.collectAsStateWithLifecycle()
    val dailyBoardState by viewModel.dailyBoardState.collectAsStateWithLifecycle()
    val lastSubmission by viewModel.lastSubmission.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val profile: UserProfile = (profileState as? UiState.Success)?.data ?: viewModel.currentProfile()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    BackHandler(enabled = activeTab != AppTab.PLAY) {
        viewModel.selectTab(AppTab.PLAY)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = VoidObsidian,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            CloutBottomBar(activeTab = activeTab, onSelectTab = viewModel::selectTab)
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            when (activeTab) {
                AppTab.PLAY -> PlayScreen(
                    profile = profile,
                    selectedMode = selectedMode,
                    todayChallenge = viewModel.todayChallenge,
                    arModeEnabled = arModeEnabled,
                    streamOverlayEnabled = streamOverlayEnabled,
                    reactionCamEnabled = reactionCamEnabled,
                    localPrefs = localPrefs,
                    lastSubmission = lastSubmission,
                    onSelectMode = viewModel::selectMode,
                    onSetArMode = viewModel::setArModeEnabled,
                    onSetStreamOverlay = viewModel::setStreamOverlayEnabled,
                    onSelectAvatar = viewModel::selectAvatar,
                    onToggleSound = { viewModel.setSoundEnabled(!localPrefs.soundEnabled) },
                    onRunFinished = viewModel::submitRun,
                    onClearLastSubmission = viewModel::clearLastSubmission,
                )

                AppTab.RANKS -> LeaderboardScreen(
                    currentUserId = currentUserId,
                    profile = profile,
                    todayChallenge = viewModel.todayChallenge,
                    allTimeState = allTimeBoardState,
                    dailyState = dailyBoardState,
                    creatorHandle = localPrefs.creatorHandle,
                    onPlayDaily = {
                        viewModel.selectMode(GameMode.DAILY)
                        viewModel.selectTab(AppTab.PLAY)
                    },
                )

                AppTab.SKINS -> SkinsScreen(
                    profile = profile,
                    onSelectAvatar = viewModel::selectAvatar,
                    onEquipSkin = viewModel::equipSkin,
                    onSaveDisplayName = viewModel::updateDisplayName,
                )

                AppTab.LIVE -> LiveHubScreen(
                    profile = profile,
                    localPrefs = localPrefs,
                    streamOverlayEnabled = streamOverlayEnabled,
                    reactionCamEnabled = reactionCamEnabled,
                    onSetStreamOverlay = viewModel::setStreamOverlayEnabled,
                    onSetReactionCam = viewModel::setReactionCamEnabled,
                    onSetSoundEnabled = viewModel::setSoundEnabled,
                    onSetHapticsEnabled = viewModel::setHapticsEnabled,
                    onSetStreamSafeGuides = viewModel::setStreamSafeGuides,
                    onSetTargetPlatform = viewModel::setTargetPlatform,
                    onSaveHandle = viewModel::setCreatorHandle,
                    onLaunchLiveGame = { viewModel.selectTab(AppTab.PLAY) },
                    onShowMessage = viewModel::showToast,
                    onSignOut = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun CloutBottomBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    NavigationBar(
        containerColor = DeepMidnight,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets.navigationBars,
    ) {
        NavigationBarItem(
            selected = activeTab == AppTab.PLAY,
            onClick = { onSelectTab(AppTab.PLAY) },
            icon = {
                Icon(
                    if (activeTab == AppTab.PLAY) Icons.Rounded.SportsEsports else Icons.Outlined.SportsEsports,
                    contentDescription = stringResource(R.string.nav_play),
                )
            },
            label = {
                Text(
                    stringResource(R.string.nav_play),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (activeTab == AppTab.PLAY) FontWeight.Bold else FontWeight.Medium,
                )
            },
            colors = navItemColors(),
            modifier = Modifier.testTag("nav_play"),
        )
        NavigationBarItem(
            selected = activeTab == AppTab.RANKS,
            onClick = { onSelectTab(AppTab.RANKS) },
            icon = {
                Icon(
                    if (activeTab == AppTab.RANKS) Icons.Rounded.Leaderboard else Icons.Outlined.Leaderboard,
                    contentDescription = stringResource(R.string.nav_ranks),
                )
            },
            label = {
                Text(
                    stringResource(R.string.nav_ranks),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (activeTab == AppTab.RANKS) FontWeight.Bold else FontWeight.Medium,
                )
            },
            colors = navItemColors(),
            modifier = Modifier.testTag("nav_ranks"),
        )
        NavigationBarItem(
            selected = activeTab == AppTab.SKINS,
            onClick = { onSelectTab(AppTab.SKINS) },
            icon = {
                Icon(
                    if (activeTab == AppTab.SKINS) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                    contentDescription = stringResource(R.string.nav_skins),
                )
            },
            label = {
                Text(
                    stringResource(R.string.nav_skins),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (activeTab == AppTab.SKINS) FontWeight.Bold else FontWeight.Medium,
                )
            },
            colors = navItemColors(),
            modifier = Modifier.testTag("nav_skins"),
        )
        NavigationBarItem(
            selected = activeTab == AppTab.LIVE,
            onClick = { onSelectTab(AppTab.LIVE) },
            icon = {
                Icon(
                    if (activeTab == AppTab.LIVE) Icons.Rounded.LiveTv else Icons.Outlined.LiveTv,
                    contentDescription = stringResource(R.string.nav_live),
                )
            },
            label = {
                Text(
                    stringResource(R.string.nav_live),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (activeTab == AppTab.LIVE) FontWeight.Bold else FontWeight.Medium,
                )
            },
            colors = navItemColors(),
            modifier = Modifier.testTag("nav_live"),
        )
    }
}

@Composable
private fun navItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = VoidObsidian,
    selectedTextColor = NeonLime,
    indicatorColor = NeonLime,
    unselectedIconColor = TextMuted,
    unselectedTextColor = TextMuted,
    disabledIconColor = SurfaceCardHigh,
    disabledTextColor = Color.Gray,
)
