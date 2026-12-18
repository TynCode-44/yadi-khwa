package com.yadikhwa.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.yadikhwa.app.YadiKhwaApp

/**
 * System-bound AccessibilityService owned directly by Android's AccessibilityManagerService (PID 1000).
 *
 * Why this keeps Yadi Khwa alive even after closing the app from Recent Apps:
 * - Android's system_server maintains an active BIND_AUTO_CREATE connection to this service,
 *   preventing task-swipe / "Clear All" from permanently stopping reminders (and automatically
 *   re-spawning/re-binding the process if killed).
 * - Provides 0%-CPU event-driven app launch detection (TYPE_WINDOW_STATE_CHANGED) with
 *   canRetrieveWindowContent="false" (never reads personal screen text).
 * - Enables native TYPE_ACCESSIBILITY_OVERLAY floating banners directly over any app.
 */
class ZikrAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
        val app = application as? YadiKhwaApp ?: return
        app.container.detectionRuntime.attachAccessibilityService(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        if (ev.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = ev.packageName?.toString()
        if (pkg.isNullOrBlank()) return
        val cls = ev.className?.toString()
        val app = application as? YadiKhwaApp ?: return
        app.container.detectionRuntime.onAccessibilityWindowChanged(pkg, cls)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        isConnected = false
        val app = application as? YadiKhwaApp
        app?.container?.detectionRuntime?.detachAccessibilityService(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        isConnected = false
        val app = application as? YadiKhwaApp
        app?.container?.detectionRuntime?.detachAccessibilityService(this)
        super.onDestroy()
    }

    companion object {
        @Volatile
        var isConnected: Boolean = false
            private set
    }
}
