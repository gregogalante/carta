package com.gregoriogalante.carta

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Point
import android.view.View
import android.widget.RemoteViews

/**
 * Home screen pair of switches: Carta in the light theme and Carta in the dark one. At most one is on;
 * tapping the other switches theme without turning Carta off.
 */
class ThemeWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, views(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        val theme = CartaTheme.entries.find { it.key == intent.getStringExtra(EXTRA_THEME) }
        if (intent.action != ACTION_SWITCH || theme == null) return super.onReceive(context, intent)
        val mode = EinkMode(context)
        // The launcher reports the tapped switch, so the curtain grows from it.
        val origin = intent.sourceBounds?.let { Point(it.centerX(), it.centerY()) }
        if (isOn(mode, theme)) {
            EinkOverlayService.cover(mode.isDark(), origin) { mode.toggle() }
        } else {
            EinkOverlayService.cover(theme.dark ?: mode.isDark(), origin) { mode.switchOn(theme) }
        }
    }

    companion object {
        private const val ACTION_SWITCH = "com.gregoriogalante.carta.action.SWITCH_THEME"
        private const val EXTRA_THEME = "theme"

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ThemeWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context))
        }

        // Carta on and following a phone that is already in that theme counts as on too.
        private fun isOn(mode: EinkMode, theme: CartaTheme) = mode.isActive() && mode.isDark() == theme.dark

        private fun views(context: Context): RemoteViews {
            val mode = EinkMode(context)
            return RemoteViews(context.packageName, R.layout.widget_theme).apply {
                bindSwitch(context, CartaTheme.LIGHT, isOn(mode, CartaTheme.LIGHT), R.id.theme_light, R.string.theme_light,
                    R.id.light_track, R.id.light_knob_on, R.id.light_knob_off)
                bindSwitch(context, CartaTheme.DARK, isOn(mode, CartaTheme.DARK), R.id.theme_dark, R.string.theme_dark,
                    R.id.dark_track, R.id.dark_knob_on, R.id.dark_knob_off)
            }
        }

        private fun RemoteViews.bindSwitch(
            context: Context, theme: CartaTheme, on: Boolean,
            rootId: Int, labelId: Int, trackId: Int, knobOnId: Int, knobOffId: Int,
        ) {
            val state = context.getString(if (on) R.string.widget_state_on else R.string.widget_state_off)
            setContentDescription(rootId, "${context.getString(R.string.app_name)} ${context.getString(labelId)}: $state")
            setOnClickPendingIntent(rootId, switchPendingIntent(context, theme))
            setInt(trackId, "setBackgroundResource", if (on) R.drawable.bg_widget_track_on else R.drawable.bg_widget_track_off)
            setViewVisibility(knobOnId, if (on) View.VISIBLE else View.GONE)
            setViewVisibility(knobOffId, if (on) View.GONE else View.VISIBLE)
        }

        // One request code per theme, or the second PendingIntent would replace the first's extra.
        private fun switchPendingIntent(context: Context, theme: CartaTheme) = PendingIntent.getBroadcast(
            context,
            theme.ordinal,
            Intent(context, ThemeWidget::class.java).setAction(ACTION_SWITCH).putExtra(EXTRA_THEME, theme.key),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
