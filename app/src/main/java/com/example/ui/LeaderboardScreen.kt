package com.example.ui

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AllTimeLeaderboardEntry
import com.example.data.DailyLeaderboardEntry
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.game.DailyChallengeSpec
import com.example.game.GameCatalog
import com.example.game.GameMode
import com.example.social.ShareHelper
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DeepMidnight
import com.example.ui.theme.ElectricMagenta
import com.example.ui.theme.NeonLime
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardHigh
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.VoidObsidian

private data class DisplayRankRow(
    val userId: String,
    val displayName: String,
    val avatarId: String,
    val skinId: String,
    val score: Long,
    val subtitle: String,
)

@Composable
fun LeaderboardScreen(
    currentUserId: String,
    profile: UserProfile,
    todayChallenge: DailyChallengeSpec,
    allTimeState: UiState<List<AllTimeLeaderboardEntry>>,
    dailyState: UiState<List<DailyLeaderboardEntry>>,
    creatorHandle: String,
    onPlayDaily: () -> Unit,
    isGuest: Boolean = false,
    onSignInSuccess: () -> Unit = {},
    onSignInError: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var showDaily by remember { mutableStateOf(false) }

    val activeRowsState: UiState<List<DisplayRankRow>> = if (showDaily) {
        when (dailyState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> dailyState
            is UiState.Success -> UiState.Success(
                dailyState.data.map {
                    DisplayRankRow(
                        userId = it.userId,
                        displayName = it.displayName,
                        avatarId = it.avatarId,
                        skinId = it.skinId,
                        score = it.score,
                        subtitle = todayChallenge.title,
                    )
                }
            )
        }
    } else {
        when (allTimeState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> allTimeState
            is UiState.Success -> UiState.Success(
                allTimeState.data.map {
                    DisplayRankRow(
                        userId = it.userId,
                        displayName = it.displayName,
                        avatarId = it.avatarId,
                        skinId = it.skinId,
                        score = it.score,
                        subtitle = "${it.bestCombo}x combo",
                    )
                }
            )
        }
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Global Ranks",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "See top players & today's challenge",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        onClick = {
                            val score = if (showDaily) profile.bestDailyScore.toInt() else profile.highScore.toInt()
                            val msg = ShareHelper.buildChallengeMessage(
                                displayName = profile.displayName,
                                score = score,
                                combo = profile.bestCombo.toInt(),
                                mode = if (showDaily) GameMode.DAILY else GameMode.CLASSIC,
                                modifierTitle = if (showDaily) todayChallenge.title else null,
                                avatarName = GameCatalog.avatarById(profile.avatarId).name,
                                handle = creatorHandle,
                            )
                            ShareHelper.shareScoreCard(context, msg)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("leaderboard_share_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share score", tint = CyberCyan, modifier = Modifier.size(18.dp))
                            Text("Share", style = MaterialTheme.typography.labelLarge, color = CyberCyan)
                        }
                    }
                }
            }

            // Daily Challenge Spotlight Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, todayChallenge.accent.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.CalendarToday, null, tint = todayChallenge.accent, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "TODAY • ${todayChallenge.dateKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = todayChallenge.accent,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SolarGold.copy(alpha = 0.16f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = SolarGold, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = "${profile.dailyStreak}d",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SolarGold,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = todayChallenge.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Text(
                            text = todayChallenge.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onPlayDaily,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("play_daily_from_ranks_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = todayChallenge.accent,
                                contentColor = VoidObsidian,
                            ),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play Daily Challenge", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Board Switcher Tabs
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceStroke, RoundedCornerShape(16.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BoardSegmentButton(
                        label = "ALL-TIME",
                        icon = Icons.Rounded.Public,
                        selected = !showDaily,
                        accent = NeonLime,
                        onClick = { showDaily = false },
                        modifier = Modifier.weight(1f).testTag("ranks_alltime_tab"),
                    )
                    BoardSegmentButton(
                        label = "TODAY",
                        icon = Icons.Rounded.Bolt,
                        selected = showDaily,
                        accent = todayChallenge.accent,
                        onClick = { showDaily = true },
                        modifier = Modifier.weight(1f).testTag("ranks_daily_tab"),
                    )
                }
            }

            if (isGuest) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "YOUR LOCAL BEST",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonLime,
                                )
                                Text(
                                    text = "${if (showDaily) profile.bestDailyScore else profile.highScore} pts",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                )
                            }
                            Text(
                                text = "${profile.bestCombo}x combo",
                                style = MaterialTheme.typography.labelLarge,
                                color = CyberCyan,
                            )
                        }
                    }
                }
                item {
                    GuestRankUpsellBanner(
                        onSignInSuccess = onSignInSuccess,
                        onSignInError = onSignInError,
                    )
                }
            } else when (activeRowsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = NeonLime)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.error_load_leaderboard),
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color(0xFFFFB4BE),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val rows = activeRowsState.data
                    if (rows.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = SurfaceCard,
                                border = BorderStroke(1.dp, SurfaceStroke),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = SolarGold,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.empty_leaderboard_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = stringResource(R.string.empty_leaderboard_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        if (rows.size >= 3) {
                            item {
                                PodiumRow(rows.take(3))
                            }
                        }
                        itemsIndexed(rows, key = { idx, r -> "${r.userId}_$idx" }) { index, row ->
                            RankRowCard(
                                rank = index + 1,
                                row = row,
                                isMe = row.userId == currentUserId,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardSegmentButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent else Color.Transparent,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp),
        ) {
            Icon(
                icon,
                null,
                tint = if (selected) VoidObsidian else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) VoidObsidian else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PodiumRow(topThree: List<DisplayRankRow>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        PodiumCard(rank = 2, row = topThree[1], accent = CyberCyan, heightDp = 128, modifier = Modifier.weight(1f))
        PodiumCard(rank = 1, row = topThree[0], accent = SolarGold, heightDp = 148, modifier = Modifier.weight(1.1f))
        PodiumCard(rank = 3, row = topThree[2], accent = ElectricMagenta, heightDp = 120, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PodiumCard(
    rank: Int,
    row: DisplayRankRow,
    accent: Color,
    heightDp: Int,
    modifier: Modifier = Modifier,
) {
    val avatar = GameCatalog.avatarById(row.avatarId)
    Surface(
        modifier = modifier.height(heightDp.dp),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCardHigh,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = "#$rank", style = MaterialTheme.typography.labelLarge, color = accent)
            Image(
                painter = painterResource(id = avatar.spriteRes),
                contentDescription = avatar.name,
                modifier = Modifier.size(if (rank == 1) 54.dp else 44.dp),
                contentScale = ContentScale.Fit,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = row.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${row.score}",
                    style = MaterialTheme.typography.titleLarge,
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun RankRowCard(
    rank: Int,
    row: DisplayRankRow,
    isMe: Boolean,
) {
    val avatar = GameCatalog.avatarById(row.avatarId)
    val skin = GameCatalog.skinById(row.skinId)
    val rankColor = when (rank) {
        1 -> SolarGold
        2 -> CyberCyan
        3 -> ElectricMagenta
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isMe) SurfaceCardHigh else SurfaceCard,
        border = BorderStroke(
            width = if (isMe) 1.5.dp else 1.dp,
            color = if (isMe) NeonLime else SurfaceStroke,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.labelLarge,
                color = rankColor,
                modifier = Modifier.width(34.dp),
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(skin.primaryColor.copy(alpha = 0.16f))
                    .border(1.5.dp, skin.primaryColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = avatar.spriteRes),
                    contentDescription = avatar.name,
                    modifier = Modifier.size(36.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = row.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isMe) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NeonLime,
                        ) {
                            Text(
                                text = "YOU",
                                style = MaterialTheme.typography.labelSmall,
                                color = VoidObsidian,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = "${avatar.name} • ${row.subtitle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "${row.score}",
                style = MaterialTheme.typography.headlineMedium,
                color = if (isMe) NeonLime else Color.White,
            )
        }
    }
}
