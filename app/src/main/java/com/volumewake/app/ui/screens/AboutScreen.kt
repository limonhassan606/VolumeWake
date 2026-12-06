package com.volumewake.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.volumewake.app.R
import com.volumewake.app.ui.components.AppCard
import com.volumewake.app.ui.components.ScreenColumn
import com.volumewake.app.ui.theme.Brand

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (t: Throwable) {
            "1.0"
        }
    }

    ScreenColumn(title = stringResource(R.string.title_about), onBack = onBack) {
        // Logo: the adaptive-icon foreground drawn on the brand gradient.
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(112.dp)
                    .shadow(10.dp, RoundedCornerShape(30.dp))
                    .clip(RoundedCornerShape(30.dp))
                    .background(Brush.linearGradient(listOf(Brand.Blue, Brand.Indigo, Brand.Violet))),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(112.dp),
                )
            }
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(R.string.about_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(stringResource(R.string.about_version, version), style = MaterialTheme.typography.labelLarge)
            Text(
                stringResource(R.string.about_badges),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }

        AppCard(title = stringResource(R.string.about_privacy_title)) {
            Text(stringResource(R.string.about_privacy_body), style = MaterialTheme.typography.bodyMedium)
        }
        AppCard(title = stringResource(R.string.about_acc_title)) {
            Text(stringResource(R.string.about_acc_body), style = MaterialTheme.typography.bodyMedium)
        }
        AppCard(title = stringResource(R.string.about_perm_title)) {
            Text(stringResource(R.string.about_perm_body), style = MaterialTheme.typography.bodyMedium)
        }
        AppCard(title = stringResource(R.string.about_limits_title)) {
            Text(stringResource(R.string.about_limits_body), style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            stringResource(R.string.about_oss),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}
