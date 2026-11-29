package com.example.dynamicisland

import android.app.Notification
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class IslandNotificationListener : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var controllers: List<MediaController> = emptyList()

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishMedia()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishMedia()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        sessionManager = getSystemService(MEDIA_SESSION_SERVICE) as? MediaSessionManager
        refreshMedia()
    }

    override fun onListenerDisconnected() {
        controllers.forEach { it.unregisterCallback(controllerCallback) }
        controllers = emptyList()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        if (isMediaNotification(sbn.notification)) {
            refreshMedia()
            return
        }
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        IslandBus.post(
            IslandEvent.Notification(
                key = sbn.key,
                title = title,
                text = text,
                packageName = sbn.packageName,
            ),
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        IslandBus.post(IslandEvent.Removed(sbn.key))
    }

    private fun isMediaNotification(notification: Notification): Boolean {
        val extras = notification.extras ?: return false
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return true
        return notification.channelId?.contains("media", ignoreCase = true) == true
    }

    private fun refreshMedia() {
        val manager = sessionManager ?: return
        val component = ComponentName(this, IslandNotificationListener::class.java)
        try {
            controllers.forEach { it.unregisterCallback(controllerCallback) }
            controllers = manager.getActiveSessions(component)
            controllers.forEach { it.registerCallback(controllerCallback) }
            publishMedia()
        } catch (_: SecurityException) {
            controllers = emptyList()
        }
    }

    private fun publishMedia() {
        val controller = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull() ?: return

        val metadata = controller.metadata ?: return
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        if (title.isBlank() && artist.isBlank()) return

        val playback = controller.playbackState
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
        val progress = if (playback != null && duration > 0) {
            playback.position.toFloat() / duration.toFloat()
        } else {
            -1f
        }

        IslandBus.post(
            IslandEvent.Media(
                title = title.ifBlank { artist },
                artist = if (title.isBlank()) "" else artist,
                albumArt = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART),
                playing = playback?.state == PlaybackState.STATE_PLAYING,
                progress = progress,
            ),
        )
    }
}
