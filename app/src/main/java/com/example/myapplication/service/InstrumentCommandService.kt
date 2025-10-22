package com.example.myapplication.service

import android.util.Log
import com.example.myapplication.bluetooth.BluetoothManager
import com.example.myapplication.model.*
import com.example.myapplication.parser.MeasurementDataParserFactory
import com.example.myapplication.protocol.MessageBuilder
import com.example.myapplication.protocol.MessageParser
import com.example.myapplication.util.RawDataLogger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 仪器命令服务
 * 封装三个核心命令接口：请求连接、获取基础信息、获取测量数据
 */
class InstrumentCommandService(
    private val bluetoothManager: BluetoothManager,
    private val rawDataLogger: RawDataLogger? = null
) {
    companion object {
        private const val TAG = "InstrumentCommandService"
    }

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    // 等待响应的Job
    private var waitingJob: CompletableDeferred<ProtocolMessage?>? = null
    
    // 仪器基础信息
    private val _basicInfo = MutableStateFlow<InstrumentBasicInfo?>(null)
    val basicInfo: StateFlow<InstrumentBasicInfo?> = _basicInfo
    
    // 连接确认数据
    private val _connectConfirm = MutableStateFlow<ConnectConfirmData?>(null)
    val connectConfirm: StateFlow<ConnectConfirmData?> = _connectConfirm
    
    // 当前测量数据（原始报文，待后续按类型解析）
    private val _currentMeasurementData = MutableStateFlow<ProtocolMessage?>(null)
    val currentMeasurementData: StateFlow<ProtocolMessage?> = _currentMeasurementData
    
    init {
        // 设置数据接收回调
        bluetoothManager.onDataReceived = { data ->
            handleReceivedData(data)
        }
    }
    
    /**
     * 1. 请求连接仪器
     * 发送请求连接报文，等待设备响应
     */
    suspend fun requestConnect(): Result<ConnectConfirmData> = withContext(Dispatchers.IO) {
        try {
            rawDataLogger?.logEvent("开始请求连接仪器")
            val command = MessageBuilder.buildRequestConnect()

            // 发送命令
            val sendResult = bluetoothManager.sendData(command)
            if (sendResult.isFailure) {
                val error = sendResult.exceptionOrNull()!!
                rawDataLogger?.logEvent("发送请求连接命令失败: ${error.message}", isError = true, exception = error)
                return@withContext Result.failure(error)
            }

            // 等待响应
            rawDataLogger?.logEvent("等待连接确认响应...")
            val response = waitForResponse(11000) // 5秒超时
            if (response == null) {
                val error = TimeoutException("等待连接确认超时")
                rawDataLogger?.logEvent("等待连接确认超时", isError = true, exception = error)
                return@withContext Result.failure(error)
            }

            // 解析连接确认数据
            val rawData = response.toByteArray()
            val confirmData = MessageParser.parseConnectConfirm(response)

            if (confirmData == null) {
                rawDataLogger?.logParseEvent(
                    data = rawData,
                    parseType = "连接确认数据",
                    success = false,
                    error = "解析失败: 数据格式不正确或命令类型不匹配"
                )
                return@withContext Result.failure(IllegalStateException("解析连接确认数据失败"))
            }

            rawDataLogger?.logParseEvent(
                data = rawData,
                parseType = "连接确认数据",
                success = true,
                result = "仪器类型: ${confirmData.instrumentType?.displayName ?: "未知"}, 状态: ${confirmData.status.description}"
            )

            _connectConfirm.value = confirmData
            Result.success(confirmData)
        } catch (e: Exception) {
            rawDataLogger?.logEvent("请求连接异常: ${e.message}", isError = true, exception = e)
            Result.failure(e)
        }
    }
    
    /**
     * 2. 获取仪器基础信息
     * 发送获取基础信息报文，等待设备响应并解析
     */
    suspend fun getBasicInfo(): Result<InstrumentBasicInfo> = withContext(Dispatchers.IO) {
        try {
            rawDataLogger?.logEvent("开始获取仪器基础信息")
            val command = MessageBuilder.buildGetBasicInfo()

            // 发送命令
            val sendResult = bluetoothManager.sendData(command)
            if (sendResult.isFailure) {
                val error = sendResult.exceptionOrNull()!!
                rawDataLogger?.logEvent("发送获取基础信息命令失败: ${error.message}", isError = true, exception = error)
                return@withContext Result.failure(error)
            }

            // 等待响应
            rawDataLogger?.logEvent("等待基础信息响应...")
            val response = waitForResponse(35000) // 5秒超时
            if (response == null) {
                val error = TimeoutException("等待基础信息响应超时")
                rawDataLogger?.logEvent("等待基础信息响应超时", isError = true, exception = error)
                return@withContext Result.failure(error)
            }

            // 解析基础信息
            val rawData = response.toByteArray()
            val basicInfo = try {
                MessageParser.parseBasicInfo(response)
            } catch (e: Exception) {
                rawDataLogger?.logParseEvent(
                    data = rawData,
                    parseType = "仪器基础信息",
                    success = false,
                    error = "解析异常: ${e.message}",
                    exception = e
                )
                throw e
            }

            if (basicInfo == null) {
                rawDataLogger?.logParseEvent(
                    data = rawData,
                    parseType = "仪器基础信息",
                    success = false,
                    error = "解析失败: 数据格式不正确、长度不匹配或命令类型错误\n" +
                            "期望数据长度: 126字节, 实际数据长度: ${response.dataLength}字节\n" +
                            "命令类型: ${response.commandType}"
                )
                return@withContext Result.failure(IllegalStateException("解析基础信息失败"))
            }

            // 解析成功，记录详细信息
            val resultInfo = buildString {
                appendLine("仪器类型: ${basicInfo.instrumentType?.displayName ?: "未知"}")
                appendLine("厂家: ${basicInfo.manufacturer}")
                appendLine("型号: ${basicInfo.model}")
                appendLine("序列号: ${basicInfo.serialNumber}")
                appendLine("协议版本: ${basicInfo.protocolVersion}")
                basicInfo.temperature?.let { appendLine("温度: ${it}℃") }
                basicInfo.humidity?.let { appendLine("湿度: ${it}%") }
                basicInfo.longitude?.let { appendLine("经度: $it") }
                basicInfo.latitude?.let { appendLine("纬度: $it") }
                basicInfo.altitude?.let { appendLine("海拔: ${it}m") }
            }

            rawDataLogger?.logParseEvent(
                data = rawData,
                parseType = "仪器基础信息",
                success = true,
                result = resultInfo
            )

            _basicInfo.value = basicInfo
            Result.success(basicInfo)
        } catch (e: Exception) {
            rawDataLogger?.logEvent("获取基础信息异常: ${e.message}", isError = true, exception = e)
            Result.failure(e)
        }
    }
    
    /**
     * 3. 获取当前测量数据
     * 发送获取当前测量数据报文，等待设备响应
     * 返回原始报文，需要根据设备类型进一步解析
     */
    suspend fun getCurrentMeasurementData(): Result<ProtocolMessage> = withContext(Dispatchers.IO) {
        try {
            rawDataLogger?.logEvent("开始获取当前测量数据")
            val command = MessageBuilder.buildGetCurrentData()

            // 发送命令
            val sendResult = bluetoothManager.sendData(command)
            if (sendResult.isFailure) {
                val error = sendResult.exceptionOrNull()!!
                rawDataLogger?.logEvent("发送获取测量数据命令失败: ${error.message}", isError = true, exception = error)
                return@withContext Result.failure(error)
            }

            // 等待响应
            rawDataLogger?.logEvent("等待测量数据响应...")
            val response = waitForResponse(100000) // 10秒超时（测量数据可能较大）
            if (response == null) {
                val error = TimeoutException("等待测量数据响应超时")
                rawDataLogger?.logEvent("等待测量数据响应超时", isError = true, exception = error)
                return@withContext Result.failure(error)
            }

            // 检查是否有数据
            if (response.dataLength == 0) {
                val error = IllegalStateException("设备无当前测量数据")
                rawDataLogger?.logEvent("设备返回空数据", isError = true, exception = error)
                return@withContext Result.failure(error)
            }

            rawDataLogger?.logEvent("成功接收测量数据: ${response.dataLength}字节")

            _currentMeasurementData.value = response
            Result.success(response)
        } catch (e: Exception) {
            rawDataLogger?.logEvent("获取测量数据异常: ${e.message}", isError = true, exception = e)
            Result.failure(e)
        }
    }
    
    /**
     * 发送接收确认
     */
    suspend fun sendReceiveConfirm(success: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val command = MessageBuilder.buildReceiveConfirm(success)
            bluetoothManager.sendData(command)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * 处理接收到的数据
     */
    private fun handleReceivedData(data: ByteArray) {
        scope.launch {
            // 记录原始接收数据（已在BluetoothManager中记录）

            // 解析报文
            val message = MessageParser.parseMessage(data)

            if (message != null) {
                // 解析成功，记录详细信息
                val parseResult = buildString {
                    appendLine("命令字: ${message.commandType.name} (0x${message.commandType.code.toString(16).uppercase()})")
                    appendLine("数据区长度: ${message.dataLength}字节")

                    // 根据命令字类型解析具体数据
                    when (message.commandType) {
                        CommandType.REQUEST_CONNECT -> {
                            val connectData = MessageParser.parseConnectConfirm(message)
                            if (connectData != null) {
                                appendLine("\n=== 连接确认 ===")
                                appendLine("仪器类型: ${connectData.instrumentType.displayName}")
                                appendLine("  原始数据: ${message.data.getOrNull(0)?.let { "%02X".format(it) } ?: "N/A"}")
                                appendLine("仪器状态: ${connectData.status.description}")
                                appendLine("  原始数据: ${message.data.getOrNull(1)?.let { "%02X".format(it) } ?: "N/A"}")

                                // 输出到 Logcat
                                Log.d(TAG, "========== 连接确认数据 ==========")
                                Log.d(TAG, "仪器类型: ${connectData.instrumentType.displayName}")
                                Log.d(TAG, "仪器状态: ${connectData.status.description}")
                                Log.d(TAG, "====================================")
                            }
                        }
                        CommandType.GET_BASIC_INFO -> {
                            val basicInfo = MessageParser.parseBasicInfo(message)
                            if (basicInfo != null) {
                                appendLine("\n=== 仪器基础信息 ===")

                                // 仪器类型 [0:0] 1字节
                                appendLine("仪器类型: ${basicInfo.instrumentType.displayName}")
                                appendLine("  原始数据: ${message.data.sliceArray(0..0).joinToString(" ") { "%02X".format(it) }}")

                                // 厂家 [1:32] 32字节
                                appendLine("厂家: ${basicInfo.manufacturer}")
                                appendLine("  原始数据: ${message.data.sliceArray(1..32).joinToString(" ") { "%02X".format(it) }}")

                                // 型号 [33:64] 32字节
                                appendLine("型号: ${basicInfo.model}")
                                appendLine("  原始数据: ${message.data.sliceArray(33..64).joinToString(" ") { "%02X".format(it) }}")

                                // 序列号 [65:96] 32字节
                                appendLine("序列号: ${basicInfo.serialNumber}")
                                appendLine("  原始数据: ${message.data.sliceArray(65..96).joinToString(" ") { "%02X".format(it) }}")

                                // 协议版本 [97:100] 4字节
                                appendLine("协议版本: ${basicInfo.protocolVersion}")
                                appendLine("  原始数据: ${message.data.sliceArray(97..100).joinToString(" ") { "%02X".format(it) }}")

                                // 温度 [101:104] 4字节
                                basicInfo.temperature?.let {
                                    appendLine("温度: $it ℃")
                                    appendLine("  原始数据: ${message.data.sliceArray(101..104).joinToString(" ") { "%02X".format(it) }}")
                                }

                                // 湿度 [105:105] 1字节
                                basicInfo.humidity?.let {
                                    appendLine("湿度: $it %")
                                    appendLine("  原始数据: ${message.data.sliceArray(105..105).joinToString(" ") { "%02X".format(it) }}")
                                }

                                // 经度 [106:113] 8字节
                                basicInfo.longitude?.let {
                                    val direction = if (it >= 0) "东经" else "西经"
                                    appendLine("经度: ${kotlin.math.abs(it)} $direction")
                                    appendLine("  原始数据: ${message.data.sliceArray(106..113).joinToString(" ") { "%02X".format(it) }}")
                                }

                                // 纬度 [114:121] 8字节
                                basicInfo.latitude?.let {
                                    val direction = if (it >= 0) "北纬" else "南纬"
                                    appendLine("纬度: ${kotlin.math.abs(it)} $direction")
                                    appendLine("  原始数据: ${message.data.sliceArray(114..121).joinToString(" ") { "%02X".format(it) }}")
                                }

                                // 海拔 [122:125] 4字节
                                basicInfo.altitude?.let {
                                    appendLine("海拔: $it 米")
                                    appendLine("  原始数据: ${message.data.sliceArray(122..125).joinToString(" ") { "%02X".format(it) }}")
                                }

                                // 输出到 Logcat
                                Log.d(TAG, "========== 仪器基础信息 ==========")
                                Log.d(TAG, "仪器类型: ${basicInfo.instrumentType.displayName}")
                                Log.d(TAG, "厂家: ${basicInfo.manufacturer}")
                                Log.d(TAG, "型号: ${basicInfo.model}")
                                Log.d(TAG, "序列号: ${basicInfo.serialNumber}")
                                Log.d(TAG, "协议版本: ${basicInfo.protocolVersion}")
                                basicInfo.temperature?.let { Log.d(TAG, "温度: $it ℃") }
                                basicInfo.humidity?.let { Log.d(TAG, "湿度: $it %") }
                                basicInfo.longitude?.let {
                                    val direction = if (it >= 0) "东经" else "西经"
                                    Log.d(TAG, "经度: ${kotlin.math.abs(it)} $direction")
                                }
                                basicInfo.latitude?.let {
                                    val direction = if (it >= 0) "北纬" else "南纬"
                                    Log.d(TAG, "纬度: ${kotlin.math.abs(it)} $direction")
                                }
                                basicInfo.altitude?.let { Log.d(TAG, "海拔: $it 米") }
                                Log.d(TAG, "====================================")
                            }
                        }
                        CommandType.GET_CURRENT_DATA -> {
                            // 测量数据需要根据仪器类型进一步解析
                            appendLine("原始数据长度: ${message.dataLength}字节")

                            // 尝试解析测量数据
                            val currentInstrumentType = _connectConfirm.value?.instrumentType
                                ?: _basicInfo.value?.instrumentType

                            if (currentInstrumentType != null) {
                                try {
                                    val parser = MeasurementDataParserFactory.getParser(currentInstrumentType)
                                    val measurementData = parser.parse(message)
                                    if (measurementData != null) {
                                        // 使用带原始数据的格式化方法
                                        val displayTextWithRawData = measurementData.formatDisplayWithRawData(message.data)
                                        appendLine("\n测量数据解析结果:")
                                        appendLine(displayTextWithRawData)

                                        // 输出到 Logcat - 使用不带原始数据的格式（简洁）
                                        val displayText = measurementData.formatDisplay()
                                        Log.d(TAG, "========== 测量数据解析结果 ==========")
                                        displayText.lines().forEach { line ->
                                            if (line.isNotBlank()) {
                                                Log.d(TAG, line)
                                            }
                                        }
                                        Log.d(TAG, "====================================")
                                    }
                                } catch (e: Exception) {
                                    appendLine("\n测量数据解析失败: ${e.message}")
                                    Log.e(TAG, "测量数据解析失败: ${e.message}", e)
                                }
                            } else {
                                appendLine("\n无法解析测量数据: 未知仪器类型")
                                Log.w(TAG, "无法解析测量数据: 未知仪器类型")
                            }
                        }
                        else -> {
                            // 其他命令字
                        }
                    }
                }

                rawDataLogger?.logParseEvent(
                    data = data,
                    parseType = "报文解析",
                    success = true,
                    result = parseResult
                )

                // 如果有等待的响应，完成它
                waitingJob?.complete(message)
                waitingJob = null
            } else {
                // 解析失败，记录完整的原始报文
                rawDataLogger?.logParseEvent(
                    data = data,
                    parseType = "报文解析",
                    success = false,
                    error = "报文解析失败 - 可能是报文头错误、CRC校验失败、命令字未知或数据格式错误"
                )
            }
        }
    }
    
    /**
     * 等待响应
     */
    private suspend fun waitForResponse(timeoutMillis: Long): ProtocolMessage? {
        waitingJob = CompletableDeferred()
        
        return try {
            withTimeout(timeoutMillis) {
                waitingJob?.await()
            }
        } catch (e: TimeoutCancellationException) {
            waitingJob = null
            null
        }
    }
    
    /**
     * 清理资源
     */
    fun cleanup() {
        waitingJob?.cancel()
        scope.cancel()
    }
}

/**
 * 超时异常
 */
class TimeoutException(message: String) : Exception(message)

