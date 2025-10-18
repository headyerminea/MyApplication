package com.example.myapplication.model

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 协议报文结构
 * 根据文档"报文结构和命令字类型.md"定义
 */
data class ProtocolMessage(
    // 报文头 3字节 固定为"BEG"的ASCII码 (0x42 0x45 0x47)
    val header: ByteArray = HEADER_BYTES,

    // 报文长度 4字节 从报文头开始计算，到校验码结束，包含校验码
    val messageLength: Int,

    // 控制命令字 2字节
    val commandType: CommandType,

    // 数据区长度 4字节
    val dataLength: Int,

    // 数据区 N字节
    val data: ByteArray = ByteArray(0),

    // 校验码 2字节 CRC16
    val crc: Int
) {
    companion object {
        val HEADER_BYTES = byteArrayOf(0x42, 0x45, 0x47) // "BEG"
        const val HEADER_SIZE = 3
        const val MESSAGE_LENGTH_SIZE = 4
        const val COMMAND_SIZE = 2
        const val DATA_LENGTH_SIZE = 4
        const val CRC_SIZE = 2
        const val MIN_MESSAGE_SIZE = HEADER_SIZE + MESSAGE_LENGTH_SIZE +
                                     COMMAND_SIZE + DATA_LENGTH_SIZE + CRC_SIZE // 15字节
    }

    /**
     * 将协议报文转换为字节数组
     */
    fun toByteArray(): ByteArray {
        val buffer = ByteBuffer.allocate(messageLength)
        buffer.order(ByteOrder.LITTLE_ENDIAN)

        // 报文头
        buffer.put(header)

        // 报文长度
        buffer.putInt(messageLength)

        // 命令字
        buffer.putShort(commandType.code.toShort())

        // 数据区长度
        buffer.putInt(dataLength)

        // 数据区
        if (dataLength > 0) {
            buffer.put(data)
        }

        // 校验码 (小端序)
        buffer.put((crc and 0xFF).toByte())
        buffer.put((crc shr 8 and 0xFF).toByte())

        return buffer.array()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as ProtocolMessage

        if (!header.contentEquals(other.header)) return false
        if (messageLength != other.messageLength) return false
        if (commandType != other.commandType) return false
        if (dataLength != other.dataLength) return false
        if (!data.contentEquals(other.data)) return false
        if (crc != other.crc) return false

        return true
    }

    override fun hashCode(): Int {
        var result = header.contentHashCode()
        result = 31 * result + messageLength
        result = 31 * result + commandType.hashCode()
        result = 31 * result + dataLength
        result = 31 * result + data.contentHashCode()
        result = 31 * result + crc
        return result
    }
}

/**
 * 仪器状态
 */
enum class InstrumentStatus(val code: Int, val description: String) {
    IDLE(0x01, "空闲"),
    BUSY(0x02, "繁忙");

    companion object {
        fun fromCode(code: Int): InstrumentStatus? {
            return values().find { it.code == code }
        }
    }
}

/**
 * 接收状态
 */
enum class ReceiveStatus(val code: Int, val description: String) {
    FAILED(0x00, "接收失败"),
    SUCCESS(0x01, "接收成功");

    companion object {
        fun fromCode(code: Int): ReceiveStatus? {
            return values().find { it.code == code }
        }
    }
}

/**
 * 连接确认响应数据
 */
data class ConnectConfirmData(
    val instrumentType: InstrumentType,
    val status: InstrumentStatus
)

