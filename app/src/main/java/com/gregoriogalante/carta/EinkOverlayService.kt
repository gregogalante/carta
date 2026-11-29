package com.gregoriogalante.carta

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent

/**
 * Accessibility service used only for its overlay window type: TYPE_ACCESSIBILITY_OVERLAY covers
 * system bars and needs no "display over other apps" permission.
 */
class EinkOverlayService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {

    private val prefs by lazy { einkPrefs() }
    private val windowManager by lazy { getSystemService(WindowManager::class.java) }
    private var overlay: PaperOverlayView? = null
    private val curtain by lazy { Curtain(this) { windowManager.addView(it, overlayParams()) } }

    // A 1 px transparent window kept for the service's whole life. When the last overlay window
    // closed during a theme change, Android hid the whole accessibility overlay layer and never showed
    // it again until a reboot (seen on Android 16, Motorola): with this one there, it is never empty.
    private var anchor: View? = null

    override fun onServiceConnected() {
        instance = this
        anchor = View(this).also { windowManager.addView(it, overlayParams(size = 1)) }
        prefs.registerOnSharedPreferenceChangeListener(this)
        syncOverlay()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) = syncOverlay()

    // The service is the long-lived component, so it keeps the wallpaper and the automatic texture
    // intensity in step with dark/light switches.
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The theme being forced, not the in-between ones Android passes through on the way.
        NeutralWallpaper(this).followTheme(EinkMode(this).isDark())
        syncOverlay()
        EinkWidget.refreshAll(this) // The theme switches can follow the phone.
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instance = null
        curtain.remove()
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        removeOverlay()
        anchor?.let(windowManager::removeView)
        anchor = null
        super.onDestroy()
    }

    companion object {
        private var instance: EinkOverlayService? = null

        /**
         * Covers the screen in [dark]'s color, growing from [origin] (screen coordinates), while
         * [change] runs; without the service, just runs it.
         */
        fun cover(dark: Boolean, origin: Point?, change: () -> Unit) =
            instance?.curtain?.cover(dark, origin, change) ?: change()
    }

    private fun syncOverlay() {
        val intensity = if (prefs.isOn(Toggle.PAPER)) prefs.paperIntensity(isDarkTheme()) / 100f else 0f
        // Nothing to draw: no window, so the compositor has no extra layer to read every frame.
        if (intensity == 0f) return removeOverlay()
        val view = overlay ?: PaperOverlayView(this).also {
            windowManager.addView(it, overlayParams())
            overlay = it
        }
        view.intensity = intensity
    }

    private fun removeOverlay() {
        overlay?.let(windowManager::removeView)
        overlay = null
    }

    private fun overlayParams(size: Int = LayoutParams.MATCH_PARENT) = LayoutParams(
        size,
        size,
        LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_TOUCHABLE or
            LayoutParams.FLAG_NOT_FOCUSABLE or
            LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }
}
