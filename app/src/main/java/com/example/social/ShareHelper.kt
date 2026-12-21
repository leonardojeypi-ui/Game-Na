package com.example.social

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.example.game.GameMode

object ShareHelper {
    fun buildChallengeMessage(
        displayName: String,
        score: Int,
        combo: Int,
        mode: GameMode,
        modifierTitle: String?,
        avatarName: String,
        handle: String,
    ): String {
        val modeLine = if (mode == GameMode.DAILY && !modifierTitle.isNullOrBlank()) {
            "Daily Challenge ($modifierTitle)"
        } else {
            "Classic Mode"
        }
        val tag = if (handle.isNotBlank()) " • $handle" else ""
        return buildString {
            appendLine("I just dropped $score pts in Clout Flap ($modeLine)!")
            appendLine("Avatar: $avatarName | Best Combo: ${combo}x | Pilot: $displayName$tag")
            appendLine("Think you can beat my run? Drop into #CloutFlap")
        }.trim()
    }

    fun shareScoreCard(context: Context, message: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            putExtra(Intent.EXTRA_TITLE, "Challenge friends on Clout Flap")
        }
        val chooser = Intent.createChooser(sendIntent, "Share your Clout Flap run")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        manager.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun openPlatformForLive(
        context: Context,
        platform: String,
        captionText: String,
    ): String {
        copyToClipboard(context, "Clout Flap Stream Caption", captionText)
        val pm = context.packageManager
        val packages = when (platform) {
            "TikTok Live" -> listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
            else -> listOf("com.google.android.youtube")
        }
        for (pkg in packages) {
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return "Caption copied! Opening $platform"
            }
        }
        shareScoreCard(context, captionText)
        return "Caption copied! Opened Share Sheet for $platform"
    }
}
