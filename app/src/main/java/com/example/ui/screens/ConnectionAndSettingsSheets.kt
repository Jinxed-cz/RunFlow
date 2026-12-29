package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ble.BleConnectionState
import com.example.ble.ConnectionMode
import com.example.data.local.AppSettings
import com.example.data.local.FitnessMath
import com.example.data.local.RunnerProfileEntity
import com.example.data.local.WorkoutEntity
import com.example.data.model.TreadmillProfile
import com.example.data.model.TreadmillProfiles
import com.example.export.WorkoutExporter
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.RunnerAvatarPalette
import com.example.ui.theme.SecondaryEmerald
import com.example.ui.theme.SecondaryEmeraldContainer
import com.example.ui.theme.TertiaryCoral
import com.example.ui.theme.TertiaryCoralContainer
import kotlin.math.roundToInt

private const val RUNFLOW_GITHUB_URL = "https://github.com/Jinxed-cz/RunFlow"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionBottomSheet(
    connectionState: BleConnectionState,
    treadmillProfile: TreadmillProfile,
    settings: AppSettings,
    hasBlePermissions: Boolean,
    detectedSpeedRange: Pair<Double, Double>?,
    detectedInclineRange: Pair<Double, Double>?,
    onToggleAutoConnect: (Boolean) -> Unit,
    onToggleShowAllBle: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (String, String) -> Unit,
    onStartSimulation: () -> Unit,
    onDisconnect: () -> Unit,
    onForgetSaved: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val requiredPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            onStartScan()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            onStopScan()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (strings.language == AppLanguage.CS) "Připojení pásu (${treadmillProfile.nameCs})" else "Connect treadmill (${treadmillProfile.nameEn})",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = connectionState.statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = when (connectionState.mode) {
                    ConnectionMode.CONNECTED_BLE -> SecondaryEmerald
                    ConnectionMode.SIMULATED -> TertiaryCoral
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = FontWeight.Medium,
            )
            if (detectedSpeedRange != null) {
                val incText = detectedInclineRange?.let { " • sklon 0–${it.second.toInt()} %" } ?: ""
                Text(
                    text = if (strings.language == AppLanguage.CS) {
                        "Zjištěný rozsah FTMS: ${FitnessMath.formatDecimal1(detectedSpeedRange.first)}–${FitnessMath.formatDecimal1(detectedSpeedRange.second)} km/h$incText"
                    } else {
                        "Detected FTMS range: ${FitnessMath.formatDecimal1(detectedSpeedRange.first)}–${FitnessMath.formatDecimal1(detectedSpeedRange.second)} km/h$incText"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryEmerald,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            connectionState.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(err, style = MaterialTheme.typography.bodySmall, color = ErrorRed, modifier = Modifier.padding(12.dp))
                }
            }

            // Active Connection Card
            if (connectionState.isConnected) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (connectionState.isSimulated) TertiaryCoralContainer else SecondaryEmeraldContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (connectionState.isSimulated) Icons.Rounded.Science else Icons.Rounded.BluetoothConnected,
                                contentDescription = null,
                                tint = if (connectionState.isSimulated) TertiaryCoral else SecondaryEmerald,
                            )
                            Column {
                                Text(
                                    connectionState.connectedName ?: treadmillProfile.nameCs,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    if (connectionState.isSimulated) "Režim bez fyzického pásu" else "Bluetooth FTMS aktivní",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        OutlinedButton(onClick = onDisconnect, shape = RoundedCornerShape(12.dp)) {
                            Text("Odpojit")
                        }
                    }
                }
            }

            // Quick connect to last saved T900D (still manual tap unless Auto-connect is ON)
            if (!connectionState.isConnected && !settings.lastDeviceAddress.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Naposledy připojený pás", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(settings.lastDeviceName ?: "Uložený pás", style = MaterialTheme.typography.titleSmall)
                        }
                        Row {
                            IconButton(onClick = onForgetSaved) {
                                Icon(Icons.Rounded.BluetoothDisabled, contentDescription = "Zapomenout pás")
                            }
                            Button(
                                onClick = {
                                    if (hasBlePermissions) onConnectDevice(settings.lastDeviceAddress, settings.lastDeviceName ?: "Uložený pás")
                                    else permLauncher.launch(requiredPerms)
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) { Text("Připojit") }
                        }
                    }
                }
            }

            // Scan / Stop Scan button
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (connectionState.mode == ConnectionMode.SCANNING) {
                            onStopScan()
                        } else if (hasBlePermissions) {
                            onStartScan()
                        } else {
                            permLauncher.launch(requiredPerms)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ble_scan_button"),
                ) {
                    if (connectionState.mode == ConnectionMode.SCANNING) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Zastavit")
                    } else {
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (strings.language == AppLanguage.CS) "Vyhledat pás" else "Scan FTMS")
                    }
                }
                OutlinedButton(
                    onClick = onStartSimulation,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("start_simulation_button"),
                ) {
                    Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test bez pásu")
                }
            }

            // Discovered devices list
            if (connectionState.discoveredDevices.isNotEmpty()) {
                Text("Nalezená zařízení", style = MaterialTheme.typography.titleSmall)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((connectionState.discoveredDevices.size * 64).coerceAtMost(210).dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(connectionState.discoveredDevices, key = { it.address }) { dev ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (dev.isDomyos || dev.isFtms) PrimaryBlue.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onConnectDevice(dev.address, dev.name) },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${dev.address} • ${dev.rssi} dBm" + if (dev.isFtms) " • FTMS" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text("Připojit", color = PrimaryBlue, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Auto-connect switch (User explicitly requested toggle in menu + accessible here!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Automatické připojení při spuštění", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Výchozí: vypnuto (nepřepne pás, když běží někdo jiný)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.autoConnectEnabled,
                    onCheckedChange = onToggleAutoConnect,
                    modifier = Modifier.testTag("auto_connect_switch_conn"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Zobrazit všechna BLE zařízení", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = settings.showAllBleDevices, onCheckedChange = onToggleShowAllBle)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    runners: List<RunnerProfileEntity>,
    activeRunnerId: Long,
    workouts: List<WorkoutEntity>,
    settings: AppSettings,
    treadmillProfile: TreadmillProfile,
    onSelectRunner: (Long) -> Unit,
    onSaveRunner: (RunnerProfileEntity) -> Unit,
    onDeleteRunner: (Long) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSelectTreadmillProfile: (String) -> Unit,
    onSaveCustomTreadmillLimits: (Double, Double, Double) -> Unit,
    onToggleAutoConnect: (Boolean) -> Unit,
    onToggleDefaultWarmup: (Boolean) -> Unit,
    onTogglePerformanceMode: (Boolean) -> Unit,
    onExportJsonBackup: (Uri) -> Unit,
    onImportJsonBackup: (Uri) -> Unit,
    onOpenConnection: () -> Unit,
    onForgetSavedDevice: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingRunner by remember { mutableStateOf<RunnerProfileEntity?>(null) }
    var showAddRunner by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportJsonBackup(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportJsonBackup(uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(strings.menuTitle, style = MaterialTheme.typography.headlineMedium)
            }

            // CZ / ENG Language Switcher (requested ad3)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = PrimaryBlue)
                            Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = settings.languageCode == lang.code,
                                    onClick = { onSetLanguage(lang) },
                                    label = {
                                        Text(
                                            text = if (lang == AppLanguage.CS) "CZ" else "ENG",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    },
                                    modifier = Modifier.testTag("lang_chip_${lang.code}"),
                                )
                            }
                        }
                    }
                }
            }

            // Treadmill Profile & Connection Preferences
            item {
                var customMin by remember(settings.customMinSpeed) { mutableDoubleStateOf(settings.customMinSpeed) }
                var customMax by remember(settings.customMaxSpeed) { mutableDoubleStateOf(settings.customMaxSpeed) }
                var customInc by remember(settings.customMaxIncline) { mutableDoubleStateOf(settings.customMaxIncline) }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.treadmillSection, style = MaterialTheme.typography.titleMedium)

                        Text(strings.treadmillProfileLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(TreadmillProfiles.allPresets, key = { it.id }) { preset ->
                                FilterChip(
                                    selected = settings.treadmillProfileId == preset.id,
                                    onClick = { onSelectTreadmillProfile(preset.id) },
                                    label = { Text(if (strings.language == AppLanguage.CS) preset.nameCs else preset.nameEn, maxLines = 1) },
                                    modifier = Modifier.testTag("treadmill_preset_${preset.id}"),
                                )
                            }
                        }

                        if (settings.treadmillProfileId == TreadmillProfiles.CUSTOM.id) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Min rychlost: ${FitnessMath.formatDecimal1(customMin)} km/h", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = customMin.toFloat().coerceIn(0.5f, 4.0f),
                                    onValueChange = { customMin = ((it * 2f).roundToInt() / 2.0) },
                                    valueRange = 0.5f..4.0f,
                                )
                                Text("Max rychlost: ${FitnessMath.formatDecimal1(customMax)} km/h", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = customMax.toFloat().coerceIn(5.0f, 25.0f),
                                    onValueChange = { customMax = it.roundToInt().toDouble() },
                                    valueRange = 5.0f..25.0f,
                                )
                                Text("Max sklon: ${customInc.roundToInt()} % (0 = bez sklonu)", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = customInc.toFloat().coerceIn(0f, 20f),
                                    onValueChange = { customInc = it.roundToInt().toDouble() },
                                    valueRange = 0f..20f,
                                )
                                Button(
                                    onClick = { onSaveCustomTreadmillLimits(customMin, customMax, customInc) },
                                    shape = RoundedCornerShape(12.dp),
                                ) { Text(strings.save) }
                            }
                        } else {
                            Text(
                                text = treadmillProfile.notesCs,
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue,
                            )
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.autoConnectTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (settings.autoConnectEnabled) strings.autoConnectOnDesc else strings.autoConnectOffDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.autoConnectEnabled,
                                onCheckedChange = onToggleAutoConnect,
                                modifier = Modifier.testTag("auto_connect_switch_menu"),
                            )
                        }
                        if (!settings.lastDeviceName.isNullOrBlank()) {
                            Text(
                                "${if (strings.language == AppLanguage.CS) "Uložený pás" else "Saved treadmill"}: ${settings.lastDeviceName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onDismiss(); onOpenConnection() }, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("BT")
                            }
                            if (!settings.lastDeviceAddress.isNullOrBlank()) {
                                TextButton(onClick = onForgetSavedDevice) { Text(if (strings.language == AppLanguage.CS) "Zapomenout pás" else "Forget") }
                            }
                        }
                    }
                }
            }

            // Household Runner Profiles
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(strings.profilesTitle, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showAddRunner = true }, modifier = Modifier.testTag("add_runner_btn")) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.addRunner)
                    }
                }
            }

            items(runners, key = { it.id }) { r ->
                val active = r.id == activeRunnerId
                val c = RunnerAvatarPalette.getOrElse(r.colorIndex) { PrimaryBlue }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) c.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, if (active) c else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectRunner(r.id) },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(c),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(r.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${r.weightKg.toInt()} kg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (active) {
                            Icon(Icons.Rounded.Check, contentDescription = "Active", tint = c)
                        }
                        IconButton(onClick = { editingRunner = r }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                        }
                        if (runners.size > 1) {
                            IconButton(onClick = { onDeleteRunner(r.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = strings.delete, tint = ErrorRed)
                            }
                        }
                    }
                }
            }

            // Default Warmup / Cooldown
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (strings.language == AppLanguage.CS) "Výchozí zahřátí a zklidnění" else "Default warm-up & cool-down",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            if (strings.language == AppLanguage.CS) "Automaticky zapnuto u nových programů" else "Enabled by default for new programs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = settings.defaultWarmupCooldown, onCheckedChange = onToggleDefaultWarmup)
                }
            }

            // Lite Performance Mode for slower tablets
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.performanceModeTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            strings.performanceModeDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.performanceMode,
                        onCheckedChange = onTogglePerformanceMode,
                        modifier = Modifier.testTag("performance_mode_switch"),
                    )
                }
            }

            // Full Local JSON Backup & Restore + CSV export
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.backupTitle, style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { exportBackupLauncher.launch("runflow_backup.json") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("export_json_backup_btn"),
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.exportBackup, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("import_json_backup_btn"),
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.importBackup, maxLines = 1)
                            }
                        }
                        if (workouts.isNotEmpty()) {
                            TextButton(
                                onClick = { WorkoutExporter.shareHistoryCsv(context, workouts) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (strings.language == AppLanguage.CS) "Exportovat historii tréninků (CSV)" else "Export workout history (CSV)")
                            }
                        }
                    }
                }
            }

            // About RunFlow Section (requested ad4: Version 1.0 + GitHub link)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth().testTag("about_runflow_card"),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = PrimaryBlue)
                                Text(strings.aboutTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = PrimaryBlue,
                            ) {
                                Text(
                                    text = strings.aboutVersion,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Text(
                            text = strings.aboutDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = RUNFLOW_GITHUB_URL,
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryBlue,
                        )
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RUNFLOW_GITHUB_URL)))
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("open_github_link_btn"),
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.aboutOpenGithub)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Rendered AFTER ModalBottomSheet so it cleanly appears above the sheet window
    if (showAddRunner || editingRunner != null) {
        RunnerEditorDialog(
            existing = editingRunner,
            defaultColorIdx = runners.size % RunnerAvatarPalette.size,
            onSave = {
                onSaveRunner(it)
                showAddRunner = false
                editingRunner = null
            },
            onDismiss = {
                showAddRunner = false
                editingRunner = null
            },
        )
    }
}

