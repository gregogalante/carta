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

/** Home screen switch with one button per page tone: turns Carta on in that tone, or off if it is the current one. */
class ToneWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, views(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TONE) return super.onReceive(context, intent)
        val tone = Tone.entries.getOrNull(intent.getIntExtra(EXTRA_TONE, -1)) ?: return
        if (!EinkMode(context).toggle(tone)) Toast.makeText(context, R.string.missing_setup, Toast.LENGTH_SHORT).show()
    }

    /** The views of one tone's button. */
    private class Button(val id: Int, val labelId: Int, val label: Int)

    companion object {
        private const val ACTION_TONE = "com.gregoriogalante.carta.action.TONE"
        private const val EXTRA_TONE = "tone"

        private const val MIN_WIDTH_DP = 110f
        private const val MIN_HEIGHT_DP = 40f

        // Below this height (dp) only the swatches fit.
        private const val LABELS_MIN_HEIGHT_DP = 60f

        private val BUTTONS = mapOf(
            Tone.COLOR to Button(R.id.widget_color, R.id.widget_color_label, R.string.tone_color),
            Tone.GRAY to Button(R.id.widget_gray, R.id.widget_gray_label, R.string.tone_gray),
            Tone.WARM to Button(R.id.widget_warm, R.id.widget_warm_label, R.string.tone_warm),
        )

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ToneWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context))
        }

        /** The launcher picks the layout per size on its own. */
        private fun views(context: Context): RemoteViews {
            val mode = EinkMode(context)
            val current = mode.tone().takeIf { mode.isActive() }
            return RemoteViews(
                mapOf(
                    SizeF(MIN_WIDTH_DP, MIN_HEIGHT_DP) to layout(context, current, labels = false),
                    SizeF(MIN_WIDTH_DP, LABELS_MIN_HEIGHT_DP) to layout(context, current, labels = true),
                ),
            )
        }

        private fun layout(context: Context, current: Tone?, labels: Boolean) =
            RemoteViews(context.packageName, R.layout.widget_tone).apply {
                BUTTONS.forEach { (tone, button) ->
                    val on = tone == current
                    val state = context.getString(if (on) R.string.widget_state_on else R.string.widget_state_off)
                    setContentDescription(button.id, "${context.getString(button.label)}: $state")
                    setInt(button.id, "setBackgroundResource", if (on) R.drawable.bg_widget_tone_on else 0)
                    setOnClickPendingIntent(button.id, broadcast(context, tone))
                    setViewVisibility(button.labelId, if (labels) View.VISIBLE else View.GONE)
                    // By resource, so the launcher follows the system theme by itself.
                    setColor(button.labelId, "setTextColor", if (on) R.color.widget_surface else R.color.widget_on_surface)
                }
            }

        private fun broadcast(context: Context, tone: Tone) = PendingIntent.getBroadcast(
            context,
            tone.ordinal, // Extras alone would not tell the three intents apart.
            Intent(context, ToneWidget::class.java).setAction(ACTION_TONE).putExtra(EXTRA_TONE, tone.ordinal),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
