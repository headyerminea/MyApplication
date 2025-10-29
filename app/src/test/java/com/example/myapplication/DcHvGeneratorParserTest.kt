package com.example.myapplication

import com.example.myapplication.model.CommandType
import com.example.myapplication.model.InstrumentType
import com.example.myapplication.model.ProtocolMessage
import com.example.myapplication.parser.DcHvGeneratorParser
import com.example.myapplication.parser.DcHvGeneratorMeasurementData
import org.junit.Test
import org.junit.Assert.*

/**
 * 直流高压发生器解析器单元测试
 * 测试 DcHvGeneratorParser 的 parse 方法
 */
class DcHvGeneratorParserTest {

    /**
     * 将十六进制字符串转换为字节数组
     * 支持空格分隔的十六进制字符串
     */
    private fun hexStringToByteArray(hexString: String): ByteArray {
        val cleanHex = hexString.replace("\\s+".toRegex(), "")
        return cleanHex.chunked(2)
            .map { it.toInt(16).toByte() }
            .toByteArray()
    }

    @Test
    fun testDcHvGeneratorParser() {
        println("========== 直流高压发生器解析器测试 ==========")
        
        // ============================================================
        // 请在这里填写完整的报文数据（十六进制格式）
        // 格式说明：
        // - 可以使用空格分隔，方便阅读
        // - 报文结构：BEG(3字节) + 报文长度(4字节) + 命令字(2字节) + 数据区长度(4字节) + 数据区(N字节) + CRC(2字节)
        // 
        // 数据区格式（根据表D.15/D.2）：
        // [0:6]   测试时间 7字节 (年2字节 + 月1字节 + 日1字节 + 时1字节 + 分1字节 + 秒1字节)
        // [7:10]  试验电压 4字节 float
        // [11:11] 试验电压单位 1字节
        // [12:15] 试验电流 4字节 float
        // [16:16] 试验电流单位 1字节
        // [17:20] 75%电压值 4字节 float
        // [21:21] 75%电压单位 1字节
        // [22:25] 75%电流值 4字节 float
        // [26:26] 75%电流单位 1字节
        // [27:28] 试验维持时间 2字节 uint16
        // [29:29] 时间单位 1字节
        // ============================================================
        
        val hexData = """
42 45 47 4D 00 00 00 03 00 3E 00 00 00 E9 07 0A 1C 0B 1C 17 00 58 98 47 05 00 00 80 44 0B 00 E8 64 47 05 00 00 C0 40 0B FF FF 28 FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 77 BD
        """.trimIndent()
        
        // ============================================================
        // 以下是测试代码，无需修改
        // ============================================================
        
        println("\n原始报文（十六进制）：")
        println(hexData)
        
        val rawBytes = hexStringToByteArray(hexData)
        
        println("\n原始报文长度: ${rawBytes.size} 字节")
        println("完整报文: ${rawBytes.joinToString(" ") { "%02X".format(it) }}")
        
        // 提取数据区
        // 报文结构: BEG(3) + 长度(4) + 命令字(2) + 数据长度(4) = 13字节头部
        val dataStart = 13
        val dataEnd = rawBytes.size - 2  // 减去2字节CRC
        val dataBytes = rawBytes.copyOfRange(dataStart, dataEnd)
        
        println("\n数据区长度: ${dataBytes.size} 字节")
        println("数据区内容: ${dataBytes.joinToString(" ") { "%02X".format(it) }}")
        
        // 创建ProtocolMessage
        val message = ProtocolMessage(
            messageLength = rawBytes.size,
            commandType = CommandType.GET_CURRENT_DATA,
            dataLength = dataBytes.size,
            data = dataBytes,
            crc = 0x0000  // 测试时CRC不重要
        )
        
        println("\n开始解析...")
        
        // 创建解析器并解析
        val parser = DcHvGeneratorParser()
        val result = parser.parse(message)
        
        // 验证解析结果
        assertNotNull("解析结果不应为null", result)
        assertTrue("解析结果应为 DcHvGeneratorMeasurementData 类型", 
            result is DcHvGeneratorMeasurementData)
        
        val data = result as DcHvGeneratorMeasurementData
        
        println("\n========== 解析结果 ==========")
        println(data.formatDisplay())
        
        println("\n========== 解析结果（带原始数据） ==========")
        println(data.formatDisplayWithRawData(dataBytes))
        
        // 验证基本字段
        assertEquals("仪器类型应为直流高压发生器", 
            InstrumentType.DC_HV_GENERATOR, data.instrumentType)
        
        // 验证测试时间
        assertNotNull("测试时间不应为null", data.testTime)
        println("\n测试时间: ${data.testTime}")
        
        // 验证试验电压
        if (data.testVoltage != null) {
            println("试验电压: ${data.testVoltage} ${data.testVoltageUnit?.symbol ?: ""}")
        }
        
        // 验证试验电流
        if (data.testCurrent != null) {
            println("试验电流: ${data.testCurrent} ${data.testCurrentUnit?.symbol ?: ""}")
        }
        
        // 验证75%电压值
        if (data.voltage75Percent != null) {
            println("75%电压值: ${data.voltage75Percent} ${data.voltage75PercentUnit?.symbol ?: ""}")
        }
        
        // 验证75%电流值
        if (data.current75Percent != null) {
            println("75%电流值: ${data.current75Percent} ${data.current75PercentUnit?.symbol ?: ""}")
        }
        
        // 验证试验维持时间
        if (data.testDuration != null) {
            println("试验维持时间: ${data.testDuration} ${data.durationUnit?.symbol ?: ""}")
        }
        
        println("\n========== 测试完成 ==========")
    }
    
    @Test
    fun testDcHvGeneratorParser_EmptyData() {
        println("========== 测试空数据 ==========")
        
        // 创建空数据的ProtocolMessage
        val message = ProtocolMessage(
            messageLength = 15,
            commandType = CommandType.GET_CURRENT_DATA,
            dataLength = 0,
            data = ByteArray(0),
            crc = 0x0000
        )
        
        val parser = DcHvGeneratorParser()
        val result = parser.parse(message)
        
        // 空数据应该返回null
        assertNull("空数据应返回null", result)
        
        println("测试通过：空数据正确返回null")
    }
    
    @Test
    fun testDcHvGeneratorParser_InsufficientData() {
        println("========== 测试数据长度不足 ==========")
        
        // 创建数据长度不足的ProtocolMessage（少于30字节）
        val insufficientData = ByteArray(20) { 0xFF.toByte() }
        val message = ProtocolMessage(
            messageLength = 15 + 20,
            commandType = CommandType.GET_CURRENT_DATA,
            dataLength = 20,
            data = insufficientData,
            crc = 0x0000
        )
        
        val parser = DcHvGeneratorParser()
        val result = parser.parse(message)
        
        // 数据长度不足应该返回null
        assertNull("数据长度不足应返回null", result)
        
        println("测试通过：数据长度不足正确返回null")
    }
}

