package com.princeg16.feedblocker.service

import android.view.accessibility.AccessibilityNodeInfo

internal object TargetMapping {
    private const val FIXTURE_PACKAGE = "com.princeg16.feedblocker.fixture"
    private val screens = mapOf(
        "fixture_instagram" to "com.instagram.android",
        "fixture_facebook" to "com.facebook.katana",
        "fixture_youtube" to "com.google.android.youtube",
        "fixture_snapchat" to "com.snapchat.android",
        "fixture_tiktok" to "com.zhiliaoapp.musically",
        "fixture_tiktok_lite" to "com.zhiliaoapp.musically.go",
        "fixture_chrome" to "com.android.chrome",
    )

    fun isAdditionalTarget(packageName: String): Boolean = packageName == FIXTURE_PACKAGE

    fun resolve(packageName: String, root: AccessibilityNodeInfo): String {
        if (!isAdditionalTarget(packageName)) return packageName
        return screens.entries.firstOrNull { (marker, _) ->
            val nodes = root.findAccessibilityNodeInfosByViewId("$FIXTURE_PACKAGE:id/$marker")
            try {
                nodes.any { it.isVisibleToUser }
            } finally {
                nodes.forEach(AccessibilityNodeInfo::recycle)
            }
        }?.value ?: packageName
    }

    fun selector(id: String, targetPackage: String): String {
        return if (id.startsWith("$FIXTURE_PACKAGE:id/")) {
            "$targetPackage:id/${id.substringAfter(":id/")}"
        } else {
            id
        }
    }
}
