package com.ivisystem.launcher

import android.content.Context
import android.media.AudioManager
import kotlin.math.roundToInt

class AudioControlManager(context: Context) {
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun getVolumePercent(streamType: Int): Int {
        val current = audioManager.getStreamVolume(streamType)
        val max = audioManager.getStreamMaxVolume(streamType).coerceAtLeast(1)
        return ((current.toFloat() / max.toFloat()) * 100f).roundToInt()
    }

    fun setVolumePercent(streamType: Int, percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        val max = audioManager.getStreamMaxVolume(streamType)
        val target = ((clamped / 100f) * max).roundToInt()
        audioManager.setStreamVolume(streamType, target, 0)
    }

    fun toggleMuteMedia(): Boolean {
        val muted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (muted) AudioManager.ADJUST_UNMUTE else AudioManager.ADJUST_MUTE,
            0
        )
        return !muted
    }

    companion object {
        const val STREAM_MEDIA = AudioManager.STREAM_MUSIC
        const val STREAM_NAV = AudioManager.STREAM_NOTIFICATION
        const val STREAM_ALERT = AudioManager.STREAM_ALARM
        const val STREAM_CALL = AudioManager.STREAM_VOICE_CALL
    }
}
