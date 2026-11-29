package com.example.dynamicisland

import android.graphics.Bitmap
import java.util.concurrent.CopyOnWriteArrayList

object IslandBus {
    private val listeners = CopyOnWriteArrayList<(IslandEvent) -> Unit>()

    fun subscribe(listener: (IslandEvent) -> Unit) {
        if (listener !in listeners) listeners.add(listener)
    }

    fun unsubscribe(listener: (IslandEvent) -> Unit) {
        listeners.remove(listener)
    }

    fun post(event: IslandEvent) {
        listeners.forEach { listener ->
            try {
                listener(event)
            } catch (_: Exception) {
            }
        }
    }
}

sealed class IslandEvent {
    data class Notification(
        val key: String,
        val title: String,
        val text: String,
        val packageName: String,
    ) : IslandEvent()

    data class Media(
        val title: String,
        val artist: String,
        val albumArt: Bitmap?,
        val playing: Boolean,
        val progress: Float,
    ) : IslandEvent()

    data class Removed(val key: String) : IslandEvent()

    object Idle : IslandEvent()

    object PrefsChanged : IslandEvent()
}
