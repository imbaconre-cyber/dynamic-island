package com.example.dynamicisland

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)

        findViewById<Button>(R.id.enableBtn).setOnClickListener {
            openPermissionSettings()
        }
        findViewById<Button>(R.id.startBtn).setOnClickListener {
            startIsland()
        }
        findViewById<Button>(R.id.stopBtn).setOnClickListener {
            stopService(Intent(this, IslandService::class.java))
            updateStatus()
        }
        findViewById<Button>(R.id.testBtn).setOnClickListener {
            postTestNotification()
        }

        bindSliders()
        maybeRequestNotificationPermission()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun bindSliders() {
        val prefs = IslandPrefs.get(this)

        bindSeek(R.id.xSeek, R.id.xValue, -40, 240, prefs.xDp) { value ->
            updatePrefs { it.copy(xDp = value) }
        }
        bindSeek(R.id.ySeek, R.id.yValue, 0, 160, prefs.yDp) { value ->
            updatePrefs { it.copy(yDp = value) }
        }
        bindSeek(R.id.wSeek, R.id.wValue, 70, 240, prefs.collapsedWidthDp) { value ->
            updatePrefs { it.copy(collapsedWidthDp = value) }
        }
        bindSeek(R.id.hSeek, R.id.hValue, 28, 80, prefs.collapsedHeightDp) { value ->
            updatePrefs { it.copy(collapsedHeightDp = value) }
        }
        bindSeek(R.id.radiusSeek, R.id.radiusValue, 4, 40, prefs.cornerRadiusDp) { value ->
            updatePrefs { it.copy(cornerRadiusDp = value) }
        }
        bindSeek(R.id.expandedWSeek, R.id.expandedWValue, 160, 430, prefs.expandedWidthDp) { value ->
            updatePrefs { it.copy(expandedWidthDp = value) }
        }
        bindSeek(R.id.expandedHSeek, R.id.expandedHValue, 70, 260, prefs.expandedHeightDp) { value ->
            updatePrefs { it.copy(expandedHeightDp = value) }
        }
    }

    private fun bindSeek(
        seekId: Int,
        valueId: Int,
        min: Int,
        max: Int,
        current: Float,
        onValue: (Float) -> Unit,
    ) {
        val seek = findViewById<SeekBar>(seekId)
        val valueView = findViewById<TextView>(valueId)
        seek.max = max - min
        seek.progress = current.toInt().coerceIn(min, max) - min
        valueView.text = "${current.toInt()} dp"

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = (min + progress).toFloat()
                valueView.text = "${value.toInt()} dp"
                if (fromUser) onValue(value)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
    }

    private fun updatePrefs(block: (IslandPrefs.Values) -> IslandPrefs.Values) {
        IslandPrefs.save(this, block(IslandPrefs.get(this)))
        IslandBus.post(IslandEvent.PrefsChanged)
    }

    private fun openPermissionSettings() {
        val intents = arrayOf(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        )
        try {
            startActivities(intents)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Permission settings unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startIsland() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Grant 'Display over other apps' first", Toast.LENGTH_LONG).show()
            openPermissionSettings()
            return
        }
        if (!isListenerEnabled()) {
            Toast.makeText(this, "Enable notification access first", Toast.LENGTH_LONG).show()
            openPermissionSettings()
            return
        }
        IslandService.start(this)
        Toast.makeText(this, "Island started", Toast.LENGTH_SHORT).show()
        updateStatus()
    }

    private fun isListenerEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_NOTIFICATION_LISTENERS,
        ).orEmpty()
        val component = "$packageName/${IslandNotificationListener::class.java.name}"
        return enabled.split(':').any { it.trim() == component }
    }

    private fun isServiceRunning(): Boolean {
        val manager = getSystemService(ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return manager.getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == IslandService::class.java.name }
    }

    private fun updateStatus() {
        val overlay = if (Settings.canDrawOverlays(this)) "ON" else "OFF"
        val listener = if (isListenerEnabled()) "ON" else "OFF"
        val running = if (isServiceRunning()) "RUNNING" else "STOPPED"
        statusText.text = "Overlay: $overlay    Notification access: $listener    Service: $running"
    }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
        }
    }

    private fun postTestNotification() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        createChannel(manager)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        manager.notify(
            TEST_NOTIFICATION_ID,
            builder
                .setSmallIcon(R.drawable.ic_stat_island)
                .setContentTitle("Island test")
                .setContentText("Your custom island is working")
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun createChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.channel_description)
                setShowBadge(false)
            },
        )
    }

    companion object {
        private const val CHANNEL_ID = "island_service"
        private const val TEST_NOTIFICATION_ID = 4242
    }
}
