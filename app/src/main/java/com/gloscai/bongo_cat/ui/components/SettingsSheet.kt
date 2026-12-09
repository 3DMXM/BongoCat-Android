package com.gloscai.bongo_cat.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gloscai.bongo_cat.data.AppStrings
import com.gloscai.bongo_cat.data.LocaleStrings
import com.gloscai.bongo_cat.nativebridge.EngineConfig
import com.gloscai.bongo_cat.nativebridge.ThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    config: EngineConfig,
    hasCubism: Boolean,
    hapticsEnabled: Boolean,
    strings: AppStrings,
    onUpdateConfig: ((EngineConfig) -> EngineConfig) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val fpsOptions = listOf(30, 60, 120)
    var langExpanded by remember { mutableStateOf(false) }
    val currentLocale = LocaleStrings.supportedLocales.getOrElse(config.languageIndex) {
        LocaleStrings.supportedLocales[0]
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = strings.settingsTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Appearance & Language Card
            SettingsCard {
                Text(
                    text = strings.themeMode,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        ThemeMode.AUTO to strings.themeAuto,
                        ThemeMode.LIGHT to strings.themeLight,
                        ThemeMode.DARK to strings.themeDark,
                    )
                    modes.forEachIndexed { idx, (mode, label) ->
                        SegmentedButton(
                            selected = config.theme == mode,
                            onClick = { onUpdateConfig { it.copy(theme = mode) } },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.language,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Box {
                        TextButton(onClick = { langExpanded = true }) {
                            Text(currentLocale.displayName)
                        }
                        DropdownMenu(
                            expanded = langExpanded,
                            onDismissRequest = { langExpanded = false },
                        ) {
                            LocaleStrings.supportedLocales.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.displayName) },
                                    onClick = {
                                        langExpanded = false
                                        onUpdateConfig { it.copy(languageIndex = opt.index) }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Interaction & Model Card
            SettingsCard {
                SwitchRow(
                    title = strings.mirrorMode,
                    checked = config.mirror,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(mirror = v) } },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SwitchRow(
                    title = strings.mouseMirror,
                    checked = config.mouseMirror,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(mouseMirror = v) } },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SwitchRow(
                    title = strings.ignoreTouch,
                    checked = config.ignoreMouse,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(ignoreMouse = v) } },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SwitchRow(
                    title = strings.audioEnabled,
                    checked = config.audioEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(audioEnabled = v) } },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SwitchRow(
                    title = strings.hapticsEnabled,
                    checked = hapticsEnabled,
                    onCheckedChange = onToggleHaptics,
                )
            }

            // Timing & Performance Card
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.autoReleaseDelay,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${(config.autoReleaseSeconds * 10f).roundToInt() / 10f}s",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = config.autoReleaseSeconds.coerceIn(0.1f, 5.0f),
                    onValueChange = { v -> onUpdateConfig { it.copy(autoReleaseSeconds = v) } },
                    valueRange = 0.1f..5.0f,
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.maxFps,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    fpsOptions.forEachIndexed { idx, fps ->
                        SegmentedButton(
                            selected = config.maxFps == fps,
                            onClick = { onUpdateConfig { it.copy(maxFps = fps) } },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = fpsOptions.size),
                        ) {
                            Text("$fps FPS")
                        }
                    }
                }
            }

            // Runtime Info Card
            SettingsCard {
                Text(
                    text = strings.runtimeEngine,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (hasCubism) strings.runtimeCubism else strings.runtimeBuiltin,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!hasCubism) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.runtimeCubismHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "com.gloscai.bongo_cat · AGPL-3.0 / MIT Assets",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
