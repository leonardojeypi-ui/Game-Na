package com.example.game

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.data.UserProfile
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricMagenta
import com.example.ui.theme.HyperViolet
import com.example.ui.theme.NeonLime
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SuccessMint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class MemeAvatar(
    val id: String,
    val name: String,
    val vibeTag: String,
    val catchphrase: String,
    @DrawableRes val spriteRes: Int,
    val accentColor: Color,
    val unlockHint: String? = null, // null = unlocked by default
    val unlockCheck: (UserProfile) -> Boolean = { true },
)

data class SkinAura(
    val id: String,
    val name: String,
    val rarity: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val trailEmoji: String,
    val unlockLabel: String,
    val isUnlockedBy: (UserProfile) -> Boolean,
)

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val rewardSkinId: String?,
    val iconTag: String,
    val accent: Color,
    val targetProgress: Int,
    val currentProgress: (UserProfile) -> Int,
)

enum class GameMode {
    CLASSIC,
    DAILY,
}

data class DailyChallengeSpec(
    val dateKey: String,
    val modifierId: String,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val gravityMultiplier: Float,
    val gapMultiplier: Float,
    val speedMultiplier: Float,
    val movingPipes: Boolean,
    val doubleScore: Boolean,
)

object GameCatalog {
    val avatars = listOf(
        MemeAvatar(
            id = "capy",
            name = "Cyber Capy",
            vibeTag = "ZERO STRESS",
            catchphrase = "Unbothered. Floating. Thriving.",
            spriteRes = R.drawable.img_avatar_capy,
            accentColor = CyberCyan,
        ),
        MemeAvatar(
            id = "cat",
            name = "Sigma Cat",
            vibeTag = "LASER LOCK",
            catchphrase = "Pure side-eye velocity.",
            spriteRes = R.drawable.img_avatar_cat,
            accentColor = ElectricMagenta,
        ),
        MemeAvatar(
            id = "frog",
            name = "Glow-Up Frog",
            vibeTag = "MAX DRIP",
            catchphrase = "Chain heavy, hops light.",
            spriteRes = R.drawable.img_avatar_frog,
            accentColor = NeonLime,
        ),
        MemeAvatar(
            id = "penguin",
            name = "Aura Penguin",
            vibeTag = "MAX AURA",
            catchphrase = "Bucket hat. Halo active.",
            spriteRes = R.drawable.img_avatar_penguin,
            accentColor = SolarGold,
        ),
    )

    val skins = listOf(
        SkinAura(
            id = "neon_lime",
            name = "Acid Lime",
            rarity = "STARTER",
            primaryColor = NeonLime,
            secondaryColor = SuccessMint,
            trailEmoji = "BOLT",
            unlockLabel = "Default unlocked",
            isUnlockedBy = { true },
        ),
        SkinAura(
            id = "cyber_cyan",
            name = "Glitch Cyan",
            rarity = "STARTER",
            primaryColor = CyberCyan,
            secondaryColor = HyperViolet,
            trailEmoji = "PULSE",
            unlockLabel = "Default unlocked",
            isUnlockedBy = { true },
        ),
        SkinAura(
            id = "hot_magenta",
            name = "Viral Pink",
            rarity = "RARE",
            primaryColor = ElectricMagenta,
            secondaryColor = SolarGold,
            trailEmoji = "HEART",
            unlockLabel = "Score 10 in any run",
            isUnlockedBy = { it.highScore >= 10L || it.bestDailyScore >= 10L },
        ),
        SkinAura(
            id = "holo_gold",
            name = "24K Clout",
            rarity = "EPIC",
            primaryColor = SolarGold,
            secondaryColor = ElectricMagenta,
            trailEmoji = "CROWN",
            unlockLabel = "Score 25 in Classic",
            isUnlockedBy = { it.highScore >= 25L },
        ),
        SkinAura(
            id = "ar_prism",
            name = "AR Prism",
            rarity = "EPIC",
            primaryColor = CyberCyan,
            secondaryColor = NeonLime,
            trailEmoji = "SPARK",
            unlockLabel = "Play 1 run in AR Mode",
            isUnlockedBy = { it.arRunsCount >= 1L },
        ),
        SkinAura(
            id = "creator_flame",
            name = "Live Flame",
            rarity = "MYTHIC",
            primaryColor = Color(0xFFFF4560),
            secondaryColor = SolarGold,
            trailEmoji = "FIRE",
            unlockLabel = "Play 1 run in Live Overlay",
            isUnlockedBy = { it.streamRunsCount >= 1L },
        ),
        SkinAura(
            id = "hyper_void",
            name = "Hyper Void",
            rarity = "LEGEND",
            primaryColor = HyperViolet,
            secondaryColor = CyberCyan,
            trailEmoji = "STAR",
            unlockLabel = "Hit a 5x combo streak",
            isUnlockedBy = { it.bestCombo >= 5L },
        ),
    )

