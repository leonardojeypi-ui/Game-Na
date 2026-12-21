package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.LocalGamePrefs
import com.example.data.UserProfile
import com.example.game.GameCatalog
import com.example.game.GameMode
import com.example.social.ShareHelper
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DeepMidnight
import com.example.ui.theme.ElectricMagenta
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.NeonLime
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.VoidObsidian

@Composable
fun LiveHubScreen(
    profile: UserProfile,
    localPrefs: LocalGamePrefs,
    streamOverlayEnabled: Boolean,
    reactionCamEnabled: Boolean,
    onSetStreamOverlay: (Boolean) -> Unit,
    onSetReactionCam: (Boolean) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetStreamSafeGuides: (Boolean) -> Unit,
    onSetTargetPlatform: (String) -> Unit,
    onSaveHandle: (String) -> Unit,
    onLaunchLiveGame: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    isGuest: Boolean = false,
    onSignInSuccess: () -> Unit = {},
) {
    val context = LocalContext.current
    val avatar = GameCatalog.avatarById(profile.avatarId)
    val skin = GameCatalog.skinById(profile.equippedSkinId)
    var handleDraft by remember { mutableStateOf(localPrefs.creatorHandle) }
    LaunchedEffect(localPrefs.creatorHandle) {
        handleDraft = localPrefs.creatorHandle
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val camLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            onSetStreamOverlay(true)
            onSetReactionCam(true)
        } else {
            onShowMessage("Camera permission denied — overlay works without PiP cam")
        }
    }

    val caption = ShareHelper.buildChallengeMessage(
        displayName = profile.displayName,
        score = profile.highScore.toInt(),
        combo = profile.bestCombo.toInt(),
        mode = GameMode.CLASSIC,
        modifierTitle = null,
        avatarName = avatar.name,
        handle = handleDraft.ifBlank { localPrefs.creatorHandle },
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DeepMidnight, VoidObsidian))),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "Live Studio",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                    )
                    Text(
                        text = "Go live with an overlay on TikTok or YouTube Shorts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Live Stream Frame Preview Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.5.dp, ElectricMagenta.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF141836), Color(0xFF231039), Color(0xFF0C0F24))
                                )
                            )
                            .padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(LivePulseRed)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .align(Alignment.TopStart),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Text(
                                text = localPrefs.targetPlatform.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }

                        Row(
                            modifier = Modifier.align(Alignment.CenterStart),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .background(skin.primaryColor.copy(alpha = 0.2f))
                                    .border(2.dp, skin.primaryColor, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(id = avatar.spriteRes),
                                    contentDescription = avatar.name,
                                    modifier = Modifier.size(64.dp),
                                    contentScale = ContentScale.Fit,
                                )
                            }
                            Column {
                                Text(
                                    text = handleDraft.ifBlank { "@cloutplayer" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                )
                                Text(
                                    text = "Best ${profile.highScore}  •  ${avatar.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = skin.primaryColor,
                                )
                                Text(
                                    text = if (streamOverlayEnabled) "Overlay Ready" else "Tap Play below to turn on",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (streamOverlayEnabled) NeonLime else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = VoidObsidian.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                            modifier = Modifier.align(Alignment.BottomEnd),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Videocam, null, tint = CyberCyan, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (reactionCamEnabled) "PiP CAM ON" else "PiP OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberCyan,
                                )
                            }
                        }
                    }
                }
            }

            // Platform selector + Handle
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, SurfaceStroke),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "LIVE PLATFORM",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricMagenta,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("TikTok Live", "YouTube Shorts").forEach { platform ->
                                val selected = localPrefs.targetPlatform == platform
                                Surface(
                                    onClick = { onSetTargetPlatform(platform) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("platform_${platform.replace(" ", "_").lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) ElectricMagenta else VoidObsidian.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, if (selected) ElectricMagenta else SurfaceStroke),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = platform,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = handleDraft,
                            onValueChange = { handleDraft = it.take(28) },
                            label = { Text("Your Handle") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("creator_handle_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyberCyan,
                                unfocusedBorderColor = SurfaceStroke,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            trailingIcon = {
                                Surface(
                                    onClick = {
                                        onSaveHandle(handleDraft)
                                        onShowMessage("Handle saved!")
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = CyberCyan.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "SAVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberCyan,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    )
                                }
                            },
                        )

                        Button(
                            onClick = {
                                onSaveHandle(handleDraft)
                                onSetStreamOverlay(true)
                                onLaunchLiveGame()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("start_live_run_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LivePulseRed,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play With Live Overlay", style = MaterialTheme.typography.labelLarge)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val msg = ShareHelper.openPlatformForLive(
                                        context = context,
                                        platform = localPrefs.targetPlatform,
                                        captionText = caption,
                                    )
                                    onShowMessage(msg)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("launch_platform_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.7f)),
                            ) {
                                Icon(Icons.Rounded.LiveTv, null, tint = NeonLime, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open App", color = NeonLime, style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = {
                                    ShareHelper.copyToClipboard(context, "Clout Flap Caption", caption)
                                    onShowMessage("Stream caption copied!")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_caption_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.7f)),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Caption", color = CyberCyan, style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        Text(
                            text = "Note: Screen-share from ${localPrefs.targetPlatform} while playing with the Live Overlay enabled — your caption and hashtags are copied automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Studio & Game Toggles
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, SurfaceStroke),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "SETTINGS & AUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = SolarGold,
                        )
                        ToggleSettingRow(
                            title = "In-Game Live Overlay",
                            subtitle = "Shows timer, handle & LIVE badge",
                            checked = streamOverlayEnabled,
                            onCheckedChange = onSetStreamOverlay,
                        )
                        ToggleSettingRow(
                            title = "Front-Cam Reaction PiP",
                            subtitle = "Live corner selfie bubble while streaming",
                            checked = reactionCamEnabled && hasCameraPermission,
                            onCheckedChange = { wantOn ->
                                if (!wantOn) {
                                    onSetReactionCam(false)
                                } else if (hasCameraPermission) {
                                    onSetStreamOverlay(true)
                                    onSetReactionCam(true)
                                } else {
                                    camLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                        )
                        ToggleSettingRow(
                            title = "9:16 Safe-Zone Guides",
                            subtitle = "Keep pipes clear of platform UI buttons",
                            checked = localPrefs.streamSafeGuides,
                            onCheckedChange = onSetStreamSafeGuides,
                        )
                        ToggleSettingRow(
                            title = "Arcade Sound FX",
                            subtitle = "Synth flaps, combos & power-up chimes",
                            checked = localPrefs.soundEnabled,
                            onCheckedChange = onSetSoundEnabled,
                        )
                        ToggleSettingRow(
                            title = "Haptic Feedback",
                            subtitle = "Tactile pop on flaps & shield saves",
                            checked = localPrefs.hapticsEnabled,
                            onCheckedChange = onSetHapticsEnabled,
                        )
                    }
                }
            }

            // Share & Sign Out / Cloud Save
            item {
                if (isGuest) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CloudSaveSignInCard(
                            title = "Cloud Save & Global Ranks",
                            subtitle = "Sign in with Google to back up your local runs, skins, and daily streaks.",
                            accent = CyberCyan,
                            onAuthSuccess = onSignInSuccess,
                            onAuthError = onShowMessage,
                        )
                        OutlinedButton(
                            onClick = { ShareHelper.shareScoreCard(context, caption) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("live_share_invite_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                        ) {
                            Icon(Icons.Rounded.Share, null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Invite Friends", color = CyberCyan, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { ShareHelper.shareScoreCard(context, caption) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("live_share_invite_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                        ) {
                            Icon(Icons.Rounded.Share, null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Invite", color = CyberCyan, style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sign_out_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.action_sign_out),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidObsidian,
                checkedTrackColor = NeonLime,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = SurfaceStroke,
            ),
        )
    }
}
