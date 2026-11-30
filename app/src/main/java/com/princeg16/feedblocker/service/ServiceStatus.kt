package com.princeg16.feedblocker.service

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.view.accessibility.AccessibilityManager
import java.util.concurrent.CopyOnWriteArraySet

object ServiceStatus {
    private val listeners = CopyOnWriteArraySet<() -> Unit>()

    @Volatile
    var isConnected: Boolean = false
        private set

    fun isEnabled(context: Context): Boolean {
        val manager = context.getSystemService(AccessibilityManager::class.java)
        val service = ComponentName(context, FocusAccessibilityService::class.java)
        return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { ComponentName.unflattenFromString(it.id) == service }
    }

    fun addListener(listener: () -> Unit): AutoCloseable {
        listeners.add(listener)
        return AutoCloseable { listeners.remove(listener) }
    }

    internal fun setConnected(connected: Boolean) {
        if (isConnected == connected) return
        isConnected = connected
        listeners.forEach { it() }
    }
}
