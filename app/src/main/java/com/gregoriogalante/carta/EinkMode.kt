package com.gregoriogalante.carta

import android.content.Context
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

    fun select(toggle: Toggle, selected: Boolean) {
        val editor = prefs.edit().putSelected(toggle, selected)
        // Removing the last effect switches Carta off: "on" with nothing applied would be a lie.
        if (!selected && availableToggles().all { it == toggle }) editor.putBoolean(ACTIVE_KEY, false)
        editor.apply()
        refresh()
    }

    /** Switches Carta on or off. Returns false when there is nothing it is allowed to switch on. */
    fun toggle(): Boolean {
        val turnOn = !isActive()
        if (turnOn && availableToggles().isEmpty()) return false
        prefs.edit().putBoolean(ACTIVE_KEY, turnOn).apply()
        refresh()
        return true
    }

    /** Brings the phone in line with the current state; also after a reboot or a new permission. */
    fun refresh() {
        if (systemMode.hasAccess()) {
            systemMode.apply(availableToggles().filter { prefs.isActive() && it.requirement == Requirement.MODES }.toSet())
        }
        OverlayService.startIfNeeded(context) // It stops itself once there is nothing to draw.
        EinkWidget.refreshAll(context)
    }

    fun warmLightMode() = prefs.warmLightMode()

    fun setWarmLightMode(mode: WarmLightMode) = prefs.edit().putString(WARM_LIGHT_MODE_KEY, mode.key).apply()
}
