package com.volumewake.app.ui.screens

import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.volumewake.app.R
import com.volumewake.app.ui.components.AppCard
import com.volumewake.app.ui.components.ScreenColumn
import com.volumewake.app.ui.components.SoftDivider
import com.volumewake.app.ui.components.TonalButton
import com.volumewake.app.ui.viewmodel.SettingsViewModel
import com.volumewake.app.ui.viewmodel.StatusViewModel
import kotlinx.coroutines.launch

@Composable
fun MoreScreen(
    settingsVm: SettingsViewModel,
    statusVm: StatusViewModel,
    onOpenSetup: () -> Unit,
    onOpenTrouble: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stats by statusVm.stats.collectAsStateWithLifecycle()

    // Storage Access Framework: the user picks where the file goes; no storage permission needed.
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = settingsVm.exportTo(uri)
                Toast.makeText(
                    context,
                    if (ok) R.string.more_export_ok else R.string.more_export_fail,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = settingsVm.importFrom(uri)
                Toast.makeText(
                    context,
                    if (ok) R.string.more_import_ok else R.string.more_import_fail,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    ScreenColumn(title = stringResource(R.string.title_more)) {
        AppCard {
            NavRow(Icons.Rounded.Checklist, stringResource(R.string.more_setup_title), stringResource(R.string.more_setup_desc), onOpenSetup)
            SoftDivider()
            NavRow(Icons.Rounded.Build, stringResource(R.string.more_trouble_title), stringResource(R.string.more_trouble_desc), onOpenTrouble)
            SoftDivider()
            NavRow(Icons.Rounded.Info, stringResource(R.string.more_about_title), stringResource(R.string.more_about_desc), onOpenAbout)
        }

        AppCard(title = stringResource(R.string.more_stats_title)) {
            if (stats.total == 0 && stats.backupWakes == 0 && stats.failed == 0) {
                Text(
                    stringResource(R.string.stats_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                StatLine(stringResource(R.string.stats_total), stats.total)
                StatLine(stringResource(R.string.trig_single), stats.single)
                StatLine(stringResource(R.string.trig_double), stats.double)
                StatLine(stringResource(R.string.trig_long), stats.long)
                StatLine(stringResource(R.string.trig_both), stats.both)
                StatLine(stringResource(R.string.stats_backup), stats.backupWakes)
                StatLine(stringResource(R.string.stats_failed), stats.failed)
                val last = if (stats.lastAtMs > 0) {
                    DateUtils.getRelativeTimeSpanString(
                        stats.lastAtMs, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                    ).toString()
                } else {
                    stringResource(R.string.stats_never)
                }
                Text(
                    stringResource(R.string.home_usage_last, last),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { settingsVm.resetStats() }) { Text(stringResource(R.string.stats_reset)) }
            }
        }

        AppCard(title = stringResource(R.string.more_backup_title)) {
            Text(
                stringResource(R.string.more_backup_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TonalButton(
                    text = stringResource(R.string.more_export),
                    onClick = { exportLauncher.launch("volumewake-settings.txt") },
                    modifier = Modifier.weight(1f),
                )
                TonalButton(
                    text = stringResource(R.string.more_import),
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
    }
}

@Composable
private fun StatLine(label: String, value: Int) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value.toString(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}
