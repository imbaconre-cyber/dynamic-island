package com.example.dynamicisland

import android.content.Context

object IslandPrefs {
    private const val PREF_NAME = "island_prefs"

    const val KEY_X = "x_dp"
    const val KEY_Y = "y_dp"
    const val KEY_WIDTH = "collapsed_width_dp"
    const val KEY_HEIGHT = "collapsed_height_dp"
    const val KEY_RADIUS = "corner_radius_dp"
    const val KEY_EXPANDED_WIDTH = "expanded_width_dp"
    const val KEY_EXPANDED_HEIGHT = "expanded_height_dp"

    data class Values(
        val xDp: Float = 0f,
        val yDp: Float = 2f,
        val collapsedWidthDp: Float = 132f,
        val collapsedHeightDp: Float = 40f,
        val cornerRadiusDp: Float = 20f,
        val expandedWidthDp: Float = 320f,
        val expandedHeightDp: Float = 120f,
    )

    fun get(context: Context): Values {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return Values(
            xDp = p.getFloat(KEY_X, Values().xDp),
            yDp = p.getFloat(KEY_Y, Values().yDp),
            collapsedWidthDp = p.getFloat(KEY_WIDTH, Values().collapsedWidthDp),
            collapsedHeightDp = p.getFloat(KEY_HEIGHT, Values().collapsedHeightDp),
            cornerRadiusDp = p.getFloat(KEY_RADIUS, Values().cornerRadiusDp),
            expandedWidthDp = p.getFloat(KEY_EXPANDED_WIDTH, Values().expandedWidthDp),
            expandedHeightDp = p.getFloat(KEY_EXPANDED_HEIGHT, Values().expandedHeightDp),
        )
    }

    fun save(context: Context, values: Values) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().apply {
            putFloat(KEY_X, values.xDp)
            putFloat(KEY_Y, values.yDp)
            putFloat(KEY_WIDTH, values.collapsedWidthDp)
            putFloat(KEY_HEIGHT, values.collapsedHeightDp)
            putFloat(KEY_RADIUS, values.cornerRadiusDp)
            putFloat(KEY_EXPANDED_WIDTH, values.expandedWidthDp)
            putFloat(KEY_EXPANDED_HEIGHT, values.expandedHeightDp)
            apply()
        }
    }
}
