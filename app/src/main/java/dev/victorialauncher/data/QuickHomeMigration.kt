// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.Prefs.Keys
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Reads the previous launcher's private files before any native preference is observed. */
internal class QuickHomeMigration(
    private val readState: () -> String?,
    private val readWidgetIds: () -> String?,
    private val ownedWidgetIds: () -> Set<Int>,
) : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData[Keys.QUICK_HOME_MIGRATED] != true && (readState() != null || readWidgetIds() != null)

    override suspend fun migrate(currentData: Preferences): Preferences {
        if (currentData[Keys.QUICK_HOME_MIGRATED] == true) return currentData
        val state = readState()?.let { try { JSONObject(it) } catch (_: JSONException) { null } }
        val favorites = state?.let(::activeFavorites)
        val accent = (state?.opt("accent") as? String)?.takeIf(accentPattern::matches)
            ?.drop(1)?.toInt(16)?.or(0xff000000.toInt())
        val savedIds = readWidgetIds()?.split(',')?.mapNotNull { it.trim().toIntOrNull() }
            ?.filter { it > 0 }?.distinct().orEmpty()
        if (favorites == null && accent == null && savedIds.isEmpty()) return currentData

        return currentData.toMutablePreferences().apply {
            // Let a first native run use Victoria's current layout defaults.
            if (currentData.asMap().isEmpty()) this[Keys.LAYOUT_DEFAULTS_VERSION] = 1
            if (favorites != null && !contains(Keys.FAVORITES) && this[Keys.FAVORITES_EVER_SET] != true) {
                writeFavorites(favorites)
                this[Keys.FAVORITES_EVER_SET] = true
            }
            if (accent != null && !contains(Keys.QUICK_HOME_ACCENT)) this[Keys.QUICK_HOME_ACCENT] = accent
            if (savedIds.isNotEmpty() && !contains(Keys.WIDGET_ID) && !contains(Keys.WIDGET_IDS)) {
                val owned = ownedWidgetIds()
                writeWidgetIds(savedIds.filter { it in owned })
            }
            this[Keys.QUICK_HOME_MIGRATED] = true
        }
    }

    // Keep the original profile list and widget records available for future migrations.
    override suspend fun cleanUp() = Unit

    companion object {
        private val accentPattern = Regex("#[a-fA-F0-9]{6}")

        fun from(context: Context): QuickHomeMigration {
            fun legacyString(file: String, key: String): String? =
                context.getSharedPreferences(file, Context.MODE_PRIVATE).all[key] as? String
            return QuickHomeMigration(
                readState = { legacyString("quickhome", "state") },
                readWidgetIds = { legacyString("widget-host", "ids") },
                ownedWidgetIds = { (context.applicationContext as VictoriaApp).widgetHost.appWidgetIds.toSet() },
            )
        }

        private fun activeFavorites(state: JSONObject): List<String>? {
            val profiles = state.optJSONArray("profiles") ?: return null
            val lists = (0 until profiles.length()).mapNotNull { index ->
                val profile = profiles.optJSONObject(index) ?: return@mapNotNull null
                if (profile.opt("name") is String) profile.optJSONArray("ids") else null
            }
            if (lists.isEmpty()) return null
            val active = state.optInt("active", 0).coerceIn(lists.indices)
            val ids: JSONArray = lists[active]
            return (0 until ids.length()).mapNotNull { index ->
                (ids.opt(index) as? String)?.let(::componentKey)
            }.distinct()
        }

        private fun componentKey(raw: String): String? {
            val slash = raw.indexOf('/')
            if (slash <= 0 || slash == raw.lastIndex || slash != raw.lastIndexOf('/')) return null
            if (raw.any { it.isWhitespace() || it.isISOControl() || it == ':' || it == '|' }) return null
            val pkg = raw.substring(0, slash)
            val cls = raw.substring(slash + 1)
            return EntryKeys.app(if (cls.startsWith('.')) "$pkg/$pkg$cls" else raw)
        }
    }
}
