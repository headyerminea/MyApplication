package com.example.myapplication.protocol

import com.example.myapplication.model.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset

/**
 * 报文解析器
 * 根据协议规范解析接收到的报文
 */
object MessageParser {

    /**
     * 解析协议报文
     * @param bytes 接收到的字节数组
     * @return 解析后的ProtocolMessage对象，解析失败返回null
     */
    fun parseMessage(bytes: ByteArray): ProtocolMessage? {
        println("MessageParser: 开始解析报文，长度=${bytes.size}")
        println("MessageParser: 报文前20字节=${bytes.take(20).joinToString(" ") { "%02X".format(it) }}")

        if (bytes.size < ProtocolMessage.MIN_MESSAGE_SIZE) {
            println("MessageParser: 报文长度不足，最小需要${ProtocolMessage.MIN_MESSAGE_SIZE}字节")
            return null
        }

        val buffer = ByteBuffer.wrap(bytes)
        buffer.order(ByteOrder.LITTLE_ENDIAN)

        // 1. 检查报文头 "BEG"
        val header = ByteArray(3)
        buffer.get(header)
        if (!header.contentEquals(ProtocolMessage.HEADER_BYTES)) {
            println("MessageParser: 报文头不匹配，期望BEG，实际=${header.joinToString("") { it.toInt().toChar().toString() }}")
            return null
        }

        // 2. 报文长度
        val messageLength = buffer.int
        println("MessageParser: 报文长度字段=$messageLength, 实际接收=${bytes.size}")
        // 不校验长度，只要CRC通过即可
        // if (messageLength != bytes.size) {
        //     println("MessageParser: 报文长度不匹配")
        //     return null
        // }

        // 3. 命令字
        val commandCode = buffer.short.toInt() and 0xFFFF
        println("MessageParser: 命令字=0x${commandCode.toString(16)}")
        val commandType = CommandType.fromCode(commandCode)
        if (commandType == null) {
            println("MessageParser: 未知的命令字")
            return null
        }

        // 4. 数据区长度
        val dataLength = buffer.int
        println("MessageParser: 数据区长度=$dataLength")
        // 不校验数据区长度，只要CRC通过即可
        // if (dataLength < 0 || dataLength > bytes.size - ProtocolMessage.MIN_MESSAGE_SIZE) {
        //     println("MessageParser: 数据区长度无效")
        //     return null
        // }

        // 5. 数据区
        val data = ByteArray(dataLength)
        if (dataLength > 0) {
            buffer.get(data)
        }

        // 6. 校验码 (2字节，小端序)
        val receivedCrc = (buffer.get().toInt() and 0xFF) or ((buffer.get().toInt() and 0xFF) shl 8)
        println("MessageParser: 接收到的CRC=0x${receivedCrc.toString(16)}")

        // 验证CRC
        val dataForCrc = bytes.copyOfRange(0, bytes.size - ProtocolMessage.CRC_SIZE)
        val calculatedCrc = CRC16.calculate(dataForCrc)
        println("MessageParser: 计算的CRC=0x${calculatedCrc.toString(16)}")

        if (receivedCrc != calculatedCrc) {
            println("MessageParser: CRC校验失败！")
            println("MessageParser: 用于CRC计算的数据长度=${dataForCrc.size}")
            println("MessageParser: 用于CRC计算的数据前50字节=${dataForCrc.take(50).joinToString(" ") { "%02X".format(it) }}")
            println("MessageParser: 用于CRC计算的数据后10字节=${dataForCrc.takeLast(10).joinToString(" ") { "%02X".format(it) }}")
            return null
        }

        println("MessageParser: CRC校验通过，解析成功")
        return ProtocolMessage(
            header = header,
            messageLength = messageLength,
            commandType = commandType,
            dataLength = dataLength,
            data = data,
            crc = receivedCrc
        )
    }

    /**
     * 解析连接确认响应数据
     * 数据区: 1字节仪器类型 + 1字节仪器状态
     */
    fun parseConnectConfirm(message: ProtocolMessage): ConnectConfirmData? {
        if (message.commandType != CommandType.REQUEST_CONNECT || message.dataLength != 2) {
            return null
        }

        val instrumentTypeCode = message.data[0].toInt() and 0xFF
        val statusCode = message.data[1].toInt() and 0xFF

        val instrumentType = InstrumentType.fromCode(instrumentTypeCode)
        val status = InstrumentStatus.fromCode(statusCode) ?: return null

        return ConnectConfirmData(instrumentType, status)
    }

