package com.volumewake.app.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.volumewake.app.R
import com.volumewake.app.core.ImpactLevel
import com.volumewake.app.setup.SetupStatus
import com.volumewake.app.ui.components.AppCard
import com.volumewake.app.ui.components.Banner
import com.volumewake.app.ui.components.BannerKind
import com.volumewake.app.ui.components.Pill
import com.volumewake.app.ui.components.PrimaryButton
import com.volumewake.app.ui.components.ScreenColumn
import com.volumewake.app.ui.components.StatusIcon
import com.volumewake.app.ui.components.StatusRing
import com.volumewake.app.ui.components.TonalButton
import com.volumewake.app.ui.labelRes
import com.volumewake.app.ui.messageRes
import com.volumewake.app.ui.theme.StatusColors
import com.volumewake.app.ui.viewmodel.SettingsViewModel
import com.volumewake.app.ui.viewmodel.StatusViewModel
import java.util.Locale

@Composable
fun HomeScreen(
    settingsVm: SettingsViewModel,
    statusVm: StatusViewModel,
    onOpenSetup: () -> Unit,
    onOpenTest: () -> Unit,
    onOpenTriggers: () -> Unit,
) {
    val settings by settingsVm.settings.collectAsStateWithLifecycle()
    val setup by statusVm.setup.collectAsStateWithLifecycle()
    val accessibility by statusVm.accessibilityConnected.collectAsStateWithLifecycle()
    val error by statusVm.lastError.collectAsStateWithLifecycle()
    val impact by statusVm.batteryImpact.collectAsStateWithLifecycle()
    val stats by statusVm.stats.collectAsStateWithLifecycle()

    // Permissions are changed in Android's settings: re-check whenever we come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { statusVm.refresh() }

    val active = settings.serviceEnabled
    val limited = active && !accessibility

    ScreenColumn(
        title = stringResource(R.string.app_name),
        subtitle = stringResource(R.string.home_tagline),
    ) {
        // ---- the big toggle ---------------------------------------------------------------
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusRing(
                active = active,
                limited = limited,
                onToggle = { settingsVm.setServiceEnabled(!active) },
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                text = stringResource(
                    when {
                        limited -> R.string.home_status_limited
                        active -> R.string.home_status_active
                        else -> R.string.home_status_inactive
                    },
                ),
                style = MaterialTheme.typography.headlineSmall,
                color = when {
                    limited -> StatusColors.Warning
                    active -> StatusColors.Success
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = stringResource(
                    when {
                        limited -> R.string.home_hint_limited
                        active -> R.string.home_hint_active
                        else -> R.string.home_hint_inactive
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }

        PrimaryButton(
            text = stringResource(R.string.home_test_button),
            onClick = onOpenTest,
            modifier = Modifier.fillMaxWidth(),
        )

        // ---- error / empty states ---------------------------------------------------------
        error?.let { e ->
            Banner(
                kind = BannerKind.ERROR,
                title = stringResource(R.string.home_error_title),
                body = stringResource(e.messageRes),
                actionLabel = stringResource(R.string.common_ok),
                onAction = { statusVm.clearError() },
            )
        }
        if (!settings.hasActiveGesture) {
            Banner(
                kind = BannerKind.WARNING,
                title = stringResource(R.string.home_no_gesture_title),
                body = stringResource(R.string.home_no_gesture_body),
                actionLabel = stringResource(R.string.home_no_gesture_cta),
                onAction = onOpenTriggers,
            )
        }

        // ---- setup status -----------------------------------------------------------------
        if (setup.allRequiredOk) {
            Banner(
                kind = BannerKind.SUCCESS,
                title = stringResource(R.string.home_setup_done_title),
                body = stringResource(R.string.home_setup_done_body),
            )
        } else {
            Banner(
                kind = BannerKind.WARNING,
                title = stringResource(R.string.home_setup_incomplete_title),
                body = stringResource(R.string.home_setup_incomplete_body, setup.missingRequired, setup.requiredTotal),
                actionLabel = stringResource(R.string.home_setup_cta),
                onAction = onOpenSetup,
            )
        }
        StatusGrid(setup)

        // ---- battery impact ---------------------------------------------------------------
        AppCard(title = stringResource(R.string.home_battery_title)) {
            if (!settings.serviceEnabled) {
                Text(
                    stringResource(R.string.home_battery_off),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Pill(stringResource(impact.level.labelRes))
                    Text(
                        stringResource(
                            R.string.home_battery_estimate,
                            String.format(Locale.getDefault(), "%.1f", impact.percentPerDay),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                impact.items.forEach { item ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(item.feature.labelRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            String.format(Locale.getDefault(), "%.1f%%", item.percentPerDay),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (impact.level == ImpactLevel.HIGH) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // ---- usage (with empty state) ------------------------------------------------------
        AppCard(title = stringResource(R.string.home_usage_title)) {
            if (stats.total == 0 && stats.backupWakes == 0) {
                Text(
                    stringResource(R.string.home_usage_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    stringResource(R.string.home_usage_total, stats.total + stats.backupWakes),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (stats.lastAtMs > 0) {
                    val relative = DateUtils.getRelativeTimeSpanString(
                        stats.lastAtMs, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                    ).toString()
                    Text(
                        stringResource(R.string.home_usage_last, relative),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Compact 2-column grid of the six live setup checks. */
@Composable
private fun StatusGrid(setup: SetupStatus) {
    val items = listOf(
        stringResource(R.string.step_accessibility) to setup.accessibility,
        stringResource(R.string.step_battery) to setup.battery,
        stringResource(R.string.step_autostart) to setup.autoStart,
        stringResource(R.string.step_notifications) to setup.notifications,
        stringResource(R.string.step_overlay) to setup.overlay,
        stringResource(R.string.step_recents) to setup.recents,
    )
    AppCard {
        items.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (label, ok) ->
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatusIcon(ok = ok, size = 22)
                        Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    }
                }
                if (pair.size == 1) Box(Modifier.weight(1f).size(1.dp))
            }
        }
    }
}
