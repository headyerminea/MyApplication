package com.example.myapplication

import com.example.myapplication.model.CommandType
import com.example.myapplication.model.InstrumentType
import com.example.myapplication.model.ProtocolMessage
import com.example.myapplication.parser.WindingDeformationComprehensiveTesterParser
import com.example.myapplication.parser.WindingDeformationFrequencyResponseMeasurementData
import org.junit.Test
import org.junit.Assert.*

/**
 * 绕组综合变形测试仪解析器单元测试
 * 测试 WindingDeformationComprehensiveTesterParser 的 parse 方法
 */
class WindingDeformationComprehensiveTesterParserTest {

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
    fun testWindingDeformationComprehensiveTesterParser() {
        println("========== 绕组综合变形测试仪解析器测试 ==========")

        // ============================================================
        // 请在这里填写完整的报文数据（十六进制格式）
        // 格式说明：
        // - 可以使用空格分隔，方便阅读
        // - 报文结构：BEG(3字节) + 报文长度(4字节) + 命令字(2字节) + 数据区长度(4字节) + 数据区(N字节) + CRC(2字节)
        //
        // 数据区格式（根据表D.1 - 频率响应法）：
        // [0:6]   测试时间 7字节 (年2字节 + 月1字节 + 日1字节 + 时1字节 + 分1字节 + 秒1字节)
        // [7:7]   测试方法 1字节
        // [8:8]   扫描方式 1字节
        // [9:9]   测试绕组 1字节 char
        // [10:10] 分接位置 1字节
        // [11:12] 激励端与响应端（曲线1）2字节
        // [13:14] 激励端与响应端（曲线2）2字节
        // [15:16] 激励端与响应端（曲线3）2字节
        // [17:20] 频响曲线点数N 4字节 float
        // [21:20+4*N] 扫描频点序列 4*N字节
        // [21+4*N:20+8*N] 扫频幅值曲线1 4*N字节
        // [21+8*N:20+12*N] 扫频幅值曲线2 4*N字节
        // [21+12*N:20+16*N] 扫频幅值曲线3 4*N字节
        // [21+16*N:24+16*N] 低频段相关系数（1&2）4字节 float
        // [25+16*N:25+16*N] 低频段相关系数（1&2）变形程度 1字节
        // [26+16*N:29+16*N] 低频段相关系数（1&3）4字节 float
        // [30+16*N:30+16*N] 低频段相关系数（1&3）变形程度 1字节
        // [31+16*N:34+16*N] 低频段相关系数（2&3）4字节 float
        // [35+16*N:35+16*N] 低频段相关系数（2&3）变形程度 1字节
        // [36+16*N:39+16*N] 中频段相关系数（1&2）4字节 float
        // [40+16*N:40+16*N] 中频段相关系数（1&2）变形程度 1字节
        // [41+16*N:44+16*N] 中频段相关系数（1&3）4字节 float
        // [45+16*N:45+16*N] 中频段相关系数（1&3）变形程度 1字节
        // [46+16*N:49+16*N] 中频段相关系数（2&3）4字节 float
        // [50+16*N:50+16*N] 中频段相关系数（2&3）变形程度 1字节
        // [51+16*N:54+16*N] 高频段相关系数（1&2）4字节 float
        // [55+16*N:55+16*N] 高频段相关系数（1&2）变形程度 1字节
        // [56+16*N:59+16*N] 高频段相关系数（1&3）4字节 float
        // [60+16*N:60+16*N] 高频段相关系数（1&3）变形程度 1字节
        // [61+16*N:64+16*N] 高频段相关系数（2&3）4字节 float
        // [65+16*N:65+16*N] 高频段相关系数（2&3）变形程度 1字节
        // [66+16*N:69+16*N] 全频段相关系数（1&2）4字节 float
        // [70+16*N:70+16*N] 全频段相关系数（1&2）变形程度 1字节
        // [71+16*N:74+16*N] 全频段相关系数（1&3）4字节 float
        // [75+16*N:75+16*N] 全频段相关系数（1&3）变形程度 1字节
        // [76+16*N:79+16*N] 全频段相关系数（2&3）4字节 float
        // [80+16*N:80+16*N] 全频段相关系数（2&3）变形程度 1字节
        // [81+16*N:112+16*N] 预留 32字节（忽略）
        // ============================================================

        val hexData = """
            42 45 47 80 00 00 00 03 00 71 00 00 00 E9 07 0A 1C 11 30 24 00 02 48 FF 41 4F 42 4F 43 4F 00 00 00 00 14 AE 87 40 FF 5C 8F 8A 40 FF E1 7A 84 40 FF 71 3D AA 40 FF E1 7A A4 40 FF D7 A3 A8 40 FF 1F 85 9B 40 FF C3 F5 90 40 FF E1 7A 8C 40 FF 00 00 B0 40 00 85 EB A9 40 00 AE 47 A9 40 00 FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF 0E 23
        """.trimIndent()

        if (hexData.isBlank()) {
            println("⚠️  请填写十六进制报文数据")
            println("可以从设备日志中复制原始报文，粘贴到上面的 hexData 变量中")
            return
        }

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
        val parser = WindingDeformationComprehensiveTesterParser()
        val result = parser.parse(message)

        // 验证解析结果
        assertNotNull("解析结果不应为null", result)
        assertTrue("解析结果应为 WindingDeformationFrequencyResponseMeasurementData 类型",
            result is WindingDeformationFrequencyResponseMeasurementData)

        val data = result as WindingDeformationFrequencyResponseMeasurementData

        println("\n========== 解析结果 ==========")
        println(data.formatDisplay())

        println("\n========== 解析结果（带原始数据） ==========")
        println(data.formatDisplayWithRawData(dataBytes))

        // 验证基本字段
        assertEquals("仪器类型应为绕组综合变形测试仪",
            InstrumentType.WINDING_DEFORMATION_COMPREHENSIVE_TESTER, data.instrumentType)

        // 验证测试时间
        assertNotNull("测试时间不应为null", data.testTime)
        println("\n测试时间: ${data.testTime}")

        // 验证测试方法
        println("测试方法: ${data.testMethod.displayName}")

        // 验证扫描方式
        println("扫描方式: ${data.scanMode.displayName}")

        // 验证测试绕组
        println("测试绕组: ${data.testWinding}")

        // 验证分接位置
        data.tapPosition?.let {
            if (it != 0xFF) println("分接位置: $it")
            else println("分接位置: 无分接")
        }

        // 验证激励端与响应端
        println("\n激励端与响应端:")
        println("  曲线1: ${data.curve1Excitation} → ${data.curve1Response}")
        println("  曲线2: ${data.curve2Excitation} → ${data.curve2Response}")
        println("  曲线3: ${data.curve3Excitation} → ${data.curve3Response}")

        // 验证频响曲线点数
        println("\n频响曲线点数: ${data.frequencyPointCount}")

        // 验证频率序列和幅值曲线
        if (data.frequencyPointCount > 0) {
            if (data.frequencySequence != null && data.amplitudeCurve1 != null &&
                data.amplitudeCurve2 != null && data.amplitudeCurve3 != null) {
                println("频率序列数据点数: ${data.frequencySequence.size}")
                println("幅值曲线1数据点数: ${data.amplitudeCurve1.size}")
                println("幅值曲线2数据点数: ${data.amplitudeCurve2.size}")
                println("幅值曲线3数据点数: ${data.amplitudeCurve3.size}")

                // 打印前5个数据点
                println("\n前5个数据点:")
                for (i in 0 until minOf(5, data.frequencyPointCount)) {
                    val freq = data.frequencySequence.getOrNull(i)
                    val amp1 = data.amplitudeCurve1.getOrNull(i)
                    val amp2 = data.amplitudeCurve2.getOrNull(i)
                    val amp3 = data.amplitudeCurve3.getOrNull(i)
                    println("  点$i: 频率=$freq Hz, 幅值1=$amp1 dB, 幅值2=$amp2 dB, 幅值3=$amp3 dB")
                }
            }
        }

        // 验证相关系数
        println("\n低频段相关系数:")
        println("  曲线1&2: ${data.lowFreqCorrelation12} ${data.lowFreqCorrelation12Deformation?.let { "(${it.displayName})" } ?: ""}")
        println("  曲线1&3: ${data.lowFreqCorrelation13} ${data.lowFreqCorrelation13Deformation?.let { "(${it.displayName})" } ?: ""}")
        println("  曲线2&3: ${data.lowFreqCorrelation23} ${data.lowFreqCorrelation23Deformation?.let { "(${it.displayName})" } ?: ""}")

        println("\n中频段相关系数:")
        println("  曲线1&2: ${data.midFreqCorrelation12} ${data.midFreqCorrelation12Deformation?.let { "(${it.displayName})" } ?: ""}")
        println("  曲线1&3: ${data.midFreqCorrelation13} ${data.midFreqCorrelation13Deformation?.let { "(${it.displayName})" } ?: ""}")
        println("  曲线2&3: ${data.midFreqCorrelation23} ${data.midFreqCorrelation23Deformation?.let { "(${it.displayName})" } ?: ""}")

        println("\n高频段相关系数:")
        println("  曲线1&2: ${data.highFreqCorrelation12} ${data.highFreqCorrelation12Deformation?.let { "(${it.displayName})" } ?: ""}")
        println("  曲线1&3: ${data.highFreqCorrelation13} ${data.highFreqCorrelation13Deformation?.let { "(${it.displayName})" } ?: ""}")
        println("  曲线2&3: ${data.highFreqCorrelation23} ${data.highFreqCorrelation23Deformation?.let { "(${it.displayName})" } ?: ""}")

        println("\n全频段相关系数:")
        println("  曲线1&2: ${data.fullFreqCorrelation12} ${data.fullFreqCorrelation12Deformation?.let { "(${it.displayName})" } ?: ""}")
        println("  曲线1&3: ${data.fullFreqCorrelation13} ${data.fullFreqCorrelation13Deformation?.let { "(${it.displayName})" } ?: ""}")
        println("  曲线2&3: ${data.fullFreqCorrelation23} ${data.fullFreqCorrelation23Deformation?.let { "(${it.displayName})" } ?: ""}")

        println("\n========== 测试完成 ==========")
    }