    /**
     * 解析仪器基础信息
     * 数据区: 126字节
     */
    fun parseBasicInfo(message: ProtocolMessage): InstrumentBasicInfo? {
        if (message.commandType != CommandType.GET_BASIC_INFO || message.dataLength != 126) {
            return null
        }

        val buffer = ByteBuffer.wrap(message.data)
        buffer.order(ByteOrder.LITTLE_ENDIAN)

        try {
            // [0:0] 试验仪器类型 1字节
            val instrumentTypeCode = buffer.get().toInt() and 0xFF
            val instrumentType = InstrumentType.fromCode(instrumentTypeCode)

            // [1:32] 仪器厂家 32字节 UCS-2编码
            val manufacturerBytes = ByteArray(32)
            buffer.get(manufacturerBytes)
            val manufacturer = parseUCS2String(manufacturerBytes)

            // [33:64] 仪器型号 32字节 ASCII编码
            val modelBytes = ByteArray(32)
            buffer.get(modelBytes)
            val model = parseASCIIString(modelBytes)

            // [65:96] 仪器出厂编号 32字节 ASCII编码
            val serialNumberBytes = ByteArray(32)
            buffer.get(serialNumberBytes)
            val serialNumber = parseASCIIString(serialNumberBytes)

            // [97:100] 规程版本号 4字节
            val versionMajor = buffer.get().toInt() and 0xFF
            val versionMinor = buffer.get().toInt() and 0xFF
            val versionPatch = buffer.get().toInt() and 0xFF
            val versionBuild = buffer.get().toInt() and 0xFF
            val protocolVersion = ProtocolVersion(versionMajor, versionMinor, versionPatch, versionBuild)

            // [101:104] 温度 4字节 float
            val temperature = buffer.float.takeIf { !it.isNaN() }

            // [105:105] 湿度 1字节 int8
            val humidity = buffer.get().toInt().takeIf { it != 0 }

            // [106:113] 经度 8字节 double
            val longitude = buffer.double.takeIf { !it.isNaN() && it != 0.0 }

            // [114:121] 纬度 8字节 double
            val latitude = buffer.double.takeIf { !it.isNaN() && it != 0.0 }

            // [122:125] 海拔 4字节 int32
            val altitude = buffer.int.takeIf { it != 0 }

            return InstrumentBasicInfo(
                instrumentType = instrumentType,
                manufacturer = manufacturer,
                model = model,
                serialNumber = serialNumber,
                protocolVersion = protocolVersion,
                temperature = temperature,
                humidity = humidity,
                longitude = longitude,
                latitude = latitude,
                altitude = altitude
            )
        } catch (e: Exception) {
            return null
        }
    }

    /**
     * 解析UCS-2编码的字符串
     * 遇到0x0000结束
     */
    private fun parseUCS2String(bytes: ByteArray): String {
        val buffer = ByteBuffer.wrap(bytes)
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        val chars = mutableListOf<Char>()

        while (buffer.hasRemaining()) {
            val char = buffer.short.toInt() and 0xFFFF
            if (char == 0) break
            chars.add(char.toChar())
        }

        return String(chars.toCharArray())
    }

    /**
     * 解析ASCII编码的字符串
     * 遇到0x00结束
     */
    private fun parseASCIIString(bytes: ByteArray): String {
        val endIndex = bytes.indexOfFirst { it == 0.toByte() }
        val validBytes = if (endIndex >= 0) bytes.copyOfRange(0, endIndex) else bytes
        return String(validBytes, Charset.forName("ASCII"))
    }

    /**
     * 检查是否有完整的报文
     * @param buffer 接收缓冲区
     * @return 如果有完整报文返回报文长度，否则返回-1
     */
    fun hasCompleteMessage(buffer: ByteArray): Int {
        println("MessageParser.hasCompleteMessage: 缓冲区大小=${buffer.size}")

        if (buffer.size < ProtocolMessage.MIN_MESSAGE_SIZE) {
            println("MessageParser.hasCompleteMessage: 缓冲区太小，返回-1")
            return -1
        }

        // 检查报文头
        val header = buffer.sliceArray(0..2)
        println("MessageParser.hasCompleteMessage: 报文头=${header.joinToString("") { it.toInt().toChar().toString() }}")
        if (!header.contentEquals(ProtocolMessage.HEADER_BYTES)) {
            println("MessageParser.hasCompleteMessage: 报文头不匹配，返回-1")
            return -1
        }

        // 读取报文长度
        val messageLength = ByteBuffer.wrap(buffer, 3, 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .int

        println("MessageParser.hasCompleteMessage: 报文长度字段=$messageLength, 缓冲区大小=${buffer.size}")

        // 检查是否接收完整
        val result = if (buffer.size >= messageLength) messageLength else -1
        println("MessageParser.hasCompleteMessage: 返回=$result")
        return result
    }
}

