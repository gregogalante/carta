package com.gregoriogalante.carta

import android.content.Context
import android.content.SharedPreferences

/** What the user must allow, each with one switch in Android's settings. */
enum class Requirement {
    /** "Do Not Disturb access": lets Carta register a system mode, which carries the screen effects. */
    MODES,

    /** The accessibility service: the layer drawing texture, warm tint and dimming. */
    OVERLAY,
}

enum class Toggle(
    val key: String,
    val title: Int,
    val description: Int,
    val shortLabel: Int,
    val requirement: Requirement,
    /** Off for effects added after 2.0, so an update never changes how the phone behaves. */
    val selectedByDefault: Boolean = true,
) {
    GRAYSCALE(
        "grayscale", R.string.effect_grayscale_title, R.string.effect_grayscale_description,
        R.string.short_grayscale, Requirement.MODES,
    ),
    DIM_WALLPAPER(
        "dim_wallpaper", R.string.effect_wallpaper_title, R.string.effect_wallpaper_description,
        R.string.short_wallpaper, Requirement.MODES,
    ),
    EXTRA_DIM(
        "extra_dim", R.string.effect_extra_dim_title, R.string.effect_extra_dim_description,
        R.string.short_extra_dim, Requirement.OVERLAY,
    ),
    PAPER(
        "paper", R.string.effect_paper_title, R.string.effect_paper_description,
        R.string.short_paper, Requirement.OVERLAY,
    ),
    WARM_LIGHT(
        "warm_light", R.string.effect_warm_light_title, R.string.effect_warm_light_description,
        R.string.short_warm_light, Requirement.OVERLAY,
    ),
    QUIET(
        "quiet", R.string.effect_quiet_title, R.string.effect_quiet_description,
        R.string.short_quiet, Requirement.MODES, selectedByDefault = false,
    ),
    NO_AOD(
        "no_aod", R.string.effect_aod_title, R.string.effect_aod_description,
        R.string.short_aod, Requirement.MODES, selectedByDefault = false,
    ),
}

fun Context.einkPrefs(): SharedPreferences = getSharedPreferences("eink", Context.MODE_PRIVATE)

/** Whether Carta is switched on (hero card, widget). */
const val ACTIVE_KEY = "active"

private val Toggle.selectedKey get() = "${key}_selected"

/**
 * Part of the user's Carta configuration; remembered while Carta is off. Grayscale wins over warm
 * light: Android turns the whole screen gray, the warm layer included (both were on up to 2.0).
 */
fun SharedPreferences.isSelected(toggle: Toggle): Boolean =
    getBoolean(toggle.selectedKey, toggle.selectedByDefault) &&
        !(toggle == Toggle.WARM_LIGHT && isSelected(Toggle.GRAYSCALE))

/** The color of the page: one choice, because grayscale would cancel the warm tint. */
enum class Tone(val toggle: Toggle?) { COLOR(null), GRAY(Toggle.GRAYSCALE), WARM(Toggle.WARM_LIGHT) }

fun SharedPreferences.tone() = Tone.entries.find { it.toggle != null && isSelected(it.toggle) } ?: Tone.COLOR

fun SharedPreferences.Editor.putSelected(toggle: Toggle, selected: Boolean): SharedPreferences.Editor =
    putBoolean(toggle.selectedKey, selected)

fun SharedPreferences.isActive() = getBoolean(ACTIVE_KEY, false)

/** Whether the effect is applied right now. */
fun SharedPreferences.isOn(toggle: Toggle) = isActive() && isSelected(toggle)

const val PAPER_INTENSITY_KEY = "paper_intensity"

/** Warm tint and extra dim strength, 0..100; 50 is the look up to 2.0. */
const val WARM_INTENSITY_KEY = "warm_intensity"
const val DIM_INTENSITY_KEY = "dim_intensity"

fun SharedPreferences.warmIntensity() = getInt(WARM_INTENSITY_KEY, 50)

fun SharedPreferences.dimIntensity() = getInt(DIM_INTENSITY_KEY, 50)

/** When a pause ends, epoch milliseconds; 0 while not paused. */
const val RESUME_AT_KEY = "resume_at"

fun SharedPreferences.resumeAt() = getLong(RESUME_AT_KEY, 0)

/** Texture strength as a 0..100 percentage. */
fun SharedPreferences.paperIntensity() = getInt(PAPER_INTENSITY_KEY, 40)

/** The grain of the paper texture. */
enum class PaperType(val key: String) { SMOOTH("smooth"), ROUGH("rough"), LAID("laid"), RECYCLED("recycled") }

const val PAPER_TYPE_KEY = "paper_type"

fun SharedPreferences.paperType() =
    PaperType.entries.find { it.key == getString(PAPER_TYPE_KEY, null) } ?: PaperType.ROUGH

/** How warm light changes while on: following the time of day, or at its evening warmth throughout. */
enum class WarmLightMode(val key: String) { GRADUAL("gradual"), ALWAYS("always") }

const val WARM_LIGHT_MODE_KEY = "warm_light_mode"

fun SharedPreferences.warmLightMode() =
    WarmLightMode.entries.find { it.key == getString(WARM_LIGHT_MODE_KEY, null) } ?: WarmLightMode.GRADUAL
