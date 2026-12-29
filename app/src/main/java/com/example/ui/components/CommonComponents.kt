package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ble.BleConnectionState
import com.example.ble.ConnectionMode
import com.example.data.local.RunnerProfileEntity
import com.example.data.model.TrainingMode
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppBackground
import com.example.ui.theme.RunnerAvatarPalette
import com.example.ui.theme.SecondaryEmerald
import com.example.ui.theme.SecondaryEmeraldContainer
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TertiaryCoral
import com.example.ui.theme.TertiaryCoralContainer

/**
 * Clean solid dark navy background with explicit light content color so text
 * inside transparent Scaffolds always remains high-contrast.
 */
@Composable
fun RunnerWatermarkBackground(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") performanceMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = AppBackground,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        content()
    }
}

fun modeIcon(mode: TrainingMode): ImageVector = when (mode) {
    TrainingMode.FAT_BURN -> Icons.Rounded.LocalFireDepartment
    TrainingMode.HIIT -> Icons.Rounded.Whatshot
    TrainingMode.STRENGTH -> Icons.Rounded.FitnessCenter
    TrainingMode.SPEED -> Icons.Rounded.Bolt
    TrainingMode.ENDURANCE -> Icons.Rounded.Timer
    TrainingMode.HEALTH -> Icons.Rounded.Spa
    TrainingMode.CUSTOM -> Icons.Rounded.Tune
}

@Composable
fun DomyosTopHeader(
    runner: RunnerProfileEntity?,
    runners: List<RunnerProfileEntity>,
    treadmillName: String,
    connectionState: BleConnectionState,
    autoConnectEnabled: Boolean,
    onSelectRunner: (Long) -> Unit,
    onEditRunner: (RunnerProfileEntity) -> Unit,
    onAddRunner: () -> Unit,
    onConnectionClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    var showRunnerMenu by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Runner avatar pill with DropdownMenu switcher & pencil edit icons
            val avatarColor = RunnerAvatarPalette.getOrElse((runner?.colorIndex ?: 0)) { RunnerAvatarPalette.first() }
            Box(modifier = Modifier.weight(1f, fill = false)) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .testTag("runner_switcher_chip")
                        .clickable { showRunnerMenu = true },
                ) {
                    Row(
                        modifier = Modifier.padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(avatarColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = runner?.name?.take(1)?.uppercase() ?: "B",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = runner?.name ?: if (strings.language == AppLanguage.CS) "Běžec 1" else "Runner 1",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${runner?.weightKg?.toInt() ?: 75} kg • $treadmillName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                DropdownMenu(
                    expanded = showRunnerMenu,
                    onDismissRequest = { showRunnerMenu = false },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    runners.forEach { r ->
                        val active = r.id == runner?.id
                        val rColor = RunnerAvatarPalette.getOrElse(r.colorIndex) { RunnerAvatarPalette.first() }
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(rColor),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = r.name.take(1).uppercase(),
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = r.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${r.weightKg.toInt()} kg",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (active) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = rColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        showRunnerMenu = false
                                        onEditRunner(r)
                                    },
                                    modifier = Modifier.testTag("edit_runner_dropdown_${r.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = if (strings.language == AppLanguage.CS) "Upravit ${r.name}" else "Edit ${r.name}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                            onClick = {
                                showRunnerMenu = false
                                onSelectRunner(r.id)
                            },
                            modifier = Modifier.testTag("select_runner_dropdown_${r.id}"),
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        text = {
                            Text(
                                text = strings.addRunner,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        onClick = {
                            showRunnerMenu = false
                            onAddRunner()
                        },
                        modifier = Modifier.testTag("add_runner_dropdown_btn"),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Treadmill BLE Connection Pill
            val (bgColor, fgColor, icon, label) = when (connectionState.mode) {
                ConnectionMode.CONNECTED_BLE -> Quad(
                    SecondaryEmeraldContainer,
                    SecondaryEmerald,
                    Icons.Rounded.BluetoothConnected,
                    strings.connected,
                )
                ConnectionMode.SIMULATED -> Quad(
                    TertiaryCoralContainer,
                    TertiaryCoral,
                    Icons.Rounded.Science,
                    strings.testMode,
                )
                ConnectionMode.SCANNING, ConnectionMode.CONNECTING -> Quad(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.primary,
                    Icons.Rounded.Bluetooth,
                    strings.connecting,
                )
                ConnectionMode.DISCONNECTED -> Quad(
                    MaterialTheme.colorScheme.surfaceContainer,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    Icons.Rounded.Bluetooth,
                    if (autoConnectEnabled) strings.autoLabel else strings.connect,
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = bgColor,
                border = BorderStroke(1.dp, fgColor.copy(alpha = 0.25f)),
                modifier = Modifier
                    .testTag("ble_connection_chip")
                    .clickable(onClick = onConnectionClick),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = fgColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = label,
                        color = fgColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            // Settings / Menu button (48dp touch target)
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.testTag("settings_menu_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = strings.menuTitle,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
    ) {
        content()
    }
}

@Composable
fun MetricPill(
    label: String,
    value: String,
    unit: String = "",
    accent: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = value,
                    style = TelemetryTextStyle.copy(
                        fontSize = MaterialTheme.typography.titleMedium.fontSize,
                        color = accent,
                    ),
                    maxLines = 1,
                )
                if (unit.isNotEmpty()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 1.dp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector = Icons.AutoMirrored.Rounded.DirectionsRun,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                androidx.compose.material3.Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("empty_state_action_btn"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}
