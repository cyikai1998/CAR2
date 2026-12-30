package com.ivisystem.launcher

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NowPlayingState(
    val title: String = "尚未偵測到播放內容",
    val artist: String = "請連接手機藍牙或開啟 Spotify",
    val isPlaying: Boolean = false,
    val sourcePackage: String = ""
)

class MediaSyncService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshActiveSession(this)
    }

    companion object {
        private val _nowPlaying = MutableStateFlow(NowPlayingState())
        val nowPlaying: StateFlow<NowPlayingState> = _nowPlaying
        private var activeController: MediaController? = null

        fun refreshActiveSession(context: Context) {
            try {
                val manager =
                    context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                val component = ComponentName(context, MediaSyncService::class.java)
                val sessions = manager.getActiveSessions(component)
                val controller = sessions.firstOrNull() ?: return
                activeController = controller

                val metadata = controller.metadata
                val state = controller.playbackState
                _nowPlaying.value = NowPlayingState(
                    title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "同步媒體中",
                    artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: controller.packageName,
                    isPlaying = state?.state == PlaybackState.STATE_PLAYING,
                    sourcePackage = controller.packageName
                )
            } catch (_: SecurityException) {
                // 使用者尚未授權通知存取權限
            }
        }

        fun togglePlayPause() {
            val controller = activeController ?: return
            val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING
            if (playing) controller.transportControls.pause() else controller.transportControls.play()
        }

        fun skipNext() {
            activeController?.transportControls?.skipToNext()
        }

        fun skipPrevious() {
            activeController?.transportControls?.skipToPrevious()
        }
    }
}
