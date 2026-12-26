// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import dev.victorialauncher.data.Prefs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Black-box smoke test for the app's basic job: being a working HOME launcher.
 *
 * Driven through UiAutomator rather than a Compose test rule, because what matters here
 * crosses process boundaries a Compose tree can't see — the system's default-home selection,
 * HOME presses redelivered as intents, and eventually (future tests) another app's pin-shortcut
 * request and the system confirm dialog it raises.
 */
@RunWith(AndroidJUnit4::class)
class LauncherSmokeTest {

    private lateinit var device: UiDevice
    private lateinit var targetPackage: String

    @Before
    fun setUp() {
        device = LauncherTestUtils.uiDevice()
        targetPackage = LauncherTestUtils.targetPackageName()
        LauncherTestUtils.setAsDefaultHome()
    }

    // Instrumented test names become DEX method names, which (unlike JVM-only unit tests)
    // can't contain spaces — so these stay camelCase rather than the backtick style used
    // in app/src/test.

    @Test
    fun pressingHomeBringsTheLaunchersOwnUiToTheForeground() {
        LauncherTestUtils.goHome()
        assertEquals(targetPackage, device.currentPackageName)
    }

    @Test
    fun dockSearchWorksWhenTheNormalAppListSearchFieldIsHidden() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = Prefs(context.applicationContext)
        val previous = runBlocking { prefs.appListSearchEnabled.first() }
        val allApps = By.text(context.getString(R.string.dock_apps))
        val search = By.text(context.getString(R.string.dock_search))
        val field = By.pkg(targetPackage).clazz("android.widget.EditText")
        try {
            runBlocking { prefs.setAppListSearchEnabled(false) }
            LauncherTestUtils.goHome()
            checkNotNull(device.wait(Until.findObject(allApps), 6000)).click()
            assertTrue(device.wait(Until.gone(allApps), 6000))
            assertTrue(device.wait(Until.gone(field), 6000))
            device.pressBack()
            checkNotNull(device.wait(Until.findObject(search), 6000)).click()
            assertTrue(device.wait(Until.hasObject(field.focused(true)), 6000))
            assertTrue(!runBlocking { prefs.appListSearchEnabled.first() })
        } finally {
            runBlocking { prefs.setAppListSearchEnabled(previous) }
            device.pressHome()
        }
    }

    @Test
    fun theEdgeGestureOpensTheAppListWhichListsSettings() {
        LauncherTestUtils.goHome()
        LauncherTestUtils.openAppList()
        // Wherever Settings sorts among what is installed, this brings its row on screen.
        // Only part of the name is typed: the box holding the whole of it would itself be the
        // text waited for below, and the check could then never fail.
        LauncherTestUtils.filterAppList("Setti")
        assertTrue(
            "expected the A-Z app list to be open and showing a Settings entry",
            LauncherTestUtils.waitForText("Settings"),
        )
    }
}
