package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ar.CameraArPreview
import com.example.data.LocalGamePrefs
import com.example.data.RunSubmissionResult
import com.example.data.UserProfile
import com.example.game.ArcadeSoundEngine
import com.example.game.CloutGameEngine
import com.example.game.DailyChallengeSpec
import com.example.game.GameCatalog
import com.example.game.GameMode
import com.example.game.GamePhase
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricMagenta
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.NeonLime
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.VoidObsidian
import java.util.Locale

private data class PlayHudState(
    val phase: GamePhase = GamePhase.READY,
    val score: Int = 0,
    val pipesCleared: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val hasShield: Boolean = false,
    val doubleCloutSecInt: Int = 0,
    val elapsedSecInt: Int = 0,
)

private fun CloutGameEngine.toHudState(): PlayHudState = PlayHudState(
    phase = currentPhase,
    score = currentScore,
    pipesCleared = currentPipesCleared,
    combo = currentCombo,
    maxCombo = currentMaxCombo,
    hasShield = currentHasShield,
    doubleCloutSecInt = kotlin.math.ceil(currentDoubleCloutRemainingSec).toInt(),
    elapsedSecInt = currentElapsedSec.toInt(),
)

@Composable
fun PlayScreen(
    profile: UserProfile,
    selectedMode: GameMode,
    todayChallenge: DailyChallengeSpec,
    arModeEnabled: Boolean,
    streamOverlayEnabled: Boolean,
    reactionCamEnabled: Boolean,
    localPrefs: LocalGamePrefs,
    lastSubmission: RunSubmissionResult?,
    onSelectMode: (GameMode) -> Unit,
    onSetArMode: (Boolean) -> Unit,
    onSetStreamOverlay: (Boolean) -> Unit,
    onSelectAvatar: (String) -> Unit,
    onToggleSound: () -> Unit,
    onRunFinished: (score: Int, pipesCleared: Int, maxCombo: Int, mode: GameMode, ar: Boolean, live: Boolean) -> Unit,
    onClearLastSubmission: () -> Unit,
    isGuest: Boolean = false,
    onOpenCloudSave: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val soundEngine = remember { ArcadeSoundEngine() }
    val engine = remember { CloutGameEngine() }

    LaunchedEffect(localPrefs.soundEnabled) {
        soundEngine.soundEnabled = localPrefs.soundEnabled
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            onSetArMode(true)
        }
    }

    val avatar = GameCatalog.avatarById(profile.avatarId)
    val skin = GameCatalog.skinById(profile.equippedSkinId)

    // Frame tick is read strictly inside GameCanvas's draw lambda so active play doesn't recompose UI
    val frameTick = remember { mutableLongStateOf(0L) }
    var hud by remember { mutableStateOf(PlayHudState()) }

    val latestSkin by rememberUpdatedState(skin)
    val latestMode by rememberUpdatedState(selectedMode)
    val latestProfile by rememberUpdatedState(profile)
    val latestLocalPrefs by rememberUpdatedState(localPrefs)
    val latestArEnabled by rememberUpdatedState(arModeEnabled)
    val latestHasCamPerm by rememberUpdatedState(hasCameraPermission)
    val latestStreamOverlay by rememberUpdatedState(streamOverlayEnabled)
    val latestOnRunFinished by rememberUpdatedState(onRunFinished)
    val latestOnClearSubmission by rememberUpdatedState(onClearLastSubmission)

    LaunchedEffect(selectedMode, todayChallenge.dateKey) {
        engine.configureMode(selectedMode, todayChallenge)
        onClearLastSubmission()
        hud = engine.toHudState()
        frameTick.longValue++
    }

    // Smooth 60fps Choreographer-synced loop that never restarts on state/score updates
    LaunchedEffect(engine) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                val dt = if (lastNanos == 0L) 1f / 60f else (nowNanos - lastNanos) / 1_000_000_000f
                lastNanos = nowNanos
                val currentSkin = latestSkin
                val currentPrefs = latestLocalPrefs
                val currentMode = latestMode
                val currentProfile = latestProfile
                engine.stepInPlace(
                    dtSecRaw = dt,
                    primaryColor = currentSkin.primaryColor,
                    secondaryColor = currentSkin.secondaryColor,
                    onScore = { _, combo ->
                        soundEngine.playScore(combo)
                        if (currentPrefs.hapticsEnabled && combo >= 3) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onPowerUp = {
                        soundEngine.playPowerUp()
                        if (currentPrefs.hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onShieldBreak = {
                        soundEngine.playCrash()
                        if (currentPrefs.hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onGameOver = { finalScore, pipesCleared, maxCombo ->
                        val prevBest = if (currentMode == GameMode.DAILY) currentProfile.bestDailyScore else currentProfile.highScore
                        if (finalScore > prevBest && finalScore > 0) {
                            soundEngine.playNewRecord()
                        } else {
                            soundEngine.playCrash()
                        }
                        if (currentPrefs.hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        latestOnRunFinished(
                            finalScore,
                            pipesCleared,
                            maxCombo,
                            currentMode,
                            latestArEnabled && latestHasCamPerm,
                            latestStreamOverlay,
                        )
                    },
                )
                frameTick.longValue++
                val nextHud = engine.toHudState()
                if (nextHud != hud) {
                    hud = nextHud
                }
            }
        }
    }

    val doFlap = {
        if (engine.currentPhase != GamePhase.GAME_OVER) {
            val didFlap = engine.flap(
                primaryColor = latestSkin.primaryColor,
                secondaryColor = latestSkin.secondaryColor,
                onStarted = { latestOnClearSubmission() },
                onFlap = {
                    soundEngine.playFlap()
                    if (latestLocalPrefs.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
            )
            if (didFlap) {
                val nextHud = engine.toHudState()
                if (nextHud != hud) {
                    hud = nextHud
                }
                frameTick.longValue++
            }
        }
    }
    val latestDoFlap by rememberUpdatedState(doFlap)

    val activeAr = arModeEnabled && hasCameraPermission
    val activeReactionCam = streamOverlayEnabled && reactionCamEnabled && hasCameraPermission && !activeAr

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .pointerInput(engine) {
                detectTapGestures(onTap = {
                    if (engine.currentPhase != GamePhase.GAME_OVER) {
                        latestDoFlap()
                    }
                })
            }
            .testTag("game_playfield")
    ) {
        // Real CameraX AR Passthrough Layer
        if (activeAr) {
            CameraArPreview(
                modifier = Modifier.fillMaxSize(),
                useFrontCamera = false,
            )
        }

        // High-performance 60fps Game World Canvas (draw-phase only updates)
        GameCanvas(
            engine = engine,
            frameTick = { frameTick.longValue },
            avatar = avatar,
            skin = skin,
            arMode = activeAr,
            showSafeZoneGuides = streamOverlayEnabled && localPrefs.streamSafeGuides,
            modifier = Modifier.fillMaxSize(),
        )

        // Creator Live-Stream Overlay Frame
        if (streamOverlayEnabled) {
            LiveStreamOverlayHud(
                handle = localPrefs.creatorHandle,
                platform = localPrefs.targetPlatform,
                elapsedSec = hud.elapsedSecInt,
                score = hud.score,
                bestScore = if (selectedMode == GameMode.DAILY) profile.bestDailyScore.toInt() else profile.highScore.toInt(),
                reactionCamActive = activeReactionCam,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 62.dp, start = 14.dp, end = 14.dp),
            )
        }

        // Top Floating Control Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Mode Switch Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SurfaceCard.copy(alpha = 0.88f))
                    .border(1.dp, SurfaceStroke, RoundedCornerShape(999.dp))
                    .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModeChip(
                    label = "CLASSIC",
                    selected = selectedMode == GameMode.CLASSIC,
                    accent = NeonLime,
                    onClick = { onSelectMode(GameMode.CLASSIC) },
                    modifier = Modifier.testTag("mode_classic_chip"),
                )
                ModeChip(
                    label = "DAILY",
                    selected = selectedMode == GameMode.DAILY,
                    accent = todayChallenge.accent,
                    onClick = { onSelectMode(GameMode.DAILY) },
                    modifier = Modifier.testTag("mode_daily_chip"),
                )
            }

            // Right utility controls with clear labels & 48.dp touch targets
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    onClick = {
                        if (arModeEnabled) {
                            onSetArMode(false)
                        } else if (hasCameraPermission) {
                            onSetArMode(true)
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .testTag("toggle_ar_button"),
                    shape = RoundedCornerShape(999.dp),
                    color = if (activeAr) CyberCyan else SurfaceCard.copy(alpha = 0.88f),
                    border = BorderStroke(
                        1.dp,
                        if (activeAr) Color.White else CyberCyan.copy(alpha = 0.55f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Toggle AR Camera Mode",
                            tint = if (activeAr) VoidObsidian else CyberCyan,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "AR",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (activeAr) VoidObsidian else CyberCyan,
                        )
                    }
                }

                Surface(
                    onClick = { onSetStreamOverlay(!streamOverlayEnabled) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .testTag("toggle_live_overlay_button"),
                    shape = RoundedCornerShape(999.dp),
                    color = if (streamOverlayEnabled) LivePulseRed else SurfaceCard.copy(alpha = 0.88f),
                    border = BorderStroke(
                        1.dp,
                        if (streamOverlayEnabled) Color.White else ElectricMagenta.copy(alpha = 0.55f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = "Toggle Live Stream Overlay",
                            tint = if (streamOverlayEnabled) Color.White else ElectricMagenta,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (streamOverlayEnabled) Color.White else ElectricMagenta,
                        )
                    }
                }

                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.testTag("toggle_sound_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SurfaceCard.copy(alpha = 0.88f))
                            .border(1.dp, SurfaceStroke, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (localPrefs.soundEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = "Toggle Sound",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Giant Arcade Score Counter during play
        if (hud.phase == GamePhase.PLAYING) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = if (streamOverlayEnabled) 118.dp else 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = hud.score.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 68.sp,
                        lineHeight = 70.sp,
                        fontWeight = FontWeight.Black,
                        shadow = Shadow(
                            color = VoidObsidian.copy(alpha = 0.85f),
                            offset = Offset(0f, 5f),
                            blurRadius = 14f,
                        ),
                    ),
                    color = Color.White,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hud.combo >= 2) {
                        StatusChip("${hud.combo}x COMBO", SolarGold)
                    }
                    if (hud.hasShield) {
                        StatusChip("SHIELD", CyberCyan, Icons.Rounded.Shield)
                    }
                    if (hud.doubleCloutSecInt > 0) {
                        StatusChip(
                            "2x ${hud.doubleCloutSecInt}s",
                            NeonLime,
                            Icons.Rounded.Bolt,
                        )
                    }
                }
            }
        }

        // Ready Start Overlay
        if (hud.phase == GamePhase.READY) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = if (streamOverlayEnabled) 116.dp else 78.dp, start = 20.dp, end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (selectedMode == GameMode.DAILY) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = todayChallenge.accent.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, todayChallenge.accent),
                    ) {
                        Text(
                            text = "DAILY • ${todayChallenge.title.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = todayChallenge.accent,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = todayChallenge.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Black)) {
                                append("CLOUT ")
                            }
                            withStyle(SpanStyle(color = skin.primaryColor, fontWeight = FontWeight.Black)) {
                                append("FLAP")
                            }
                        },
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 42.sp,
                            lineHeight = 46.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1.0).sp,
                            shadow = Shadow(
                                color = VoidObsidian.copy(alpha = 0.8f),
                                offset = Offset(0f, 4f),
                                blurRadius = 16f,
                            ),
                        ),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VoidObsidian.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, skin.primaryColor.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = "Best Score: ${profile.highScore}  •  ${avatar.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = skin.primaryColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Bottom ready controls: Tap prompt + Quick Meme Avatar Switcher
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 26.dp, start = 16.dp, end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val pulse = rememberInfiniteTransition(label = "tap_pulse")
                val alpha by pulse.animateFloat(
                    initialValue = 0.65f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
                    label = "tap_alpha",
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = skin.primaryColor.copy(alpha = 0.92f),
                    modifier = Modifier
                        .alpha(alpha)
                        .clickable { doFlap() }
                        .testTag("tap_to_start_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = VoidObsidian,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "TAP TO FLAP",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                            color = VoidObsidian,
                        )
                    }
                }

                // Quick 4-avatar picker bar with friendly label
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SurfaceCard.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, SurfaceStroke),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Tap a character to switch",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GameCatalog.avatars.forEach { item ->
                                val selected = item.id == profile.avatarId
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) item.accentColor.copy(alpha = 0.24f) else Color.Transparent
                                        )
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) item.accentColor else SurfaceStroke,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable { onSelectAvatar(item.id) }
                                        .testTag("quick_avatar_${item.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        painter = painterResource(id = item.spriteRes),
                                        contentDescription = item.name,
                                        modifier = Modifier.size(44.dp),
                                        contentScale = ContentScale.Fit,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Game Over Result Overlay
        AnimatedVisibility(
            visible = hud.phase == GamePhase.GAME_OVER,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp),
        ) {
            val isNewBest = (selectedMode == GameMode.CLASSIC && lastSubmission?.isNewAllTimeBest == true) ||
                (selectedMode == GameMode.DAILY && lastSubmission?.isNewDailyBest == true)
            val displayBest = if (selectedMode == GameMode.DAILY) {
                maxOf(profile.bestDailyScore.toInt(), hud.score)
            } else {
                maxOf(profile.highScore.toInt(), hud.score)
            }

            Surface(
                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = SurfaceCard.copy(alpha = 0.96f),
                border = BorderStroke(1.5.dp, if (isNewBest) SolarGold else skin.primaryColor),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (isNewBest && hud.score > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SolarGold.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, SolarGold),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.EmojiEvents, null, tint = SolarGold, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (selectedMode == GameMode.DAILY) "NEW DAILY BEST!" else "NEW PERSONAL BEST!",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SolarGold,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    } else {
                        Text(
                            text = if (selectedMode == GameMode.DAILY) "DAILY RUN COMPLETE" else "RUN COMPLETE",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricMagenta,
                        )
                    }

                    Text(
                        text = hud.score.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 62.sp),
                        color = Color.White,
                    )

                    if (!lastSubmission?.newlyUnlockedSkins.isNullOrEmpty()) {
                        val unlockedSkin = GameCatalog.skinById(lastSubmission!!.newlyUnlockedSkins.first())
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = unlockedSkin.primaryColor.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, unlockedSkin.primaryColor),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = unlockedSkin.primaryColor, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Unlocked ${unlockedSkin.name} Aura!",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = unlockedSkin.primaryColor,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatMiniTile("BEST", "$displayBest", SolarGold, Modifier.weight(1f))
                        StatMiniTile("COMBO", "${hud.maxCombo}x", CyberCyan, Modifier.weight(1f))
                        StatMiniTile("GATES", "${hud.pipesCleared}", NeonLime, Modifier.weight(1f))
                    }

                    if (isGuest && onOpenCloudSave != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            onClick = onOpenCloudSave,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("game_over_cloud_save_chip"),
                            shape = RoundedCornerShape(12.dp),
                            color = CyberCyan.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                text = "Saved locally • Tap to Sign in for Cloud Save & Global Ranks",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            engine.reset(selectedMode, todayChallenge)
                            onClearLastSubmission()
                            hud = engine.toHudState()
                            frameTick.longValue++
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("play_again_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = skin.primaryColor,
                            contentColor = VoidObsidian,
                        ),
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "PLAY AGAIN",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(40.dp),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent else Color.Transparent,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (selected) VoidObsidian else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusChip(
    text: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = VoidObsidian.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, accent),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(13.dp))
            }
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = accent)
        }
    }
}

