package com.example.myapplication

import com.example.myapplication.protocol.CRC16
import org.junit.Test
import org.junit.Assert.*

/**
 * CRC16计算测试
 * 用于验证接收到的报文CRC是否正确
 */
class CRC16Test {

    /**
     * 测试实际接收到的报文CRC
     * 
     * 接收到的完整报文（17字节）：
     * 42 45 47 10 00 00 00 01 00 02 00 00 00 0F 01 92 B6
     * 
     * 报文结构分析：
     * - [0-2]   报文头: 42 45 47 ("BEG")
     * - [3-6]   报文长度: 10 00 00 00 (小端序) = 0x00000010 = 16字节
     * - [7-8]   命令字: 01 00 (小端序) = 0x0001 (REQUEST_CONNECT)
     * - [9-12]  数据区长度: 02 00 00 00 (小端序) = 0x00000002 = 2字节
     * - [13-14] 数据区: 0F 01 (仪器类型=0x0F, 状态=0x01)
     * - [15-16] CRC: 92 B6 (小端序) = 0xB692
     * 
     * 问题：报文长度字段是16，但实际报文有17字节！
     */
    @Test
    fun testReceivedMessageCRC() {
        println("========== CRC16 测试：实际接收报文 ==========")
        
        // 完整接收到的报文
        val fullMessage = byteArrayOf(
            0x42, 0x45, 0x47,                   // "BEG"
            0x10, 0x00, 0x00, 0x00,             // 报文长度 = 16
            0x01, 0x00,                         // 命令字 = 0x0001
            0x02, 0x00, 0x00, 0x00,             // 数据区长度 = 2
            0x0F, 0x01,                         // 数据区
            0x92.toByte(), 0xB6.toByte()        // CRC
        )
        
        println("完整报文长度: ${fullMessage.size} 字节")
        println("完整报文(HEX): ${fullMessage.joinToString(" ") { "%02X".format(it) }}")
        
        // 提取报文长度字段
        val messageLengthField = (fullMessage[3].toInt() and 0xFF) or
                                 ((fullMessage[4].toInt() and 0xFF) shl 8) or
                                 ((fullMessage[5].toInt() and 0xFF) shl 16) or
                                 ((fullMessage[6].toInt() and 0xFF) shl 24)
        println("\n报文长度字段值: $messageLengthField 字节")
        println("实际接收字节数: ${fullMessage.size} 字节")
        println("差异: ${fullMessage.size - messageLengthField} 字节")
        
        // 提取接收到的CRC（最后2字节，小端序）
        val receivedCrcLow = fullMessage[15].toInt() and 0xFF
        val receivedCrcHigh = fullMessage[16].toInt() and 0xFF
        val receivedCrc = (receivedCrcHigh shl 8) or receivedCrcLow
        println("\n接收到的CRC: 0x${receivedCrc.toString(16).uppercase()}")
        println("  低字节: 0x${receivedCrcLow.toString(16).uppercase()}")
        println("  高字节: 0x${receivedCrcHigh.toString(16).uppercase()}")
        
        // 测试1: 按照报文长度字段计算（前16字节，不包含最后的CRC）
        println("\n========== 测试1: 按报文长度字段（16字节）计算 ==========")
        val dataForCrc1 = fullMessage.copyOfRange(0, 16)
        println("用于CRC计算的数据长度: ${dataForCrc1.size} 字节")
        println("用于CRC计算的数据(HEX): ${dataForCrc1.joinToString(" ") { "%02X".format(it) }}")
        val calculatedCrc1 = CRC16.calculate(dataForCrc1)
        println("计算得到的CRC: 0x${calculatedCrc1.toString(16).uppercase()}")
        println("CRC匹配: ${calculatedCrc1 == receivedCrc}")
        
        // 测试2: 按实际报文长度-2计算（前15字节）
        println("\n========== 测试2: 按实际长度-2（15字节）计算 ==========")
        val dataForCrc2 = fullMessage.copyOfRange(0, 15)
        println("用于CRC计算的数据长度: ${dataForCrc2.size} 字节")
        println("用于CRC计算的数据(HEX): ${dataForCrc2.joinToString(" ") { "%02X".format(it) }}")
        val calculatedCrc2 = CRC16.calculate(dataForCrc2)
        println("计算得到的CRC: 0x${calculatedCrc2.toString(16).uppercase()}")
        println("CRC匹配: ${calculatedCrc2 == receivedCrc}")
        
        // 测试3: 如果报文长度应该是17
        println("\n========== 测试3: 假设报文长度应该是17 ==========")
        val correctedMessage = byteArrayOf(
            0x42, 0x45, 0x47,                   // "BEG"
            0x11, 0x00, 0x00, 0x00,             // 报文长度 = 17
            0x01, 0x00,                         // 命令字 = 0x0001
            0x02, 0x00, 0x00, 0x00,             // 数据区长度 = 2
            0x0F, 0x01,                         // 数据区
            0x92.toByte(), 0xB6.toByte()        // CRC
        )
        val dataForCrc3 = correctedMessage.copyOfRange(0, 15)
        println("用于CRC计算的数据长度: ${dataForCrc3.size} 字节")
        println("用于CRC计算的数据(HEX): ${dataForCrc3.joinToString(" ") { "%02X".format(it) }}")
        val calculatedCrc3 = CRC16.calculate(dataForCrc3)
        println("计算得到的CRC: 0x${calculatedCrc3.toString(16).uppercase()}")
        println("CRC匹配: ${calculatedCrc3 == receivedCrc}")
        
        // 测试4: 尝试不同的CRC计算范围
        println("\n========== 测试4: 尝试其他可能的CRC范围 ==========")
        for (endIndex in 13..16) {
            val testData = fullMessage.copyOfRange(0, endIndex)
            val testCrc = CRC16.calculate(testData)
            println("前${endIndex}字节 CRC: 0x${testCrc.toString(16).uppercase()} - 匹配: ${testCrc == receivedCrc}")
        }
        

    }
    
