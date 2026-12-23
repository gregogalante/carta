package com.gregoriogalante.carta

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Puts Carta back after a reboot or an app update, and at the end of a pause. */
class RefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = EinkMode(context).refresh()
}
