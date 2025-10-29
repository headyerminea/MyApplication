package com.example.myapplication.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.bluetooth.BluetoothManager
import com.example.myapplication.model.*
import com.example.myapplication.parser.DcHvGeneratorMeasurementData
import com.example.myapplication.parser.DcResistanceMeasurementData
import com.example.myapplication.parser.InsulationResistanceMeasurementData
import com.example.myapplication.parser.MeasurementData
import com.example.myapplication.parser.MeasurementDataParserFactory
import com.example.myapplication.parser.RawMeasurementData
import com.example.myapplication.parser.VoltageRatioMeasurementData
import com.example.myapplication.service.InstrumentCommandService
import com.example.myapplication.util.RawDataLogger
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * 主界面ViewModel
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val bluetoothManager = BluetoothManager(application)
    private val rawDataLogger = RawDataLogger(application)
    private val commandService = InstrumentCommandService(bluetoothManager, rawDataLogger)
    
    // 蓝牙设备列表
    private val _deviceList = MutableStateFlow<List<BluetoothDeviceInfo>>(emptyList())
    val deviceList: StateFlow<List<BluetoothDeviceInfo>> = _deviceList.asStateFlow()
    
    // 连接状态
    val connectionState = bluetoothManager.connectionState
    val connectedDevice = bluetoothManager.connectedDevice
    
    // 仪器基础信息
    val basicInfo = commandService.basicInfo
    
    // 连接确认数据
    val connectConfirm = commandService.connectConfirm
    
    // 测量数据
    private val _measurementData = MutableStateFlow<MeasurementData?>(null)
    val measurementData: StateFlow<MeasurementData?> = _measurementData.asStateFlow()
    
    // 操作状态
    private val _operationStatus = MutableStateFlow<OperationStatus>(OperationStatus.Idle)
    val operationStatus: StateFlow<OperationStatus> = _operationStatus.asStateFlow()
    
    // 错误消息
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    // 数据格式（true=16进制，false=10进制）
    private val _isHexFormat = MutableStateFlow(true)
    val isHexFormat: StateFlow<Boolean> = _isHexFormat.asStateFlow()

    init {
        // 默认开启原始数据记录
        rawDataLogger.isEnabled = true

        // 设置原始数据记录回调
        bluetoothManager.onRawDataSent = { data ->
            if (rawDataLogger.isEnabled) {
                rawDataLogger.logSent(data)
            }
        }

        bluetoothManager.onRawDataReceived = { data ->
            if (rawDataLogger.isEnabled) {
                rawDataLogger.logReceived(data)
            }
        }
    }
    
    /**
     * 刷新设备列表
     */
    fun refreshDeviceList() {
        viewModelScope.launch {
            try {
                if (!bluetoothManager.isBluetoothAvailable()) {
                    _errorMessage.value = "蓝牙不可用，请检查蓝牙是否已开启"
                    return@launch
                }
                
                if (!bluetoothManager.hasPermissions()) {
                    _errorMessage.value = "缺少蓝牙权限"
                    return@launch
                }
                
                val devices = bluetoothManager.getPairedDevices()
                _deviceList.value = devices
            } catch (e: Exception) {
                _errorMessage.value = "获取设备列表失败: ${e.message}"
            }
        }
    }
    
    /**
     * 连接设备
     */
    fun connectDevice(deviceInfo: BluetoothDeviceInfo) {
        viewModelScope.launch {
            _operationStatus.value = OperationStatus.Connecting
            
            val result = bluetoothManager.connect(deviceInfo)
            if (result.isSuccess) {
                _operationStatus.value = OperationStatus.Idle
            } else {
                _operationStatus.value = OperationStatus.Idle
                _errorMessage.value = "连接失败: ${result.exceptionOrNull()?.message}"
            }
        }
    }
    
    /**
     * 断开连接
     */
    fun disconnect() {
        bluetoothManager.disconnect()
        _measurementData.value = null
    }
    
    /**
     * 执行完整的数据获取流程
     * 1. 请求连接 -> 2. 获取基础信息 -> 3. 获取测量数据
     */
    fun executeDataAcquisition() {
        viewModelScope.launch {
            try {
                _operationStatus.value = OperationStatus.RequestingConnect
                
                // 1. 请求连接
                val connectResult = commandService.requestConnect()
                if (connectResult.isFailure) {
                    throw connectResult.exceptionOrNull()!!
                }
                
                val confirmData = connectResult.getOrNull()!!
                if (confirmData.status != InstrumentStatus.IDLE) {
                    _errorMessage.value = "设备状态为繁忙，请稍后再试"
                    _operationStatus.value = OperationStatus.Idle
                    return@launch
                }
                
                _operationStatus.value = OperationStatus.GettingBasicInfo
                
                // 2. 获取基础信息
                val basicInfoResult = commandService.getBasicInfo()
                if (basicInfoResult.isFailure) {
                    throw basicInfoResult.exceptionOrNull()!!
                }
                
                val basicInfo = basicInfoResult.getOrNull()!!
                
                _operationStatus.value = OperationStatus.GettingMeasurementData
                
                // 3. 获取测量数据
                val measurementResult = commandService.getCurrentMeasurementData()
                if (measurementResult.isFailure) {
                    throw measurementResult.exceptionOrNull()!!
                }
                
                val message = measurementResult.getOrNull()!!

                // 根据设备类型解析数据
                rawDataLogger.logEvent("开始解析测量数据，仪器类型: ${basicInfo.instrumentType?.displayName ?: "未知"}")

                // 首先尝试使用基础信息中的仪器类型解析
                var parser = MeasurementDataParserFactory.getParser(basicInfo.instrumentType)
                var parsedData = try {
                    parser.parse(message)
                } catch (e: Exception) {
                    rawDataLogger.logParseEvent(
                        data = message.toByteArray(),
                        parseType = "测量数据 (${basicInfo.instrumentType?.displayName ?: "未知"})",
                        success = false,
                        error = "解析异常: ${e.message}",
                        exception = e
                    )
                    throw e
                }

                // 记录解析结果
                val resultInfo = buildString {
                    appendLine("仪器类型: ${basicInfo.instrumentType?.displayName ?: "未知"}")
                    when (parsedData) {
                        is RawMeasurementData -> {
                            appendLine("数据类型: 原始数据")
                            appendLine("数据长度: ${parsedData.rawData.size} 字节")
                        }
                        is DcResistanceMeasurementData -> {
                            appendLine("数据类型: 直流电阻测试")
                            appendLine("电流: ${parsedData.current}")
                            appendLine("电流单位:  ${parsedData.currentUnit.symbol}")
                            appendLine("电阻单位: ${parsedData.resistanceUnit.symbol}")
                            appendLine("分接数量: ${parsedData.tapPositions.size}")
                            parsedData.oilTemperature?.let { appendLine("油温: $it") }
                        }
                        is VoltageRatioMeasurementData -> {
                            appendLine("数据类型: 电压比测试")
                            appendLine("高压接线方式: ${parsedData.highVoltageWiring.displayName}")
                            appendLine("低压接线方式: ${parsedData.lowVoltageWiring.displayName}")
                            appendLine("组别: ${parsedData.groupNumber}")
                            appendLine("极性: ${parsedData.polarity.displayName}")
                            appendLine("分接数量: ${parsedData.tapPositions.size}")
                        }
                        is DcHvGeneratorMeasurementData -> {
                            appendLine("数据类型: 直流高压发生器测试")
                            parsedData.testVoltage?.let { appendLine("试验电压: $it ${parsedData.testVoltageUnit?.symbol ?: ""}") }
                            parsedData.testCurrent?.let { appendLine("试验电流: $it ${parsedData.testCurrentUnit?.symbol ?: ""}") }
                            parsedData.voltage75Percent?.let { appendLine("75%电压值: $it ${parsedData.voltage75PercentUnit?.symbol ?: ""}") }
                            parsedData.current75Percent?.let { appendLine("75%电流值: $it ${parsedData.current75PercentUnit?.symbol ?: ""}") }
                        }
                        is InsulationResistanceMeasurementData -> {
                            appendLine("数据类型: 绝缘电阻测试")
                            appendLine("测试电压: ${parsedData.testVoltage} ${parsedData.voltageUnit.symbol}")
                            appendLine("加压15s绝缘电阻: ${parsedData.resistance15s} ${parsedData.resistanceUnit.symbol}")
                            appendLine("加压60s绝缘电阻: ${parsedData.resistance60s} ${parsedData.resistanceUnit.symbol}")
                            appendLine("加压10min绝缘电阻: ${parsedData.resistance10min} ${parsedData.resistanceUnit.symbol}")
                        }
                        else -> {
                            appendLine("数据类型: ${parsedData?.javaClass?.simpleName}")
                        }
                    }
                }

                rawDataLogger.logParseEvent(
                    data = message.toByteArray(),
                    parseType = "测量数据 (${basicInfo.instrumentType?.displayName ?: "未知"})",
                    success = true,
                    result = resultInfo
                )

                _measurementData.value = parsedData
                _operationStatus.value = OperationStatus.Idle

            } catch (e: Exception) {
                _operationStatus.value = OperationStatus.Idle
                _errorMessage.value = "数据获取失败: ${e.message}"
                rawDataLogger.logEvent("数据获取流程失败: ${e.message}", isError = true, exception = e)
            }
        }
    }
    


    /**
     * 导出原始报文
     */
    fun exportRawData() {
        viewModelScope.launch {
            _operationStatus.value = OperationStatus.Exporting

            val result = rawDataLogger.exportToFile()
            if (result.isSuccess) {
                _errorMessage.value = "导出成功: ${result.getOrNull()}"
            } else {
                _errorMessage.value = "导出失败: ${result.exceptionOrNull()?.message}"
            }

            _operationStatus.value = OperationStatus.Idle
        }
    }

    /**
     * 获取原始报文记录
     */
    fun getRawDataLogs(): String {
        return rawDataLogger.formatLogs()
    }

    /**
     * 清空原始报文记录
     */
    fun clearRawDataLogs() {
        rawDataLogger.clear()
        _errorMessage.value = "已清空所有记录"
    }
    
    /**
     * 清除错误消息
     */
    fun clearError() {
        _errorMessage.value = null
    }

    /**
     * 切换数据格式（16进制/10进制）
     */
    fun toggleDataFormat() {
        _isHexFormat.value = !_isHexFormat.value
        val format = if (_isHexFormat.value) "16进制" else "10进制"
        rawDataLogger.logEvent("切换数据格式为: $format")
    }

    override fun onCleared() {
        super.onCleared()
        bluetoothManager.cleanup()
        commandService.cleanup()
    }
}

/**
 * 操作状态
 */
sealed class OperationStatus {
    object Idle : OperationStatus()
    object Connecting : OperationStatus()
    object RequestingConnect : OperationStatus()
    object GettingBasicInfo : OperationStatus()
    object GettingMeasurementData : OperationStatus()
    object Exporting : OperationStatus()
}

