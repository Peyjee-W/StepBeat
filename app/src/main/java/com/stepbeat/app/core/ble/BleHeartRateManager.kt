package com.stepbeat.app.core.ble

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
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class BleHrDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val tag: String = "附近设备",
    val priority: Int = 1,
)

data class BleHeartRateState(
    val isScanning: Boolean = false,
    val isConnected: Boolean = false,
    val connectedDeviceName: String? = null,
    val currentBpm: Int? = null,
    val simulatedMode: Boolean = false,
    val discoveredDevices: List<BleHrDevice> = emptyList(),
    val statusMessage: String = "未连接心率设备",
)

/**
 * 标准 BLE Heart Rate Profile (0x180D / 0x2A37) 蓝牙心率管理器：
 * 1. 自动读取手机当前已连接（GATT）与已配对的手表/手环/心率带，无需重新配对即可点击同步心率；
 * 2. 同时扫描附近 BLE 设备，优先置顶携带 0x180D 心率广播服务或穿戴设备特征的设备；
 * 3. 修复重复扫描导致的 SCAN_FAILED_ALREADY_STARTED (1) 错误，并内置 15 秒自动停止扫描。
 */
class BleHeartRateManager(context: Context) {

    private val appContext = context.applicationContext
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(BleHeartRateState())
    val state: StateFlow<BleHeartRateState> = _state.asStateFlow()

    private val deviceMap = mutableMapOf<String, BluetoothDevice>()
    private var gatt: BluetoothGatt? = null
    private var autoStopRunnable: Runnable? = null

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val advUuids = result.scanRecord?.serviceUuids.orEmpty()
            val hasHrUuid = advUuids.any { it == ParcelUuid(HR_SERVICE_UUID) }
            val rawName = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                ?: device.name?.takeIf { it.isNotBlank() }

            // 忽略无名且无心率广播 UUID 的杂散 BLE 设备，保持列表干净
            if (rawName == null && !hasHrUuid) return

            val displayName = rawName ?: "BLE 心率设备 (${address.takeLast(5)})"
            val isLikelyWearable = WEARABLE_KEYWORDS.any { displayName.contains(it, ignoreCase = true) }
            val tag = when {
                hasHrUuid -> "心率广播"
                isLikelyWearable -> "穿戴设备"
                else -> "附近蓝牙"
            }
            val priority = when {
                hasHrUuid -> 4
                isLikelyWearable -> 2
                else -> 1
            }

