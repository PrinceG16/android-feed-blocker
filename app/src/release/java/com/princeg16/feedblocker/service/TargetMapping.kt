package com.princeg16.feedblocker.service

import android.view.accessibility.AccessibilityNodeInfo

internal object TargetMapping {
    fun isAdditionalTarget(packageName: String): Boolean = false

    fun resolve(packageName: String, root: AccessibilityNodeInfo): String = packageName

    fun selector(id: String, targetPackage: String): String = id
}
