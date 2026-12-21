package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.UserProfile
import com.example.game.AchievementDef
import com.example.game.GameCatalog
import com.example.game.MemeAvatar
import com.example.game.SkinAura
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DeepMidnight
import com.example.ui.theme.ElectricMagenta
import com.example.ui.theme.NeonLime
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardHigh
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.VoidObsidian

@Composable
fun SkinsScreen(
    profile: UserProfile,
    onSelectAvatar: (String) -> Unit,
    onEquipSkin: (String) -> Unit,
    onSaveDisplayName: (String) -> Unit,
    topBanner: (@Composable () -> Unit)? = null,
) {
    var nameDraft by remember { mutableStateOf(profile.displayName) }
    LaunchedEffect(profile.displayName) {
        nameDraft = profile.displayName
    }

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
                        text = "Locker & Skins",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                    )
                    Text(
                        text = "Swap avatars & unlock holographic auras",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (topBanner != null) {
                item { topBanner() }
            }

            // Gamer Tag Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, SurfaceStroke),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "YOUR DISPLAY NAME",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = it.take(30) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("display_name_input"),
                                placeholder = { Text("Enter tag") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NeonLime,
                                    unfocusedBorderColor = SurfaceStroke,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                ),
                                shape = RoundedCornerShape(14.dp),
                            )
                            Button(
                                onClick = { onSaveDisplayName(nameDraft) },
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("save_display_name_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonLime,
                                    contentColor = VoidObsidian,
                                ),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = "Save Tag", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Meme Avatars Section
            item {
                Text(
                    text = "CHARACTERS",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonLime,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GameCatalog.avatars.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { avatar ->
                                AvatarLockerCard(
                                    avatar = avatar,
                                    selected = avatar.id == profile.avatarId,
                                    onClick = { onSelectAvatar(avatar.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // Skin Auras Section
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "UNLOCKABLE SKINS",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricMagenta,
                    )
                    val unlockedCount = GameCatalog.skins.count {
                        it.id in profile.unlockedSkins || it.isUnlockedBy(profile)
                    }
                    Text(
                        text = "$unlockedCount/${GameCatalog.skins.size} UNLOCKED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(GameCatalog.skins, key = { it.id }) { skin ->
                val unlocked = skin.id in profile.unlockedSkins || skin.isUnlockedBy(profile)
                val equipped = skin.id == profile.equippedSkinId
                SkinAuraRow(
                    skin = skin,
                    unlocked = unlocked,
                    equipped = equipped,
                    onClick = { onEquipSkin(skin.id) },
                )
            }

            // Achievements Section
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ACHIEVEMENTS",
                    style = MaterialTheme.typography.labelLarge,
                    color = SolarGold,
                )
            }

            items(GameCatalog.achievements, key = { it.id }) { ach ->
                AchievementCard(ach = ach, profile = profile)
            }
        }
    }
}

@Composable
private fun AvatarLockerCard(
    avatar: MemeAvatar,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("locker_avatar_${avatar.id}"),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) SurfaceCardHigh else SurfaceCard,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) avatar.accentColor else SurfaceStroke,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = avatar.accentColor.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = avatar.vibeTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = avatar.accentColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (selected) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = avatar.accentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Image(
                painter = painterResource(id = avatar.spriteRes),
                contentDescription = avatar.name,
                modifier = Modifier.size(86.dp),
                contentScale = ContentScale.Fit,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = avatar.name,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = avatar.catchphrase,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SkinAuraRow(
    skin: SkinAura,
    unlocked: Boolean,
    equipped: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .alpha(if (unlocked) 1f else 0.72f)
            .testTag("skin_row_${skin.id}"),
        shape = RoundedCornerShape(16.dp),
        color = if (equipped) SurfaceCardHigh else SurfaceCard,
        border = BorderStroke(
            width = if (equipped) 1.5.dp else 1.dp,
            color = if (equipped) skin.primaryColor else SurfaceStroke,
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(skin.primaryColor, skin.secondaryColor))
                    )
                    .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (unlocked) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = VoidObsidian,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = skin.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = skin.primaryColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = skin.rarity,
                            style = MaterialTheme.typography.labelSmall,
                            color = skin.primaryColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = if (unlocked) "Trail FX: ${skin.trailEmoji}" else skin.unlockLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    equipped -> skin.primaryColor
                    unlocked -> SurfaceStroke
                    else -> VoidObsidian.copy(alpha = 0.6f)
                },
            ) {
                Text(
                    text = when {
                        equipped -> "ACTIVE"
                        unlocked -> "EQUIP"
                        else -> "LOCKED"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (equipped) VoidObsidian else Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun AchievementCard(
    ach: AchievementDef,
    profile: UserProfile,
) {
    val current = ach.currentProgress(profile).coerceAtMost(ach.targetProgress)
    val done = current >= ach.targetProgress || ach.id in profile.unlockedAchievements
    val progress = (current.toFloat() / ach.targetProgress.coerceAtLeast(1)).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, if (done) ach.accent.copy(alpha = 0.7f) else SurfaceStroke),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ach.accent.copy(alpha = if (done) 0.25f else 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (done) Icons.Rounded.EmojiEvents else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = ach.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ach.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Text(
                        text = ach.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = if (done) "DONE" else "$current/${ach.targetProgress}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (done) ach.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = ach.accent,
                trackColor = VoidObsidian.copy(alpha = 0.8f),
            )
            if (ach.rewardSkinId != null) {
                val skinName = GameCatalog.skinById(ach.rewardSkinId).name
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Reward: $skinName Aura",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarGold,
                )
            }
        }
    }
}
