package com.example.myapplication.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import com.example.myapplication.model.BluetoothDeviceInfo
import com.example.myapplication.model.ConnectionState
import com.example.myapplication.protocol.MessageParser
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.*

/**
 * 蓝牙管理器
 * 负责蓝牙设备扫描、连接、数据收发
 */
class BluetoothManager(private val context: Context) {
    
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private var bluetoothSocket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var receiveJob: Job? = null
    
    // 标准串口服务UUID
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    
    // 状态流
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState
    
    private val _connectedDevice = MutableStateFlow<BluetoothDeviceInfo?>(null)
    val connectedDevice: StateFlow<BluetoothDeviceInfo?> = _connectedDevice
    
    // 接收缓冲区
    private val receiveBuffer = mutableListOf<Byte>()
    
    // 数据接收回调
    var onDataReceived: ((ByteArray) -> Unit)? = null
    
    // 原始报文记录回调
    var onRawDataSent: ((ByteArray) -> Unit)? = null
    var onRawDataReceived: ((ByteArray) -> Unit)? = null
    
    /**
     * 检查蓝牙是否可用
     */
    fun isBluetoothAvailable(): Boolean {
        return bluetoothAdapter != null && bluetoothAdapter.isEnabled
    }
    
    /**
     * 检查权限
     */
    fun hasPermissions(): Boolean {
        return ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * 获取已配对的设备列表
     */
    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDeviceInfo> {
        if (!hasPermissions() || bluetoothAdapter == null) {
            return emptyList()
        }
        
        return bluetoothAdapter.bondedDevices.map { device ->
            BluetoothDeviceInfo(
                device = device,
                name = device.name,
                address = device.address,
                isPaired = true
            )
        }
    }
    
    /**
     * 连接到指定设备
     */
    @SuppressLint("MissingPermission")
    suspend fun connect(deviceInfo: BluetoothDeviceInfo): Result<Unit> = withContext(Dispatchers.IO) {
        if (!hasPermissions()) {
            return@withContext Result.failure(SecurityException("缺少蓝牙权限"))
        }
        
        if (_connectionState.value != ConnectionState.DISCONNECTED) {
            disconnect()
        }
        
        _connectionState.value = ConnectionState.CONNECTING
        
        try {
            val device = deviceInfo.device
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            
            // 取消发现以提高连接速度
            bluetoothAdapter?.cancelDiscovery()
            
            // 连接
            socket.connect()
            
            bluetoothSocket = socket
            inputStream = socket.inputStream
            outputStream = socket.outputStream
            
            _connectionState.value = ConnectionState.CONNECTED
            _connectedDevice.value = deviceInfo
            
            // 启动接收线程
            startReceiving()
            
            Result.success(Unit)
        } catch (e: IOException) {
            _connectionState.value = ConnectionState.DISCONNECTED
            _connectedDevice.value = null
            Result.failure(e)
        }
    }
    
    /**
     * 断开连接
     */
    fun disconnect() {
        _connectionState.value = ConnectionState.DISCONNECTING
        
        receiveJob?.cancel()
        receiveJob = null
        
        try {
            inputStream?.close()
            outputStream?.close()
            bluetoothSocket?.close()
        } catch (e: IOException) {
            // 忽略关闭异常
        } finally {
            inputStream = null
            outputStream = null
            bluetoothSocket = null
            receiveBuffer.clear()
            
            _connectionState.value = ConnectionState.DISCONNECTED
            _connectedDevice.value = null
        }
    }
    
    /**
     * 发送数据
     */
    suspend fun sendData(data: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        println("BluetoothManager: ========== 准备发送数据 ==========")
        println("BluetoothManager: 发送字节数=${data.size}")
        println("BluetoothManager: 发送数据(HEX): ${data.joinToString(" ") { "%02X".format(it) }}")

        if (_connectionState.value != ConnectionState.CONNECTED) {
            println("BluetoothManager: [错误] 发送失败 - 未连接到设备")
            println("BluetoothManager: ====================================")
            return@withContext Result.failure(IllegalStateException("未连接到设备"))
        }

        try {
            outputStream?.write(data)
            outputStream?.flush()
            println("BluetoothManager: [成功] 数据发送成功")
            println("BluetoothManager: ====================================")

            // 记录原始发送数据
            onRawDataSent?.invoke(data)

            Result.success(Unit)
        } catch (e: IOException) {
            println("BluetoothManager: [错误] 发送数据异常 - ${e.message}")
            e.printStackTrace()
            println("BluetoothManager: ====================================")
            disconnect()
            Result.failure(e)
        }
    }
    
    /**
     * 启动数据接收
     */
    private fun startReceiving() {
        receiveJob = scope.launch {
            val buffer = ByteArray(1024)

            while (isActive && _connectionState.value == ConnectionState.CONNECTED) {
                try {
                    val bytesRead = inputStream?.read(buffer) ?: -1

                    if (bytesRead > 0) {
                        val receivedData = buffer.copyOfRange(0, bytesRead)

                        println("BluetoothManager: ========== 接收到原始数据 ==========")
                        println("BluetoothManager: 接收字节数=${bytesRead}")
                        println("BluetoothManager: 原始数据(HEX): ${receivedData.joinToString(" ") { "%02X".format(it) }}")
                        println("BluetoothManager: ====================================")

                        // 记录原始接收数据
                        onRawDataReceived?.invoke(receivedData)

                        // 添加到接收缓冲区
                        receiveBuffer.addAll(receivedData.toList())

                        // 尝试解析完整报文
                        processReceiveBuffer()
                    } else if (bytesRead == -1) {
                        // 连接断开
                        withContext(Dispatchers.Main) {
                            disconnect()
                        }
                        break
                    }
                } catch (e: IOException) {
                    println("BluetoothManager: 接收数据异常 - ${e.message}")
                    e.printStackTrace()
                    if (isActive) {
                        withContext(Dispatchers.Main) {
                            disconnect()
                        }
                    }
                    break
                }
            }
        }
    }
    
    /**
     * 处理接收缓冲区，提取完整报文
     */
    private fun processReceiveBuffer() {
        println("BluetoothManager.processReceiveBuffer: ========== 处理接收缓冲区 ==========")
        println("BluetoothManager.processReceiveBuffer: 缓冲区大小=${receiveBuffer.size}字节")

        while (receiveBuffer.size >= 15) { // 最小报文长度
            val bufferArray = receiveBuffer.toByteArray()
            val messageLength = MessageParser.hasCompleteMessage(bufferArray)

            if (messageLength > 0) {
                println("BluetoothManager.processReceiveBuffer: [成功] 提取完整报文，长度=${messageLength}字节")
                // 提取完整报文
                val messageBytes = bufferArray.copyOfRange(0, messageLength)

                // 从缓冲区移除已处理的数据
                repeat(messageLength) { receiveBuffer.removeAt(0) }

                println("BluetoothManager.processReceiveBuffer: 调用 onDataReceived 回调")
                println("BluetoothManager.processReceiveBuffer: ====================================")
                // 回调完整报文
                onDataReceived?.invoke(messageBytes)
            } else {
                println("BluetoothManager.processReceiveBuffer: [等待] 没有完整报文，继续等待更多数据")
                println("BluetoothManager.processReceiveBuffer: ====================================")
                // 没有完整报文，等待更多数据
                break
            }
        }
    }
    
    /**
     * 清理资源
     */
    fun cleanup() {
        disconnect()
        scope.cancel()
    }
}