    /**
     * 测试标准的连接确认报文CRC
     * 按照协议文档，连接确认报文应该是17字节
     */
    @Test
    fun testStandardConnectConfirmCRC() {
        println("\n========== CRC16 测试：标准连接确认报文 ==========")
        
        // 按照协议构建标准报文（17字节）
        // 报文长度 = 3(头) + 4(长度) + 2(命令) + 4(数据长度) + 2(数据) + 2(CRC) = 17
        val messageWithoutCrc = byteArrayOf(
            0x42, 0x45, 0x47,                   // "BEG"
            0x11, 0x00, 0x00, 0x00,             // 报文长度 = 17
            0x01, 0x00,                         // 命令字 = 0x0001
            0x02, 0x00, 0x00, 0x00,             // 数据区长度 = 2
            0x0F, 0x01                          // 数据区
        )
        
        println("不含CRC的报文长度: ${messageWithoutCrc.size} 字节")
        println("不含CRC的报文(HEX): ${messageWithoutCrc.joinToString(" ") { "%02X".format(it) }}")
        
        val calculatedCrc = CRC16.calculate(messageWithoutCrc)
        println("计算得到的CRC: 0x${calculatedCrc.toString(16).uppercase()}")
        
        val crcLow = calculatedCrc and 0xFF
        val crcHigh = (calculatedCrc shr 8) and 0xFF
        println("CRC低字节: 0x${crcLow.toString(16).uppercase()}")
        println("CRC高字节: 0x${crcHigh.toString(16).uppercase()}")
        
        // 完整报文
        val fullMessage = messageWithoutCrc + byteArrayOf(crcLow.toByte(), crcHigh.toByte())
        println("\n完整报文(HEX): ${fullMessage.joinToString(" ") { "%02X".format(it) }}")
        println("完整报文长度: ${fullMessage.size} 字节")
    }
    
    /**
     * 测试报文长度字段为16的情况
     */
    @Test
    fun testMessageLengthField16() {
        println("\n========== CRC16 测试：报文长度字段=16 ==========")
        
        // 如果报文长度字段是16，那么报文应该只有16字节
        // 这意味着：3(头) + 4(长度) + 2(命令) + 4(数据长度) + 2(数据) + 1(CRC?) = 16
        // 但CRC应该是2字节，所以这不合理
        
        // 或者理解为：报文长度不包含报文头的3字节？
        // 那么：4(长度) + 2(命令) + 4(数据长度) + 2(数据) + 2(CRC) = 14字节，加上3字节头 = 17字节
        // 但这样报文长度字段应该是14，不是16
        
        // 再或者：报文长度不包含报文长度字段本身的4字节？
        // 那么：3(头) + 2(命令) + 4(数据长度) + 2(数据) + 2(CRC) = 13字节，加上4字节长度字段 = 17字节
        // 但这样报文长度字段应该是13，不是16
        
        println("分析：报文长度字段=16，但实际报文17字节")
        println("可能的解释：")
        println("1. 报文长度 = 3(头) + 4(长度) + 2(命令) + 4(数据长度) + 2(数据) + 2(CRC) - 1 = 16")
        println("   这意味着设备计算错误，少算了1字节")
        println("2. 或者CRC只占1字节？但协议明确说是2字节")
        println("3. 或者报文长度的定义与我们理解的不同")
    }
}

