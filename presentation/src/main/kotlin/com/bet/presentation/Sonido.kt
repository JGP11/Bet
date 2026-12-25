package com.bet.presentation

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val MUESTRAS = 1_100 // 25 ms a 44,1 kHz

/** Sonido propio de BET: un clic corto. Calla si el teléfono está en silencio o vibración. */
@Composable
fun rememberClic(): () -> Unit {
    val view = LocalView.current
    val audio = LocalContext.current.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val pista = remember {
        val onda = ShortArray(MUESTRAS) {
            (sin(2 * PI * 1_400 * it / 44_100) * exp(-it / 180.0) * 9_000).toInt().toShort()
        }
        AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(44_100).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(MUESTRAS * 2).build()
            .also { it.write(onda, 0, onda.size) }
    }
    DisposableEffect(pista) { onDispose { pista.release() } }
    return {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            pista.stop()
            pista.reloadStaticData()
            pista.play()
        }
    }
}