            deviceMap[address] = device
            upsertDevice(
                BleHrDevice(
                    name = displayName,
                    address = address,
                    rssi = result.rssi,
                    tag = tag,
                    priority = priority,
                ),
            )
        }

        override fun onScanFailed(errorCode: Int) {
            // errorCode == 1 表示 SCAN_FAILED_ALREADY_STARTED，说明已在扫描中，不覆盖已列出的手机已连设备
            if (errorCode == SCAN_FAILED_ALREADY_STARTED) {
                _state.update { it.copy(isScanning = true, statusMessage = "正在扫描附近蓝牙设备...") }
                return
            }
            val reason = when (errorCode) {
                SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "系统蓝牙注册失败，请开关一次蓝牙重试"
                SCAN_FAILED_INTERNAL_ERROR -> "系统蓝牙内部异常，请重试"
                SCAN_FAILED_FEATURE_UNSUPPORTED -> "当前设备不支持低功耗蓝牙扫描"
                else -> "蓝牙扫描失败 ($errorCode)"
            }
            _state.update { it.copy(isScanning = false, statusMessage = reason) }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                val devName = g.device?.name?.takeIf { it.isNotBlank() } ?: "蓝牙设备"
                _state.update {
                    it.copy(
                        isConnected = true,
                        simulatedMode = false,
                        connectedDeviceName = devName,
                        statusMessage = "已连接 $devName，正在读取心率服务...",
                    )
                }
                g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                val wasConnected = _state.value.isConnected
                _state.update {
                    it.copy(
                        isConnected = false,
                        connectedDeviceName = null,
                        currentBpm = null,
                        statusMessage = if (wasConnected) "心率设备已断开" else "连接失败，请确认设备在附近并已开启心率广播",
                    )
                }
                runCatching { g.close() }
                if (gatt === g) gatt = null
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val devName = g.device?.name?.takeIf { it.isNotBlank() } ?: "该设备"
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.update { it.copy(statusMessage = "读取 $devName 服务失败 ($status)") }
                return
            }
            val service = g.getService(HR_SERVICE_UUID)
            val characteristic = service?.getCharacteristic(HR_MEASUREMENT_UUID)
            if (service == null || characteristic == null) {
                _state.update {
                    it.copy(
                        isConnected = false,
                        connectedDeviceName = null,
                        currentBpm = null,
                        statusMessage = "$devName 未开启心率广播 (0x180D)，请在手表/手环设置中开启「心率广播/推送」后重连",
                    )
                }
                runCatching {
                    g.disconnect()
                    g.close()
                }
                if (gatt === g) gatt = null
                return
            }

            g.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(CCCD_UUID)
            if (descriptor != null) {
                val props = characteristic.properties
                val enableVal = if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                } else {
                    BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    g.writeDescriptor(descriptor, enableVal)
                } else {
                    @Suppress("DEPRECATION")
                    descriptor.value = enableVal
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(descriptor)
                }
            }
            _state.update { it.copy(statusMessage = "已订阅 $devName 实时心率，等待数据...") }
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (characteristic.uuid == HR_MEASUREMENT_UUID) {
                parseHeartRate(value)
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (characteristic.uuid == HR_MEASUREMENT_UUID) {
                @Suppress("DEPRECATION")
                characteristic.value?.let { parseHeartRate(it) }
            }
        }
    }

    private fun upsertDevice(incoming: BleHrDevice) {
        _state.update { s ->
            val existing = s.discoveredDevices.firstOrNull { it.address == incoming.address }
            val merged = if (existing != null && existing.priority > incoming.priority) {
                existing.copy(rssi = maxOf(existing.rssi, incoming.rssi))
            } else {
                incoming
            }
            val list = s.discoveredDevices.filterNot { it.address == incoming.address } + merged
            s.copy(
                discoveredDevices = list.sortedWith(
                    compareByDescending<BleHrDevice> { it.priority }.thenByDescending { it.rssi },
                ),
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun loadConnectedAndBondedDevices(): Int {
        val bt = adapter ?: return 0
        var count = 0

        // 1. 优先读取手机当前已通过 GATT 连接的蓝牙设备（如已连手机的手表/手环）
        runCatching {
            bluetoothManager?.getConnectedDevices(BluetoothProfile.GATT).orEmpty().forEach { dev ->
                val addr = dev.address ?: return@forEach
                val name = dev.name?.takeIf { it.isNotBlank() } ?: "已连蓝牙设备 (${addr.takeLast(5)})"
                deviceMap[addr] = dev
                upsertDevice(BleHrDevice(name = name, address = addr, rssi = -40, tag = "手机已连接", priority = 5))
                count++
            }
        }

        // 2. 读取手机已配对设备（支持 BLE / 双模设备，优先穿戴设备）
        runCatching {
            bt.bondedDevices.orEmpty().forEach { dev ->
                val addr = dev.address ?: return@forEach
                val name = dev.name?.takeIf { it.isNotBlank() } ?: return@forEach
                val isBleCapable = dev.type == BluetoothDevice.DEVICE_TYPE_LE ||
                    dev.type == BluetoothDevice.DEVICE_TYPE_DUAL ||
                    dev.type == BluetoothDevice.DEVICE_TYPE_UNKNOWN
                if (!isBleCapable) return@forEach
                val isWearable = WEARABLE_KEYWORDS.any { name.contains(it, ignoreCase = true) }
                deviceMap[addr] = dev
                upsertDevice(
                    BleHrDevice(
                        name = name,
                        address = addr,
                        rssi = if (isWearable) -45 else -60,
                        tag = if (isWearable) "已配对穿戴" else "手机已配对",
                        priority = if (isWearable) 3 else 2,
                    ),
                )
                count++
            }
        }
        return count
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        val bt = adapter
        if (bt == null || !bt.isEnabled) {
            _state.update { it.copy(isScanning = false, statusMessage = "请先打开手机蓝牙") }
            return
        }

        // 先停止旧扫描，彻底避免 SCAN_FAILED_ALREADY_STARTED (1)
        stopScanInternal()

        deviceMap.clear()
        _state.update {
            it.copy(
                isScanning = true,
                discoveredDevices = emptyList(),
                statusMessage = "正在读取手机已连设备并扫描附近心率设备...",
            )
        }

        val knownCount = loadConnectedAndBondedDevices()

        val scanner = bt.bluetoothLeScanner
        if (scanner == null) {
            _state.update {
                it.copy(
                    isScanning = false,
                    statusMessage = if (knownCount > 0) "已列出 $knownCount 台手机已配对设备，请点击连接" else "设备不支持 BLE 扫描",
                )
            }
            return
        }

        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            // 不做硬性 UUID 过滤，确保未在广播包暴露 0x180D 的手表/手环也能被搜到
            scanner.startScan(null, settings, scanCallback)
            val stopTask = Runnable {
                stopScanInternal()
                _state.update { s ->
                    val msg = when {
                        s.isConnected -> s.statusMessage
                        s.discoveredDevices.isNotEmpty() -> "已找到 ${s.discoveredDevices.size} 台设备，点击即可同步心率"
                        else -> "未发现心率设备，请确认手表已开启「心率广播」"
                    }
                    s.copy(isScanning = false, statusMessage = msg)
                }
            }
            autoStopRunnable = stopTask
            mainHandler.postDelayed(stopTask, SCAN_TIMEOUT_MS)
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isScanning = false,
                    statusMessage = if (knownCount > 0) "已列出 $knownCount 台已连/已配对设备，请直接点击连接" else "缺少蓝牙扫描权限，请检查系统设置",
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopScanInternal() {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        autoStopRunnable = null
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        stopScanInternal()
        _state.update { it.copy(isScanning = false) }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        stopScan()
        val device = deviceMap[address] ?: runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return
        disconnect()
        val label = device.name?.takeIf { it.isNotBlank() } ?: address
        _state.update { it.copy(statusMessage = "正在连接 $label 并同步心率...") }
        gatt = device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        runCatching {
            gatt?.disconnect()
            gatt?.close()
        }
        gatt = null
        _state.update {
            it.copy(
                isConnected = false,
                simulatedMode = false,
                connectedDeviceName = null,
                currentBpm = null,
                statusMessage = "未连接心率设备",
            )
        }
    }

    /** 启用/关闭虚拟心率模拟（无心率带时也能完整体验 Zone 2 ERG 自动调档） */
    fun setSimulatedMode(enabled: Boolean) {
        if (enabled) {
            disconnect()
            _state.update {
                it.copy(
                    isConnected = true,
                    simulatedMode = true,
                    connectedDeviceName = "模拟心率传感器",
                    currentBpm = 128,
                    statusMessage = "模拟心率运行中（随档位生理响应）",
                )
            }
        } else {
            disconnect()
        }
    }

    fun updateSimulatedBpm(bpm: Int) {
        if (!_state.value.simulatedMode) return
        _state.update { it.copy(currentBpm = bpm.coerceIn(70, 195)) }
    }

    private fun parseHeartRate(bytes: ByteArray) {
        if (bytes.size < 2) return
        val flags = bytes[0].toInt()
        val isUint16 = (flags and 0x01) != 0
        val bpm = if (isUint16 && bytes.size >= 3) {
            (bytes[1].toInt() and 0xFF) or ((bytes[2].toInt() and 0xFF) shl 8)
        } else {
            bytes[1].toInt() and 0xFF
        }
        if (bpm in 35..230) {
            val devName = _state.value.connectedDeviceName ?: "蓝牙心率"
            _state.update { it.copy(currentBpm = bpm, statusMessage = "$devName 实时心率同步中") }
        }
    }

    companion object {
        private const val SCAN_TIMEOUT_MS = 15_000L
        private val WEARABLE_KEYWORDS = listOf(
            "keep", "keep b", "b4", "b3", "b2",
            "watch", "band", "mi ", "xiaomi", "redmi", "huawei", "honor", "oppo", "vivo",
            "garmin", "polar", "coros", "amazfit", "suunto", "wahoo", "magene", "coospo",
            "hrm", "heart", "pulse", "fit", "tickr", "手表", "手环", "心率",
        )
        val HR_SERVICE_UUID: UUID = UUID.fromString("0000180D-0000-1000-8000-00805F9B34FB")
        val HR_MEASUREMENT_UUID: UUID = UUID.fromString("00002A37-0000-1000-8000-00805F9B34FB")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
    }
}