    @Test
    fun testWindingDeformationComprehensiveTesterParser_EmptyData() {
        println("========== 测试空数据 ==========")

        // 创建空数据的ProtocolMessage
        val message = ProtocolMessage(
            messageLength = 15,
            commandType = CommandType.GET_CURRENT_DATA,
            dataLength = 0,
            data = ByteArray(0),
            crc = 0x0000
        )

        val parser = WindingDeformationComprehensiveTesterParser()
        val result = parser.parse(message)

        // 空数据应该返回null
        assertNull("空数据应返回null", result)

        println("测试通过：空数据正确返回null")
    }

    @Test
    fun testWindingDeformationComprehensiveTesterParser_InsufficientData() {
        println("========== 测试数据长度不足 ==========")

        // 创建数据长度不足的ProtocolMessage（少于21字节）
        val insufficientData = ByteArray(15) { 0xFF.toByte() }
        val message = ProtocolMessage(
            messageLength = 15 + 15,
            commandType = CommandType.GET_CURRENT_DATA,
            dataLength = 15,
            data = insufficientData,
            crc = 0x0000
        )

        val parser = WindingDeformationComprehensiveTesterParser()
        val result = parser.parse(message)

        // 数据长度不足应该返回ParseFailedMeasurementData
        assertNotNull("数据长度不足应返回错误信息", result)

        println("测试通过：数据长度不足正确返回错误")
    }

