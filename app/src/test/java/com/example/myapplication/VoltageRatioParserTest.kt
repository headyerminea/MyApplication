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
            42 45 47 8A 04 00 00 03 00 7B 04 00 00 
            E9 07 0A 12 0B 29 07 
            64 3B 5F BE 5C 8F FE 41 B8 1E FF 41 
            81 95 43 BE 1F 85 07 42 8F C2 07 42 
            0E 2D F2 BE CD CC 96 41 1F 85 97 41 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            AC 1C 9A 3E 3D 0A 4F 41 66 66 4E 41 
            CF F7 93 BE 0A D7 04 42 71 3D 05 42 
            C5 20 30 BD A4 70 CF 41 1F 85 CF 41 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            E3 A5 1B BD 52 B8 F0 41 CD CC F0 41 
            02 2B 87 3E 5C 8F 7E 41 85 EB 7D 41 
            D5 78 E9 3D 3D 0A F9 41 52 B8 F8 41 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            1B 2F DD 3D D7 A3 92 41 E1 7A 92 41 
            9C C4 E0 BE D7 A3 AE 41 A4 70 AF 41 
            A8 C6 8B 3E EC 51 07 42 C3 F5 06 42 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            BC 74 13 BD 3D 0A 8B 41 B8 1E 8B 41 
            FA 7E EA 3E 71 3D 08 42 9A 99 07 42 
            A4 70 3D 3E B8 1E 07 42 48 E1 06 42 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            05 01 03 02 
            FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 
            70 12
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

        // 验证测试时间
        assertNotNull("测试时间不应为null", data.testTime)
        assertEquals("年份应该是2025", 2025, data.testTime?.year)
        assertEquals("月份应该是10", 10, data.testTime?.monthValue)
        assertEquals("日期应该是18", 18, data.testTime?.dayOfMonth)
        assertEquals("小时应该是11", 11, data.testTime?.hour)
        assertEquals("分钟应该是41", 41, data.testTime?.minute)
        assertEquals("秒应该是7", 7, data.testTime?.second)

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

        // 验证接线方式
        assertEquals("高压接线方式应该是Z-", 
            VoltageRatioMeasurementData.WiringMode.ZN, data.highVoltageWiring)
        assertEquals("低压接线方式应该是D-", 
            VoltageRatioMeasurementData.WiringMode.D, data.lowVoltageWiring)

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

