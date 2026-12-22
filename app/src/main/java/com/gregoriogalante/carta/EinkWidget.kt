package com.gregoriogalante.carta

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast

/**
 * Home screen switch: the same ink/paper look as the app, toggling every effect at once. While Carta
 * is on, the wide widget's circle pauses it for five minutes.
 */
class EinkWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, views(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_PAUSE) {
            EinkMode(context).pause()
        } else if (intent.action == ACTION_TOGGLE) {
            // Nothing allowed yet: open the app, where the setup is.
            if (!EinkMode(context).toggle()) Toast.makeText(context, R.string.missing_setup, Toast.LENGTH_SHORT).show()
        } else {
            super.onReceive(context, intent)
        }
    }

    companion object {
        private const val ACTION_TOGGLE = "com.gregoriogalante.carta.action.TOGGLE"
        private const val ACTION_PAUSE = "com.gregoriogalante.carta.action.PAUSE"

        // Below this width (dp) only the square glyph + switch fits.
        private const val WIDE_MIN_WIDTH_DP = 110f
        private const val MIN_SIZE_DP = 40f

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, EinkWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context))
        }

        /** The launcher picks the layout per size on its own. */
        private fun views(context: Context): RemoteViews {
            val mode = EinkMode(context)
            val wide = layout(context, R.layout.widget_wide, mode)
            return RemoteViews(
                mapOf(
                    SizeF(MIN_SIZE_DP, MIN_SIZE_DP) to layout(context, R.layout.widget_square, mode),
                    SizeF(WIDE_MIN_WIDTH_DP, MIN_SIZE_DP) to wide,
                ),
            )
        }

        /**
         * Colors live in the layouts as day/night resources, so the launcher follows the system theme by
         * itself. Only the switch, the glyph and the state label follow Carta's state.
         */
        private fun layout(context: Context, layoutId: Int, mode: EinkMode): RemoteViews {
            val active = mode.isActive()
            val paused = mode.isPaused()
            val wide = layoutId == R.layout.widget_wide
            val state = when {
                paused -> context.getString(R.string.widget_state_paused, resumeTime(context))
                active -> context.getString(R.string.widget_state_on)
                else -> context.getString(R.string.widget_state_off)
            }
            // The wide circle offers the pause; the square one only tells it is running.
            val pauseGlyph = paused || (wide && active)
            return RemoteViews(context.packageName, layoutId).apply {
                setContentDescription(android.R.id.background, "${context.getString(R.string.app_name)}: $state")
                setOnClickPendingIntent(android.R.id.background, broadcast(context, ACTION_TOGGLE))
                setImageViewResource(R.id.widget_icon, if (pauseGlyph) R.drawable.ic_pause else R.drawable.ic_page)
                setInt(R.id.widget_track, "setBackgroundResource", if (active) R.drawable.bg_widget_track_on else R.drawable.bg_widget_track_off)
                setViewVisibility(R.id.widget_knob_on, if (active) View.VISIBLE else View.GONE)
                setViewVisibility(R.id.widget_knob_off, if (active) View.GONE else View.VISIBLE)
                if (wide) {
                    setTextViewText(R.id.widget_state, state)
                    setContentDescription(R.id.widget_chip, if (active) context.getString(R.string.pause_label) else null)
                    setOnClickPendingIntent(R.id.widget_chip, broadcast(context, if (active) ACTION_PAUSE else ACTION_TOGGLE))
                }
            }
        }

        private fun broadcast(context: Context, action: String) = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, EinkWidget::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
