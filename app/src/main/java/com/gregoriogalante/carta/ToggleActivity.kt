package com.gregoriogalante.carta

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Bundle
import android.widget.Toast

/** Switches Carta without showing anything: behind the icon shortcut and the Quick Settings tile. */
class ToggleActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = EinkMode(this)
        if (intent.action == ACTION_PAUSE && mode.isActive()) {
            mode.pause()
        } else if (!mode.toggle()) {
            Toast.makeText(this, R.string.missing_setup, Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, MainActivity::class.java))
        }
        finish()
    }

    companion object {
        const val ACTION_PAUSE = "com.gregoriogalante.carta.action.PAUSE"

        /** Published at runtime, so the labels say what the tap will do; pause only while on. */
        fun publishShortcut(context: Context, active: Boolean) {
            fun shortcut(id: String, label: Int, action: String) = ShortcutInfo.Builder(context, id)
                .setShortLabel(context.getString(label))
                .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
                .setIntent(Intent(context, ToggleActivity::class.java).setAction(action))
                .build()
            context.getSystemService(ShortcutManager::class.java).dynamicShortcuts = listOfNotNull(
                shortcut("toggle", if (active) R.string.shortcut_off else R.string.shortcut_on, Intent.ACTION_VIEW),
                if (active) shortcut("pause", R.string.pause_label, ACTION_PAUSE) else null,
            )
        }
    }
}
