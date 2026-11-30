package com.lockbox.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

object KsCbProtocol {
    const val NAME_FILTER = "KS-CB"
    val CONTROL_SERVICE_UUID: UUID = UUID.fromString("0000FFE0-0000-1000-8000-00805F9B34FB")
    val WRITE_CHAR_UUID: UUID = UUID.fromString("0000FFE3-0000-1000-8000-00805F9B34FB")
    val BATTERY_SERVICE_UUID: UUID = UUID.fromString("0000180F-0000-1000-8000-00805F9B34FB")
    val BATTERY_LEVEL_UUID: UUID = UUID.fromString("00002A19-0000-1000-8000-00805F9B34FB")

    val CMD_UNLOCK: ByteArray = byteArrayOf(0x01, 0x06)
    val CMD_LOCK: ByteArray = byteArrayOf(0x01, 0x00)
}

enum class BleConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    READY,
    ERROR,
}

data class ScannedBleDevice(
    val name: String,
    val macAddress: String,
    val rssi: Int,
    val device: BluetoothDevice,
)

@SuppressLint("MissingPermission")
class RealBleLockController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gattMutex = Mutex()

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager.adapter

    private val _connectionState = MutableStateFlow(BleConnectionState.DISCONNECTED)
    val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<ScannedBleDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedBleDevice>> = _scannedDevices.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _connectedMac = MutableStateFlow<String?>(null)
    val connectedMac: StateFlow<String?> = _connectedMac.asStateFlow()

    private val _batteryLevel = MutableStateFlow<Int?>(null)
    val batteryLevel: StateFlow<Int?> = _batteryLevel.asStateFlow()

    private val _lastLog = MutableStateFlow("等待扫描 KS-CB 蓝牙锁盒")
    val lastLog: StateFlow<String> = _lastLog.asStateFlow()

    private var activeGatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var batteryChar: BluetoothGattCharacteristic? = null
    private var lastTargetDevice: BluetoothDevice? = null
    private var reconnectAttempts = 0
    private var userRequestedDisconnect = false

    private var pendingWriteDeferred: CompletableDeferred<Boolean>? = null
    private var pendingReadDeferred: CompletableDeferred<Int?>? = null

    private fun failPendingOps() {
        pendingWriteDeferred?.complete(false)
        pendingWriteDeferred = null
        pendingReadDeferred?.complete(null)
        pendingReadDeferred = null
    }

    fun hasBlePermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val dev = result.device ?: return
            val name = result.scanRecord?.deviceName ?: dev.name ?: return
            if (!name.contains(KsCbProtocol.NAME_FILTER, ignoreCase = true)) return

            val item = ScannedBleDevice(
                name = name,
                macAddress = dev.address,
                rssi = result.rssi,
                device = dev,
            )
            val current = _scannedDevices.value.toMutableList()
            val idx = current.indexOfFirst { it.macAddress == item.macAddress }
            if (idx >= 0) current[idx] = item else current.add(item)
            _scannedDevices.value = current
        }

        override fun onScanFailed(errorCode: Int) {
            _lastLog.value = "BLE 扫描失败 (code=$errorCode)"
            _connectionState.value = BleConnectionState.ERROR
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                failPendingOps()
                try { gatt.close() } catch (_: SecurityException) { }
                activeGatt = null
                writeChar = null
                batteryChar = null
                _connectionState.value = BleConnectionState.DISCONNECTED
                _lastLog.value = "GATT 连接异常 (status=$status)"
                if (!userRequestedDisconnect && reconnectAttempts < 3) {
                    val target = lastTargetDevice ?: return
                    reconnectAttempts++
                    val backoffMs = 500L * (1 shl (reconnectAttempts - 1))
                    scope.launch {
                        _lastLog.value = "GATT $status 退避重连中 ($reconnectAttempts/3)..."
                        delay(backoffMs)
                        connectInternal(target)
                    }
                }
                return
            }

            if (newState == BluetoothProfile.STATE_CONNECTED) {
                reconnectAttempts = 0
                _lastLog.value = "已连接 ${gatt.device.address}，正在发现服务..."
                try {
                    gatt.discoverServices()
                } catch (e: SecurityException) {
                    _connectionState.value = BleConnectionState.ERROR
                    _lastLog.value = "缺少蓝牙权限：${e.message}"
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                failPendingOps()
                try { gatt.close() } catch (_: SecurityException) { }
                activeGatt = null
                writeChar = null
                batteryChar = null
                _connectionState.value = BleConnectionState.DISCONNECTED
                _lastLog.value = "蓝牙锁盒已断开"
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _connectionState.value = BleConnectionState.ERROR
                _lastLog.value = "服务发现失败 (status=$status)"
                return
            }
            val ctrlService = gatt.getService(KsCbProtocol.CONTROL_SERVICE_UUID)
            writeChar = ctrlService?.getCharacteristic(KsCbProtocol.WRITE_CHAR_UUID)
            val batService = gatt.getService(KsCbProtocol.BATTERY_SERVICE_UUID)
            batteryChar = batService?.getCharacteristic(KsCbProtocol.BATTERY_LEVEL_UUID)

            if (writeChar == null) {
                _connectionState.value = BleConnectionState.ERROR
                _lastLog.value = "未找到 0xFFE3 控制写入特征值"
                return
            }

            _connectionState.value = BleConnectionState.READY
            _connectedDeviceName.value = gatt.device.name ?: "KS-CB"
            _connectedMac.value = gatt.device.address
            _lastLog.value = "服务就绪 (0xFFE0/0xFFE3)，正在读取 0x2A19 电量..."

            scope.launch {
                readBattery()
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            pendingWriteDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
            pendingWriteDeferred = null
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                val lvl = if (status == BluetoothGatt.GATT_SUCCESS) {
                    characteristic.value?.firstOrNull()?.toInt()?.and(0xFF)
                } else null
                handleBatteryRead(lvl)
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            val lvl = if (status == BluetoothGatt.GATT_SUCCESS) {
                value.firstOrNull()?.toInt()?.and(0xFF)
            } else null
            handleBatteryRead(lvl)
        }
    }

    private fun handleBatteryRead(level: Int?) {
        if (level != null) {
            _batteryLevel.value = level.coerceIn(0, 100)
            _lastLog.value = "设备就绪 · 实时电量 ${_batteryLevel.value}%"
        }
        pendingReadDeferred?.complete(level)
        pendingReadDeferred = null
    }

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    fun startScan() {
        if (!hasBlePermissions()) {
            _connectionState.value = BleConnectionState.ERROR
            _lastLog.value = "缺少蓝牙/定位权限，请在系统设置中授权"
            return
        }
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) {
            _lastLog.value = "蓝牙未开启或设备不支持 BLE"
            return
        }
        _scannedDevices.value = emptyList()
        _connectionState.value = BleConnectionState.SCANNING
        _lastLog.value = "正在扫描名称包含 KS-CB 的蓝牙锁盒..."
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        try {
            scanner.startScan(null, settings, scanCallback)
            scope.launch {
                delay(8000)
                if (_connectionState.value == BleConnectionState.SCANNING) {
                    stopScan()
                }
            }
        } catch (e: SecurityException) {
            _connectionState.value = BleConnectionState.ERROR
            _lastLog.value = "BLE 扫描权限异常：${e.message}"
        }
    }

    fun stopScan() {
        if (hasBlePermissions()) {
            try {
                adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            } catch (_: SecurityException) {
            }
        }
        if (_connectionState.value == BleConnectionState.SCANNING) {
            _connectionState.value = if (activeGatt != null && writeChar != null) {
                BleConnectionState.READY
            } else {
                BleConnectionState.DISCONNECTED
            }
        }
    }

    fun connect(device: BluetoothDevice) {
        if (!hasBlePermissions()) {
            _connectionState.value = BleConnectionState.ERROR
            _lastLog.value = "缺少蓝牙连接权限，请先授权"
            return
        }
        stopScan()
        userRequestedDisconnect = false
        reconnectAttempts = 0
        lastTargetDevice = device
        connectInternal(device)
    }

    fun connectByMac(mac: String): Boolean {
        if (!hasBlePermissions()) return false
        val dev = try {
            adapter?.getRemoteDevice(mac)
        } catch (_: Exception) {
            null
        } ?: return false
        connect(dev)
        return true
    }

    private fun connectInternal(device: BluetoothDevice) {
        if (!hasBlePermissions()) {
            _connectionState.value = BleConnectionState.ERROR
            _lastLog.value = "缺少蓝牙连接权限"
            return
        }
        try {
            activeGatt?.close()
            activeGatt = null
            _connectionState.value = BleConnectionState.CONNECTING
            _lastLog.value = "正在直连 ${device.name ?: "KS-CB"} (${device.address})..."
            activeGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: SecurityException) {
            _connectionState.value = BleConnectionState.ERROR
            _lastLog.value = "蓝牙连接权限异常：${e.message}"
        }
    }

    fun disconnect() {
        userRequestedDisconnect = true
        failPendingOps()
        stopScan()
        try {
            activeGatt?.disconnect()
            activeGatt?.close()
        } catch (_: SecurityException) {
        }
        activeGatt = null
        writeChar = null
        batteryChar = null
        _connectionState.value = BleConnectionState.DISCONNECTED
        _lastLog.value = "已手动断开连接"
    }

    suspend fun sendUnlock(): Result<Unit> = writeControlCommand(KsCbProtocol.CMD_UNLOCK, "开锁/释放 (01 06)")

    suspend fun sendLock(): Result<Unit> = writeControlCommand(KsCbProtocol.CMD_LOCK, "闭锁/复位 (01 00)")

    private suspend fun writeControlCommand(payload: ByteArray, label: String): Result<Unit> = gattMutex.withLock {
        if (!hasBlePermissions()) return Result.failure(IllegalStateException("缺少蓝牙连接权限"))
        val gatt = activeGatt ?: return Result.failure(IllegalStateException("蓝牙未连接"))
        val ch = writeChar ?: return Result.failure(IllegalStateException("0xFFE3 特征值未就绪"))

        val deferred = CompletableDeferred<Boolean>()
        pendingWriteDeferred = deferred

        val initiated = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val code = gatt.writeCharacteristic(ch, payload, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
                code == android.bluetooth.BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                @Suppress("DEPRECATION")
                ch.value = payload
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(ch)
            }
        } catch (e: SecurityException) {
            pendingWriteDeferred = null
            return Result.failure(IllegalStateException("蓝牙写入权限异常：${e.message}"))
        }

        if (!initiated) {
            pendingWriteDeferred = null
            _lastLog.value = "下发失败：$label"
            return Result.failure(IllegalStateException("GATT 写入启动失败"))
        }

        val ok = try {
            withTimeoutOrNull(4000) { deferred.await() } ?: false
        } finally {
            pendingWriteDeferred = null
        }
        val hex = payload.joinToString(" ") { "%02X".format(it) }
        if (ok) {
            _lastLog.value = "已写入 0xFFE3 [$hex] -> $label"
            return Result.success(Unit)
        } else {
            _lastLog.value = "写入超时或失败 [$hex] -> $label"
            return Result.failure(IllegalStateException("GATT 写入超时或回调异常"))
        }
    }

    suspend fun readBattery(): Int? = gattMutex.withLock {
        if (!hasBlePermissions()) return null
        val gatt = activeGatt ?: return null
        val ch = batteryChar ?: return null
        val deferred = CompletableDeferred<Int?>()
        pendingReadDeferred = deferred
        val started = try {
            gatt.readCharacteristic(ch)
        } catch (_: SecurityException) {
            false
        }
        if (!started) {
            pendingReadDeferred = null
            return null
        }
        return try {
            withTimeoutOrNull(3000) { deferred.await() }
        } finally {
            pendingReadDeferred = null
        }
    }
}