@Composable
private fun StatMiniTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = VoidObsidian.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = value, style = MaterialTheme.typography.headlineMedium, color = accent)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LiveStreamOverlayHud(
    handle: String,
    platform: String,
    elapsedSec: Int,
    score: Int,
    bestScore: Int,
    reactionCamActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val pulse = rememberInfiniteTransition(label = "live_dot")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "dot",
    )
    val mins = elapsedSec / 60
    val secs = elapsedSec % 60
    val timer = String.format(Locale.US, "%02d:%02d", mins, secs)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = VoidObsidian.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, LivePulseRed.copy(alpha = 0.65f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(LivePulseRed.copy(alpha = dotAlpha))
                )
                Text(
                    text = "LIVE • $timer",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
                Text(
                    text = "| $handle • $platform",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyberCyan,
                    maxLines = 1,
                )
            }
        }

        if (reactionCamActive) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(2.dp, ElectricMagenta, RoundedCornerShape(16.dp))
            ) {
                CameraArPreview(
                    modifier = Modifier.fillMaxSize(),
                    useFrontCamera = true,
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, VoidObsidian.copy(alpha = 0.8f)))
                        )
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Videocam, null, tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        } else if (bestScore > 0 && score >= bestScore) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SolarGold.copy(alpha = 0.9f),
            ) {
                Text(
                    text = "PB!",
                    style = MaterialTheme.typography.labelSmall,
                    color = VoidObsidian,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}
