package com.volumewake.app.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.volumewake.app.R
import com.volumewake.app.core.ThemeMode
import com.volumewake.app.ui.components.AppCard
import com.volumewake.app.ui.components.ScreenColumn
import com.volumewake.app.ui.components.SoftDivider
import com.volumewake.app.ui.components.SwitchRow
import com.volumewake.app.ui.labelRes
import com.volumewake.app.ui.theme.Brand
import com.volumewake.app.ui.viewmodel.SettingsViewModel
import androidx.compose.material3.FilterChip

@Composable
fun AppearanceScreen(settingsVm: SettingsViewModel) {
    val s by settingsVm.settings.collectAsStateWithLifecycle()
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    ScreenColumn(title = stringResource(R.string.title_appearance)) {
        AppCard(title = stringResource(R.string.appear_theme_title)) {
            // 2 x 2 grid of theme chips
            val modes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED)
            modes.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { mode ->
                        FilterChip(
                            selected = s.theme == mode,
                            onClick = { settingsVm.update { it.copy(theme = mode) } },
                            label = { Text(stringResource(mode.labelRes)) },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Text(
                stringResource(R.string.appear_theme_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SoftDivider()
            SwitchRow(
                title = stringResource(R.string.appear_dynamic),
                description = stringResource(
                    if (dynamicSupported) R.string.appear_dynamic_desc else R.string.appear_dynamic_unsupported,
                ),
                checked = s.dynamicColor && dynamicSupported,
                enabled = dynamicSupported,
                onCheckedChange = { v -> settingsVm.update { it.copy(dynamicColor = v) } },
            )
        }

        AppCard(title = stringResource(R.string.appear_preview)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Brush.linearGradient(listOf(Brand.Blue, Brand.Indigo, Brand.Violet))),
                contentAlignment = Alignment.CenterStart,
            ) {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        stringResource(R.string.appear_preview_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    Text(
                        stringResource(R.string.appear_preview_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.secondary,
                    MaterialTheme.colorScheme.tertiary,
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.surfaceContainerHigh,
                ).forEach { swatch ->
                    Box(Modifier.size(36.dp).clip(CircleShape).background(swatch))
                }
            }
        }
    }
}
