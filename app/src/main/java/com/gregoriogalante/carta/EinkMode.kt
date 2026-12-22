package com.gregoriogalante.carta

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings

/**
 * Carta has a configuration (which effects the user selected, kept while off) and an on/off state.
 * Switching on applies only the selected effects the user has allowed. Shared by app and widget.
 */
class EinkMode(private val context: Context) {

    private val prefs = context.einkPrefs()
    private val systemMode = SystemMode(context)

    fun isActive() = prefs.isActive()

    fun isSelected(toggle: Toggle) = prefs.isSelected(toggle)

    fun isGranted(requirement: Requirement) = when (requirement) {
        Requirement.MODES -> systemMode.hasAccess()
        Requirement.OVERLAY -> Settings.canDrawOverlays(context)
    }

    /** Selected effects that can actually be applied. */
    fun availableToggles() = Toggle.entries.filter { isSelected(it) && isGranted(it.requirement) }

    fun select(toggle: Toggle, selected: Boolean) = configure { putSelected(toggle, selected) }

    fun tone() = prefs.tone()

    fun setTone(tone: Tone) = configure {
        Tone.entries.forEach { other -> other.toggle?.let { putSelected(it, other == tone) } }
    }

    private fun configure(change: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(change).apply()
        // Removing the last effect switches Carta off: "on" with nothing applied would be a lie.
        if (availableToggles().isEmpty()) prefs.edit().putBoolean(ACTIVE_KEY, false).apply()
        refresh()
    }

    /** Switches Carta on or off. Returns false when there is nothing it is allowed to switch on. */
    fun toggle(): Boolean {
        val turnOn = !isActive()
        if (turnOn && availableToggles().isEmpty()) return false
        prefs.edit().putBoolean(ACTIVE_KEY, turnOn).remove(RESUME_AT_KEY).apply()
        refresh()
        return true
    }

    fun isPaused() = prefs.resumeAt() != 0L

    /** Switches Carta off for a few minutes, after which it comes back by itself. */
    fun pause(now: Long = System.currentTimeMillis()) {
        if (!isActive()) return
        prefs.edit().putBoolean(ACTIVE_KEY, false).putLong(RESUME_AT_KEY, now + PAUSE_MILLIS).apply()
        refresh()
    }

    fun resumeIfDue(now: Long = System.currentTimeMillis()) {
        if (isPaused() && now >= prefs.resumeAt()) {
            prefs.edit().putBoolean(ACTIVE_KEY, true).remove(RESUME_AT_KEY).apply()
        }
    }

    /** Brings the phone in line with the current state; also after a reboot or a new permission. */
    fun refresh() {
        resumeIfDue()
        if (systemMode.hasAccess()) {
            systemMode.apply(availableToggles().filter { prefs.isActive() && it.requirement == Requirement.MODES }.toSet())
        }
        OverlayService.startIfNeeded(context) // It stops itself once there is nothing to draw.
        EinkWidget.refreshAll(context)
        EinkTile.refresh(context)
        EinkPauseTile.refresh(context)
        ToggleActivity.publishShortcut(context, prefs.isActive())
    }

    fun warmLightMode() = prefs.warmLightMode()

    fun setWarmLightMode(mode: WarmLightMode) = prefs.edit().putString(WARM_LIGHT_MODE_KEY, mode.key).apply()

    private companion object {
        const val PAUSE_MILLIS = 5 * 60_000L
    }
}
