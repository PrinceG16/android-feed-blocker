package com.princeg16.feedblocker

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.princeg16.feedblocker.data.FocusPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val device = UiDevice.getInstance(instrumentation)
    private val preferences = FocusPreferences(app)

    private var originalMaster = false
    private var originalInstagramHome = false
    private var originalInstagramReels = false

    @Before
    fun openDashboard() {
        originalMaster = preferences.masterEnabled
        originalInstagramHome = preferences.isRuleEnabled(BlockRule.INSTAGRAM_HOME)
        originalInstagramReels = preferences.isRuleEnabled(BlockRule.INSTAGRAM_REELS)
        instrumentation.runOnMainSync {
            preferences.masterEnabled = true
            preferences.setRuleEnabled(BlockRule.INSTAGRAM_HOME, true)
            preferences.setRuleEnabled(BlockRule.INSTAGRAM_REELS, true)
        }
        launchFreshDashboard()
    }

    @After
    fun restorePreferences() {
        instrumentation.runOnMainSync {
            preferences.masterEnabled = originalMaster
            preferences.setRuleEnabled(BlockRule.INSTAGRAM_HOME, originalInstagramHome)
            preferences.setRuleEnabled(BlockRule.INSTAGRAM_REELS, originalInstagramReels)
        }
    }

    @Test
    fun switchesPersistAcrossActivityLaunchAndLeaveNeighborRuleAlone() {
        val master = By.desc(app.getString(R.string.block_distractions))
        val instagramHome = ruleSelector(R.string.instagram, R.string.home_feed)

        assertTrue(requireView(master).isChecked)
        requireView(master).click()
        assertFalse(requireView(master).isChecked)
        assertFalse(preferences.masterEnabled)

        assertTrue(requireView(instagramHome).isChecked)
        requireView(instagramHome).click()
        assertFalse(requireView(instagramHome).isChecked)
        assertFalse(preferences.isRuleEnabled(BlockRule.INSTAGRAM_HOME))
        assertTrue(preferences.isRuleEnabled(BlockRule.INSTAGRAM_REELS))

        launchFreshDashboard()

        assertFalse(requireView(master).isChecked)
        assertFalse(requireView(instagramHome).isChecked)
        assertTrue(preferences.isRuleEnabled(BlockRule.INSTAGRAM_REELS))
    }

    @Test
    fun accessibilityDisclosureAppearsBeforeOpeningSettings() {
        requireView(By.desc(app.getString(R.string.help_title))).click()
        requireView(By.text(app.getString(R.string.manage_accessibility))).click()

        requireView(By.text(app.getString(R.string.accessibility_disclosure_title)))
        requireView(By.textContains("Screen contents, messages, credentials, and screenshots"))
        requireView(By.text(app.getString(R.string.open_android_settings)))
        assertEquals(app.packageName, device.currentPackageName)

        requireView(By.text(app.getString(R.string.cancel))).click()
        requireView(By.text(app.getString(R.string.focus_controls)))
    }

    private fun launchFreshDashboard() {
        app.startActivity(Intent(app, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        })
        requireView(By.text(app.getString(R.string.focus_controls)))
        instrumentation.waitForIdleSync()
    }

    private fun ruleSelector(appName: Int, ruleName: Int): BySelector =
        By.desc(
            app.getString(
                R.string.rule_accessibility_label,
                app.getString(appName),
                app.getString(ruleName),
            ),
        )

    private fun requireView(selector: BySelector): UiObject2 =
        checkNotNull(device.wait(Until.findObject(selector), 5_000)) { "Missing view: $selector" }
}
