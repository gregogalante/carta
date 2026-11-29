package com.gregoriogalante.carta

import android.content.Context
import android.content.Intent

/**
 * Carta has a configuration (which effects the user selected, kept while off) and an on/off state.
 * Switching on applies only the selected effects. Shared by the app screen and the widget.
 *
 * [startActivity] is needed to bring back a live wallpaper; without it that step is skipped.
 */
class EinkMode(private val context: Context) {

    private val prefs = context.einkPrefs()
    private val secureSettings = SecureSettings(context)
    private val wallpaper = NeutralWallpaper(context)

    fun isActive() = prefs.isActive()

    fun isSelected(toggle: Toggle) = prefs.isSelected(toggle)

    fun selectedToggles() = Toggle.supported.filter(prefs::isSelected)

    fun isGranted(requirement: Requirement) = when (requirement) {
        Requirement.NONE -> true
        Requirement.SECURE_SETTINGS -> secureSettings.hasPermission()
        Requirement.ALL_FILES -> wallpaper.hasPermission()
    }

    /**
     * Adds or removes an effect from the configuration, applying it right away while Carta is on.
     * Returns false when it cannot be selected (missing permission or failure).
     */
    fun select(toggle: Toggle, selected: Boolean, startActivity: ((Intent) -> Unit)? = null): Boolean {
        if (selected && !isGranted(toggle.requirement)) return false
        if (isActive() && !apply(toggle, selected, startActivity)) return false
        val editor = prefs.edit().putSelected(toggle, selected)
        // Removing the last effect switches Carta off: "on" with nothing applied would be a lie.
        if (!selected && isActive() && selectedToggles().all { it == toggle }) editor.putBoolean(ACTIVE_KEY, false)
        editor.apply()
        EinkWidget.refreshAll(context)
        return true
    }

    fun preferredTheme() = prefs.preferredTheme()

    /** Theme forced right now; [CartaTheme.SYSTEM] while off or following the phone. */
    fun activeTheme() = prefs.activeTheme()

    /** Whether the phone is dark, or is about to be: a forced theme reaches this process with a delay. */
    fun isDark() = activeTheme().dark ?: context.isDarkTheme()

    fun warmLightMode() = prefs.warmLightMode()

    /** Saves how warm light behaves, applying it right away while warm light is on. */
    fun setWarmLightMode(mode: WarmLightMode) {
        prefs.edit().putString(WARM_LIGHT_MODE_KEY, mode.key).apply()
        if (prefs.isOn(Toggle.WARM_LIGHT)) apply(Toggle.WARM_LIGHT, true, null)
    }

    /** Theme color to cover the screen with while toggling: the one Carta switches to, or the one it leaves. */
    fun toggleCurtainDark() = if (isActive()) isDark() else preferredTheme().dark ?: context.isDarkTheme()

    /**
     * Saves the theme to use while on, switching to it right away if Carta is on. Returns false when
     * it needs the system permission and is missing it.
     */
    fun setPreferredTheme(theme: CartaTheme): Boolean {
        if (theme != CartaTheme.SYSTEM && !isGranted(Requirement.SECURE_SETTINGS)) return false
        prefs.edit().putString(THEME_KEY, theme.key).apply()
        if (isActive()) switchTheme(theme)
        return true
    }

    /** Switches Carta on (selected effects only) or off. Returns the selected effects it could not apply. */
    fun toggle(startActivity: ((Intent) -> Unit)? = null): List<Toggle> =
        switch(!isActive(), preferredTheme(), startActivity)

    /** Switches Carta on in [theme], or only changes the theme if it is on already. */
    fun switchOn(theme: CartaTheme): List<Toggle> {
        if (!isActive()) return switch(true, theme, null)
        switchTheme(theme)
        return emptyList()
    }

    private fun switch(turnOn: Boolean, theme: CartaTheme, startActivity: ((Intent) -> Unit)?): List<Toggle> {
        // Nothing selected: fall back to the default configuration rather than a no-op "on".
        if (turnOn && selectedToggles().isEmpty()) {
            prefs.edit().apply { Toggle.supported.forEach { putSelected(it, true) } }.apply()
        }
        // Theme first, so the wallpaper takes the color of the theme being switched to.
        val forced = forceTheme(if (turnOn) theme else CartaTheme.SYSTEM)
        prefs.edit().putString(ACTIVE_THEME_KEY, forced.key).apply()
        val skipped = selectedToggles().filterNot { apply(it, turnOn, startActivity) }
        prefs.edit().putBoolean(ACTIVE_KEY, turnOn).apply()
        EinkWidget.refreshAll(context)
        return skipped
    }

    private fun switchTheme(theme: CartaTheme) {
        prefs.edit().putString(ACTIVE_THEME_KEY, forceTheme(theme).key).apply()
        wallpaper.followTheme(isDark())
        EinkWidget.refreshAll(context)
    }

    /** Forces [theme], or gives the phone its own back for SYSTEM. Returns the theme now in force. */
    private fun forceTheme(theme: CartaTheme): CartaTheme {
        val dark = theme.dark
        if (dark == null) {
            secureSettings.setNightMode(null)
            return CartaTheme.SYSTEM
        }
        val forced = isGranted(Requirement.SECURE_SETTINGS) && secureSettings.setNightMode(dark)
        return if (forced) theme else CartaTheme.SYSTEM
    }

    private fun apply(toggle: Toggle, on: Boolean, startActivity: ((Intent) -> Unit)?): Boolean {
        val granted = isGranted(toggle.requirement)
        if (on && !granted) return false
        if (!granted) return true // Nothing was applied, so there is nothing to undo.
        return when (toggle) {
            Toggle.WARM_LIGHT -> secureSettings.set(toggle, on).also { applied ->
                // Only the gradual mode changes over the day and needs waking up.
                if (on && applied && warmLightMode() == WarmLightMode.GRADUAL) {
                    WarmLightSchedule.schedule(context)
                } else {
                    WarmLightSchedule.cancel(context)
                }
            }
            Toggle.GRAYSCALE, Toggle.EXTRA_DIM, Toggle.BOLD_TEXT, Toggle.NO_ANIMATIONS ->
                secureSettings.set(toggle, on)
            Toggle.WALLPAPER ->
                if (on) {
                    wallpaper.apply(isDark())
                } else {
                    wallpaper.restore()?.let { intent -> startActivity?.invoke(intent) }
                    true
                }
            Toggle.PAPER -> true // EinkOverlayService follows the prefs.
        }
    }
}
