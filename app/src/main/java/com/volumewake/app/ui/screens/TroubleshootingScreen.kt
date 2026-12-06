package com.volumewake.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.volumewake.app.R
import com.volumewake.app.ui.components.AppCard
import com.volumewake.app.ui.components.Banner
import com.volumewake.app.ui.components.BannerKind
import com.volumewake.app.ui.components.CheckRow
import com.volumewake.app.ui.components.FaqItem
import com.volumewake.app.ui.components.ScreenColumn
import com.volumewake.app.ui.components.SoftDivider
import com.volumewake.app.ui.components.TonalButton
import com.volumewake.app.ui.messageRes
import com.volumewake.app.ui.viewmodel.SettingsViewModel
import com.volumewake.app.ui.viewmodel.StatusViewModel

private val FAQS: List<Pair<Int, Int>> = listOf(
    R.string.faq_1_q to R.string.faq_1_a,
    R.string.faq_2_q to R.string.faq_2_a,
    R.string.faq_3_q to R.string.faq_3_a,
    R.string.faq_4_q to R.string.faq_4_a,
    R.string.faq_5_q to R.string.faq_5_a,
    R.string.faq_6_q to R.string.faq_6_a,
    R.string.faq_7_q to R.string.faq_7_a,
    R.string.faq_8_q to R.string.faq_8_a,
    R.string.faq_9_q to R.string.faq_9_a,
    R.string.faq_10_q to R.string.faq_10_a,
    R.string.faq_11_q to R.string.faq_11_a,
    R.string.faq_12_q to R.string.faq_12_a,
)

@Composable
fun TroubleshootingScreen(
    settingsVm: SettingsViewModel,
    statusVm: StatusViewModel,
    onBack: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val settings by settingsVm.settings.collectAsStateWithLifecycle()
    val setup by statusVm.setup.collectAsStateWithLifecycle()
    val running by statusVm.serviceRunning.collectAsStateWithLifecycle()
    val accessibility by statusVm.accessibilityConnected.collectAsStateWithLifecycle()
    val keepAlive by statusVm.keepAliveActive.collectAsStateWithLifecycle()
    val error by statusVm.lastError.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { statusVm.refresh() }

    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    // Resolve all strings in composition so the report text can be built in a click handler.
    val rows: List<Pair<String, Boolean>> = listOf(
        stringResource(R.string.diag_accessibility) to accessibility,
        stringResource(R.string.diag_service) to running,
        stringResource(R.string.diag_keepalive) to (keepAlive || !settings.keepAliveAudio),
        stringResource(R.string.diag_battery) to setup.battery,
        stringResource(R.string.diag_notifications) to setup.notifications,
        stringResource(R.string.diag_gesture) to settings.hasActiveGesture,
    )
    val header = stringResource(R.string.diag_report_title)
    val okText = stringResource(R.string.common_ok_status)
    val missingText = stringResource(R.string.common_missing_status)

    ScreenColumn(
        title = stringResource(R.string.title_trouble),
        subtitle = stringResource(R.string.trouble_intro),
        onBack = onBack,
    ) {
        AppCard(title = stringResource(R.string.trouble_diag_title)) {
            rows.forEachIndexed { index, (label, ok) ->
                CheckRow(title = label, ok = ok)
                if (index < rows.lastIndex) SoftDivider()
            }
            error?.let {
                Banner(
                    kind = BannerKind.ERROR,
                    title = null,
                    body = stringResource(it.messageRes),
                    actionLabel = stringResource(R.string.common_ok),
                    onAction = { statusVm.clearError() },
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TonalButton(
                    text = stringResource(R.string.home_setup_cta),
                    onClick = onOpenSetup,
                    modifier = Modifier.weight(1f),
                )
                TonalButton(
                    text = stringResource(R.string.common_copy_report),
                    onClick = {
                        val report = statusVm.buildReport(rows.toMap(), header, okText, missingText)
                        clipboard.setText(AnnotatedString(report))
                        copied = true
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            if (copied) {
                Text(
                    stringResource(R.string.common_report_copied),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        AppCard(title = stringResource(R.string.trouble_how_title)) {
            Text(stringResource(R.string.trouble_how_body), style = MaterialTheme.typography.bodyMedium)
        }

        AppCard(title = stringResource(R.string.trouble_faq_title)) {
            FAQS.forEachIndexed { index, (q, a) ->
                FaqItem(question = stringResource(q), answer = stringResource(a))
                if (index < FAQS.lastIndex) SoftDivider()
            }
        }
    }
}
