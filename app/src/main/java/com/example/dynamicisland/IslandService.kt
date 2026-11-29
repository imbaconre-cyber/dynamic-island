package com.example.dynamicisland

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager

class IslandService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var islandView: IslandView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var attached = false
    private var expanded = false
    private var state = IslandState.idle()
    private var currentNotificationKey: String? = null

    private val eventListener: (IslandEvent) -> Unit = { event -> handleEvent(event) }
    private val collapseRunnable = Runnable {
        currentNotificationKey = null
        applyState(IslandState.idle(), false)
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        IslandBus.subscribe(eventListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(SERVICE_ID, buildServiceNotification())
        showIsland()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showIsland() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        if (attached) return

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        layoutParams = WindowManager.LayoutParams(
            1,
            1,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val view = IslandView(this)
        view.onToggle = {
            if (expanded) collapse() else expand()
        }
        islandView = view
        windowManager?.addView(view, layoutParams)
        attached = true
        applyLayout()
    }

    private fun applyLayout() {
        if (!attached || islandView == null || layoutParams == null) return
        val prefs = IslandPrefs.get(this)
        val density = resources.displayMetrics.density
        val width = if (expanded) prefs.expandedWidthDp else prefs.collapsedWidthDp
        val height = if (expanded) prefs.expandedHeightDp else prefs.collapsedHeightDp

        layoutParams?.width = (width * density).toInt()
        layoutParams?.height = (height * density).toInt()
        layoutParams?.x = (prefs.xDp * density).toInt()
        layoutParams?.y = (prefs.yDp * density).toInt()
        islandView?.prefs = prefs
        islandView?.refreshPrefs()
        try {
            windowManager?.updateViewLayout(islandView, layoutParams)
        } catch (_: Exception) {
        }
    }

    private fun applyState(newState: IslandState, expand: Boolean) {
        state = newState
        expanded = expand
        islandView?.setState(state, expand)
        applyLayout()
    }

    private fun expand() {
        applyState(state, true)
        scheduleCollapse()
    }

    private fun collapse() {
        handler.removeCallbacks(collapseRunnable)
        applyState(state, false)
    }

    private fun scheduleCollapse() {
        handler.removeCallbacks(collapseRunnable)
        if (state.kind != IslandState.Kind.MEDIA) {
            handler.postDelayed(collapseRunnable, 3500L)
        }
    }

    private fun handleEvent(event: IslandEvent) {
        when (event) {
            is IslandEvent.Notification -> {
                currentNotificationKey = event.key
                val title = event.title.ifBlank { event.text }
                val subtitle = if (title == event.title) event.text else ""
                applyState(
                    IslandState(
                        kind = IslandState.Kind.NOTIFICATION,
                        title = title,
                        subtitle = subtitle,
                    ),
                    true,
                )
                scheduleCollapse()
            }

            is IslandEvent.Media -> {
                currentNotificationKey = null
                applyState(
                    IslandState(
                        kind = IslandState.Kind.MEDIA,
                        title = event.title,
                        subtitle = event.artist,
                        albumArt = event.albumArt,
                        playing = event.playing,
                        progress = event.progress,
                    ),
                    false,
                )
            }

            is IslandEvent.Removed -> {
                if (currentNotificationKey == event.key) {
                    handler.removeCallbacks(collapseRunnable)
                    currentNotificationKey = null
                    applyState(IslandState.idle(), false)
                }
            }

            IslandEvent.Idle -> {
                handler.removeCallbacks(collapseRunnable)
                currentNotificationKey = null
                applyState(IslandState.idle(), false)
            }

            IslandEvent.PrefsChanged -> applyLayout()
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildServiceNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val immutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE
        } else {
            0
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or immutable
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, flags)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(R.drawable.ic_stat_island)
            .setContentTitle(getString(R.string.service_notification_title))
            .setContentText(getString(R.string.service_notification_text))
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        IslandBus.unsubscribe(eventListener)
        handler.removeCallbacks(collapseRunnable)
        islandView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
        attached = false
        islandView = null
        windowManager = null
        super.onDestroy()
    }

    companion object {
        private const val SERVICE_ID = 1001
        private const val CHANNEL_ID = "island_service"

        fun start(context: Context) {
            val intent = Intent(context, IslandService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
