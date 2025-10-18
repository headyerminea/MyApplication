package com.example.myapplication.protocol

import com.example.myapplication.model.CommandType
import com.example.myapplication.model.ProtocolMessage
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 报文构建器
 * 根据协议规范构建各种命令报文
 */
object MessageBuilder {

    /**
     * 构建请求连接仪器报文
     * 命令字: 0x0001
     * 数据区长度: 0
     * 报文长度: 15字节 (0x0000000F)
     */
    fun buildRequestConnect(): ByteArray {
        return buildMessage(CommandType.REQUEST_CONNECT, ByteArray(0))
    }

    /**
     * 构建获取仪器基础信息报文
     * 命令字: 0x0005
     * 数据区长度: 0
     * 报文长度: 15字节 (0x0000000F)
     */
    fun buildGetBasicInfo(): ByteArray {
        return buildMessage(CommandType.GET_BASIC_INFO, ByteArray(0))
    }

    /**
     * 构建获取仪器当前测量数据报文
     * 命令字: 0x0003
     * 数据区长度: 0
     * 报文长度: 15字节 (0x0000000F)
     */
    fun buildGetCurrentData(): ByteArray {
        return buildMessage(CommandType.GET_CURRENT_DATA, ByteArray(0))
    }

    /**
     * 构建获取仪器历史测量数据报文
     * 命令字: 0x0002
     * 数据区: 2字节历史数据序号
     * 报文长度: 17字节 (0x00000011)
     */
    fun buildGetHistoryData(sequenceNumber: Int): ByteArray {
        val data = ByteBuffer.allocate(2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putShort(sequenceNumber.toShort())
            .array()
        return buildMessage(CommandType.GET_HISTORY_DATA, data)
    }

    /**
     * 构建接收数据确认报文
     * 命令字: 0x0004
     * 数据区: 1字节接收状态 (0x01成功, 0x00失败)
     * 报文长度: 16字节 (0x00000010)
     */
    fun buildReceiveConfirm(success: Boolean): ByteArray {
        val data = byteArrayOf(if (success) 0x01 else 0x00)
        return buildMessage(CommandType.RECEIVE_CONFIRM, data)
    }

    /**
     * 通用报文构建方法
     * @param commandType 命令类型
     * @param data 数据区内容
     * @return 完整的报文字节数组
     */
    private fun buildMessage(commandType: CommandType, data: ByteArray): ByteArray {
        val dataLength = data.size
        val messageLength = ProtocolMessage.MIN_MESSAGE_SIZE + dataLength

        // 创建缓冲区
        val buffer = ByteBuffer.allocate(messageLength)
        buffer.order(ByteOrder.LITTLE_ENDIAN)

        // 1. 报文头 "BEG" (3字节)
        buffer.put(ProtocolMessage.HEADER_BYTES)

        // 2. 报文长度 (4字节)
        buffer.putInt(messageLength)

        // 3. 命令字 (2字节)
        buffer.putShort(commandType.code.toShort())

        // 4. 数据区长度 (4字节)
        buffer.putInt(dataLength)

        // 5. 数据区 (N字节)
        if (dataLength > 0) {
            buffer.put(data)
        }

        // 计算CRC16校验码 (从报文头到数据区)
        val dataForCrc = buffer.array().copyOfRange(0, messageLength - ProtocolMessage.CRC_SIZE)
        val crc = CRC16.calculate(dataForCrc)

        // 6. 校验码 (2字节) - 小端序
        buffer.put((crc and 0xFF).toByte())
        buffer.put((crc shr 8).toByte())

        return buffer.array()
    }

    /**
     * 将字节数组转换为十六进制字符串（用于调试和日志）
     */
    fun toHexString(bytes: ByteArray): String {
        return bytes.joinToString(" ") { "%02X".format(it) }
    }
}

