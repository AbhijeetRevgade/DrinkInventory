package com.example.drinkinventory.android.camera

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember

/**
 * Short scanner beeps using Android's built-in ToneGenerator (no sound file needed).
 * Success = one short beep, error = a lower "rejected" tone.
 */
class ScanSound {
    // Some devices can't create a ToneGenerator; then we just stay silent instead of crashing.
    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME)
    } catch (e: RuntimeException) {
        null
    }

    fun success() {
        tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
    }

    fun error() {
        tone?.startTone(ToneGenerator.TONE_PROP_NACK, 300)
    }

    fun release() {
        tone?.release()
    }

    private companion object {
        const val VOLUME = 80 // 0..100, relative to the media volume
    }
}

/** Creates a [ScanSound] for this screen and releases it when the screen goes away. */
@Composable
fun rememberScanSound(): ScanSound {
    val sound = remember { ScanSound() }
    DisposableEffect(sound) {
        onDispose { sound.release() }
    }
    return sound
}
