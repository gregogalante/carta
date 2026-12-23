package com.gregoriogalante.carta

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager

/**
 * Optional host for the overlay. Buttons with `filterTouchesWhenObscured` drop every tap that passes
 * under another app's window, however transparent; Android exempts only accessibility overlays.
 * Receives no events and cannot read the screen: it only lends its window type to [OverlayService].
 */
class TrustedLayerService : AccessibilityService() {

    override fun onServiceConnected() = setConnected(this)

    override fun onUnbind(intent: Intent?): Boolean {
        setConnected(null)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        /** The running service, or null while the user has not allowed it. Main thread only. */
        var connected: TrustedLayerService? = null
            private set

        /** Called when [connected] changes, to move the overlay to its new host. */
        var onConnectionChanged: (() -> Unit)? = null

        private fun setConnected(service: TrustedLayerService?) {
            connected = service
            onConnectionChanged?.invoke()
        }

        /** Whether the user allowed it; [connected] follows a moment later when the process starts. */
        fun isEnabled(context: Context) =
            context.getSystemService(AccessibilityManager::class.java)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { it.resolveInfo.serviceInfo.run { packageName == context.packageName && name == TrustedLayerService::class.java.name } }
    }
}
