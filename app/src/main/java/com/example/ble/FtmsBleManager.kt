package com.example.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import com.example.data.model.TreadmillSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

object FtmsUuids {
    val FTMS_SERVICE: UUID = UUID.fromString("00001826-0000-1000-8000-00805f9b34fb")
    val TREADMILL_DATA: UUID = UUID.fromString("00002acd-0000-1000-8000-00805f9b34fb")
    val CONTROL_POINT: UUID = UUID.fromString("00002ad9-0000-1000-8000-00805f9b34fb")
    val MACHINE_STATUS: UUID = UUID.fromString("00002ada-0000-1000-8000-00805f9b34fb")
    val SUPPORTED_SPEED_RANGE: UUID = UUID.fromString("00002ad4-0000-1000-8000-00805f9b34fb")
    val SUPPORTED_INCLINE_RANGE: UUID = UUID.fromString("00002ad5-0000-1000-8000-00805f9b34fb")
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
}

enum class ConnectionMode {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED_BLE,
    SIMULATED,
}

data class DiscoveredDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val isFtms: Boolean,
    val isDomyos: Boolean,
)

data class BleConnectionState(
    val mode: ConnectionMode = ConnectionMode.DISCONNECTED,
    val connectedAddress: String? = null,
    val connectedName: String? = null,
    val discoveredDevices: List<DiscoveredDevice> = emptyList(),
    val statusMessage: String = "Odpojeno — ruční připojení",
    val errorMessage: String? = null,
    val unexpectedDisconnect: Boolean = false,
) {
    val isConnected: Boolean
        get() = mode == ConnectionMode.CONNECTED_BLE || mode == ConnectionMode.SIMULATED
    val isSimulated: Boolean
        get() = mode == ConnectionMode.SIMULATED
}

data class TreadmillTelemetry(
    val speedKmh: Double = 0.0,
    val inclinePct: Double = 0.0,
    val distanceMeters: Double? = null,
    val elapsedSeconds: Int? = null,
    val calories: Int? = null,
    val heartRateBpm: Int? = null,
    val updatedAtMillis: Long = 0L,
)

