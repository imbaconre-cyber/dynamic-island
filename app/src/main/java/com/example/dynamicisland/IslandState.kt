package com.example.dynamicisland

import android.graphics.Bitmap

data class IslandState(
    val kind: Kind = Kind.IDLE,
    val title: String = "",
    val subtitle: String = "",
    val albumArt: Bitmap? = null,
    val playing: Boolean = false,
    val progress: Float = -1f,
) {
    enum class Kind { IDLE, NOTIFICATION, MEDIA }

    companion object {
        fun idle(): IslandState = IslandState()
    }
}
