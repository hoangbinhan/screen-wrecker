package com.hoangbinhan.screenwrecker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.hoangbinhan.screenwrecker.MainActivity
import com.hoangbinhan.screenwrecker.R
import com.hoangbinhan.screenwrecker.audio.SoundBank
import com.hoangbinhan.screenwrecker.haptics.Haptics
import com.hoangbinhan.screenwrecker.overlay.RestoreBubble
import com.hoangbinhan.screenwrecker.overlay.SmashView
import com.hoangbinhan.screenwrecker.settings.WreckPrefs

/**
 * Keeps the smash overlay alive while the user is on the home screen (spec 001, FR-001..FR-006).
 * Started by the app's Start button; stopped by the overlay's Exit button, the notification's
 * Stop action, or the app's Stop button. Removing the overlay leaves the real screen untouched.
 * The bar's Hide button (spec 003 US1) makes the layer invisible and lets touches through, and shows
 * a small [RestoreBubble] that brings it back.
 */
class WreckService : Service() {

    private var windowManager: WindowManager? = null
    private var view: SmashView? = null
    private var params: WindowManager.LayoutParams? = null
    private var bubble: RestoreBubble? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var bubbleX = -1
    private var bubbleY = -1
    private var sounds: SoundBank? = null
    private var haptics: Haptics? = null
    private lateinit var prefs: WreckPrefs

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = WreckPrefs(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopEverything()
                return START_NOT_STICKY
            }
            ACTION_SETTINGS -> {
                sounds?.enabled = prefs.soundOn
                haptics?.enabled = prefs.vibrationOn
                view?.applySettings()
                return START_NOT_STICKY
            }
        }
        if (!Settings.canDrawOverlays(this)) {
            // Permission was taken away; nothing to show.
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    0
                },
            )
        } catch (e: Exception) {
            // Background start restrictions or a missing permission: give up quietly.
            stopSelf()
            return START_NOT_STICKY
        }
        showOverlay()
        return START_NOT_STICKY
    }

    private fun showOverlay() {
        if (view != null) {
            // Start pressed again while the layer is hidden: bring it back instead of doing nothing.
            if (bubble != null) showOverlayAgain()
            return
        }
        val wm = windowManager ?: return
        val sb = SoundBank(this, prefs.soundOn).also { sounds = it }
        val hp = Haptics(this, prefs.vibrationOn).also { haptics = it }
        val v = SmashView(this, prefs, sb, hp, onExit = { stopEverything() }, onHide = { hideOverlay() })
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "Screen Wrecker"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
            }
        }
        try {
            wm.addView(v, params)
            view = v
            this.params = params
            isRunning = true
        } catch (e: Exception) {
            sb.release()
            sounds = null
            haptics = null
            stopEverything()
        }
    }

    /** Hides the smash layer: invisible, touches pass through to the phone, damage is kept. */
    private fun hideOverlay() {
        val v = view ?: return
        val p = params ?: return
        v.setHidden(true)
        p.flags = p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        p.alpha = 0f
        try {
            windowManager?.updateViewLayout(v, p)
        } catch (_: Exception) {
        }
        showBubble()
    }

    /** Brings the smash layer back exactly as it was. */
    private fun showOverlayAgain() {
        removeBubble()
        val v = view ?: return
        val p = params ?: return
        p.flags = p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        p.alpha = 1f
        try {
            windowManager?.updateViewLayout(v, p)
        } catch (_: Exception) {
        }
        v.setHidden(false)
    }

    private fun showBubble() {
        if (bubble != null) return
        val wm = windowManager ?: return
        val metrics = resources.displayMetrics
        val b = RestoreBubble(
            this,
            onTap = { showOverlayAgain() },
            onDrag = { dx, dy -> moveBubble(dx, dy) },
            onDragEnd = { },
        )
        if (bubbleX < 0) {
            bubbleX = metrics.widthPixels - b.sizePx - (8 * metrics.density).toInt()
            bubbleY = metrics.heightPixels / 2 - b.sizePx / 2
        }
        val bp = WindowManager.LayoutParams(
            b.sizePx,
            b.sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = bubbleX
            y = bubbleY
            title = "Screen Wrecker bubble"
        }
        try {
            wm.addView(b, bp)
            bubble = b
            bubbleParams = bp
        } catch (_: Exception) {
            // Could not show the bubble: never leave the user without a way back.
            showOverlayAgain()
        }
    }

    private fun moveBubble(dx: Int, dy: Int) {
        val b = bubble ?: return
        val bp = bubbleParams ?: return
        val m = resources.displayMetrics
        bubbleX = (bp.x + dx).coerceIn(0, m.widthPixels - b.sizePx)
        bubbleY = (bp.y + dy).coerceIn(0, m.heightPixels - b.sizePx)
        bp.x = bubbleX
        bp.y = bubbleY
        try {
            windowManager?.updateViewLayout(b, bp)
        } catch (_: Exception) {
        }
    }

    private fun removeBubble() {
        val b = bubble ?: return
        bubble = null
        bubbleParams = null
        try {
            windowManager?.removeView(b)
        } catch (_: Exception) {
        }
    }

    private fun removeOverlay() {
        removeBubble()
        val v = view ?: return
        view = null
        params = null
        v.flushHits()
        try {
            windowManager?.removeView(v)
        } catch (_: Exception) {
        }
        haptics?.cancel()
        sounds?.release()
        sounds = null
        haptics = null
    }

    private fun stopEverything() {
        removeOverlay()
        isRunning = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        removeOverlay()
        isRunning = false
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, WreckService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_wreck)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(R.drawable.ic_stat_stop, getString(R.string.notif_stop), stop)
            .build()
    }

    companion object {
        const val ACTION_START = "com.hoangbinhan.screenwrecker.START"
        const val ACTION_STOP = "com.hoangbinhan.screenwrecker.STOP"
        const val ACTION_SETTINGS = "com.hoangbinhan.screenwrecker.SETTINGS"
        private const val CHANNEL_ID = "wreck_overlay"
        private const val NOTIFICATION_ID = 42

        /** True while the overlay is on screen (read by the app's main screen). */
        @Volatile
        var isRunning = false
            private set

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context, Intent(context, WreckService::class.java).setAction(ACTION_START),
            )
        }

        fun stop(context: Context) {
            if (!isRunning) return
            context.startService(Intent(context, WreckService::class.java).setAction(ACTION_STOP))
        }

        /** Pushes changed sound / vibration switches to a running overlay. */
        fun refreshSettings(context: Context) {
            if (!isRunning) return
            context.startService(Intent(context, WreckService::class.java).setAction(ACTION_SETTINGS))
        }
    }
}
