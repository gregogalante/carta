package com.gregoriogalante.carta

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import java.time.LocalTime

/**
 * Draws the overlay (texture, warm tint, dimming). An accessibility service because Android trusts
 * only their windows: under any other app's window, however transparent, buttons with
 * `filterTouchesWhenObscured` drop every tap. It receives no events and cannot read the screen.
 * Android keeps it running while allowed, so it also ends pauses on time.
 */
class OverlayService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {

    private val prefs by lazy { einkPrefs() }
    private val windowManager by lazy { getSystemService(WindowManager::class.java) }
    private var overlay: PaperOverlayView? = null
    private val handler = Handler(Looper.getMainLooper())

    // The handler sleeps with the phone; the clock receiver catches up when the screen comes back.
    private val endPause = Runnable { syncOverlay() }

    // Gradual warm light follows the clock.
    private val clock = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = syncOverlay()
    }

    override fun onServiceConnected() {
        prefs.registerOnSharedPreferenceChangeListener(this)
        registerReceiver(clock, IntentFilter(Intent.ACTION_TIME_TICK).apply { addAction(Intent.ACTION_SCREEN_ON) })
        syncOverlay()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        unregisterReceiver(clock)
        handler.removeCallbacks(endPause)
        removeOverlay()
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) = syncOverlay()

    private fun syncOverlay() {
        handler.removeCallbacks(endPause)
        val pauseLeft = prefs.resumeAt() - System.currentTimeMillis()
        if (prefs.resumeAt() != 0L) {
            if (pauseLeft <= 0) return EinkMode(this).refresh() // Resumes, which calls back here.
            handler.postDelayed(endPause, pauseLeft)
        }
        if (Toggle.entries.none { it.requirement == Requirement.OVERLAY && prefs.isOn(it) }) return removeOverlay()

        val view = overlay ?: PaperOverlayView(this).also {
            windowManager.addView(it, overlayParams())
            overlay = it
        }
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

    private fun removeOverlay() {
        overlay?.let(windowManager::removeView)
        overlay = null
    }

    private fun overlayParams() = LayoutParams(
        LayoutParams.MATCH_PARENT,
        LayoutParams.MATCH_PARENT,
        LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_TOUCHABLE or
            LayoutParams.FLAG_NOT_FOCUSABLE or
            LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        alpha = LAYER_ALPHA
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }

    companion object {
        /** The look the effect strengths were tuned for. */
        private const val LAYER_ALPHA = 0.8f

        /** Whether the user allowed it. Read from settings: the service itself connects a moment later. */
        fun isEnabled(context: Context): Boolean {
            val own = ComponentName(context, OverlayService::class.java)
            return Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == own }
        }
    }
}