class FtmsBleManager(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _connectionState = MutableStateFlow(BleConnectionState())
    val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _telemetry = MutableStateFlow(TreadmillTelemetry())
    val telemetry: StateFlow<TreadmillTelemetry> = _telemetry.asStateFlow()

    private val _detectedSpeedRange = MutableStateFlow<Pair<Double, Double>?>(null)
    val detectedSpeedRange: StateFlow<Pair<Double, Double>?> = _detectedSpeedRange.asStateFlow()

    private val _detectedInclineRange = MutableStateFlow<Pair<Double, Double>?>(null)
    val detectedInclineRange: StateFlow<Pair<Double, Double>?> = _detectedInclineRange.asStateFlow()

    @Volatile private var activeMinSpeed = TreadmillSpec.MIN_SPEED_KMH
    @Volatile private var activeMaxSpeed = TreadmillSpec.MAX_SPEED_KMH
    @Volatile private var activeMaxIncline = TreadmillSpec.MAX_INCLINE_PCT

    fun updateActiveLimits(minSpeed: Double, maxSpeed: Double, maxIncline: Double) {
        activeMinSpeed = minSpeed.coerceIn(0.5, 5.0)
        activeMaxSpeed = maxSpeed.coerceIn(4.0, 25.0)
        activeMaxIncline = maxIncline.coerceIn(0.0, 20.0)
    }

    private var activeGatt: BluetoothGatt? = null
    private var controlPointChar: BluetoothGattCharacteristic? = null
    private var scanTimeoutJob: Job? = null
    private var manualDisconnectRequested = false
    private val deviceMap = linkedMapOf<String, DiscoveredDevice>()
    private var scanCallback: ScanCallback? = null

    fun hasBlePermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun startScan(showAllDevices: Boolean) {
        if (!hasBlePermissions()) {
            _connectionState.update {
                it.copy(errorMessage = "Chybí oprávnění pro Bluetooth. Povolte vyhledávání zařízení.")
            }
            return
        }
        val bleAdapter = adapter
        if (bleAdapter == null || !bleAdapter.isEnabled) {
            _connectionState.update {
                it.copy(errorMessage = "Bluetooth je vypnutý. Zapněte ho nebo spusťte testovací režim bez pásu.")
            }
            return
        }

        stopScan()
        deviceMap.clear()
        _connectionState.update {
            it.copy(
                mode = ConnectionMode.SCANNING,
                discoveredDevices = emptyList(),
                statusMessage = "Hledám běžecký pás…",
                errorMessage = null,
                unexpectedDisconnect = false,
            )
        }

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return
                val rawName = try {
                    device.name ?: result.scanRecord?.deviceName ?: ""
                } catch (_: SecurityException) {
                    result.scanRecord?.deviceName ?: ""
                }
                val serviceUuids = result.scanRecord?.serviceUuids.orEmpty()
                val isFtms = serviceUuids.contains(ParcelUuid(FtmsUuids.FTMS_SERVICE))
                val lower = rawName.lowercase()
                val knownBrand = listOf(
                    "domyos", "t900", "t540", "t520", "decathlon", "ew",
                    "nordictrack", "proform", "horizon", "sole", "tunturi",
                    "reebok", "walkingpad", "kingsmith", "merach", "yesoul",
                    "capital", "technogym", "bowflex", "lifespan", "treadmill",
                )
                val isDomyos = knownBrand.any { lower.contains(it) }

                if (!showAllDevices && !isFtms && !isDomyos) return
                val displayName = rawName.ifBlank { if (isFtms) "FTMS pás (${device.address.takeLast(5)})" else "BLE zařízení (${device.address.takeLast(5)})" }
                val entry = DiscoveredDevice(
                    address = device.address,
                    name = displayName,
                    rssi = result.rssi,
                    isFtms = isFtms,
                    isDomyos = isDomyos,
                )
                deviceMap[device.address] = entry
                val sorted = deviceMap.values.sortedWith(
                    compareByDescending<DiscoveredDevice> { it.isDomyos }
                        .thenByDescending { it.isFtms }
                        .thenByDescending { it.rssi }
                )
                _connectionState.update { it.copy(discoveredDevices = sorted) }
            }

            override fun onScanFailed(errorCode: Int) {
                _connectionState.update {
                    it.copy(
                        mode = ConnectionMode.DISCONNECTED,
                        statusMessage = "Vyhledávání selhalo",
                        errorMessage = "Chyba Bluetooth skenování (kód $errorCode).",
                    )
                }
            }
        }

        scanCallback = callback
        try {
            val scanner = bleAdapter.bluetoothLeScanner
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scanner?.startScan(null, settings, callback)
        } catch (ex: Exception) {
            _connectionState.update {
                it.copy(
                    mode = ConnectionMode.DISCONNECTED,
                    statusMessage = "Odpojeno",
                    errorMessage = "Nelze spustit vyhledávání: ${ex.localizedMessage}",
                )
            }
            return
        }

        scanTimeoutJob = scope.launch {
            delay(15_000L)
            if (_connectionState.value.mode == ConnectionMode.SCANNING) {
                stopScan()
                _connectionState.update {
                    it.copy(
                        mode = ConnectionMode.DISCONNECTED,
                        statusMessage = if (it.discoveredDevices.isEmpty()) {
                            "Žádný pás nenalezen"
                        } else {
                            "Vyberte pás ze seznamu"
                        },
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        val cb = scanCallback ?: return
        scanCallback = null
        try {
            adapter?.bluetoothLeScanner?.stopScan(cb)
        } catch (_: Exception) {
        }
        if (_connectionState.value.mode == ConnectionMode.SCANNING) {
            _connectionState.update {
                it.copy(
                    mode = ConnectionMode.DISCONNECTED,
                    statusMessage = "Odpojeno — ruční připojení",
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(address: String, displayName: String? = null) {
        if (!hasBlePermissions()) {
            _connectionState.update {
                it.copy(errorMessage = "Chybí Bluetooth oprávnění pro připojení.")
            }
            return
        }
        val bleAdapter = adapter ?: run {
            _connectionState.update {
                it.copy(errorMessage = "Bluetooth není na tomto zařízení dostupný.")
            }
            return
        }
        stopScan()
        closeGattInternal()
        manualDisconnectRequested = false

        val device: BluetoothDevice = try {
            bleAdapter.getRemoteDevice(address)
        } catch (ex: Exception) {
            _connectionState.update {
                it.copy(errorMessage = "Neplatná adresa zařízení.")
            }
            return
        }

        val name = displayName ?: try {
            device.name ?: TreadmillSpec.MODEL_NAME
        } catch (_: SecurityException) {
            TreadmillSpec.MODEL_NAME
        }

        _connectionState.update {
            it.copy(
                mode = ConnectionMode.CONNECTING,
                connectedAddress = address,
                connectedName = name,
                statusMessage = "Připojuji se k $name…",
                errorMessage = null,
                unexpectedDisconnect = false,
            )
        }

        activeGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    fun startSimulationMode() {
        stopScan()
        closeGattInternal()
        manualDisconnectRequested = false
        _telemetry.value = TreadmillTelemetry(updatedAtMillis = System.currentTimeMillis())
        _connectionState.update {
            it.copy(
                mode = ConnectionMode.SIMULATED,
                connectedAddress = "SIM-T900D",
                connectedName = "Testovací pás (Simulace)",
                statusMessage = "Testovací režim bez pásu",
                errorMessage = null,
                unexpectedDisconnect = false,
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        manualDisconnectRequested = true
        stopScan()
        closeGattInternal()
        _connectionState.update {
            it.copy(
                mode = ConnectionMode.DISCONNECTED,
                statusMessage = "Odpojeno — ruční připojení",
                errorMessage = null,
                unexpectedDisconnect = false,
            )
        }
    }

    fun clearUnexpectedDisconnectFlag() {
        _connectionState.update { it.copy(unexpectedDisconnect = false) }
    }

    fun clearError() {
        _connectionState.update { it.copy(errorMessage = null) }
    }

    // --- FTMS Control Point Commands ---
    fun sendStartOrResume() {
        if (_connectionState.value.mode == ConnectionMode.CONNECTED_BLE) {
            writeControlCommand(byteArrayOf(0x07))
        }
    }

    fun sendPause() {
        if (_connectionState.value.mode == ConnectionMode.CONNECTED_BLE) {
            writeControlCommand(byteArrayOf(0x08, 0x02)) // 0x02 = pause
        }
    }

    fun sendStop() {
        if (_connectionState.value.mode == ConnectionMode.CONNECTED_BLE) {
            writeControlCommand(byteArrayOf(0x08, 0x01)) // 0x01 = stop
        }
    }

    fun sendTargetSpeed(speedKmh: Double) {
        val clamped = speedKmh.coerceIn(activeMinSpeed, activeMaxSpeed)
        if (_connectionState.value.mode == ConnectionMode.CONNECTED_BLE) {
            val raw = (clamped * 100.0).toInt().coerceIn(0, 65535)
            val payload = ByteBuffer.allocate(3).order(ByteOrder.LITTLE_ENDIAN)
                .put(0x02)
                .putShort(raw.toShort())
                .array()
            writeControlCommand(payload)
        }
    }

    fun sendTargetIncline(inclinePct: Double) {
        if (activeMaxIncline <= 0.0) return
        val clamped = inclinePct.coerceIn(0.0, activeMaxIncline)
        if (_connectionState.value.mode == ConnectionMode.CONNECTED_BLE) {
            val raw = (clamped * 10.0).toInt().coerceIn(-1000, 1000)
            val payload = ByteBuffer.allocate(3).order(ByteOrder.LITTLE_ENDIAN)
                .put(0x03)
                .putShort(raw.toShort())
                .array()
            writeControlCommand(payload)
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeControlCommand(payload: ByteArray) {
        val gatt = activeGatt ?: return
        val cp = controlPointChar ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(cp, payload, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
            } else {
                @Suppress("DEPRECATION")
                cp.value = payload
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(cp)
            }
        } catch (_: Exception) {
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                val addr = gatt.device?.address
                val name = try {
                    gatt.device?.name ?: _connectionState.value.connectedName ?: TreadmillSpec.MODEL_NAME
                } catch (_: SecurityException) {
                    TreadmillSpec.MODEL_NAME
                }
                _connectionState.update {
                    it.copy(
                        mode = ConnectionMode.CONNECTED_BLE,
                        connectedAddress = addr,
                        connectedName = name,
                        statusMessage = "Připojeno: $name",
                        errorMessage = null,
                        unexpectedDisconnect = false,
                    )
                }
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                val wasUnexpected = !manualDisconnectRequested &&
                    (_connectionState.value.mode == ConnectionMode.CONNECTED_BLE)
                closeGattInternal()
                _connectionState.update {
                    it.copy(
                        mode = ConnectionMode.DISCONNECTED,
                        statusMessage = if (wasUnexpected) "Spojení přerušeno — běh pozastaven" else "Odpojeno — ruční připojení",
                        unexpectedDisconnect = wasUnexpected,
                    )
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            val ftms = gatt.getService(FtmsUuids.FTMS_SERVICE)
            if (ftms == null) {
                _connectionState.update {
                    it.copy(
                        errorMessage = "Zařízení nepodporuje standard FTMS.",
                    )
                }
                return
            }

            controlPointChar = ftms.getCharacteristic(FtmsUuids.CONTROL_POINT)
            val speedRangeChar = ftms.getCharacteristic(FtmsUuids.SUPPORTED_SPEED_RANGE)
            val inclineRangeChar = ftms.getCharacteristic(FtmsUuids.SUPPORTED_INCLINE_RANGE)
            if (speedRangeChar != null) {
                runCatching { gatt.readCharacteristic(speedRangeChar) }
            }
            val treadmillData = ftms.getCharacteristic(FtmsUuids.TREADMILL_DATA)
            if (treadmillData != null) {
                gatt.setCharacteristicNotification(treadmillData, true)
                val cccd = treadmillData.getDescriptor(FtmsUuids.CCCD)
                if (cccd != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    } else {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        gatt.writeDescriptor(cccd)
                    }
                }
            }

            scope.launch {
                if (inclineRangeChar != null) {
                    delay(250)
                    runCatching { gatt.readCharacteristic(inclineRangeChar) }
                }
                delay(350)
                // Request control on FTMS Control Point so speed/incline commands are accepted
                writeControlCommand(byteArrayOf(0x00))
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                parseRangeCharacteristic(characteristic.uuid, value)
            }
        }

        @Deprecated("Legacy API < 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && status == BluetoothGatt.GATT_SUCCESS) {
                characteristic.value?.let { parseRangeCharacteristic(characteristic.uuid, it) }
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (characteristic.uuid == FtmsUuids.TREADMILL_DATA) {
                parseTreadmillData(value)
            }
        }

        @Deprecated("Legacy API < 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && characteristic.uuid == FtmsUuids.TREADMILL_DATA) {
                characteristic.value?.let { parseTreadmillData(it) }
            }
        }
    }

    /**
     * Parses Bluetooth FTMS Treadmill Data (0x2ACD) bitfield specification.
     */
    private fun parseTreadmillData(data: ByteArray) {
        if (data.size < 4) return
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val flags = buf.short.toInt() and 0xFFFF

        // Bit 0 == 0 means instantaneous speed is present (0.01 km/h)
        var speedKmh = _telemetry.value.speedKmh
        if ((flags and 0x0001) == 0 && buf.remaining() >= 2) {
            speedKmh = (buf.short.toInt() and 0xFFFF) / 100.0
        }
        // Bit 1: Average Speed (uint16)
        if ((flags and 0x0002) != 0 && buf.remaining() >= 2) {
            buf.short
        }
        // Bit 2: Total Distance (uint24, meters)
        var distanceMeters: Double? = null
        if ((flags and 0x0004) != 0 && buf.remaining() >= 3) {
            val b0 = buf.get().toInt() and 0xFF
            val b1 = buf.get().toInt() and 0xFF
            val b2 = buf.get().toInt() and 0xFF
            distanceMeters = (b0 or (b1 shl 8) or (b2 shl 16)).toDouble()
        }
        // Bit 3: Inclination (sint16, 0.1%) & Ramp Angle Setting (sint16)
        var inclinePct = _telemetry.value.inclinePct
        if ((flags and 0x0008) != 0 && buf.remaining() >= 4) {
            inclinePct = buf.short.toInt() / 10.0
            buf.short // ramp angle
        }
        // Bit 4: Elevation Gain (2 x uint16)
        if ((flags and 0x0010) != 0 && buf.remaining() >= 4) {
            buf.short; buf.short
        }
        // Bit 5: Instantaneous Pace (uint8)
        if ((flags and 0x0020) != 0 && buf.remaining() >= 1) {
            buf.get()
        }
        // Bit 6: Average Pace (uint8)
        if ((flags and 0x0040) != 0 && buf.remaining() >= 1) {
            buf.get()
        }
        // Bit 7: Expended Energy (Total uint16, per hour uint16, per min uint8)
        var calories: Int? = null
        if ((flags and 0x0080) != 0 && buf.remaining() >= 5) {
            calories = buf.short.toInt() and 0xFFFF
            buf.short
            buf.get()
        }
        // Bit 8: Heart Rate (uint8)
        var hr: Int? = null
        if ((flags and 0x0100) != 0 && buf.remaining() >= 1) {
            val v = buf.get().toInt() and 0xFF
            if (v in 30..240) hr = v
        }
        // Bit 9: Metabolic Equivalent (uint8)
        if ((flags and 0x0200) != 0 && buf.remaining() >= 1) {
            buf.get()
        }
        // Bit 10: Elapsed Time (uint16 seconds)
        var elapsedSec: Int? = null
        if ((flags and 0x0400) != 0 && buf.remaining() >= 2) {
            elapsedSec = buf.short.toInt() and 0xFFFF
        }

        _telemetry.value = TreadmillTelemetry(
            speedKmh = speedKmh.coerceIn(0.0, activeMaxSpeed),
            inclinePct = inclinePct.coerceIn(0.0, 20.0),
            distanceMeters = distanceMeters,
            elapsedSeconds = elapsedSec,
            calories = calories,
            heartRateBpm = hr,
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    private fun parseRangeCharacteristic(uuid: UUID, data: ByteArray) {
        if (data.size < 4) return
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        when (uuid) {
            FtmsUuids.SUPPORTED_SPEED_RANGE -> {
                val min = (buf.short.toInt() and 0xFFFF) / 100.0
                val max = (buf.short.toInt() and 0xFFFF) / 100.0
                if (max >= 3.0) {
                    activeMinSpeed = min.coerceIn(0.5, 5.0)
                    activeMaxSpeed = max.coerceIn(4.0, 25.0)
                    _detectedSpeedRange.value = activeMinSpeed to activeMaxSpeed
                }
            }
            FtmsUuids.SUPPORTED_INCLINE_RANGE -> {
                val min = buf.short.toInt() / 10.0
                val max = buf.short.toInt() / 10.0
                if (max >= 0.0) {
                    activeMaxIncline = max.coerceIn(0.0, 20.0)
                    _detectedInclineRange.value = min to activeMaxIncline
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeGattInternal() {
        val g = activeGatt
        activeGatt = null
        controlPointChar = null
        try {
            g?.disconnect()
            g?.close()
        } catch (_: Exception) {
        }
    }
}
