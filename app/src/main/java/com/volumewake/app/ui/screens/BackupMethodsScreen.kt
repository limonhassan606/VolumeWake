package com.volumewake.app.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.volumewake.app.R
import com.volumewake.app.core.AppSettings
import com.volumewake.app.core.ShakeSensitivity
import com.volumewake.app.core.TriggerAction
import com.volumewake.app.setup.SystemIntents
import com.volumewake.app.ui.ALL_ACTIONS
import com.volumewake.app.ui.components.AppCard
import com.volumewake.app.ui.components.Banner
import com.volumewake.app.ui.components.BannerKind
import com.volumewake.app.ui.components.ChipChoice
import com.volumewake.app.ui.components.DropdownField
import com.volumewake.app.ui.components.ScreenColumn
import com.volumewake.app.ui.components.SliderRow
import com.volumewake.app.ui.components.SoftDivider
import com.volumewake.app.ui.components.SwitchRow
import com.volumewake.app.ui.components.TonalButton
import com.volumewake.app.ui.labelRes
import com.volumewake.app.ui.viewmodel.SettingsViewModel

@Composable
fun BackupMethodsScreen(settingsVm: SettingsViewModel) {
    val s by settingsVm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Sensor availability is a property of the hardware: look it up once.
    val hasProximity = remember { hasSensor(context, Sensor.TYPE_PROXIMITY) }
    val hasAccelerometer = remember { hasSensor(context, Sensor.TYPE_ACCELEROMETER) }

    ScreenColumn(
        title = stringResource(R.string.title_backup),
        subtitle = stringResource(R.string.backup_intro),
    ) {
        // ---- hand wave -----------------------------------------------------------------
        AppCard {
            SwitchRow(
                title = stringResource(R.string.backup_proximity),
                description = stringResource(R.string.backup_proximity_desc),
                checked = s.proximityWave && hasProximity,
                enabled = hasProximity,
                onCheckedChange = { v -> settingsVm.update { it.copy(proximityWave = v) } },
            )
            if (!hasProximity) {
                Banner(
                    kind = BannerKind.ERROR,
                    title = stringResource(R.string.backup_unsupported_title),
                    body = stringResource(R.string.backup_unsupported_proximity),
                )
            }
            SoftDivider()

            // ---- shake -------------------------------------------------------------------
            SwitchRow(
                title = stringResource(R.string.backup_shake),
                description = stringResource(R.string.backup_shake_desc),
                checked = s.shake && hasAccelerometer,
                enabled = hasAccelerometer,
                onCheckedChange = { v -> settingsVm.update { it.copy(shake = v) } },
            )
            if (!hasAccelerometer) {
                Banner(
                    kind = BannerKind.ERROR,
                    title = stringResource(R.string.backup_unsupported_title),
                    body = stringResource(R.string.backup_unsupported_shake),
                )
            } else if (s.shake) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.backup_shake_sens),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ChipChoice(
                        options = listOf(ShakeSensitivity.LOW, ShakeSensitivity.MEDIUM, ShakeSensitivity.HIGH),
                        selected = s.shakeSensitivity,
                        optionLabel = { stringResource(it.labelRes) },
                        onSelect = { v -> settingsVm.update { it.copy(shakeSensitivity = v) } },
                    )
                }
            }
            SoftDivider()

            // ---- charger -----------------------------------------------------------------
            SwitchRow(
                title = stringResource(R.string.backup_charger),
                description = stringResource(R.string.backup_charger_desc),
                checked = s.chargerWake,
                onCheckedChange = { v -> settingsVm.update { it.copy(chargerWake = v) } },
            )
        }

        // ---- double-tap to wake guidance -------------------------------------------------
        AppCard(title = stringResource(R.string.backup_doubletap_title)) {
            Text(stringResource(R.string.backup_doubletap_body), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.backup_doubletap_steps),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TonalButton(
                text = stringResource(R.string.backup_doubletap_open),
                onClick = { SystemIntents.displaySettings(context) },
                modifier = Modifier.fillMaxWidth(),
            )
            SwitchRow(
                title = stringResource(R.string.backup_doubletap_done),
                checked = s.doubleTapGuideDone,
                onCheckedChange = { v -> settingsVm.update { it.copy(doubleTapGuideDone = v) } },
            )
        }

        OverlayCard(s, settingsVm)
    }
}

@Composable
private fun OverlayCard(s: AppSettings, vm: SettingsViewModel) {
    val context = LocalContext.current
    var canDraw by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { canDraw = Settings.canDrawOverlays(context) }

    AppCard {
        SwitchRow(
            title = stringResource(R.string.backup_overlay_title),
            description = stringResource(R.string.backup_overlay_desc),
            checked = s.overlayEnabled,
            onCheckedChange = { v -> vm.update { it.copy(overlayEnabled = v) } },
        )
        if (s.overlayEnabled) {
            if (!canDraw) {
                Banner(
                    kind = BannerKind.INFO,
                    title = null,
                    body = stringResource(R.string.backup_overlay_perm_needed),
                    actionLabel = stringResource(R.string.backup_overlay_grant),
                    onAction = { SystemIntents.overlaySettings(context) },
                )
            }
            SliderRow(
                title = stringResource(R.string.backup_overlay_size),
                valueLabel = stringResource(R.string.backup_dp_value, s.overlaySizeDp),
                value = s.overlaySizeDp,
                range = AppSettings.OVERLAY_SIZE_RANGE,
                step = 4,
                labelFor = { stringResource(R.string.backup_dp_value, it) },
                onCommit = { v -> vm.update { it.copy(overlaySizeDp = v) } },
            )
            SliderRow(
                title = stringResource(R.string.backup_overlay_opacity),
                valueLabel = stringResource(R.string.backup_percent_value, s.overlayOpacityPct),
                value = s.overlayOpacityPct,
                range = AppSettings.OVERLAY_OPACITY_RANGE,
                step = 5,
                labelFor = { stringResource(R.string.backup_percent_value, it) },
                onCommit = { v -> vm.update { it.copy(overlayOpacityPct = v) } },
            )
            DropdownField(
                label = stringResource(R.string.backup_overlay_tap),
                selected = s.overlayTapAction,
                options = ALL_ACTIONS.filter { it != TriggerAction.NONE },
                optionLabel = { stringResource(it.labelRes) },
                onSelect = { v -> vm.update { it.copy(overlayTapAction = v) } },
            )
            DropdownField(
                label = stringResource(R.string.backup_overlay_long),
                selected = s.overlayLongPressAction,
                options = ALL_ACTIONS.filter { it != TriggerAction.NONE },
                optionLabel = { stringResource(it.labelRes) },
                onSelect = { v -> vm.update { it.copy(overlayLongPressAction = v) } },
            )
        }
    }
}

private fun hasSensor(context: Context, type: Int): Boolean = try {
    (context.getSystemService(Context.SENSOR_SERVICE) as SensorManager).getDefaultSensor(type) != null
} catch (t: Throwable) {
    false
}
