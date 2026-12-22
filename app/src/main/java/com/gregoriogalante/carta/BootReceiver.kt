package com.gregoriogalante.carta

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Puts Carta back after a reboot or an app update, which both stop the overlay. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val restarted = intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (restarted && context.einkPrefs().isActive()) EinkMode(context).refresh()
    }
}
