// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R

@Composable
internal fun QuickHomeDock(
    onAllApps: () -> Unit,
    onQuickActions: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = modifier.widthIn(max = 440.dp).fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(shape).background(colors.surfaceContainerHigh)
            .border(1.dp, colors.outlineVariant, shape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        DockButton(R.string.dock_apps, onAllApps, Modifier.weight(1f)) {
            Icon(Icons.Outlined.Apps, null, Modifier.size(20.dp))
        }
        DockButton(R.string.dock_actions, onQuickActions, Modifier.weight(1.15f)) {
            Image(
                painterResource(R.drawable.ic_launcher_foreground), null,
                Modifier.size(20.dp).graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
            )
        }
        DockButton(R.string.dock_search, onSearch, Modifier.weight(1f), primary = true) {
            Icon(Icons.Outlined.Search, null, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun DockButton(
    @StringRes label: Int,
    onClick: () -> Unit,
    modifier: Modifier,
    primary: Boolean = false,
    icon: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (primary) colors.onPrimary else colors.onSurface
    androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides tint) {
        Column(
            modifier.clip(RoundedCornerShape(19.dp))
                .then(if (primary) Modifier.background(colors.primary) else Modifier)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 52.dp).padding(horizontal = 3.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            icon()
            Text(
                stringResource(label), style = MaterialTheme.typography.labelMedium, color = tint,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun QuickActionsSheet(onDismiss: () -> Unit, onCustomize: () -> Unit) {
    val context = LocalContext.current
    val settings = listOf(
        Triple(R.string.dock_wifi, Icons.Outlined.Wifi, Settings.ACTION_WIFI_SETTINGS),
        Triple(R.string.dock_bluetooth, Icons.Outlined.Bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS),
        Triple(R.string.dock_display, Icons.Outlined.BrightnessMedium, Settings.ACTION_DISPLAY_SETTINGS),
        Triple(R.string.dock_sound, Icons.Outlined.VolumeUp, Settings.ACTION_SOUND_SETTINGS),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.dock_actions), Modifier.padding(start = 8.dp, bottom = 12.dp),
                style = MaterialTheme.typography.headlineSmall)
            settings.forEach { (name, icon, action) ->
                QuickActionRow(name, icon) {
                    if (context.openSettings(action) || context.openSettings(Settings.ACTION_SETTINGS)) {
                        onDismiss()
                    } else {
                        Toast.makeText(context, R.string.dock_settings_unavailable, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            QuickActionRow(R.string.dock_customize, Icons.Outlined.Tune, onCustomize)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun QuickActionRow(@StringRes label: Int, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp).padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
    }
}

private fun Context.openSettings(action: String): Boolean = try {
    startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
