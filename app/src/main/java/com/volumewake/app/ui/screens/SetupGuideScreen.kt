package com.volumewake.app.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.volumewake.app.R
import com.volumewake.app.setup.Oem
import com.volumewake.app.setup.OemGuide
import com.volumewake.app.setup.SetupStatus
import com.volumewake.app.setup.SetupStep
import com.volumewake.app.setup.SystemIntents
import com.volumewake.app.ui.components.AppCard
import com.volumewake.app.ui.components.Banner
import com.volumewake.app.ui.components.BannerKind
import com.volumewake.app.ui.components.CheckRow
import com.volumewake.app.ui.components.Pill
import com.volumewake.app.ui.components.PrimaryButton
import com.volumewake.app.ui.components.ScreenColumn
import com.volumewake.app.ui.components.StatusIcon
import com.volumewake.app.ui.components.SwitchRow
import com.volumewake.app.ui.components.TonalButton
import com.volumewake.app.ui.titleRes
import com.volumewake.app.ui.viewmodel.SettingsViewModel
import com.volumewake.app.ui.viewmodel.StatusViewModel

private const val TEST_DELAY_SECONDS = 8

/** Which OEM text to show inside the OEM card. */
private enum class OemTopic { AUTOSTART, BATTERY, RECENTS }

/**
 * Step-by-step wizard. Page 0 is the checklist overview; pages 1..7 are the individual steps.
 * Every status is live: it is re-read each time the screen resumes (i.e. when the user comes back
 * from Android's settings).
 */
