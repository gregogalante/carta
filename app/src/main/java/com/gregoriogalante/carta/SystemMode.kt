package com.gregoriogalante.carta

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.service.notification.Condition
import android.service.notification.ZenDeviceEffects
import android.util.Log

/**
 * Carta as an Android "mode" (Android 15+), the public way for an app to turn the screen gray and dim
 * the wallpaper. The mode lets every notification through: it carries
 * screen effects only. Android undoes them by itself when the mode goes off or Carta is uninstalled.
 */
class SystemMode(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)
    private val state = context.getSharedPreferences("system_mode", Context.MODE_PRIVATE)
    private val conditionId = Uri.parse("carta://mode")

    fun hasAccess() = manager.isNotificationPolicyAccessGranted

    /** Turns on exactly [effects]; an empty set turns the mode off. Returns false if Android refuses. */
    fun apply(effects: Set<Toggle>): Boolean = runCatching {
        val id = state.getString(KEY_ID, null)?.takeIf { manager.getAutomaticZenRule(it) != null }
        if (effects.isEmpty()) {
            id?.let { setState(it, false) }
        } else {
            val rule = rule(effects)
            val current = id?.let(manager::getAutomaticZenRule)
            val ruleId = when {
                current == null -> manager.addAutomaticZenRule(rule).also { state.edit().putString(KEY_ID, it).apply() }
                current.deviceEffects != rule.deviceEffects || !current.isEnabled -> id.also {
                    setState(it, false) // Restarted, so the new effects apply at once.
                    manager.updateAutomaticZenRule(it, rule)
                }
                else -> id
            }
            setState(ruleId, true)
        }
    }.onFailure { Log.w(TAG, "Could not update the Carta mode", it) }.isSuccess

    // Every change comes from a tap of the user, which also lifts a manual deactivation of the mode.
    private fun setState(id: String, on: Boolean) = manager.setAutomaticZenRuleState(
        id,
        Condition(conditionId, "", if (on) Condition.STATE_TRUE else Condition.STATE_FALSE, Condition.SOURCE_USER_ACTION),
    )

    private fun rule(effects: Set<Toggle>) =
        AutomaticZenRule.Builder(context.getString(R.string.app_name), conditionId)
            .setConfigurationActivity(ComponentName(context, MainActivity::class.java))
            .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            .setIconResId(R.drawable.ic_page)
            .setDeviceEffects(
                ZenDeviceEffects.Builder()
                    .setShouldDisplayGrayscale(Toggle.GRAYSCALE in effects)
                    .setShouldDimWallpaper(Toggle.DIM_WALLPAPER in effects)
                    .build(),
            )
            .build()

    private companion object {
        const val TAG = "SystemMode"
        const val KEY_ID = "rule_id"
    }
}
