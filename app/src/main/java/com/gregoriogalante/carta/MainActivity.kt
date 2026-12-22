package com.gregoriogalante.carta

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val prefs by lazy { einkPrefs() }
    private val mode by lazy { EinkMode(this) }
    private val switches = mutableMapOf<Toggle, Switch>()
    private lateinit var hero: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        hero = findViewById<View>(R.id.hero).apply {
            setOnClickListener { toggleCarta() }
            accessibilityDelegate = SwitchAccessibility { mode.isActive() }
        }
        val effects = findViewById<LinearLayout>(R.id.effects)
        val intensityRow = findViewById<View>(R.id.intensity_row)
        (intensityRow.parent as ViewGroup).removeView(intensityRow)
        val warmModeRow = findViewById<View>(R.id.warm_mode_row)
        (warmModeRow.parent as ViewGroup).removeView(warmModeRow)
        Toggle.entries.forEach {
            effects.addView(effectRow(effects, it))
            // The slider belongs right under the effect it tunes.
            if (it == Toggle.PAPER) effects.addView(intensityRow)
            if (it == Toggle.WARM_LIGHT) effects.addView(warmModeRow)
        }
        bindIntensity()
        bindWarmMode()

        findViewById<View>(R.id.modes_button).setOnClickListener { openSettingsFor(Requirement.MODES) }
        findViewById<View>(R.id.overlay_button).setOnClickListener { openSettingsFor(Requirement.OVERLAY) }
        findViewById<TextView>(R.id.version).text =
            getString(R.string.version, packageManager.getPackageInfo(packageName, 0).versionName)
    }

    override fun onResume() {
        super.onResume()
        mode.refresh() // Back from settings with a new permission, or the service was stopped.
        refreshEffects()
        refreshSetup()
    }

    private fun effectRow(parent: LinearLayout, toggle: Toggle): View {
        val row = layoutInflater.inflate(R.layout.row_effect, parent, false)
        row.findViewById<TextView>(R.id.title).setText(toggle.title)
        row.findViewById<TextView>(R.id.description).setText(toggle.description)
        val switch = row.findViewById<Switch>(R.id.toggle).apply {
            // Every row shares this id: restoring saved state on recreation (theme, language, rotation)
            // would push one row's state into all and fire the listeners. Prefs are the source of truth.
            isSaveEnabled = false
            tag = toggle
            setOnCheckedChangeListener(::onSwitchChanged)
        }
        row.findViewById<View>(R.id.row).setOnClickListener { switch.toggle() }
        switches[toggle] = switch
        return row
    }

    /** Auto uses the suggested intensity; dragging the slider switches to manual. */
    private fun bindIntensity() {
        val value = findViewById<TextView>(R.id.intensity_value)
        val autoChip = findViewById<TextView>(R.id.intensity_auto)
        val slider = findViewById<SeekBar>(R.id.intensity)
        val show = {
            slider.progress = prefs.paperIntensity(isDarkTheme())
            value.text = getString(R.string.paper_intensity_value, slider.progress)
            autoChip.isActivated = prefs.isPaperIntensityAuto()
        }
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                prefs.edit()
                    .putBoolean(PAPER_INTENSITY_AUTO_KEY, false)
                    .putInt(PAPER_INTENSITY_KEY, progress)
                    .apply()
                show()
            }

            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })
        autoChip.setOnClickListener {
            prefs.edit().putBoolean(PAPER_INTENSITY_AUTO_KEY, true).apply()
            show()
        }
        show()
    }

    private val warmModeChips by lazy {
        mapOf(
            WarmLightMode.GRADUAL to findViewById<View>(R.id.chip_warm_gradual),
            WarmLightMode.ALWAYS to findViewById<View>(R.id.chip_warm_always),
        )
    }

    private fun bindWarmMode() = warmModeChips.forEach { (warmMode, chip) ->
        chip.setOnClickListener {
            mode.setWarmLightMode(warmMode)
            refreshEffects()
        }
    }

    /** The switches edit the configuration; it is applied right away only while Carta is on. */
    private fun onSwitchChanged(button: CompoundButton, selected: Boolean) {
        val toggle = button.tag as Toggle
        mode.select(toggle, selected)
        // Choosing an effect that still needs a permission leads straight to it.
        if (selected && !mode.isGranted(toggle.requirement)) openSettingsFor(toggle.requirement)
        refreshEffects()
    }

    private fun toggleCarta() {
        if (!mode.toggle()) openSettingsFor(Requirement.entries.first { !mode.isGranted(it) })
        refreshEffects()
    }

    private fun openSettingsFor(requirement: Requirement) {
        val intent = when (requirement) {
            Requirement.MODES -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            Requirement.OVERLAY ->
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", packageName, null))
        }
        Toast.makeText(this, R.string.setup_hint, Toast.LENGTH_LONG).show()
        startActivity(intent)
    }

    private fun refreshEffects() {
        Toggle.entries.forEach { showSwitch(it, mode.isSelected(it)) }
        refreshHero()
        // Tunable while Carta is off too, as long as the texture is part of the configuration.
        val paperSelected = mode.isSelected(Toggle.PAPER)
        findViewById<View>(R.id.intensity_row).alpha = if (paperSelected) 1f else DISABLED_ALPHA
        findViewById<View>(R.id.intensity).isEnabled = paperSelected
        // Like the slider: set while Carta is off too, as long as warm light is selected.
        val warmSelected = mode.isSelected(Toggle.WARM_LIGHT)
        findViewById<View>(R.id.warm_mode_row).alpha = if (warmSelected) 1f else DISABLED_ALPHA
        warmModeChips.forEach { (warmMode, chip) ->
            chip.isEnabled = warmSelected
            chip.isActivated = warmMode == mode.warmLightMode()
        }
    }

    private fun refreshHero() {
        val active = mode.isActive()
        // Activation propagates to the children: colors, icon tint and pill all follow it.
        hero.isActivated = active
        val knob = findViewById<View>(R.id.hero_knob)
        knob.layoutParams = (knob.layoutParams as FrameLayout.LayoutParams).apply {
            gravity = Gravity.CENTER_VERTICAL or if (active) Gravity.END else Gravity.START
        }
        findViewById<TextView>(R.id.hero_title).setText(if (active) R.string.hero_title_on else R.string.hero_title_off)
        findViewById<TextView>(R.id.hero_summary).text =
            if (active) {
                mode.availableToggles().joinToString(getString(R.string.summary_separator)) { getString(it.shortLabel) }
            } else {
                getString(R.string.hero_summary_off)
            }
    }

    private fun showSwitch(toggle: Toggle, checked: Boolean) {
        val switch = switches.getValue(toggle)
        if (switch.isChecked == checked) return
        switch.setOnCheckedChangeListener(null)
        switch.isChecked = checked
        switch.setOnCheckedChangeListener(::onSwitchChanged)
    }

    private fun refreshSetup() {
        val complete = Requirement.entries.all(mode::isGranted)
        findViewById<View>(R.id.setup).visibility = if (complete) View.GONE else View.VISIBLE
        showSetup(Requirement.MODES, 1, R.id.modes_marker, R.id.modes_body, R.id.modes_button,
            R.string.setup_modes_pending, R.string.setup_modes_done)
        showSetup(Requirement.OVERLAY, 2, R.id.overlay_marker, R.id.overlay_body, R.id.overlay_button,
            R.string.setup_overlay_pending, R.string.setup_overlay_done)
    }

    private fun showSetup(
        requirement: Requirement, step: Int, markerId: Int, bodyId: Int, buttonId: Int, pending: Int, done: Int,
    ) {
        val granted = mode.isGranted(requirement)
        showMarker(markerId, granted, step)
        findViewById<TextView>(bodyId).setText(if (granted) done else pending)
        findViewById<View>(buttonId).visibility = if (granted) View.GONE else View.VISIBLE
    }

    /** Step number while pending, an accent check once done. */
    private fun showMarker(id: Int, done: Boolean, step: Int) {
        findViewById<TextView>(id).apply {
            text = if (done) "✓" else "$step."
            setTextColor(getColor(if (done) R.color.accent else R.color.on_page))
        }
    }

    /** Announces the hero card as a switch to TalkBack. */
    private class SwitchAccessibility(private val isOn: () -> Boolean) : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.className = Switch::class.java.name
            info.isCheckable = true
            info.isChecked = isOn()
        }
    }

    private companion object {
        const val DISABLED_ALPHA = 0.4f
    }
}
