package com.princeg16.feedblocker.data

import android.content.Context
import android.content.SharedPreferences
import com.princeg16.feedblocker.BlockRule

internal class FocusPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "focus_preferences",
        Context.MODE_PRIVATE,
    )

    var masterEnabled: Boolean
        get() = preferences.getBoolean("master_enabled", true)
        set(enabled) = preferences.edit().putBoolean("master_enabled", enabled).apply()

    var onboardingComplete: Boolean
        get() = preferences.getBoolean("onboarding_complete", false)
        set(complete) = preferences.edit().putBoolean("onboarding_complete", complete).apply()

    fun isRuleEnabled(rule: BlockRule): Boolean = preferences.getBoolean(ruleKey(rule), true)

    fun setRuleEnabled(rule: BlockRule, enabled: Boolean) {
        preferences.edit().putBoolean(ruleKey(rule), enabled).apply()
    }

    fun addListener(listener: () -> Unit): AutoCloseable {
        val observer = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> listener() }
        preferences.registerOnSharedPreferenceChangeListener(observer)
        return AutoCloseable { preferences.unregisterOnSharedPreferenceChangeListener(observer) }
    }

    private fun ruleKey(rule: BlockRule): String = "rule_${rule.name}"
}
