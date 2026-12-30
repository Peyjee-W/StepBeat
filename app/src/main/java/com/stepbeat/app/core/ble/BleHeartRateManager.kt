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
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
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
 * 兼容 Polar / Garmin / 迈金 / 迪卡侬心率带，以及开启心率广播的华为/小米/佳明手表。
 * 同时内置「模拟心率模式」，方便无心率带时体验 Zone 2 自动巡航调档。
 */
class BleHeartRateManager(context: Context) {

    private val appContext = context.applicationContext
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(BleHeartRateState())
    val state: StateFlow<BleHeartRateState> = _state.asStateFlow()

    private val deviceMap = mutableMapOf<String, BluetoothDevice>()
    private var gatt: BluetoothGatt? = null

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val name = device.name?.takeIf { it.isNotBlank() } ?: "BLE 心率设备 ($address)"
            deviceMap[address] = device
            _state.update { s ->
                val list = s.discoveredDevices.filterNot { it.address == address } +
                    BleHrDevice(name = name, address = address, rssi = result.rssi)
                s.copy(discoveredDevices = list.sortedByDescending { it.rssi })
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _state.update { it.copy(isScanning = false, statusMessage = "蓝牙扫描失败 ($errorCode)") }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                val devName = g.device?.name ?: "蓝牙心率设备"
                _state.update {
                    it.copy(
                        isConnected = true,
                        simulatedMode = false,
                        connectedDeviceName = devName,
                        statusMessage = "已连接 $devName，正在订阅心率...",
                    )
                }
                g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _state.update {
                    it.copy(
                        isConnected = false,
                        connectedDeviceName = null,
                        currentBpm = null,
                        statusMessage = "心率设备已断开",
                    )
                }
                g.close()
                if (gatt === g) gatt = null
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            val service = g.getService(HR_SERVICE_UUID) ?: return
            val characteristic = service.getCharacteristic(HR_MEASUREMENT_UUID) ?: return
            g.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(CCCD_UUID) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                g.writeDescriptor(descriptor)
            }
            _state.update { it.copy(statusMessage = "实时心率监测中") }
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

    @SuppressLint("MissingPermission")
    fun startScan() {
        val bt = adapter
        if (bt == null || !bt.isEnabled) {
            _state.update { it.copy(statusMessage = "请先打开手机蓝牙") }
            return
        }
        val scanner = bt.bluetoothLeScanner ?: run {
            _state.update { it.copy(statusMessage = "设备不支持 BLE 扫描") }
            return
        }
        deviceMap.clear()
        _state.update {
            it.copy(
                isScanning = true,
                discoveredDevices = emptyList(),
                statusMessage = "正在搜索标准 BLE 心率设备...",
            )
        }
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(HR_SERVICE_UUID)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(listOf(filter), settings, scanCallback)
        } catch (e: Exception) {
            _state.update { it.copy(isScanning = false, statusMessage = "缺少蓝牙权限或扫描异常") }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        try {
            adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Exception) {
        }
        _state.update { it.copy(isScanning = false) }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        stopScan()
        val device = deviceMap[address] ?: return
        disconnect()
        _state.update { it.copy(statusMessage = "正在连接 ${device.name ?: address}...") }
        gatt = device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: Exception) {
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
            _state.update { it.copy(currentBpm = bpm, statusMessage = "实时心率监测中") }
        }
    }

    companion object {
        val HR_SERVICE_UUID: UUID = UUID.fromString("0000180D-0000-1000-8000-00805F9B34FB")
        val HR_MEASUREMENT_UUID: UUID = UUID.fromString("00002A37-0000-1000-8000-00805F9B34FB")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
    }
}
