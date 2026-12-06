package com.volumewake.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.volumewake.app.R
import com.volumewake.app.core.ActiveSchedule
import com.volumewake.app.core.AppSettings
import com.volumewake.app.core.BlockMode
import com.volumewake.app.core.GestureType
import com.volumewake.app.core.KeyScope
import com.volumewake.app.core.TriggerAction
import com.volumewake.app.ui.ALL_ACTIONS
import com.volumewake.app.ui.components.AppCard
import com.volumewake.app.ui.components.Banner
import com.volumewake.app.ui.components.BannerKind
import com.volumewake.app.ui.components.ChipChoice
import com.volumewake.app.ui.components.DropdownField
import com.volumewake.app.ui.components.SliderRow
import com.volumewake.app.ui.components.SoftDivider
import com.volumewake.app.ui.components.ScreenColumn
import com.volumewake.app.ui.components.SwitchRow
import com.volumewake.app.ui.labelRes
import com.volumewake.app.ui.viewmodel.SettingsViewModel
import com.volumewake.app.ui.viewmodel.StatusViewModel

@Composable
fun TriggersScreen(settingsVm: SettingsViewModel, statusVm: StatusViewModel) {
    val s by settingsVm.settings.collectAsStateWithLifecycle()

    ScreenColumn(
        title = stringResource(R.string.title_triggers),
        subtitle = stringResource(R.string.trig_intro),
    ) {
        if (!s.hasActiveGesture) {
            Banner(
                kind = BannerKind.WARNING,
                title = stringResource(R.string.trig_empty_title),
                body = stringResource(R.string.trig_empty_body),
            )
        }

        GestureCard(
            title = stringResource(R.string.trig_single),
            description = stringResource(R.string.trig_single_desc),
            action = s.singleAction,
            scope = s.singleKey,
            onAction = { a -> settingsVm.update { it.copy(singleAction = a) } },
            onScope = { k -> settingsVm.update { it.copy(singleKey = k) } },
        )
        GestureCard(
            title = stringResource(R.string.trig_double),
            description = stringResource(R.string.trig_double_desc),
            action = s.doubleAction,
            scope = s.doubleKey,
            onAction = { a -> settingsVm.update { it.copy(doubleAction = a) } },
            onScope = { k -> settingsVm.update { it.copy(doubleKey = k) } },
        )
        GestureCard(
            title = stringResource(R.string.trig_long),
            description = stringResource(R.string.trig_long_desc),
            action = s.longAction,
            scope = s.longKey,
            onAction = { a -> settingsVm.update { it.copy(longAction = a) } },
            onScope = { k -> settingsVm.update { it.copy(longKey = k) } },
        )
        GestureCard(
            title = stringResource(R.string.trig_both),
            description = stringResource(R.string.trig_both_desc),
            action = s.bothAction,
            scope = null,
            onAction = { a -> settingsVm.update { it.copy(bothAction = a) } },
            onScope = {},
        )

        GestureTester(statusVm)

        TimingCard(s, settingsVm)
        BehaviorCard(s, settingsVm)
        ScheduleCard(s, settingsVm)
        ReliabilityCard(s, settingsVm)
    }
}

@Composable
private fun GestureCard(
    title: String,
    description: String,
    action: TriggerAction,
    scope: KeyScope?,
    onAction: (TriggerAction) -> Unit,
    onScope: (KeyScope) -> Unit,
) {
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownField(
            label = stringResource(R.string.trig_action_label),
            selected = action,
            options = ALL_ACTIONS,
            optionLabel = { stringResource(it.labelRes) },
            onSelect = onAction,
        )
        if (scope != null && action != TriggerAction.NONE) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.trig_key_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ChipChoice(
                    options = listOf(KeyScope.UP, KeyScope.DOWN, KeyScope.EITHER),
                    selected = scope,
                    optionLabel = { stringResource(it.labelRes) },
                    onSelect = onScope,
                )
            }
        }
    }
}

