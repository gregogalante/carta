package com.gregoriogalante.carta

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.input.InputManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import java.time.LocalTime

/**
 * Keeps the overlay (texture, warm tint, dimming) on screen. A foreground service, or Android would
 * drop the layer as soon as it reclaimed the app's process. It also stays up through a pause, to
 * switch Carta back on when it ends.
 */
class OverlayService : Service(), SharedPreferences.OnSharedPreferenceChangeListener {

    private val prefs by lazy { einkPrefs() }
    private var overlay: PaperOverlayView? = null
    private var overlayHost: Context? = null
    private val handler = Handler(Looper.getMainLooper())

    // The handler sleeps with the phone; the clock receiver catches up when the screen comes back.
    private val endPause = Runnable { syncOverlay() }

    // Gradual warm light follows the clock.
    private val clock = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = syncOverlay()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        prefs.registerOnSharedPreferenceChangeListener(this)
        TrustedLayerService.onConnectionChanged = ::syncOverlay
        registerReceiver(clock, IntentFilter(Intent.ACTION_TIME_TICK).apply { addAction(Intent.ACTION_SCREEN_ON) })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        syncOverlay()
        return START_STICKY
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) = syncOverlay()

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        TrustedLayerService.onConnectionChanged = null
        unregisterReceiver(clock)
        handler.removeCallbacks(endPause)
        removeOverlay()
        super.onDestroy()
    }

    private fun syncOverlay() {
        handler.removeCallbacks(endPause)
        val pauseLeft = prefs.resumeAt() - System.currentTimeMillis()
        if (prefs.resumeAt() != 0L && pauseLeft <= 0) EinkMode(this).refresh()
        if (!isNeeded(this)) {
            removeOverlay()
            return stopSelf()
        }
        if (prefs.resumeAt() != 0L) {
            handler.postDelayed(endPause, pauseLeft.coerceAtLeast(0))
            return removeOverlay()
        }
        val host = TrustedLayerService.connected ?: this
        if (host != overlayHost) removeOverlay()
        val view = overlay ?: addOverlay(host)
        view.paperType = prefs.paperType()
        view.intensity = if (prefs.isOn(Toggle.PAPER)) prefs.paperIntensity() / 100f else 0f
        view.warmStrength = prefs.warmIntensity() / 50f
        view.warmth = if (prefs.isOn(Toggle.WARM_LIGHT)) {
            WarmLightSchedule.warmthAt(LocalTime.now(), prefs.warmLightMode())
        } else {
            null
        }
        view.dim = if (prefs.isOn(Toggle.EXTRA_DIM)) prefs.dimIntensity() / 50f else 0f
    }

    private fun addOverlay(host: Context) = PaperOverlayView(host).also {
        val type = if (host is TrustedLayerService) {
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            LayoutParams.TYPE_APPLICATION_OVERLAY
        }
        host.getSystemService(WindowManager::class.java).addView(it, overlayParams(type))
        overlay = it
        overlayHost = host
    }

    private fun removeOverlay() {
        overlay?.let { overlayHost?.getSystemService(WindowManager::class.java)?.removeView(it) }
        overlay = null
        overlayHost = null
    }

    private fun overlayParams(type: Int) = LayoutParams(
        LayoutParams.MATCH_PARENT,
        LayoutParams.MATCH_PARENT,
        type,
        LayoutParams.FLAG_NOT_TOUCHABLE or
            LayoutParams.FLAG_NOT_FOCUSABLE or
            LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        // Android blocks touches passing through a more opaque window; kept for both types, for one look.
        alpha = getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_MIN),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_page)
            .setContentTitle(getString(R.string.notification_text))
            .setContentIntent(open)
            .build()
    }

    companion object {
        private const val CHANNEL = "overlay"
        private const val NOTIFICATION_ID = 1

        private fun isNeeded(context: Context): Boolean {
            val prefs = context.einkPrefs()
            val drawing = Settings.canDrawOverlays(context) &&
                Toggle.entries.any { it.requirement == Requirement.OVERLAY && prefs.isOn(it) }
            return drawing || prefs.resumeAt() != 0L
        }

        fun startIfNeeded(context: Context) {
            if (isNeeded(context)) context.startForegroundService(Intent(context, OverlayService::class.java))
        }
    }
}
