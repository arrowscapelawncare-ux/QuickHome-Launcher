// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import dev.victorialauncher.data.Prefs.Keys
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickHomeMigrationTest {
    private val state = """{
        "active": 1, "accent": "#40A15b",
        "profiles": [
          {"name":"Home","ids":["home/home.Main"]},
          {"name":"Field","ids":["maps/.Trip","timer/timer.Clock","maps/maps.Trip",
            "not-installed/not-installed.LaunchActivity",null,42,"bad","folder:fake/x","a/b\nc"]}
        ]
    }"""

    @Test fun migratesActiveProfileAccentAndOwnedWidgetsInOrder() = runBlocking {
        val migration = QuickHomeMigration({ state }, { ",12,7,garbage,0,12,5," }, { setOf(7, 12, 91) })
        assertTrue(migration.shouldMigrate(emptyPreferences()))
        val result = migration.migrate(emptyPreferences())
        assertEquals("maps/maps.Trip\ntimer/timer.Clock\nnot-installed/not-installed.LaunchActivity", result[Keys.FAVORITES])
        assertEquals(true, result[Keys.FAVORITES_EVER_SET])
        assertEquals(0xff40a15b.toInt(), result[Keys.QUICK_HOME_ACCENT])
        assertEquals("12,7", result[Keys.WIDGET_IDS])
        assertEquals(12, result[Keys.WIDGET_ID])
        assertEquals(1, result[Keys.LAYOUT_DEFAULTS_VERSION])
        assertFalse(migration.shouldMigrate(result))
        assertSame(result, migration.migrate(result))
    }

    @Test fun existingNativeChoicesWinIncludingEmptyLists() = runBlocking {
        val current = preferencesOf(
            Keys.FAVORITES to "", Keys.QUICK_HOME_ACCENT to 0xffabcdef.toInt(),
            Keys.WIDGET_IDS to "", Keys.TEXT_SHADOW to false,
        )
        val migration = QuickHomeMigration({ state }, { ",11," }, { error("Native widget settings already exist") })
        val result = migration.migrate(current)
        assertEquals("", result[Keys.FAVORITES])
        assertEquals("", result[Keys.WIDGET_IDS])
        assertEquals(0xffabcdef.toInt(), result[Keys.QUICK_HOME_ACCENT])
        assertEquals(false, result[Keys.TEXT_SHADOW])
        assertNull(result[Keys.LAYOUT_DEFAULTS_VERSION])
    }

    @Test fun preservesAnIntentionallyEmptyProfileAndRejectsInvalidColors() = runBlocking {
        val old = """{"profiles":[null,{"name":"Home","ids":["x/x.Y"]},{"name":"Empty","ids":[]}],
            "active":999,"accent":"12345G"}"""
        val result = QuickHomeMigration({ old }, { null }, { emptySet() }).migrate(emptyPreferences())
        assertEquals("", result[Keys.FAVORITES])
        assertEquals(true, result[Keys.FAVORITES_EVER_SET])
        assertNull(result[Keys.QUICK_HOME_ACCENT])
    }

    @Test fun missingOrDamagedLegacySettingsLeaveFreshInstallDefaults() = runBlocking {
        val initial = emptyPreferences()
        val fresh = QuickHomeMigration({ null }, { null }, { error("No saved widget IDs") })
        assertFalse(fresh.shouldMigrate(initial))
        for (raw in listOf(null, "{damaged", "{}", """{"profiles":[3],"accent":"#lll123"}""")) {
            val migration = QuickHomeMigration({ raw }, { "," }, { error("No saved widget IDs") })
            assertSame(initial, migration.migrate(initial))
        }
    }

    @Test fun widgetOnlyUpgradePreservesASingleNativeWidget() = runBlocking {
        val migration = QuickHomeMigration({ null }, { ",90," }, { setOf(90) })
        assertEquals("90", migration.migrate(emptyPreferences())[Keys.WIDGET_IDS])
        val existing = migration.migrate(preferencesOf(Keys.WIDGET_ID to 15))
        assertEquals(15, existing[Keys.WIDGET_ID])
        assertNull(existing[Keys.WIDGET_IDS])
    }
}
