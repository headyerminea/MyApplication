package com.example.myapplication

import com.example.myapplication.model.CommandType
import com.example.myapplication.model.InstrumentType
import com.example.myapplication.model.ProtocolMessage
import com.example.myapplication.parser.VoltageRatioMeasurementData
import com.example.myapplication.parser.VoltageRatioTesterParser
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

/**
 * 电压比测试仪解析器单元测试
 */
class VoltageRatioParserTest {

    /**
     * 将十六进制字符串转换为字节数组
     */
    private fun hexStringToByteArray(hex: String): ByteArray {
        val cleanHex = hex.replace(" ", "").replace("\n", "")
        return cleanHex.chunked(2)
            .map { it.toInt(16).toByte() }
            .toByteArray()
    }

    /**
     * 测试真实报文解析
     * 这是从实际设备接收到的报文
     */
    @Test
    fun testParseRealMessage() {
        // 完整的NSC规约报文（十六进制）
        val hexData = """
        """.trimIndent()

        val rawBytes = hexStringToByteArray(hexData)
        
        println("原始报文长度: ${rawBytes.size}")
        println("前20字节: ${rawBytes.take(20).joinToString(" ") { "%02X".format(it) }}")

        // 提取数据区（跳过报文头部）
        // 报文结构: BEG(3) + 长度(4) + 命令字(2) + 数据长度(4) = 13字节头部
        val dataStart = 13
        val dataEnd = rawBytes.size - 2  // 减去2字节CRC
        val dataBytes = rawBytes.copyOfRange(dataStart, dataEnd)
        
        println("数据区长度: ${dataBytes.size}")
        println("数据区前50字节: ${dataBytes.take(50).joinToString(" ") { "%02X".format(it) }}")

        // 创建ProtocolMessage
        val message = ProtocolMessage(
            messageLength = rawBytes.size,
            commandType = CommandType.GET_CURRENT_DATA,
            dataLength = dataBytes.size,
            data = dataBytes,
            crc = 0x1270  // 从报文末尾提取
        )

        // 解析
        val parser = VoltageRatioTesterParser()
        val result = parser.parse(message)

        // 验证结果
        assertNotNull("解析结果不应为null", result)
        assertTrue("结果应该是VoltageRatioMeasurementData类型", result is VoltageRatioMeasurementData)

        val data = result as VoltageRatioMeasurementData


        // 验证分接数据
        assertTrue("应该至少有一个分接数据", data.tapPositions.isNotEmpty())
        println("解析到 ${data.tapPositions.size} 个分接")

        // 打印所有分接数据
        data.tapPositions.forEach { tap ->
            println("\n分接 ${tap.position}:")
            tap.abError?.let { println("  AB误差: $it %") }
            tap.abMeasuredRatio?.let { println("  AB实测变比: $it") }
            tap.abNominalRatio?.let { println("  AB标称变比: $it") }
            tap.bcError?.let { println("  BC误差: $it %") }
            tap.bcMeasuredRatio?.let { println("  BC实测变比: $it") }
            tap.bcNominalRatio?.let { println("  BC标称变比: $it") }
            tap.caError?.let { println("  CA误差: $it %") }
            tap.caMeasuredRatio?.let { println("  CA实测变比: $it") }
            tap.caNominalRatio?.let { println("  CA标称变比: $it") }
        }

        // 验证配置信息
        println("\n配置信息:")
        println("高压接线方式: ${data.highVoltageWiring.displayName}")
        println("低压接线方式: ${data.lowVoltageWiring.displayName}")
        println("组别: ${data.groupNumber}")
        println("极性: ${data.polarity.displayName}")



        // 打印格式化显示
        println("\n=== 格式化显示 ===")
        println(data.formatDisplay())
    }

    /**
     * 测试数据长度不足的情况
     */
    @Test
    fun testInsufficientData() {
        val shortData = ByteArray(5)  // 少于7字节
        val message = ProtocolMessage(
            messageLength = 20,
            commandType = CommandType.GET_CURRENT_DATA,
            dataLength = shortData.size,
            data = shortData,
            crc = 0
        )

        val parser = VoltageRatioTesterParser()
        val result = parser.parse(message)

        assertNull("数据长度不足时应返回null", result)
    }

    /**
     * 测试无有效分接数据的情况
     */
    @Test
    fun testNoValidTapData() {
        // 只有测试时间，没有有效的分接数据
        val data = ByteArray(7 + 31 * 36 + 4) { 0xFF.toByte() }
        
        // 设置测试时间
        data[0] = 0xE9.toByte()
        data[1] = 0x07.toByte()  // 2025年
        data[2] = 0x0A.toByte()  // 10月
        data[3] = 0x12.toByte()  // 18日
        data[4] = 0x0B.toByte()  // 11时
        data[5] = 0x29.toByte()  // 41分
        data[6] = 0x07.toByte()  // 7秒

        val message = ProtocolMessage(
            messageLength = data.size + 15,
            commandType = CommandType.GET_CURRENT_DATA,
            dataLength = data.size,
            data = data,
            crc = 0
        )

        val parser = VoltageRatioTesterParser()
        val result = parser.parse(message)

        assertNull("没有有效分接数据时应返回null", result)
    }
}

