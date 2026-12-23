package com.gregoriogalante.carta

import android.app.Activity
import android.app.AlertDialog
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.drawable.Icon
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
        // Each tuning row belongs right under its effect: detached here, added back in place.
        val tuningRows = TUNING_ROWS.mapValues { (_, id) ->
            findViewById<View>(id).also { (it.parent as ViewGroup).removeView(it) }
        }
        CARDS.forEach { (cardId, toggles) ->
            val card = findViewById<LinearLayout>(cardId)
            toggles.forEach { toggle ->
                card.addView(effectRow(card, toggle))
                tuningRows[toggle]?.let(card::addView)
            }
        }
        // Found through the rows: detached ones are no longer part of the activity's tree.
        bindSlider(tuningRows.getValue(Toggle.PAPER), R.string.paper_intensity_title, PAPER_INTENSITY_KEY, prefs.paperIntensity())
        bindSlider(tuningRows.getValue(Toggle.EXTRA_DIM), R.string.dim_intensity_title, DIM_INTENSITY_KEY, prefs.dimIntensity())
        bindSlider(findViewById(R.id.warm_slider), R.string.warm_intensity_title, WARM_INTENSITY_KEY, prefs.warmIntensity())
        bindQuickAccess()
        bindChips(paperChips) { prefs.edit().putString(PAPER_TYPE_KEY, it.key).apply() }
        bindChips(warmModeChips, mode::setWarmLightMode)
        bindChips(toneChips) { tone ->
            mode.setTone(tone)
            tone.toggle?.let { if (!mode.isGranted(it.requirement)) openSettingsFor(it.requirement) }
        }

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
        prefs.registerOnSharedPreferenceChangeListener(onStateChanged)
    }

    override fun onPause() {
        prefs.unregisterOnSharedPreferenceChangeListener(onStateChanged)
        super.onPause()
    }

    // A pause can end while the app is on screen.
    private val onStateChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == ACTIVE_KEY) refreshHero()
    }

    private fun effectRow(parent: LinearLayout, toggle: Toggle): View {
        val row = layoutInflater.inflate(R.layout.row_effect, parent, false)
        // Dividers only between the rows of a card.
        if (parent.childCount == 0) row.findViewById<View>(R.id.divider).visibility = View.GONE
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

    private fun bindSlider(row: View, title: Int, key: String, initial: Int) {
        row.findViewById<TextView>(R.id.slider_title).setText(title)
        val value = row.findViewById<TextView>(R.id.slider_value)
        val show = { progress: Int -> value.text = getString(R.string.percent, progress) }
        row.findViewById<SeekBar>(R.id.slider).apply {
            isSaveEnabled = false // Same id in every slider row; prefs are the source of truth.
            progress = initial
            show(initial)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    prefs.edit().putInt(key, progress).apply()
                    show(progress)
                }

                override fun onStartTrackingTouch(bar: SeekBar) = Unit
                override fun onStopTrackingTouch(bar: SeekBar) = Unit
            })
        }
    }

    /** One tap to what would otherwise stay hidden in Android's own screens. */
    private fun bindQuickAccess() {
        findViewById<View>(R.id.access_widget).setOnClickListener { addWidget(EinkWidget::class.java) }
        findViewById<View>(R.id.access_tone_widget).setOnClickListener { addWidget(ToneWidget::class.java) }
        findViewById<View>(R.id.access_tile).setOnClickListener {
            addTile(EinkTile::class.java, R.string.app_name, R.drawable.ic_page)
        }
        findViewById<View>(R.id.access_pause_tile).setOnClickListener {
            addTile(EinkPauseTile::class.java, R.string.pause_label, R.drawable.ic_pause)
        }
        findViewById<View>(R.id.access_dream).setOnClickListener {
            startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
        }
    }

    private fun addWidget(widget: Class<*>) {
        AppWidgetManager.getInstance(this).requestPinAppWidget(ComponentName(this, widget), null, null)
    }

    private fun addTile(tile: Class<*>, label: Int, icon: Int) {
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, tile), getString(label), Icon.createWithResource(this, icon), mainExecutor,
        ) { result ->
            // Android stays silent when the tile is already there.
            if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                Toast.makeText(this, R.string.tile_already_added, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val warmModeChips by lazy {
        mapOf(
            WarmLightMode.GRADUAL to findViewById<View>(R.id.chip_warm_gradual),
            WarmLightMode.ALWAYS to findViewById<View>(R.id.chip_warm_always),
        )
    }

    private val toneChips by lazy {
        mapOf(
            Tone.COLOR to findViewById<View>(R.id.tone_color),
            Tone.GRAY to findViewById<View>(R.id.tone_gray),
            Tone.WARM to findViewById<View>(R.id.tone_warm),
        )
    }

    private val paperChips by lazy {
        mapOf(
            PaperType.SMOOTH to findViewById<View>(R.id.paper_smooth),
            PaperType.ROUGH to findViewById<View>(R.id.paper_rough),
            PaperType.LAID to findViewById<View>(R.id.paper_laid),
            PaperType.RECYCLED to findViewById<View>(R.id.paper_recycled),
        )
    }

    private fun <T> bindChips(chips: Map<T, View>, select: (T) -> Unit) = chips.forEach { (value, chip) ->
        chip.setOnClickListener {
            select(value)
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
        when (requirement) {
            Requirement.MODES -> openSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            Requirement.OVERLAY -> askForAccessibility()
        }
    }

    /** Google Play requires this disclosure, and an explicit yes, right before the accessibility settings. */
    private fun askForAccessibility() {
        AlertDialog.Builder(this)
            .setTitle(R.string.disclosure_title)
            .setMessage(R.string.disclosure_body)
            .setPositiveButton(R.string.disclosure_agree) { _, _ ->
                openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            }
            .setNegativeButton(R.string.disclosure_decline, null)
            .show()
            .findViewById<TextView>(android.R.id.message).setTextAppearance(R.style.Carta_Body)
    }

    private fun openSettings(action: String) {
        Toast.makeText(this, R.string.setup_hint, Toast.LENGTH_LONG).show()
        startActivity(Intent(action))
    }

    private fun refreshEffects() {
        switches.keys.forEach { showSwitch(it, mode.isSelected(it)) }
        val tone = mode.tone()
        toneChips.forEach { (value, chip) -> chip.isActivated = value == tone }
        findViewById<TextView>(R.id.tone_description)
            .setText(tone.toggle?.description ?: R.string.tone_color_description)
        findViewById<View>(R.id.warm_row).visibility = if (tone == Tone.WARM) View.VISIBLE else View.GONE
        refreshHero()
        // Tunable while Carta is off too, as long as the effect is part of the configuration.
        TUNING_ROWS.forEach { (toggle, id) ->
            findViewById<View>(id).visibility = if (mode.isSelected(toggle)) View.VISIBLE else View.GONE
        }
        paperChips.forEach { (type, chip) -> chip.isActivated = type == prefs.paperType() }
        warmModeChips.forEach { (warmMode, chip) -> chip.isActivated = warmMode == mode.warmLightMode() }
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
            } else if (mode.isPaused()) {
                getString(R.string.hero_summary_paused, resumeTime(this))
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
        val TUNING_ROWS = mapOf(Toggle.PAPER to R.id.intensity_row, Toggle.EXTRA_DIM to R.id.dim_row)

        /** The switch rows of each group; grayscale and warm light are the page tone, above them. */
        val CARDS = mapOf(
            R.id.page_card to listOf(Toggle.PAPER, Toggle.EXTRA_DIM),
            R.id.screen_card to listOf(Toggle.DIM_WALLPAPER, Toggle.NO_AOD),
            R.id.calm_card to listOf(Toggle.QUIET),
        )
    }
}
