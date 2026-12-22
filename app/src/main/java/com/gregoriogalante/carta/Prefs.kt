package com.gregoriogalante.carta

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration

/** What the user must allow, each with one switch in Android's settings. */
enum class Requirement {
    /** "Do Not Disturb access": lets Carta register a system mode, which carries the screen effects. */
    MODES,

    /** "Display over other apps": the layer drawing texture, warm tint and dimming. */
    OVERLAY,
}

enum class Toggle(
    val key: String,
    val title: Int,
    val description: Int,
    val shortLabel: Int,
    val requirement: Requirement,
    val selectedByDefault: Boolean = true,
) {
    GRAYSCALE(
        "grayscale", R.string.effect_grayscale_title, R.string.effect_grayscale_description,
        R.string.short_grayscale, Requirement.MODES,
    ),
    DARK_THEME(
        "dark_theme", R.string.effect_dark_title, R.string.effect_dark_description,
        R.string.short_dark, Requirement.MODES, selectedByDefault = false,
    ),
    DIM_WALLPAPER(
        "dim_wallpaper", R.string.effect_wallpaper_title, R.string.effect_wallpaper_description,
        R.string.short_wallpaper, Requirement.MODES,
    ),
    PAPER(
        "paper", R.string.effect_paper_title, R.string.effect_paper_description,
        R.string.short_paper, Requirement.OVERLAY,
    ),
    WARM_LIGHT(
        "warm_light", R.string.effect_warm_light_title, R.string.effect_warm_light_description,
        R.string.short_warm_light, Requirement.OVERLAY,
    ),
    EXTRA_DIM(
        "extra_dim", R.string.effect_extra_dim_title, R.string.effect_extra_dim_description,
        R.string.short_extra_dim, Requirement.OVERLAY,
    ),
}

fun Context.einkPrefs(): SharedPreferences = getSharedPreferences("eink", Context.MODE_PRIVATE)

fun Context.isDarkTheme() =
    resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

/** Whether Carta is switched on (hero card, widget). */
const val ACTIVE_KEY = "active"

private val Toggle.selectedKey get() = "${key}_selected"

/** Part of the user's Carta configuration; remembered while Carta is off. */
fun SharedPreferences.isSelected(toggle: Toggle) = getBoolean(toggle.selectedKey, toggle.selectedByDefault)

fun SharedPreferences.Editor.putSelected(toggle: Toggle, selected: Boolean): SharedPreferences.Editor =
    putBoolean(toggle.selectedKey, selected)

fun SharedPreferences.isActive() = getBoolean(ACTIVE_KEY, false)

/** Whether the effect is applied right now. */
fun SharedPreferences.isOn(toggle: Toggle) = isActive() && isSelected(toggle)

const val PAPER_INTENSITY_KEY = "paper_intensity"
const val PAPER_INTENSITY_AUTO_KEY = "paper_intensity_auto"

/**
 * A dark theme is mostly black, where the grain cannot show and the lifted blacks read as a gray
 * veil over everything; a light theme is mostly white, where the grain is the paper.
 */
fun suggestedPaperIntensity(darkTheme: Boolean) = if (darkTheme) 30 else 50

fun SharedPreferences.isPaperIntensityAuto() = getBoolean(PAPER_INTENSITY_AUTO_KEY, true)

/** Texture strength as a 0..100 percentage: the suggested value while in auto, otherwise the user's. */
fun SharedPreferences.paperIntensity(darkTheme: Boolean): Int {
    val suggested = suggestedPaperIntensity(darkTheme)
    return if (isPaperIntensityAuto()) suggested else getInt(PAPER_INTENSITY_KEY, suggested)
}

/** How warm light changes while on: following the time of day, or at its evening warmth throughout. */
enum class WarmLightMode(val key: String) { GRADUAL("gradual"), ALWAYS("always") }

const val WARM_LIGHT_MODE_KEY = "warm_light_mode"

fun SharedPreferences.warmLightMode() =
    WarmLightMode.entries.find { it.key == getString(WARM_LIGHT_MODE_KEY, null) } ?: WarmLightMode.GRADUAL