/** Shows what VolumeWake detects while this card is on screen; actions are NOT executed meanwhile. */
@Composable
fun GestureTester(statusVm: StatusViewModel) {
    val last by statusVm.lastGesture.collectAsStateWithLifecycle()
    DisposableEffect(Unit) {
        statusVm.setTestMode(true)
        onDispose { statusVm.setTestMode(false) }
    }
    AppCard(title = stringResource(R.string.trig_test_title)) {
        val event = last
        if (event == null) {
            Text(
                stringResource(R.string.trig_test_idle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val key = event.gesture.key?.let { stringResource(it.labelRes) } ?: stringResource(R.string.trig_test_both_keys)
            Text(
                stringResource(
                    R.string.trig_test_result,
                    stringResource(event.gesture.type.labelRes),
                    key + " · " + stringResource(event.source.labelRes),
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun TimingCard(s: AppSettings, vm: SettingsViewModel) {
    AppCard(title = stringResource(R.string.trig_timing_title)) {
        SliderRow(
            title = stringResource(R.string.trig_speed_title),
            valueLabel = stringResource(R.string.trig_ms_value, s.pressSpeedMs),
            description = stringResource(R.string.trig_speed_desc),
            value = s.pressSpeedMs,
            range = AppSettings.PRESS_SPEED_RANGE,
            step = 25,
            labelFor = { stringResource(R.string.trig_ms_value, it) },
            onCommit = { v -> vm.update { it.copy(pressSpeedMs = v) } },
        )
        SoftDivider()
        SliderRow(
            title = stringResource(R.string.trig_long_title),
            valueLabel = stringResource(R.string.trig_ms_value, s.longPressMs),
            description = stringResource(R.string.trig_long_desc_slider),
            value = s.longPressMs,
            range = AppSettings.LONG_PRESS_RANGE,
            step = 50,
            labelFor = { stringResource(R.string.trig_ms_value, it) },
            onCommit = { v -> vm.update { it.copy(longPressMs = v) } },
        )
    }
}

@Composable
private fun BehaviorCard(s: AppSettings, vm: SettingsViewModel) {
    AppCard(title = stringResource(R.string.trig_behavior_title)) {
        SwitchRow(
            title = stringResource(R.string.trig_haptic),
            description = stringResource(R.string.trig_haptic_desc),
            checked = s.haptic,
            onCheckedChange = { v -> vm.update { it.copy(haptic = v) } },
        )
        SoftDivider()
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.trig_block), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.trig_block_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChipChoice(
                options = listOf(BlockMode.OFF, BlockMode.SCREEN_OFF_ONLY, BlockMode.ALWAYS),
                selected = s.blockMode,
                optionLabel = { stringResource(it.labelRes) },
                onSelect = { m -> vm.update { it.copy(blockMode = m) } },
            )
        }
        SoftDivider()
        SwitchRow(
            title = stringResource(R.string.trig_calls),
            description = stringResource(R.string.trig_calls_desc),
            checked = s.disableDuringCalls,
            onCheckedChange = { v -> vm.update { it.copy(disableDuringCalls = v) } },
        )
        SoftDivider()
        SwitchRow(
            title = stringResource(R.string.trig_media),
            description = stringResource(R.string.trig_media_desc),
            checked = s.disableDuringMedia,
            onCheckedChange = { v -> vm.update { it.copy(disableDuringMedia = v) } },
        )
    }
}

@Composable
private fun ScheduleCard(s: AppSettings, vm: SettingsViewModel) {
    AppCard(title = stringResource(R.string.trig_schedule_title)) {
        SwitchRow(
            title = stringResource(R.string.trig_schedule_switch),
            description = stringResource(R.string.trig_schedule_switch_desc),
            checked = s.scheduleEnabled,
            onCheckedChange = { v -> vm.update { it.copy(scheduleEnabled = v) } },
        )
        if (s.scheduleEnabled) {
            SliderRow(
                title = stringResource(R.string.trig_schedule_from, ActiveSchedule.format(s.scheduleStartMin)),
                valueLabel = ActiveSchedule.format(s.scheduleStartMin),
                value = s.scheduleStartMin,
                range = 0..1425,
                step = 15,
                labelFor = { ActiveSchedule.format(it) },
                onCommit = { v -> vm.update { it.copy(scheduleStartMin = v) } },
            )
            SliderRow(
                title = stringResource(R.string.trig_schedule_to, ActiveSchedule.format(s.scheduleEndMin)),
                valueLabel = ActiveSchedule.format(s.scheduleEndMin),
                value = s.scheduleEndMin,
                range = 0..1425,
                step = 15,
                labelFor = { ActiveSchedule.format(it) },
                onCommit = { v -> vm.update { it.copy(scheduleEndMin = v) } },
            )
            Text(
                stringResource(R.string.trig_schedule_days),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val days = listOf(
                R.string.day_mon, R.string.day_tue, R.string.day_wed, R.string.day_thu,
                R.string.day_fri, R.string.day_sat, R.string.day_sun,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                days.forEachIndexed { index, res ->
                    val on = (s.scheduleDays shr index) and 1 == 1
                    FilterChip(
                        selected = on,
                        onClick = { vm.update { it.copy(scheduleDays = it.scheduleDays xor (1 shl index)) } },
                        label = { Text(stringResource(res), maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReliabilityCard(s: AppSettings, vm: SettingsViewModel) {
    AppCard(title = stringResource(R.string.trig_reliability_title)) {
        SwitchRow(
            title = stringResource(R.string.trig_keepalive),
            description = stringResource(R.string.trig_keepalive_desc),
            checked = s.keepAliveAudio,
            onCheckedChange = { v -> vm.update { it.copy(keepAliveAudio = v) } },
        )
        SoftDivider()
        SwitchRow(
            title = stringResource(R.string.trig_cpu),
            description = stringResource(R.string.trig_cpu_desc),
            checked = s.keepCpuAwake,
            onCheckedChange = { v -> vm.update { it.copy(keepCpuAwake = v) } },
        )
        SoftDivider()
        SwitchRow(
            title = stringResource(R.string.trig_boot),
            description = stringResource(R.string.trig_boot_desc),
            checked = s.startOnBoot,
            onCheckedChange = { v -> vm.update { it.copy(startOnBoot = v) } },
        )
    }
}
