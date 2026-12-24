package com.bloxywave.feriverbit

import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

class MediaAccessService : NotificationListenerService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var manager: MediaSessionManager? = null
    private var active: MediaController? = null
    private val ticker = object : Runnable {
        override fun run() {
            publish()
            if (active?.playbackState?.state == PlaybackState.STATE_PLAYING) mainHandler.postDelayed(this, 1000L)
        }
    }
    private val refreshReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) { refreshSessions() }
    }
    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publish()
            mainHandler.removeCallbacks(ticker)
            if (state?.state == PlaybackState.STATE_PLAYING) mainHandler.post(ticker)
        }
        override fun onSessionDestroyed() { refreshSessions() }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        manager = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
        val filter = android.content.IntentFilter(ACTION_REFRESH)
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(refreshReceiver, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(refreshReceiver, filter)
        refreshSessions()
        mainHandler.post(ticker)
        manager?.addOnActiveSessionsChangedListener({ refreshSessions() }, ComponentName(this, MediaAccessService::class.java), mainHandler)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(ticker)
        try { unregisterReceiver(refreshReceiver) } catch (_: Exception) { }
        active?.unregisterCallback(callback)
        super.onDestroy()
    }

    override fun onListenerDisconnected() {
        active?.unregisterCallback(callback)
        active = null
        current = null
        publishEmpty()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) { refreshSessions() }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) { refreshSessions() }

    private fun refreshSessions() {
        try {
            val sessions = manager?.getActiveSessions(ComponentName(this, MediaAccessService::class.java)).orEmpty()
            val chosen = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: sessions.firstOrNull { it.metadata != null }
            if (chosen?.sessionToken != active?.sessionToken) {
                active?.unregisterCallback(callback)
                active = chosen
                current = chosen
                active?.registerCallback(callback)
            }
            current = chosen
            publish()
        } catch (_: SecurityException) {
            publishEmpty()
        } catch (_: Exception) {
            publishEmpty()
        }
    }

    private fun publish() {
        val controller = active
        val metadata = controller?.metadata
        val state = controller?.playbackState
        if (controller == null || metadata == null) {
            publishEmpty()
            return
        }
        val art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val artwork = if (art != null && (art.width > 256 || art.height > 256)) {
            val scale = minOf(256f / art.width, 256f / art.height)
            Bitmap.createScaledBitmap(art, (art.width * scale).toInt().coerceAtLeast(1), (art.height * scale).toInt().coerceAtLeast(1), true)
        } else art
        val position = if (state?.state == PlaybackState.STATE_PLAYING && state.lastPositionUpdateTime > 0L)
            state.position + (SystemClock.elapsedRealtime() - state.lastPositionUpdateTime).coerceAtLeast(0L)
        else state?.position ?: 0L
        val intent = Intent(ACTION_MEDIA_UPDATE).setPackage(packageName).apply {
            putExtra("available", true)
            putExtra("package", controller.packageName)
            putExtra("title", metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: "Unknown track")
            putExtra("artist", metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: "Unknown artist")
            putExtra("album", metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: "")
            putExtra("duration", metadata.getLong(MediaMetadata.METADATA_KEY_DURATION))
            putExtra("position", position)
            putExtra("playing", state?.state == PlaybackState.STATE_PLAYING)
            if (artwork != null) putExtra("artwork", artwork)
        }
        sendBroadcast(intent)
    }

    private fun publishEmpty() {
        current = null
        sendBroadcast(Intent(ACTION_MEDIA_UPDATE).setPackage(packageName).putExtra("available", false))
    }

    companion object {
        const val ACTION_MEDIA_UPDATE = "com.bloxywave.feriverbit.MEDIA_UPDATE"
        const val ACTION_REFRESH = "com.bloxywave.feriverbit.MEDIA_REFRESH"
        @Volatile private var current: MediaController? = null
        fun control(action: String) {
            val c = current ?: return
            try {
                when (action) {
                    "play_pause" -> {
                        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
                        else c.transportControls.play()
                    }
                    "next" -> c.transportControls.skipToNext()
                    "previous" -> c.transportControls.skipToPrevious()
                }
            } catch (_: Exception) { }
        }
    }
}
