package com.example.myapplication.util

import android.content.Context
import android.os.Environment
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.*

/**
 * 原始报文记录器
 * 用于记录和导出原始收发报文，方便排查问题
 */
class RawDataLogger(private val context: Context) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
    private val fileNameFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())

    // 报文记录列表
    private val dataLogs = mutableListOf<DataLog>()

    // 是否启用记录
    var isEnabled: Boolean = false

    companion object {
        private const val TAG = "RawDataLogger"
    }

    /**
     * 记录发送的数据
     */
    fun logSent(data: ByteArray, description: String = "") {
        if (!isEnabled) return

        synchronized(dataLogs) {
            dataLogs.add(
                DataLog(
                    timestamp = System.currentTimeMillis(),
                    direction = Direction.SENT,
                    data = data,
                    description = description
                )
            )
            Log.d(TAG, "========== 记录发送数据 ==========")
            Log.d(TAG, "字节数: ${data.size}")
            if (description.isNotEmpty()) {
                Log.d(TAG, "描述: $description")
            }
            Log.d(TAG, "HEX: ${data.joinToString(" ") { "%02X".format(it) }}")
            Log.d(TAG, "====================================")
        }
    }

    /**
     * 记录接收的数据
     */
    fun logReceived(data: ByteArray, description: String = "") {
        if (!isEnabled) return

        synchronized(dataLogs) {
            dataLogs.add(
                DataLog(
                    timestamp = System.currentTimeMillis(),
                    direction = Direction.RECEIVED,
                    data = data,
                    description = description
                )
            )
            Log.d(TAG, "========== 记录接收数据 ==========")
            Log.d(TAG, "字节数: ${data.size}")
            if (description.isNotEmpty()) {
                Log.d(TAG, "描述: $description")
            }
            Log.d(TAG, "HEX: ${data.joinToString(" ") { "%02X".format(it) }}")
            Log.d(TAG, "====================================")
        }
    }

    /**
     * 记录解析事件（成功或失败）
     */
    fun logParseEvent(
        data: ByteArray,
        parseType: String,
        success: Boolean,
        result: String? = null,
        error: String? = null,
        exception: Throwable? = null
    ) {
        if (!isEnabled) return

        synchronized(dataLogs) {
            val errorDetail = if (exception != null) {
                val sw = StringWriter()
                exception.printStackTrace(PrintWriter(sw))
                "$error\n堆栈跟踪:\n$sw"
            } else {
                error
            }

            dataLogs.add(
                DataLog(
                    timestamp = System.currentTimeMillis(),
                    direction = Direction.PARSE_EVENT,
                    data = data,
                    description = parseType,
                    parseSuccess = success,
                    parseResult = result,
                    parseError = errorDetail
                )
            )

            if (success) {
                Log.d(TAG, "✓ 解析成功: $parseType - $result")
            } else {
                Log.w(TAG, "✗ 解析失败: $parseType - $error", exception)
            }
        }
    }

    /**
     * 记录一般事件或错误
     */
    fun logEvent(message: String, isError: Boolean = false, exception: Throwable? = null) {
        if (!isEnabled) return

        synchronized(dataLogs) {
            val detail = if (exception != null) {
                val sw = StringWriter()
                exception.printStackTrace(PrintWriter(sw))
                "$message\n异常详情:\n$sw"
            } else {
                message
            }

            dataLogs.add(
                DataLog(
                    timestamp = System.currentTimeMillis(),
                    direction = Direction.EVENT,
                    data = ByteArray(0),
                    description = detail,
                    parseSuccess = !isError
                )
            )

            if (isError) {
                Log.e(TAG, "事件(错误): $message", exception)
            } else {
                Log.i(TAG, "事件: $message")
            }
        }
    }

    /**
     * 获取所有记录
     */
    fun getLogs(): List<DataLog> {
        synchronized(dataLogs) {
            return dataLogs.toList()
        }
    }

    /**
     * 清空记录
     */
    fun clear() {
        synchronized(dataLogs) {
            dataLogs.clear()
            Log.d(TAG, "清空所有记录")
        }
    }

    /**
     * 导出记录到文件
     * @return 导出的文件路径，失败返回null
     */
    suspend fun exportToFile(): Result<String> = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "开始导出原始报文...")

            val logs = getLogs()
            if (logs.isEmpty()) {
                Log.w(TAG, "导出失败: 没有可导出的数据")
                return@withContext Result.failure(IllegalStateException("没有可导出的数据"))
            }

            Log.d(TAG, "准备导出 ${logs.size} 条记录")

            // 创建导出目录
            val exportDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                "BluetoothLogs"
            )
            if (!exportDir.exists()) {
                val created = exportDir.mkdirs()
                Log.d(TAG, "创建导出目录: ${exportDir.absolutePath}, 结果: $created")
            }

            // 生成文件名
            val fileName = "bluetooth_log_${fileNameFormat.format(Date())}.txt"
            val file = File(exportDir, fileName)
            Log.d(TAG, "导出文件路径: ${file.absolutePath}")

            // 写入内容
            file.bufferedWriter().use { writer ->
                writer.write("=" * 80 + "\n")
                writer.write("蓝牙通信原始报文记录\n")
                writer.write("=" * 80 + "\n")
                writer.write("导出时间: ${dateFormat.format(Date())}\n")
                writer.write("记录数量: ${logs.size}\n")
                writer.write("=" * 80 + "\n\n")

                logs.forEachIndexed { index, log ->
                    writer.write("\n")
                    writer.write("=" * 80 + "\n")
                    writer.write("记录 #${index + 1}\n")
                    writer.write("=" * 80 + "\n")
                    writer.write("时间: ${dateFormat.format(Date(log.timestamp))}\n")
                    writer.write("类型: ${log.direction.displayName}\n")

                    if (log.description.isNotEmpty()) {
                        writer.write("描述: ${log.description}\n")
                    }

                    when (log.direction) {
                        Direction.SENT, Direction.RECEIVED -> {
                            writer.write("原始数据长度: ${log.data.size} 字节\n")
                            writer.write("-" * 80 + "\n")
                            writer.write("\n原始数据 HEX:\n")
                            writer.write(log.toHexStringOnly())
                            writer.write("\n")
                        }
                        Direction.PARSE_EVENT -> {
                            writer.write("解析状态: ${if (log.parseSuccess == true) "✓ 成功" else "✗ 失败"}\n")
                            writer.write("原始数据长度: ${log.data.size} 字节\n")

                            if (log.parseSuccess == true && log.parseResult != null) {
                                writer.write("-" * 80 + "\n")
                                writer.write("\n解析结果:\n")
                                writer.write(log.parseResult)
                                writer.write("\n")
                            }

                            if (log.parseSuccess == false && log.parseError != null) {
                                writer.write("-" * 80 + "\n")
                                writer.write("\n错误信息:\n${log.parseError}\n")
                            }

                            if (log.data.isNotEmpty()) {
                                writer.write("-" * 80 + "\n")
                                writer.write("\n原始数据 HEX:\n")
                                writer.write(log.toHexStringOnly())
                                writer.write("\n")
                            }
                        }
                        Direction.EVENT -> {
                            writer.write("状态: ${if (log.parseSuccess == true) "正常" else "错误"}\n")
                        }
                    }

                    writer.write("=" * 80 + "\n")
                }

                writer.write("\n\n")
                writer.write("=" * 80 + "\n")
                writer.write("导出完成\n")
                writer.write("=" * 80 + "\n")
            }

            Log.i(TAG, "导出成功: ${file.absolutePath}, 文件大小: ${file.length()} 字节")
            Result.success(file.absolutePath)
        } catch (e: Exception) {
            Log.e(TAG, "导出失败", e)
            Result.failure(e)
        }
    }

    /**
     * 格式化显示所有记录
     */
    fun formatLogs(): String {
        val logs = getLogs()
        if (logs.isEmpty()) {
            return "暂无记录"
        }

        return buildString {
            appendLine("=== 蓝牙通信记录 (共${logs.size}条) ===\n")

            logs.forEachIndexed { index, log ->
                appendLine("[$index] ${log.direction.displayName} - ${dateFormat.format(Date(log.timestamp))}")

                if (log.description.isNotEmpty()) {
                    appendLine("描述: ${log.description}")
                }

                when (log.direction) {
                    Direction.SENT, Direction.RECEIVED -> {
                        appendLine("长度: ${log.data.size} 字节")
                        appendLine("HEX: ${log.toHexString()}")
                    }
                    Direction.PARSE_EVENT -> {
                        appendLine("解析: ${if (log.parseSuccess == true) "✓ 成功" else "✗ 失败"}")
                        if (log.parseSuccess == true && log.parseResult != null) {
                            appendLine("结果: ${log.parseResult}")
                        }
                        if (log.parseSuccess == false && log.parseError != null) {
                            appendLine("错误: ${log.parseError}")
                        }
                    }
                    Direction.EVENT -> {
                        // 描述已经在上面显示了
                    }
                }

                appendLine()
            }
        }
    }

    /**
     * 数据记录
     */
    data class DataLog(
        val timestamp: Long,
        val direction: Direction,
        val data: ByteArray,
        val description: String = "",
        val parseSuccess: Boolean? = null,
        val parseResult: String? = null,
        val parseError: String? = null
    ) {
        /**
         * 只输出纯HEX，方便复制做单元测试
         * 一长串连续的HEX字符串，用空格分隔
         */
        fun toHexStringOnly(): String {
            if (data.isEmpty()) return "(无数据)"

            // 一长串HEX，用空格分隔
            return data.joinToString(" ") { "%02X".format(it) }
        }

        fun toHexString(): String {
            if (data.isEmpty()) return "(无数据)"

            // 每16字节一行，格式化输出
            return data.asSequence()
                .chunked(16)
                .mapIndexed { lineIndex, chunk ->
                    val offset = lineIndex * 16
                    val hex = chunk.joinToString(" ") { "%02X".format(it) }
                    val ascii = chunk.joinToString("") { byte ->
                        val char = byte.toInt() and 0xFF
                        if (char in 32..126) char.toChar().toString() else "."
                    }
                    "%04X: %-48s  %s".format(offset, hex, ascii)
                }
                .joinToString("\n")
        }

        fun toAsciiString(): String {
            if (data.isEmpty()) return "(无数据)"

            return data.joinToString("") { byte ->
                val char = byte.toInt() and 0xFF
                if (char in 32..126) char.toChar().toString() else "."
            }
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as DataLog

            if (timestamp != other.timestamp) return false
            if (direction != other.direction) return false
            if (!data.contentEquals(other.data)) return false
            if (description != other.description) return false
            if (parseSuccess != other.parseSuccess) return false
            if (parseResult != other.parseResult) return false
            if (parseError != other.parseError) return false

            return true
        }

        override fun hashCode(): Int {
            var result = timestamp.hashCode()
            result = 31 * result + direction.hashCode()
            result = 31 * result + data.contentHashCode()
            result = 31 * result + description.hashCode()
            result = 31 * result + (parseSuccess?.hashCode() ?: 0)
            result = 31 * result + (parseResult?.hashCode() ?: 0)
            result = 31 * result + (parseError?.hashCode() ?: 0)
            return result
        }
    }

    /**
     * 数据方向/类型
     */
    enum class Direction(val displayName: String) {
        SENT("发送"),
        RECEIVED("接收"),
        PARSE_EVENT("解析"),
        EVENT("事件")
    }
}

private operator fun String.times(n: Int): String = this.repeat(n)