@Composable
fun RunnerEditorDialog(
    existing: RunnerProfileEntity?,
    defaultColorIdx: Int,
    onSave: (RunnerProfileEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var weightKg by remember(existing?.id) { mutableDoubleStateOf(existing?.weightKg ?: 75.0) }
    var colorIdx by remember(existing?.id) { mutableIntStateOf(existing?.colorIndex ?: defaultColorIdx) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) {
                    if (strings.language == AppLanguage.CS) "Nový běžec" else "New runner"
                } else {
                    if (strings.language == AppLanguage.CS) "Upravit profil" else "Edit profile"
                }
            )
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (strings.language == AppLanguage.CS) "Jméno" else "Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("runner_name_input"),
                    )
                }
                item {
                    Text(
                        if (strings.language == AppLanguage.CS) "Barva avataru" else "Avatar color",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RunnerAvatarPalette.forEachIndexed { idx, col ->
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { colorIdx = idx },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(col),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (idx == colorIdx) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        if (strings.language == AppLanguage.CS) "Váha: ${weightKg.roundToInt()} kg (pro výpočet kalorií)"
                        else "Weight: ${weightKg.roundToInt()} kg (for calories)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = weightKg.toFloat(),
                        onValueChange = { weightKg = it.roundToInt().toDouble() },
                        valueRange = 35f..160f,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entity = (existing ?: RunnerProfileEntity(name = "")).copy(
                        name = name.trim().ifBlank { if (strings.language == AppLanguage.CS) "Běžec" else "Runner" },
                        weightKg = weightKg,
                        colorIndex = colorIdx,
                    )
                    onSave(entity)
                },
                modifier = Modifier.testTag("save_runner_dialog_btn"),
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        },
    )
}