    val achievements = listOf(
        AchievementDef(
            id = "first_flight",
            title = "First Flight",
            description = "Complete your very first run.",
            rewardSkinId = null,
            iconTag = "TAKEOFF",
            accent = CyberCyan,
            targetProgress = 1,
            currentProgress = { it.totalRuns.toInt() },
        ),
        AchievementDef(
            id = "viral_ten",
            title = "Going Viral",
            description = "Score 10 points in Classic or Daily mode.",
            rewardSkinId = "hot_magenta",
            iconTag = "TREND",
            accent = ElectricMagenta,
            targetProgress = 10,
            currentProgress = { maxOf(it.highScore, it.bestDailyScore).toInt() },
        ),
        AchievementDef(
            id = "combo_king",
            title = "Flow State",
            description = "Chain a 5x center-pass combo in one run.",
            rewardSkinId = "hyper_void",
            iconTag = "BOLT",
            accent = HyperViolet,
            targetProgress = 5,
            currentProgress = { it.bestCombo.toInt() },
        ),
        AchievementDef(
            id = "ar_explorer",
            title = "Real-World Flap",
            description = "Complete a run using AR camera passthrough.",
            rewardSkinId = "ar_prism",
            iconTag = "CAMERA",
            accent = NeonLime,
            targetProgress = 1,
            currentProgress = { it.arRunsCount.toInt() },
        ),
        AchievementDef(
            id = "live_creator",
            title = "On Air",
            description = "Finish a run with the TikTok/Shorts Live Overlay.",
            rewardSkinId = "creator_flame",
            iconTag = "LIVE",
            accent = Color(0xFFFF4560),
            targetProgress = 1,
            currentProgress = { it.streamRunsCount.toInt() },
        ),
        AchievementDef(
            id = "clout_25",
            title = "Main Character",
            description = "Reach score 25 in Classic mode.",
            rewardSkinId = "holo_gold",
            iconTag = "CROWN",
            accent = SolarGold,
            targetProgress = 25,
            currentProgress = { it.highScore.toInt() },
        ),
        AchievementDef(
            id = "pipe_grinder",
            title = "Gate Runner",
            description = "Clear 50 total neon gates across all runs.",
            rewardSkinId = null,
            iconTag = "GATE",
            accent = SuccessMint,
            targetProgress = 50,
            currentProgress = { it.totalPipes.toInt() },
        ),
        AchievementDef(
            id = "daily_grinder",
            title = "Daily Regular",
            description = "Play Daily Challenge 3 days in a row.",
            rewardSkinId = null,
            iconTag = "STREAK",
            accent = SolarGold,
            targetProgress = 3,
            currentProgress = { it.dailyStreak.toInt() },
        ),
    )

    fun avatarById(id: String): MemeAvatar = avatars.firstOrNull { it.id == id } ?: avatars.first()

    fun skinById(id: String): SkinAura = skins.firstOrNull { it.id == id } ?: skins.first()

    fun utcDateKey(offsetDays: Int = 0): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        val millis = System.currentTimeMillis() + offsetDays * 86_400_000L
        return sdf.format(Date(millis))
    }

    fun todayChallenge(dateKey: String = utcDateKey()): DailyChallengeSpec {
        val dayHash = dateKey.fold(7) { acc, ch -> (acc * 31 + ch.code) and 0x7FFFFFFF }
        return when (dayHash % 4) {
            0 -> DailyChallengeSpec(
                dateKey = dateKey,
                modifierId = "turbo_gravity",
                title = "Turbo Drop",
                subtitle = "1.22x gravity • Fast flaps, instant bragging rights",
                accent = ElectricMagenta,
                gravityMultiplier = 1.22f,
                gapMultiplier = 1.04f,
                speedMultiplier = 1.12f,
                movingPipes = false,
                doubleScore = false,
            )
            1 -> DailyChallengeSpec(
                dateKey = dateKey,
                modifierId = "moving_gates",
                title = "Shifting Matrix",
                subtitle = "Neon gates drift vertically while you thread the needle",
                accent = CyberCyan,
                gravityMultiplier = 1.0f,
                gapMultiplier = 1.05f,
                speedMultiplier = 1.04f,
                movingPipes = true,
                doubleScore = false,
            )
            2 -> DailyChallengeSpec(
                dateKey = dateKey,
                modifierId = "low_g_moon",
                title = "Moon Bounce",
                subtitle = "Floaty 0.80x gravity • Tighter gaps demand timing",
                accent = HyperViolet,
                gravityMultiplier = 0.80f,
                gapMultiplier = 0.89f,
                speedMultiplier = 1.08f,
                movingPipes = false,
                doubleScore = false,
            )
            else -> DailyChallengeSpec(
                dateKey = dateKey,
                modifierId = "double_clout",
                title = "2x Clout Rush",
                subtitle = "Every gate counts double • Speed ramps rapidly",
                accent = SolarGold,
                gravityMultiplier = 1.06f,
                gapMultiplier = 0.96f,
                speedMultiplier = 1.18f,
                movingPipes = true,
                doubleScore = true,
            )
        }
    }

    fun evaluateUnlocks(profile: UserProfile): Pair<List<String>, List<String>> {
        val unlockedSkins = (profile.unlockedSkins + skins.filter { it.isUnlockedBy(profile) }.map { it.id })
            .distinct()
            .take(20)
        val unlockedAchievements = (profile.unlockedAchievements + achievements.filter {
            it.currentProgress(profile) >= it.targetProgress
        }.map { it.id })
            .distinct()
            .take(20)
        return unlockedSkins to unlockedAchievements
    }
}
