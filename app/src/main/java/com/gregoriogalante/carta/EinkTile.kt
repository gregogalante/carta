package com.gregoriogalante.carta

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.text.format.DateFormat
import java.util.Date

/** A Quick Settings switch: Carta from the notification shade, over any app. */
abstract class CartaTile(private val action: String) : TileService() {

    override fun onStartListening() {
        val tile = qsTile ?: return
        render(tile, EinkMode(this))
        tile.updateTile()
    }

    protected abstract fun render(tile: Tile, mode: EinkMode)

    override fun onClick() {
        // Through an activity: Android may refuse to start the overlay service straight from a tile.
        val intent = Intent(this, ToggleActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
    }
}

/** On and off. */
class EinkTile : CartaTile(Intent.ACTION_VIEW) {

    override fun render(tile: Tile, mode: EinkMode) {
        val active = mode.isActive()
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = getString(if (active) R.string.widget_state_on else R.string.widget_state_off)
    }

    companion object {
        fun refresh(context: Context) = requestListeningState(context, ComponentName(context, EinkTile::class.java))
    }
}

/** Five minutes in full color; lit while pausing, when a tap brings Carta back at once. */
class EinkPauseTile : CartaTile(ToggleActivity.ACTION_PAUSE) {

    override fun render(tile: Tile, mode: EinkMode) {
        tile.state = when {
            mode.isPaused() -> Tile.STATE_ACTIVE
            mode.isActive() -> Tile.STATE_INACTIVE
            else -> Tile.STATE_UNAVAILABLE
        }
        tile.subtitle = if (mode.isPaused()) resumeTime(this) else null
    }

    companion object {
        fun refresh(context: Context) =
            requestListeningState(context, ComponentName(context, EinkPauseTile::class.java))
    }
}

/** When the current pause ends, as the phone writes the time. */
fun resumeTime(context: Context): String =
    DateFormat.getTimeFormat(context).format(Date(context.einkPrefs().resumeAt()))