@Composable
fun OnboardingRunnerDialog(
    currentLanguage: AppLanguage,
    initialTreadmillId: String,
    onSetLanguage: (AppLanguage) -> Unit,
    onComplete: (name: String, weightKg: Double, colorIdx: Int, treadmillId: String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf("") }
    var weightKg by remember { mutableDoubleStateOf(75.0) }
    var colorIdx by remember { mutableIntStateOf(0) }
    var treadmillId by remember { mutableStateOf(initialTreadmillId) }

    AlertDialog(
        onDismissRequest = { /* User completes their first profile */ },
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.onboardingTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Language,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(18.dp),
                    )
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = currentLanguage == lang,
                            onClick = { onSetLanguage(lang) },
                            label = {
                                Text(
                                    text = if (lang == AppLanguage.CS) "CZ" else "ENG",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            modifier = Modifier.testTag("onboarding_lang_${lang.code}"),
                        )
                    }
                }
            }
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text(
                        text = strings.onboardingSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (strings.language == AppLanguage.CS) "Vaše jméno" else "Your name") },
                        placeholder = { Text(if (strings.language == AppLanguage.CS) "např. Jan" else "e.g. Alex") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input"),
                    )
                }
                item {
                    Text(
                        if (strings.language == AppLanguage.CS) "Barva avataru" else "Avatar color",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RunnerAvatarPalette.forEachIndexed { idx, col ->
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { colorIdx = idx },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(col),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (idx == colorIdx) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        if (strings.language == AppLanguage.CS) "Váha: ${weightKg.roundToInt()} kg (pro výpočet kalorií)"
                        else "Weight: ${weightKg.roundToInt()} kg (for calories)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = weightKg.toFloat(),
                        onValueChange = { weightKg = it.roundToInt().toDouble() },
                        valueRange = 35f..160f,
                    )
                }
                item {
                    Text(strings.treadmillProfileLabel, style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TreadmillProfiles.allPresets, key = { it.id }) { preset ->
                            FilterChip(
                                selected = treadmillId == preset.id,
                                onClick = { treadmillId = preset.id },
                                label = {
                                    Text(
                                        text = if (strings.language == AppLanguage.CS) preset.nameCs else preset.nameEn,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onComplete(name, weightKg, colorIdx, treadmillId)
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.fillMaxWidth().testTag("onboarding_save_btn"),
            ) {
                Text(strings.onboardingStartBtn, fontWeight = FontWeight.Bold)
            }
        },
    )
}

