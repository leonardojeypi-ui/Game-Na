package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class ArcadeSoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile
    var soundEnabled: Boolean = true

    fun playFlap() {
        if (!soundEnabled) return
        playTone(startFreq = 320.0, endFreq = 640.0, durationMs = 75, volume = 0.22f)
    }

    fun playScore(combo: Int) {
        if (!soundEnabled) return
        val base = 540.0 + (combo.coerceAtMost(10) * 55.0)
        playTone(startFreq = base, endFreq = base * 1.25, durationMs = 95, volume = 0.25f)
    }

    fun playPowerUp() {
        if (!soundEnabled) return
        playTone(startFreq = 440.0, endFreq = 980.0, durationMs = 170, volume = 0.28f)
    }

    fun playCrash() {
        if (!soundEnabled) return
        playTone(startFreq = 220.0, endFreq = 68.0, durationMs = 220, volume = 0.30f)
    }

    fun playNewRecord() {
        if (!soundEnabled) return
        scope.launch {
            playToneBlocking(523.25, 659.25, 90, 0.26f)
            playToneBlocking(659.25, 783.99, 90, 0.26f)
            playToneBlocking(783.99, 1046.5, 160, 0.30f)
        }
    }

    private fun playTone(startFreq: Double, endFreq: Double, durationMs: Int, volume: Float) {
        scope.launch {
            playToneBlocking(startFreq, endFreq, durationMs, volume)
        }
    }

    private fun playToneBlocking(startFreq: Double, endFreq: Double, durationMs: Int, volume: Float) {
        try {
            val sampleRate = 22050
            val numSamples = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
            val buffer = ShortArray(numSamples)
            var phase = 0.0
            for (i in 0 until numSamples) {
                val t = i.toDouble() / numSamples
                val freq = startFreq + (endFreq - startFreq) * t
                val env = exp(-t * 3.5) * (1.0 - t * 0.2)
                phase += (2.0 * PI * freq) / sampleRate
                val sample = sin(phase) * env * volume
                buffer[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 30L)
            track.release()
        } catch (_: Exception) {
            // AudioTrack may fail in headless test/container environments
        }
    }
}
