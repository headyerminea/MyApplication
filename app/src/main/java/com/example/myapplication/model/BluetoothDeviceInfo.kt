package com.example.myapplication.model

import android.bluetooth.BluetoothDevice

/**
 * 蓝牙设备信息
 */
data class BluetoothDeviceInfo(
    val device: BluetoothDevice,
    val name: String?,
    val address: String,
    val isPaired: Boolean,
    val rssi: Int? = null
) {
    val displayName: String
        get() = name ?: "未知设备"
}

/**
 * 连接状态
 */
enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING
}