    @Test
    fun testWindingDeformationComprehensiveTesterParser_MinimalData() {
        println("========== 测试最小数据（无频响曲线） ==========")

        // 创建最小数据：只有基本信息，没有频响曲线数据
        val minimalData = ByteArray(21 + 80) { 0x00.toByte() }

        // 设置测试时间
        minimalData[0] = 0xE9.toByte()  // 年低字节
        minimalData[1] = 0x07.toByte()  // 年高字节 (2025)
        minimalData[2] = 0x0A.toByte()  // 月 (10)
        minimalData[3] = 0x1C.toByte()  // 日 (28)
        minimalData[4] = 0x0B.toByte()  // 时 (11)
        minimalData[5] = 0x1C.toByte()  // 分 (28)
        minimalData[6] = 0x17.toByte()  // 秒 (23)

        // 设置测试方法 (0x00 = 频率响应法)
        minimalData[7] = 0x00.toByte()

        // 设置扫描方式 (0x01 = 线性扫描)
        minimalData[8] = 0x01.toByte()

        // 设置测试绕组 (H = 高压)
        minimalData[9] = 'H'.code.toByte()

        // 设置分接位置 (0xFF = 无分接)
        minimalData[10] = 0xFF.toByte()

        // 设置激励端与响应端
        minimalData[11] = 'A'.code.toByte()  // 曲线1激励端
        minimalData[12] = 'X'.code.toByte()  // 曲线1响应端
        minimalData[13] = 'B'.code.toByte()  // 曲线2激励端
        minimalData[14] = 'Y'.code.toByte()  // 曲线2响应端
        minimalData[15] = 'C'.code.toByte()  // 曲线3激励端
        minimalData[16] = 'Z'.code.toByte()  // 曲线3响应端

        // 设置频响曲线点数为0
        minimalData[17] = 0x00.toByte()
        minimalData[18] = 0x00.toByte()
        minimalData[19] = 0x00.toByte()
        minimalData[20] = 0x00.toByte()

        // 设置相关系数数据（从位置21开始）
        // 低频段相关系数（1&2）
        minimalData[21] = 0x00.toByte()
        minimalData[22] = 0x00.toByte()
        minimalData[23] = 0x80.toByte()
        minimalData[24] = 0x3F.toByte()  // 1.0f
        minimalData[25] = 0x00.toByte()  // 正常

        // 低频段相关系数（1&3）
        minimalData[26] = 0x00.toByte()
        minimalData[27] = 0x00.toByte()
        minimalData[28] = 0x80.toByte()
        minimalData[29] = 0x3F.toByte()  // 1.0f
        minimalData[30] = 0x00.toByte()  // 正常

        // 低频段相关系数（2&3）
        minimalData[31] = 0x00.toByte()
        minimalData[32] = 0x00.toByte()
        minimalData[33] = 0x80.toByte()
        minimalData[34] = 0x3F.toByte()  // 1.0f
        minimalData[35] = 0x00.toByte()  // 正常

        // 中频段相关系数（1&2）
        minimalData[36] = 0x00.toByte()
        minimalData[37] = 0x00.toByte()
        minimalData[38] = 0x80.toByte()
        minimalData[39] = 0x3F.toByte()  // 1.0f
        minimalData[40] = 0x00.toByte()  // 正常

        // 中频段相关系数（1&3）
        minimalData[41] = 0x00.toByte()
        minimalData[42] = 0x00.toByte()
        minimalData[43] = 0x80.toByte()
        minimalData[44] = 0x3F.toByte()  // 1.0f
        minimalData[45] = 0x00.toByte()  // 正常

        // 中频段相关系数（2&3）
        minimalData[46] = 0x00.toByte()
        minimalData[47] = 0x00.toByte()
        minimalData[48] = 0x80.toByte()
        minimalData[49] = 0x3F.toByte()  // 1.0f
        minimalData[50] = 0x00.toByte()  // 正常

        // 高频段相关系数（1&2）
        minimalData[51] = 0x00.toByte()
        minimalData[52] = 0x00.toByte()
        minimalData[53] = 0x80.toByte()
        minimalData[54] = 0x3F.toByte()  // 1.0f
        minimalData[55] = 0x00.toByte()  // 正常

        // 高频段相关系数（1&3）
        minimalData[56] = 0x00.toByte()
        minimalData[57] = 0x00.toByte()
        minimalData[58] = 0x80.toByte()
        minimalData[59] = 0x3F.toByte()  // 1.0f
        minimalData[60] = 0x00.toByte()  // 正常

        // 高频段相关系数（2&3）
        minimalData[61] = 0x00.toByte()
        minimalData[62] = 0x00.toByte()
        minimalData[63] = 0x80.toByte()
        minimalData[64] = 0x3F.toByte()  // 1.0f
        minimalData[65] = 0x00.toByte()  // 正常

        // 全频段相关系数（1&2）
        minimalData[66] = 0x00.toByte()
        minimalData[67] = 0x00.toByte()
        minimalData[68] = 0x80.toByte()
        minimalData[69] = 0x3F.toByte()  // 1.0f
        minimalData[70] = 0x00.toByte()  // 正常

        // 全频段相关系数（1&3）
        minimalData[71] = 0x00.toByte()
        minimalData[72] = 0x00.toByte()
        minimalData[73] = 0x80.toByte()
        minimalData[74] = 0x3F.toByte()  // 1.0f
        minimalData[75] = 0x00.toByte()  // 正常

        // 全频段相关系数（2&3）
        minimalData[76] = 0x00.toByte()
        minimalData[77] = 0x00.toByte()
        minimalData[78] = 0x80.toByte()
        minimalData[79] = 0x3F.toByte()  // 1.0f
        minimalData[80] = 0x00.toByte()  // 正常

        val message = ProtocolMessage(
            messageLength = minimalData.size + 15,
            commandType = CommandType.GET_CURRENT_DATA,
            dataLength = minimalData.size,
            data = minimalData,
            crc = 0x0000
        )

        val parser = WindingDeformationComprehensiveTesterParser()
        val result = parser.parse(message)

        assertNotNull("最小数据应该解析成功", result)
        assertTrue("结果应该是WindingDeformationFrequencyResponseMeasurementData类型",
            result is WindingDeformationFrequencyResponseMeasurementData)

        val data = result as WindingDeformationFrequencyResponseMeasurementData

        // 验证基本信息
        assertEquals("仪器类型应为绕组综合变形测试仪",
            InstrumentType.WINDING_DEFORMATION_COMPREHENSIVE_TESTER, data.instrumentType)
        assertEquals("频响曲线点数应为0", 0, data.frequencyPointCount)
        assertEquals("测试绕组应为H", 'H', data.testWinding)

        println("测试通过：最小数据解析成功")
        println(data.formatDisplay())
    }
}