@Composable
fun SetupGuideScreen(
    settingsVm: SettingsViewModel,
    statusVm: StatusViewModel,
    initialPage: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val settings by settingsVm.settings.collectAsStateWithLifecycle()
    val setup by statusVm.setup.collectAsStateWithLifecycle()
    val accessibilityConnected by statusVm.accessibilityConnected.collectAsStateWithLifecycle()
    val steps = SetupStep.values()
    val lastPage = steps.size

    var page by rememberSaveable { mutableIntStateOf(initialPage.coerceIn(0, lastPage)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { statusVm.refresh() }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        statusVm.refresh()
    }

    ScreenColumn(
        title = stringResource(R.string.title_setup),
        subtitle = if (page == 0) {
            stringResource(R.string.setup_intro)
        } else {
            stringResource(R.string.setup_progress, page, lastPage)
        },
        onBack = onBack,
    ) {
        LinearProgressIndicator(
            progress = { page / lastPage.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape),
        )

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally(tween(260)) { if (forward) it / 5 else -it / 5 } + fadeIn(tween(260))) togetherWith
                    (slideOutHorizontally(tween(260)) { if (forward) -it / 5 else it / 5 } + fadeOut(tween(160)))
            },
            label = "setupPage",
        ) { p ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (p == 0) {
                    OverviewPage(setup = setup, steps = steps, onOpen = { index -> page = index + 1 })
                } else {
                    StepPage(
                        step = steps[p - 1],
                        setup = setup,
                        autoStartConfirmed = settings.autoStartConfirmed,
                        recentsConfirmed = settings.recentsLockConfirmed,
                        accessibilityConnected = accessibilityConnected,
                        onAutoStartConfirmed = { v -> settingsVm.update { it.copy(autoStartConfirmed = v) } },
                        onRecentsConfirmed = { v -> settingsVm.update { it.copy(recentsLockConfirmed = v) } },
                        onRequestNotifications = {
                            if (SystemIntents.needsNotificationPermission) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                SystemIntents.notificationSettings(context)
                            }
                        },
                        statusVm = statusVm,
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (page > 0) {
                TonalButton(
                    text = stringResource(R.string.common_back),
                    onClick = { page -= 1 },
                    modifier = Modifier.weight(1f),
                )
            }
            PrimaryButton(
                text = stringResource(if (page == lastPage) R.string.setup_finish else R.string.common_next),
                onClick = { if (page == lastPage) onBack() else page += 1 },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun OverviewPage(setup: SetupStatus, steps: Array<SetupStep>, onOpen: (Int) -> Unit) {
    AppCard(title = stringResource(R.string.setup_overview_title)) {
        Text(
            stringResource(R.string.setup_overview_summary, setup.requiredPassed, setup.requiredTotal),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            stringResource(R.string.setup_tap_to_open),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        steps.forEachIndexed { index, step ->
            if (step == SetupStep.TEST) return@forEachIndexed
            CheckRow(
                title = stringResource(step.titleRes),
                ok = setup.isOk(step),
                onClick = { onOpen(index) },
                trailing = {
                    if (step == SetupStep.OVERLAY) Pill(stringResource(R.string.common_optional))
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                },
            )
        }
        TonalButton(
            text = stringResource(R.string.step_test),
            onClick = { onOpen(SetupStep.TEST.ordinal) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StepPage(
    step: SetupStep,
    setup: SetupStatus,
    autoStartConfirmed: Boolean,
    recentsConfirmed: Boolean,
    accessibilityConnected: Boolean,
    onAutoStartConfirmed: (Boolean) -> Unit,
    onRecentsConfirmed: (Boolean) -> Unit,
    onRequestNotifications: () -> Unit,
    statusVm: StatusViewModel,
) {
    val context = LocalContext.current
    var oem by rememberSaveable { mutableStateOf(OemGuide.detect()) }

    // Header: live status + title
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        StatusIcon(ok = setup.isOk(step), size = 32)
        Text(
            stringResource(step.titleRes),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f),
        )
        if (step == SetupStep.OVERLAY) Pill(stringResource(R.string.common_optional))
    }

    when (step) {
        SetupStep.ACCESSIBILITY -> AppCard {
            Text(stringResource(R.string.setup_acc_why), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.setup_acc_how),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Banner(kind = BannerKind.INFO, title = null, body = stringResource(R.string.setup_acc_restricted))
            PrimaryButton(
                text = stringResource(R.string.setup_open_accessibility),
                onClick = { SystemIntents.accessibilitySettings(context) },
                modifier = Modifier.fillMaxWidth(),
            )
            TonalButton(
                text = stringResource(R.string.setup_open_appinfo),
                onClick = { SystemIntents.appInfo(context) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SetupStep.BATTERY -> {
            AppCard {
                Text(stringResource(R.string.setup_battery_why), style = MaterialTheme.typography.bodyMedium)
                PrimaryButton(
                    text = stringResource(R.string.setup_battery_button),
                    onClick = { SystemIntents.ignoreBatteryOptimization(context) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OemCard(oem = oem, onOem = { oem = it }, topic = OemTopic.BATTERY) {
                TonalButton(
                    text = stringResource(R.string.setup_battery_more),
                    onClick = {
                        if (!SystemIntents.launchFirst(context, OemGuide.batteryIntents(oem))) {
                            SystemIntents.appInfo(context)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        SetupStep.AUTOSTART -> {
            AppCard {
                Text(stringResource(R.string.setup_autostart_why), style = MaterialTheme.typography.bodyMedium)
            }
            OemCard(oem = oem, onOem = { oem = it }, topic = OemTopic.AUTOSTART) {
                TonalButton(
                    text = stringResource(R.string.setup_autostart_button),
                    onClick = {
                        if (!SystemIntents.launchFirst(context, OemGuide.autoStartIntents(oem))) {
                            SystemIntents.appInfo(context)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            ManualConfirm(checked = autoStartConfirmed, onChecked = onAutoStartConfirmed)
        }

        SetupStep.NOTIFICATIONS -> AppCard {
            Text(stringResource(R.string.setup_notif_why), style = MaterialTheme.typography.bodyMedium)
            PrimaryButton(
                text = stringResource(R.string.setup_notif_button),
                onClick = onRequestNotifications,
                modifier = Modifier.fillMaxWidth(),
            )
            TonalButton(
                text = stringResource(R.string.common_open_settings),
                onClick = { SystemIntents.notificationSettings(context) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SetupStep.OVERLAY -> AppCard {
            Text(stringResource(R.string.setup_overlay_why), style = MaterialTheme.typography.bodyMedium)
            PrimaryButton(
                text = stringResource(R.string.setup_overlay_button),
                onClick = { SystemIntents.overlaySettings(context) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SetupStep.RECENTS -> {
            AppCard {
                Text(stringResource(R.string.setup_recents_why), style = MaterialTheme.typography.bodyMedium)
                if (!accessibilityConnected) {
                    Banner(kind = BannerKind.INFO, title = null, body = stringResource(R.string.setup_recents_need_acc))
                }
                TonalButton(
                    text = stringResource(R.string.setup_recents_button),
                    onClick = { statusVm.openRecents() },
                    enabled = accessibilityConnected,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OemCard(oem = oem, onOem = { oem = it }, topic = OemTopic.RECENTS) {}
            ManualConfirm(checked = recentsConfirmed, onChecked = onRecentsConfirmed)
        }

        SetupStep.TEST -> TestPage(accessibilityConnected, statusVm)
    }
}

@Composable
private fun ManualConfirm(checked: Boolean, onChecked: (Boolean) -> Unit) {
    AppCard {
        Text(
            stringResource(R.string.setup_manual_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SwitchRow(
            title = stringResource(R.string.setup_confirm_done),
            description = stringResource(if (checked) R.string.common_confirmed else R.string.common_not_confirmed),
            checked = checked,
            onCheckedChange = onChecked,
        )
    }
}

/** Brand picker + the instructions for the chosen brand. */
@Composable
private fun OemCard(
    oem: Oem,
    onOem: (Oem) -> Unit,
    topic: OemTopic,
    extra: @Composable () -> Unit,
) {
    val instructions = OemGuide.instructions(oem)
    @StringRes val textRes = when (topic) {
        OemTopic.AUTOSTART -> instructions.autoStart
        OemTopic.BATTERY -> instructions.battery
        OemTopic.RECENTS -> instructions.recents
    }
    AppCard(title = stringResource(R.string.setup_oem_title)) {
        Text(
            stringResource(R.string.setup_oem_detected, stringResource(OemGuide.detect().labelRes)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Oem.values().forEach { option ->
                FilterChip(
                    selected = option == oem,
                    onClick = { onOem(option) },
                    label = { Text(stringResource(option.labelRes)) },
                    shape = MaterialTheme.shapes.medium,
                )
            }
        }
        Text(stringResource(textRes), style = MaterialTheme.typography.bodyMedium)
        extra()
    }
}

@Composable
private fun TestPage(accessibilityConnected: Boolean, statusVm: StatusViewModel) {
    var message by remember { mutableStateOf<Int?>(null) }
    AppCard {
        Text(
            stringResource(R.string.setup_test_body, TEST_DELAY_SECONDS),
            style = MaterialTheme.typography.bodyMedium,
        )
        PrimaryButton(
            text = stringResource(R.string.setup_test_lock_button, TEST_DELAY_SECONDS),
            onClick = {
                message = if (statusVm.testLockAndWake(TEST_DELAY_SECONDS * 1000L)) {
                    R.string.setup_test_started
                } else {
                    R.string.setup_test_needs_acc
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        message?.let {
            Banner(
                kind = if (it == R.string.setup_test_started) BannerKind.SUCCESS else BannerKind.ERROR,
                title = null,
                body = stringResource(it),
            )
        }
        if (!accessibilityConnected) {
            Banner(kind = BannerKind.WARNING, title = null, body = stringResource(R.string.setup_test_needs_acc))
        }
    }
    GestureTester(statusVm)
}
