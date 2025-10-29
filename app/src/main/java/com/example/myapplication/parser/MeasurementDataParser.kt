package com.example.myapplication.parser

import com.example.myapplication.model.InstrumentType
import com.example.myapplication.model.ProtocolMessage
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDateTime

// ============================================================================
// 辅助函数：处理未填写字段（全f）
// ============================================================================

/**
 * 检查Float值是否为未填写状态（0xFFFFFFFF转换为Float后是NaN）
 * @param value Float值
 * @return 如果是未填写状态返回"未填写"，否则返回格式化后的数值
 */
fun formatFloatValue(value: Float?): String {
    return when {
        value == null -> "未填写"
        value.isNaN() || value.isInfinite() -> "未填写"
        else -> String.format("%.6f", value).trimEnd('0').trimEnd('.')
    }
}

/**
 * 检查Int值是否为未填写状态（0xFF或0xFFFF或0xFFFFFFFF）
 * @param value Int值
 * @param byteCount 字节数（1、2或4）
 * @return 如果是未填写状态返回"未填写"，否则返回数值字符串
 */
fun formatIntValue(value: Int?, byteCount: Int = 4): String {
    return when {
        value == null -> "未填写"
        byteCount == 1 && value == 0xFF -> "未填写"
        byteCount == 2 && value == 0xFFFF -> "未填写"
        byteCount == 4 && value == 0xFFFFFFFF.toInt() -> "未填写"
        else -> value.toString()
    }
}

/**
 * 检查Byte值是否为未填写状态（0xFF）
 * @param value Byte值
 * @return 如果是未填写状态返回"未填写"，否则返回数值字符串
 */
fun formatByteValue(value: Int?): String {
    return when {
        value == null -> "未填写"
        value == 0xFF -> "未填写"
        else -> value.toString()
    }
}

/**
 * 检查Float值是否为有效值（非NaN、非Infinite、非全f）
 * @param value Float值
 * @return 如果是有效值返回true
 */
fun isValidFloat(value: Float?): Boolean {
    return value != null && !value.isNaN() && !value.isInfinite()
}

/**
 * 规范化Float值，消除浮点数精度误差
 * 例如：12.000002 -> 12.0, 5.0999999 -> 5.1
 * @param value Float值（可为null）
 * @param decimalPlaces 保留的小数位数，默认6位
 * @return 规范化后的Float值，如果输入为null则返回null
 */
fun normalizeFloat(value: Float?, decimalPlaces: Int = 6): Float? {
    if (value == null || value.isNaN() || value.isInfinite()) return value

    // 使用四舍五入到指定小数位数来消除精度误差
    val multiplier = Math.pow(10.0, decimalPlaces.toDouble())
    return (Math.round(value * multiplier) / multiplier).toFloat()
}

/**
 * 检查Int值是否为有效值（非全f）
 * @param value Int值
 * @param byteCount 字节数（1、2或4）
 * @return 如果是有效值返回true
 */
fun isValidInt(value: Int?, byteCount: Int = 4): Boolean {
    return when {
        value == null -> false
        byteCount == 1 && value == 0xFF -> false
        byteCount == 2 && value == 0xFFFF -> false
        byteCount == 4 && value == 0xFFFFFFFF.toInt() -> false
        else -> true
    }
}

/**
 * 测量数据解析器接口
 * 根据不同的仪器类型解析测量数据
 */
interface MeasurementDataParser {
    /**
     * 解析测量数据
     * @param message 包含测量数据的协议报文
     * @return 解析后的测量数据对象
     */
    fun parse(message: ProtocolMessage): MeasurementData?
}

/**
 * 测量数据基类
 */
sealed class MeasurementData {
    abstract val instrumentType: InstrumentType
    abstract val timestamp: Long

    /**
     * 格式化显示
     */
    abstract fun formatDisplay(): String

    /**
     * 格式化显示（带原始数据）
     * @param rawData 原始报文数据区
     */
    open fun formatDisplayWithRawData(rawData: ByteArray): String {
        // 默认实现：只显示解析结果，不显示原始数据
        return formatDisplay()
    }
}

/**
 * 解析失败的数据
 * 用于显示解析失败的原因
 */
data class ParseFailedMeasurementData(
    override val instrumentType: InstrumentType,
    override val timestamp: Long = System.currentTimeMillis(),
    val rawData: ByteArray,
    val errorMessage: String
) : MeasurementData() {

    override fun formatDisplay(): String {
        return buildString {
            appendLine("❌ 解析失败 ❌")
            appendLine("仪器类型: ${instrumentType.displayName}")
            appendLine("失败原因: $errorMessage")
            appendLine("数据长度: ${rawData.size} 字节")
            appendLine("\n原始数据 (HEX):")
            // 只显示前200字节
            val displayData = if (rawData.size > 200) rawData.take(200) else rawData.toList()
            appendLine(displayData.joinToString(" ") { "%02X".format(it) })
            if (rawData.size > 200) {
                appendLine("... (还有 ${rawData.size - 200} 字节)")
            }
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as ParseFailedMeasurementData

        if (instrumentType != other.instrumentType) return false
        if (timestamp != other.timestamp) return false
        if (!rawData.contentEquals(other.rawData)) return false
        if (errorMessage != other.errorMessage) return false

        return true
    }

    override fun hashCode(): Int {
        var result = instrumentType.hashCode()
        result = 31 * result + timestamp.hashCode()
        result = 31 * result + rawData.contentHashCode()
        result = 31 * result + errorMessage.hashCode()
        return result
    }
}

/**
 * 未解析的原始数据
 * 用于暂时不支持的设备类型
 */
data class RawMeasurementData(
    override val instrumentType: InstrumentType,
    override val timestamp: Long = System.currentTimeMillis(),
    val rawData: ByteArray
) : MeasurementData() {

    override fun formatDisplay(): String {
        return buildString {
            appendLine("仪器类型: ${instrumentType.displayName}")
            appendLine("数据长度: ${rawData.size} 字节")
            appendLine("原始数据 (HEX):")
            appendLine(rawData.joinToString(" ") { "%02X".format(it) })
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as RawMeasurementData

        if (instrumentType != other.instrumentType) return false
        if (timestamp != other.timestamp) return false
        if (!rawData.contentEquals(other.rawData)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = instrumentType.hashCode()
        result = 31 * result + timestamp.hashCode()
        result = 31 * result + rawData.contentHashCode()
        return result
    }
}

/**
 * 测量数据解析器工厂
 * 根据仪器类型返回对应的解析器
 */
object MeasurementDataParserFactory {

    /**
     * 获取解析器
     * @param instrumentType 仪器类型
     * @return 对应的解析器，如果不支持则返回默认解析器
     */
    fun getParser(instrumentType: InstrumentType): MeasurementDataParser {
        println("MeasurementDataParserFactory: 获取解析器，仪器类型=$instrumentType")
        return when (instrumentType) {
            InstrumentType.DC_RESISTANCE_TESTER -> {
                println("MeasurementDataParserFactory: 返回 DcResistanceTesterParser")
                DcResistanceTesterParser()
            }
            InstrumentType.VOLTAGE_RATIO_TESTER -> {
                println("MeasurementDataParserFactory: 返回 VoltageRatioTesterParser")
                VoltageRatioTesterParser()
            }
            InstrumentType.ARRESTER_RESISTIVE_CURRENT_TESTER -> {
                println("MeasurementDataParserFactory: 返回 ArresterResistiveCurrentTesterParser")
                ArresterResistiveCurrentTesterParser()
            }
            InstrumentType.ON_LOAD_TAP_CHANGER_TESTER -> {
                println("MeasurementDataParserFactory: 返回 OnLoadTapChangerTesterParser")
                OnLoadTapChangerTesterParser()
            }
            InstrumentType.DIELECTRIC_LOSS_TESTER -> {
                println("MeasurementDataParserFactory: 返回 DielectricLossTesterParser")
                DielectricLossTesterParser()
            }
            InstrumentType.LOOP_RESISTANCE_TESTER -> {
                println("MeasurementDataParserFactory: 返回 LoopResistanceTesterParser")
                LoopResistanceTesterParser()
            }
            InstrumentType.INSULATION_RESISTANCE_TESTER -> {
                println("MeasurementDataParserFactory: 返回 InsulationResistanceTesterParser")
                InsulationResistanceTesterParser()
            }
            InstrumentType.HV_SWITCH_MECHANICAL_TESTER -> {
                println("MeasurementDataParserFactory: 返回 HvSwitchMechanicalTesterParser")
                HvSwitchMechanicalTesterParser()
            }
            InstrumentType.WINDING_DEFORMATION_COMPREHENSIVE_TESTER -> {
                println("MeasurementDataParserFactory: 返回 WindingDeformationComprehensiveTesterParser")
                WindingDeformationComprehensiveTesterParser()
            }
            InstrumentType.WINDING_DEFORMATION_IMPEDANCE_TESTER -> {
                println("MeasurementDataParserFactory: 返回 WindingDeformationImpedanceTesterParser")
                WindingDeformationImpedanceTesterParser()
            }
            InstrumentType.RELATIVE_DIELECTRIC_LOSS_CAPACITANCE_TESTER -> {
                println("MeasurementDataParserFactory: 返回 RelativeDielectricLossCapacitanceTesterParser")
                RelativeDielectricLossCapacitanceTesterParser()
            }
            InstrumentType.SF6_COMPREHENSIVE_DETECTOR,
            InstrumentType.SF6_MOISTURE_DETECTOR,
            InstrumentType.SF6_PURITY_DETECTOR,
            InstrumentType.SF6_DECOMPOSITION_PRODUCT_DETECTOR,
            InstrumentType.SF6_MOISTURE_PURITY_DETECTOR,
            InstrumentType.SF6_MOISTURE_DECOMPOSITION_DETECTOR,
            InstrumentType.SF6_PURITY_DECOMPOSITION_DETECTOR,
            InstrumentType.SF6_DENSITY_RELAY_TESTER -> {
                println("MeasurementDataParserFactory: 返回 SF6DetectorParser")
                SF6DetectorParser()
            }
            InstrumentType.DC_HV_GENERATOR -> {
                println("MeasurementDataParserFactory: 返回 DcHvGeneratorParser")
                DcHvGeneratorParser()
            }
            InstrumentType.PULSE_CURRENT_PARTIAL_DISCHARGE_DETECTOR -> {
                println("MeasurementDataParserFactory: 返回 PulseCurrentPartialDischargeParser")
                PulseCurrentPartialDischargeParser()
            }
            InstrumentType.DISSOLVED_GAS_IN_OIL_DETECTOR -> {
                println("MeasurementDataParserFactory: 返回 DissolvedGasInOilParser")
                DissolvedGasInOilParser()
            }
            InstrumentType.CAPACITANCE_INDUCTANCE_TESTER -> {
                println("MeasurementDataParserFactory: 返回 CapacitanceInductanceParser")
                CapacitanceInductanceParser()
            }
            InstrumentType.CURRENT_TRANSFORMER_CHARACTERISTIC_TESTER,
            InstrumentType.VOLTAGE_TRANSFORMER_EXCITATION_TESTER -> {
                println("MeasurementDataParserFactory: 返回 TransformerComprehensiveTesterParser")
                TransformerComprehensiveTesterParser()
            }
            InstrumentType.GROUNDING_CONTINUITY_RESISTANCE_TESTER -> {
                println("MeasurementDataParserFactory: 返回 GroundingContinuityResistanceTesterParser")
                GroundingContinuityResistanceTesterParser()
            }
            InstrumentType.GROUND_GRID_RESISTANCE_TESTER -> {
                println("MeasurementDataParserFactory: 返回 GroundGridResistanceTesterParser")
                GroundGridResistanceTesterParser()
            }
            // TODO: 后续根据具体设备类型添加专用解析器
            // ...
            else -> {
                println("MeasurementDataParserFactory: 返回 DefaultMeasurementDataParser")
                DefaultMeasurementDataParser(instrumentType)
            }
        }
    }
}

/**
 * 默认测量数据解析器
 * 返回原始数据
 */
class DefaultMeasurementDataParser(
    private val instrumentType: InstrumentType
) : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData {
        return RawMeasurementData(
            instrumentType = instrumentType,
            timestamp = System.currentTimeMillis(),
            rawData = message.data
        )
    }
}

// ============================================================================
// 单位定义（根据附录C - 单位码表.txt）
// ============================================================================

/**
 * 通用单位信息
 * 包含单位码、符号、显示名称和状态量类型
 */
data class UnitInfo(
    val code: Int,
    val symbol: String,
    val displayName: String,
    val category: String  // 状态量类型：电流、电压、电阻等
)

/**
 * 通用单位映射表
 * 根据完整的单位码表定义，提供统一的单位查询接口
 * 这样即使用户传错单位类型，也能正确映射显示
 */
object UniversalUnitMapper {

    // 完整的单位码表映射
    private val unitMap = mapOf(
        0x01 to UnitInfo(0x01, "dB", "分贝", "级差"),
        0x02 to UnitInfo(0x02, "dBm", "分贝毫瓦", "功率"),
        0x03 to UnitInfo(0x03, "dBmV", "分贝毫伏", "电压"),
        0x04 to UnitInfo(0x04, "dBμV", "分贝微伏", "电压"),
        0x05 to UnitInfo(0x05, "V", "伏", "电压"),
        0x06 to UnitInfo(0x06, "mV", "毫伏", "电压"),
        0x07 to UnitInfo(0x07, "μV", "微伏", "电压"),
        0x08 to UnitInfo(0x08, "%", "百分比", "比值"),
        0x09 to UnitInfo(0x09, "A", "安培", "电流"),
        0x0A to UnitInfo(0x0A, "mA", "毫安", "电流"),
        0x0B to UnitInfo(0x0B, "μA", "微安", "电流"),
        0x0C to UnitInfo(0x0C, "Ω", "欧姆", "电阻"),
        0x0D to UnitInfo(0x0D, "mΩ", "毫欧", "电阻"),
        0x0E to UnitInfo(0x0E, "μΩ", "微欧", "电阻"),
        0x0F to UnitInfo(0x0F, "m/s²", "米每二次方秒", "加速度"),
        0x10 to UnitInfo(0x10, "mm", "毫米", "长度"),
        0x11 to UnitInfo(0x11, "℃", "摄氏度", "温度"),
        0x12 to UnitInfo(0x12, "℉", "华氏度", "温度"),
        0x13 to UnitInfo(0x13, "Pa", "帕", "压力"),
        0x14 to UnitInfo(0x14, "C", "库伦", "电荷量"),
        0x15 to UnitInfo(0x15, "mC", "毫库", "电荷量"),
        0x16 to UnitInfo(0x16, "μC", "微库", "电荷量"),
        0x17 to UnitInfo(0x17, "nC", "纳库", "电荷量"),
        0x18 to UnitInfo(0x18, "pC", "皮库", "电荷量"),
        0x19 to UnitInfo(0x19, "m/s", "米每秒", "速度"),
        0x1A to UnitInfo(0x1A, "kΩ", "千欧", "电阻"),
        0x1B to UnitInfo(0x1B, "MΩ", "兆欧", "电阻"),
        0x1C to UnitInfo(0x1C, "GΩ", "吉欧", "电阻"),
        0x1D to UnitInfo(0x1D, "TΩ", "太欧", "电阻"),
        0x1E to UnitInfo(0x1E, "Hz", "赫兹", "频率"),
        0x1F to UnitInfo(0x1F, "H", "亨", "电感量"),
        0x20 to UnitInfo(0x20, "mH", "毫亨", "电感量"),
        0x21 to UnitInfo(0x21, "μH", "微亨", "电感量"),
        0x22 to UnitInfo(0x22, "nH", "纳亨", "电感量"),
        0x23 to UnitInfo(0x23, "F", "法拉", "电容量"),
        0x24 to UnitInfo(0x24, "mF", "毫法", "电容量"),
        0x25 to UnitInfo(0x25, "μF", "微法", "电容量"),
        0x26 to UnitInfo(0x26, "nF", "纳法", "电容量"),
        0x27 to UnitInfo(0x27, "pF", "皮法", "电容量"),
        0x28 to UnitInfo(0x28, "s", "秒", "时间"),
        0x29 to UnitInfo(0x29, "ms", "毫秒", "时间"),
        0x2A to UnitInfo(0x2A, "μs", "微秒", "时间"),
        0x2B to UnitInfo(0x2B, "kPa", "千帕", "压力"),
        0x2C to UnitInfo(0x2C, "MPa", "兆帕", "压力"),
        0x2D to UnitInfo(0x2D, "μL/L", "微升每升", "比值"),
        0x2E to UnitInfo(0x2E, "°", "度", "角度")
    )

    /**
     * 根据单位码获取单位信息
     * @param code 单位码
     * @return 单位信息，如果未找到返回未知单位
     */
    fun getUnit(code: Int): UnitInfo {
        return unitMap[code] ?: UnitInfo(0xFF, "未知", "未知", "未知")
    }

    /**
     * 获取单位符号
     */
    fun getSymbol(code: Int): String = getUnit(code).symbol

    /**
     * 获取单位显示名称
     */
    fun getDisplayName(code: Int): String = getUnit(code).displayName

    /**
     * 获取单位类别
     */
    fun getCategory(code: Int): String = getUnit(code).category

    /**
     * 格式化单位显示（符号 + 显示名称）
     */
    fun formatUnit(code: Int): String {
        val unit = getUnit(code)
        return "${unit.symbol} (${unit.displayName})"
    }
}

/**
 * 电流单位枚举
 * 根据单位码表定义
 * 注意：现在使用 UniversalUnitMapper 进行映射，这里保留是为了类型安全
 */
enum class CurrentUnit(val code: Int, val symbol: String, val displayName: String) {
    DECIBEL(0x01, "dB", "分贝"),
    DECIBEL_MILLIWATT(0x02, "dBm", "分贝毫瓦"),
    AMPERE(0x09, "A", "安培"),
    MILLIAMPERE(0x0A, "mA", "毫安"),
    MICROAMPERE(0x0B, "μA", "微安"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        /**
         * 从单位码获取电流单位
         * 使用通用映射器，即使传入非电流单位码也能正确显示
         */
        fun fromCode(code: Int): CurrentUnit {
            // 先尝试匹配预定义的电流单位
            val matched = values().find { it.code == code }
            if (matched != null) return matched

            // 如果不匹配，使用通用映射器获取实际单位信息
            val unit = UniversalUnitMapper.getUnit(code)
            println("CurrentUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 电阻单位枚举
 * 根据单位码表定义
 */
enum class ResistanceUnit(val code: Int, val symbol: String, val displayName: String) {
    OHM(0x0C, "Ω", "欧姆"),
    MILLIOHM(0x0D, "mΩ", "毫欧"),
    MICROOHM(0x0E, "μΩ", "微欧"),
    KILOOHM(0x1A, "kΩ", "千欧"),
    MEGAOHM(0x1B, "MΩ", "兆欧"),
    GIGAOHM(0x1C, "GΩ", "吉欧"),
    TERAOHM(0x1D, "TΩ", "太欧"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        /**
         * 从单位码获取电阻单位
         * 使用通用映射器，即使传入非电阻单位码也能正确显示
         */
        fun fromCode(code: Int): ResistanceUnit {
            // 先尝试匹配预定义的电阻单位
            val matched = values().find { it.code == code }
            if (matched != null) return matched

            // 如果不匹配，使用通用映射器获取实际单位信息
            val unit = UniversalUnitMapper.getUnit(code)
            println("ResistanceUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 电压单位枚举
 * 根据单位码表定义
 */
enum class VoltageUnit(val code: Int, val symbol: String, val displayName: String) {
    DECIBEL(0x01, "dB", "分贝"),
    DECIBEL_MILLIWATT(0x02, "dBm", "分贝毫瓦"),
    DECIBEL_MILLIVOLT(0x03, "dBmV", "分贝毫伏"),
    DECIBEL_MICROVOLT(0x04, "dBμV", "分贝微伏"),
    VOLT(0x05, "V", "伏"),
    MILLIVOLT(0x06, "mV", "毫伏"),
    MICROVOLT(0x07, "μV", "微伏"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        /**
         * 从单位码获取电压单位
         * 使用通用映射器，即使传入非电压单位码也能正确显示
         */
        fun fromCode(code: Int): VoltageUnit {
            // 先尝试匹配预定义的电压单位
            val matched = values().find { it.code == code }
            if (matched != null) return matched

            // 如果不匹配，使用通用映射器获取实际单位信息
            val unit = UniversalUnitMapper.getUnit(code)
            println("VoltageUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 时间单位枚举
 * 根据单位码表定义
 */
enum class TimeUnit(val code: Int, val symbol: String, val displayName: String) {
    SECOND(0x28, "s", "秒"),
    MILLISECOND(0x29, "ms", "毫秒"),
    MICROSECOND(0x2A, "μs", "微秒"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        /**
         * 从单位码获取时间单位
         * 使用通用映射器，即使传入非时间单位码也能正确显示
         */
        fun fromCode(code: Int): TimeUnit {
            // 先尝试匹配预定义的时间单位
            val matched = values().find { it.code == code }
            if (matched != null) return matched

            // 如果不匹配，使用通用映射器获取实际单位信息
            val unit = UniversalUnitMapper.getUnit(code)
            println("TimeUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 电感量单位枚举
 * 根据单位码表定义
 */
enum class InductanceUnit(val code: Int, val symbol: String, val displayName: String) {
    HENRY(0x1F, "H", "亨"),
    MILLIHENRY(0x20, "mH", "毫亨"),
    MICROHENRY(0x21, "μH", "微亨"),
    NANOHENRY(0x22, "nH", "纳亨"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): InductanceUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("InductanceUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 电容量单位枚举
 * 根据单位码表定义
 */
enum class CapacitanceUnit(val code: Int, val symbol: String, val displayName: String) {
    FARAD(0x23, "F", "法拉"),
    MILLIFARAD(0x24, "mF", "毫法"),
    MICROFARAD(0x25, "μF", "微法"),
    NANOFARAD(0x26, "nF", "纳法"),
    PICOFARAD(0x27, "pF", "皮法"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): CapacitanceUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("CapacitanceUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 角度单位枚举
 * 根据单位码表定义
 */
enum class AngleUnit(val code: Int, val symbol: String, val displayName: String) {
    DEGREE(0x2E, "°", "度"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): AngleUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("AngleUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 百分比单位枚举
 * 根据单位码表定义
 */
enum class PercentageUnit(val code: Int, val symbol: String, val displayName: String) {
    PERCENT(0x08, "%", "百分比"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): PercentageUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("PercentageUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 比值单位枚举（微升每升）
 * 根据单位码表定义
 */
enum class RatioUnit(val code: Int, val symbol: String, val displayName: String) {
    MICROLITER_PER_LITER(0x2D, "μL/L", "微升每升"),
    PERCENT(0x08, "%", "百分比"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): RatioUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("RatioUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 温度单位枚举
 * 根据单位码表定义
 */
enum class TemperatureUnit(val code: Int, val symbol: String, val displayName: String) {
    CELSIUS(0x11, "℃", "摄氏度"),
    FAHRENHEIT(0x12, "℉", "华氏度"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): TemperatureUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("TemperatureUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 压力单位枚举
 * 根据单位码表定义
 */
enum class PressureUnit(val code: Int, val symbol: String, val displayName: String) {
    PASCAL(0x13, "Pa", "帕"),
    KILOPASCAL(0x2B, "kPa", "千帕"),
    MEGAPASCAL(0x2C, "MPa", "兆帕"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): PressureUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("PressureUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 电荷量单位枚举
 * 根据单位码表定义
 */
enum class ChargeUnit(val code: Int, val symbol: String, val displayName: String) {
    COULOMB(0x14, "C", "库伦"),
    MILLICOULOMB(0x15, "mC", "毫库"),
    MICROCOULOMB(0x16, "μC", "微库"),
    NANOCOULOMB(0x17, "nC", "纳库"),
    PICOCOULOMB(0x18, "pC", "皮库"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): ChargeUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("ChargeUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 加速度单位枚举
 * 根据单位码表定义
 */
enum class AccelerationUnit(val code: Int, val symbol: String, val displayName: String) {
    METER_PER_SECOND_SQUARED(0x0F, "m/s²", "米每二次方秒"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): AccelerationUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("AccelerationUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 长度单位枚举
 * 根据单位码表定义
 */
enum class LengthUnit(val code: Int, val symbol: String, val displayName: String) {
    MILLIMETER(0x10, "mm", "毫米"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): LengthUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("LengthUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 速度单位枚举
 * 根据单位码表定义
 */
enum class SpeedUnit(val code: Int, val symbol: String, val displayName: String) {
    METER_PER_SECOND(0x19, "m/s", "米每秒"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): SpeedUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("SpeedUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

/**
 * 频率单位枚举
 * 根据单位码表定义
 */
enum class FrequencyUnit(val code: Int, val symbol: String, val displayName: String) {
    HERTZ(0x1E, "Hz", "赫兹"),
    UNKNOWN(0xFF, "未知", "未知");

    companion object {
        fun fromCode(code: Int): FrequencyUnit {
            val matched = values().find { it.code == code }
            if (matched != null) return matched
            val unit = UniversalUnitMapper.getUnit(code)
            println("FrequencyUnit.fromCode: 单位码=0x${code.toString(16)}, 映射到=${unit.symbol} (${unit.displayName})")
            return UNKNOWN
        }
    }
}

// ============================================================================
// 以下是预留的各类仪器测量数据类定义
// 后续根据具体需求实现
// ============================================================================

/**
 * 直流电阻测试仪测量数据
 * 根据表D.1定义
 */
data class DcResistanceMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.DC_RESISTANCE_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 电流值和单位
    val current: Float,
    val currentUnit: CurrentUnit,

    // 分接数据列表（最多31个分接）
    val tapPositions: List<TapPositionData>,

    // 电阻单位（所有分接共用）
    val resistanceUnit: ResistanceUnit,

    // 油温（可选）
    val oilTemperature: Float?
) : MeasurementData() {

    /**
     * 单个分接位置的电阻数据
     */
    data class TapPositionData(
        val position: Int,  // 分接位置 1-31
        val anAbResistance: Float?,  // AN/AB电阻
        val bnBcResistance: Float?,  // BN/BC电阻
        val cnCaResistance: Float?   // CN/CA电阻
    )

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 直流电阻测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("电流: $current ")
            appendLine("电流单位: ${currentUnit.symbol}")
            appendLine("电阻单位: ${resistanceUnit.symbol}")
            oilTemperature?.let { appendLine("油温: $it ℃") }
            appendLine()

            tapPositions.forEach { tap ->
                appendLine("分接 ${tap.position}:")
                tap.anAbResistance?.let {
                    appendLine("  AN/AB: ${formatFloatValue(it)} ${resistanceUnit.symbol}")
                }
                tap.bnBcResistance?.let {
                    appendLine("  BN/BC: ${formatFloatValue(it)} ${resistanceUnit.symbol}")
                }
                tap.cnCaResistance?.let {
                    appendLine("  CN/CA: ${formatFloatValue(it)} ${resistanceUnit.symbol}")
                }
            }
        }
    }

    override fun formatDisplayWithRawData(rawData: ByteArray): String {
        return buildString {
            appendLine("=== 直流电阻测试数据 ===")

            // 测试时间 [0:6] 7字节
            testTime?.let {
                appendLine("测试时间: $it")
                if (rawData.size >= 7) {
                    appendLine("  原始数据: ${rawData.sliceArray(0..6).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 电流 [7:10] 4字节
            appendLine("电流: ${formatFloatValue(current)}")
            if (rawData.size >= 11) {
                appendLine("  原始数据: ${rawData.sliceArray(7..10).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电流单位 [11:11] 1字节
            appendLine("电流单位: ${currentUnit.symbol}")
            if (rawData.size >= 12) {
                appendLine("  原始数据: ${rawData.sliceArray(11..11).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电阻单位 [384:384] 1字节
            appendLine("电阻单位: ${resistanceUnit.symbol}")
            if (rawData.size >= 385) {
                appendLine("  原始数据: ${rawData.sliceArray(384..384).joinToString(" ") { "%02X".format(it) }}")
            }

            // 油温 [385:388] 4字节
            oilTemperature?.let {
                appendLine("油温: $it ℃")
                if (rawData.size >= 389) {
                    appendLine("  原始数据: ${rawData.sliceArray(385..388).joinToString(" ") { "%02X".format(it) }}")
                }
            }
            appendLine()

            // 分接数据 [12:383] 每个分接12字节
            tapPositions.forEach { tap ->
                appendLine("分接 ${tap.position}:")
                val tapStartPos = 12 + (tap.position - 1) * 12

                tap.anAbResistance?.let {
                    appendLine("  AN/AB: ${formatFloatValue(it)} ${resistanceUnit.symbol}")
                    if (rawData.size >= tapStartPos + 4) {
                        appendLine("    原始数据: ${rawData.sliceArray(tapStartPos until tapStartPos + 4).joinToString(" ") { "%02X".format(it) }}")
                    }
                }
                tap.bnBcResistance?.let {
                    appendLine("  BN/BC: ${formatFloatValue(it)} ${resistanceUnit.symbol}")
                    if (rawData.size >= tapStartPos + 8) {
                        appendLine("    原始数据: ${rawData.sliceArray(tapStartPos + 4 until tapStartPos + 8).joinToString(" ") { "%02X".format(it) }}")
                    }
                }
                tap.cnCaResistance?.let {
                    appendLine("  CN/CA: ${formatFloatValue(it)} ${resistanceUnit.symbol}")
                    if (rawData.size >= tapStartPos + 12) {
                        appendLine("    原始数据: ${rawData.sliceArray(tapStartPos + 8 until tapStartPos + 12).joinToString(" ") { "%02X".format(it) }}")
                    }
                }
            }
        }
    }
}

/**
 * 电压比测试仪测量数据
 * 根据表D.1定义
 */
data class VoltageRatioMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.VOLTAGE_RATIO_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 分接数据列表（最多31个分接）
    val tapPositions: List<TapPositionData>,

    // 高压接线方式
    val highVoltageWiring: WiringMode,

    // 低压接线方式
    val lowVoltageWiring: WiringMode,

    // 组别（0~11）
    val groupNumber: Int,

    // 极性
    val polarity: Polarity
) : MeasurementData() {

    /**
     * 单个分接位置的变比数据
     */
    data class TapPositionData(
        val position: Int,  // 分接位置 1-31

        // AB/ab(AX/ax) 相数据
        val abError: Float?,           // 误差 (%)
        val abMeasuredRatio: Float?,   // 实测变比
        val abNominalRatio: Float?,    // 标称变比

        // BC/bc(BY/by) 相数据
        val bcError: Float?,           // 误差 (%)
        val bcMeasuredRatio: Float?,   // 实测变比
        val bcNominalRatio: Float?,    // 标称变比

        // CA/ca(CZ/cz) 相数据
        val caError: Float?,           // 误差 (%)
        val caMeasuredRatio: Float?,   // 实测变比
        val caNominalRatio: Float?     // 标称变比
    )

    /**
     * 接线方式枚举
     */
    enum class WiringMode(val code: Int, val displayName: String) {
        D(0x01, "D-"),
        Y(0x02, "Y-"),
        YN(0x03, "YN"),
        Z(0x04, "Z-"),
        ZN(0x05, "ZN"),
        I(0x06, "I-"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): WiringMode {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 极性枚举
     */
    enum class Polarity(val code: Int, val displayName: String) {
        SUBTRACTIVE(0x01, "减极性"),
        ADDITIVE(0x02, "加极性"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): Polarity {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 电压比测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("高压接线方式: ${highVoltageWiring.displayName}")
            appendLine("低压接线方式: ${lowVoltageWiring.displayName}")
            appendLine("组别: $groupNumber")
            appendLine("极性: ${polarity.displayName}")
            appendLine()

            tapPositions.forEach { tap ->
                appendLine("分接 ${tap.position}:")

                // AB/ab(AX/ax) 相
                if (tap.abError != null || tap.abMeasuredRatio != null || tap.abNominalRatio != null) {
                    appendLine("  AB/ab(AX/ax):")
                    tap.abError?.let { appendLine("    误差: $it %") }
                    tap.abMeasuredRatio?.let { appendLine("    实测变比: $it") }
                    tap.abNominalRatio?.let { appendLine("    标称变比: $it") }
                }

                // BC/bc(BY/by) 相
                if (tap.bcError != null || tap.bcMeasuredRatio != null || tap.bcNominalRatio != null) {
                    appendLine("  BC/bc(BY/by):")
                    tap.bcError?.let { appendLine("    误差: $it %") }
                    tap.bcMeasuredRatio?.let { appendLine("    实测变比: $it") }
                    tap.bcNominalRatio?.let { appendLine("    标称变比: $it") }
                }

                // CA/ca(CZ/cz) 相
                if (tap.caError != null || tap.caMeasuredRatio != null || tap.caNominalRatio != null) {
                    appendLine("  CA/ca(CZ/cz):")
                    tap.caError?.let { appendLine("    误差: $it %") }
                    tap.caMeasuredRatio?.let { appendLine("    实测变比: $it") }
                    tap.caNominalRatio?.let { appendLine("    标称变比: $it") }
                }
            }
        }
    }

    override fun formatDisplayWithRawData(rawData: ByteArray): String {
        return buildString {
            appendLine("=== 电压比测试数据 ===")

            // 测试时间 [0:6] 7字节
            testTime?.let {
                appendLine("测试时间: $it")
                if (rawData.size >= 7) {
                    appendLine("  原始数据: ${rawData.sliceArray(0..6).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 高压接线方式 [7+31*36:7+31*36] 1字节 (位置1123)
            val wiringPos = 7 + 31 * 36
            appendLine("高压接线方式: ${highVoltageWiring.displayName}")
            if (rawData.size > wiringPos) {
                appendLine("  原始数据: ${"%02X".format(rawData[wiringPos])}")
            }

            // 低压接线方式 [8+31*36:8+31*36] 1字节 (位置1124)
            appendLine("低压接线方式: ${lowVoltageWiring.displayName}")
            if (rawData.size > wiringPos + 1) {
                appendLine("  原始数据: ${"%02X".format(rawData[wiringPos + 1])}")
            }

            // 组别 [9+31*36:9+31*36] 1字节 (位置1125)
            appendLine("组别: $groupNumber")
            if (rawData.size > wiringPos + 2) {
                appendLine("  原始数据: ${"%02X".format(rawData[wiringPos + 2])}")
            }

            // 极性 [10+31*36:10+31*36] 1字节 (位置1126)
            appendLine("极性: ${polarity.displayName}")
            if (rawData.size > wiringPos + 3) {
                appendLine("  原始数据: ${"%02X".format(rawData[wiringPos + 3])}")
            }
            appendLine()

            // 分接数据 [7:1122] 每个分接36字节
            tapPositions.forEach { tap ->
                appendLine("分接 ${tap.position}:")
                val tapStartPos = 7 + (tap.position - 1) * 36

                // AB/ab(AX/ax) 相
                if (tap.abError != null || tap.abMeasuredRatio != null || tap.abNominalRatio != null) {
                    appendLine("  AB/ab(AX/ax):")
                    tap.abError?.let {
                        appendLine("    误差: $it %")
                        if (rawData.size >= tapStartPos + 4) {
                            appendLine("      原始数据: ${rawData.sliceArray(tapStartPos until tapStartPos + 4).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                    tap.abMeasuredRatio?.let {
                        appendLine("    实测变比: $it")
                        if (rawData.size >= tapStartPos + 8) {
                            appendLine("      原始数据: ${rawData.sliceArray(tapStartPos + 4 until tapStartPos + 8).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                    tap.abNominalRatio?.let {
                        appendLine("    标称变比: $it")
                        if (rawData.size >= tapStartPos + 12) {
                            appendLine("      原始数据: ${rawData.sliceArray(tapStartPos + 8 until tapStartPos + 12).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                }

                // BC/bc(BY/by) 相
                if (tap.bcError != null || tap.bcMeasuredRatio != null || tap.bcNominalRatio != null) {
                    appendLine("  BC/bc(BY/by):")
                    tap.bcError?.let {
                        appendLine("    误差: $it %")
                        if (rawData.size >= tapStartPos + 16) {
                            appendLine("      原始数据: ${rawData.sliceArray(tapStartPos + 12 until tapStartPos + 16).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                    tap.bcMeasuredRatio?.let {
                        appendLine("    实测变比: $it")
                        if (rawData.size >= tapStartPos + 20) {
                            appendLine("      原始数据: ${rawData.sliceArray(tapStartPos + 16 until tapStartPos + 20).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                    tap.bcNominalRatio?.let {
                        appendLine("    标称变比: $it")
                        if (rawData.size >= tapStartPos + 24) {
                            appendLine("      原始数据: ${rawData.sliceArray(tapStartPos + 20 until tapStartPos + 24).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                }

                // CA/ca(CZ/cz) 相
                if (tap.caError != null || tap.caMeasuredRatio != null || tap.caNominalRatio != null) {
                    appendLine("  CA/ca(CZ/cz):")
                    tap.caError?.let {
                        appendLine("    误差: $it %")
                        if (rawData.size >= tapStartPos + 28) {
                            appendLine("      原始数据: ${rawData.sliceArray(tapStartPos + 24 until tapStartPos + 28).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                    tap.caMeasuredRatio?.let {
                        appendLine("    实测变比: $it")
                        if (rawData.size >= tapStartPos + 32) {
                            appendLine("      原始数据: ${rawData.sliceArray(tapStartPos + 28 until tapStartPos + 32).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                    tap.caNominalRatio?.let {
                        appendLine("    标称变比: $it")
                        if (rawData.size >= tapStartPos + 36) {
                            appendLine("      原始数据: ${rawData.sliceArray(tapStartPos + 32 until tapStartPos + 36).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 各类仪器的解析器实现
// ============================================================================

/**
 * 直流电阻测试仪解析器
 * 根据表D.1实现
 */
class DcResistanceTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            if (data.size < 12) {
                return null  // 数据长度不足
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)

            // [7:10] 电流 4字节 float
            val current = buffer.float

            // [11:11] 电流单位 1字节
            val currentUnit = CurrentUnit.fromCode(buffer.get().toInt() and 0xFF)

            // 解析分接数据
            // 注意：数据格式固定为31个分接，即使没有数据也会用0xFF填充
            val tapPositions = mutableListOf<DcResistanceMeasurementData.TapPositionData>()

            // 固定读取31个分接
            for (tapIndex in 1..31) {
                val currentPosition = 12 + (tapIndex - 1) * 12

                // 检查是否有足够的数据
                if (currentPosition + 12 > data.size) {
                    break
                }

                buffer.position(currentPosition)
                val anAbResistance = buffer.float
                val bnBcResistance = buffer.float
                val cnCaResistance = buffer.float

                // 检查是否为有效数据（非全1填充或NaN）
                val hasValidData = !anAbResistance.isNaN() ||
                                   !bnBcResistance.isNaN() ||
                                   !cnCaResistance.isNaN()

                if (hasValidData) {
                    tapPositions.add(
                        DcResistanceMeasurementData.TapPositionData(
                            position = tapIndex,
                            anAbResistance = if (anAbResistance.isNaN() || anAbResistance == Float.MAX_VALUE) null else anAbResistance,
                            bnBcResistance = if (bnBcResistance.isNaN() || bnBcResistance == Float.MAX_VALUE) null else bnBcResistance,
                            cnCaResistance = if (cnCaResistance.isNaN() || cnCaResistance == Float.MAX_VALUE) null else cnCaResistance
                        )
                    )
                }
            }

            // 如果没有找到任何分接数据，返回null
            if (tapPositions.isEmpty()) {
                return null
            }

            // [24+(n-1)×12] 电阻单位 1字节
            // 注意：n固定为31，所以位置固定为 12 + 31 * 12 = 384
            val resistanceUnitPosition = 12 + 31 * 12  // 固定位置384
            val resistanceUnit = if (resistanceUnitPosition < data.size) {
                buffer.position(resistanceUnitPosition)
                ResistanceUnit.fromCode(buffer.get().toInt() and 0xFF)
            } else {
                ResistanceUnit.OHM  // 默认欧姆
            }

            // [25+(n-1)×12:28+(n-1)×12] 油温 4字节 float（可选）
            val oilTempPosition = resistanceUnitPosition + 1
            val oilTemperature = if (oilTempPosition + 4 <= data.size) {
                buffer.position(oilTempPosition)
                val temp = buffer.float
                if (temp.isNaN() || temp == Float.MAX_VALUE) null else temp
            } else {
                null
            }

            return DcResistanceMeasurementData(
                instrumentType = InstrumentType.DC_RESISTANCE_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                current = current,
                currentUnit = currentUnit,
                tapPositions = tapPositions,
                resistanceUnit = resistanceUnit,
                oilTemperature = oilTemperature
            )

        } catch (e: Exception) {
            // 解析失败，返回null
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 电压比测试仪解析器
 * 根据表D.1实现
 */
class VoltageRatioTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("VoltageRatioTesterParser: 开始解析，数据长度=${data.size}")

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("VoltageRatioTesterParser: 测试时间=$testTime")

            // 解析分接数据
            // 每个分接占36字节：9个float（每个4字节）
            val tapPositions = mutableListOf<VoltageRatioMeasurementData.TapPositionData>()

            // 固定读取31个分接
            for (tapIndex in 1..31) {
                val currentPosition = 7 + (tapIndex - 1) * 36

                // 检查是否有足够的数据，没有就跳过
                if (currentPosition + 36 > data.size) {
                    continue
                }

                buffer.position(currentPosition)

                // [7+(n-1)×36:10+(n-1)×36] AB/ab(AX/ax)误差 (%)
                val abError = buffer.float
                // [11+(n-1)×36:14+(n-1)×36] AB/ab(AX/ax)实测变比
                val abMeasuredRatio = buffer.float
                // [15+(n-1)×36:18+(n-1)×36] AB/ab(AX/ax)标称变比
                val abNominalRatio = buffer.float

                // [19+(n-1)×36:22+(n-1)×36] BC/bc(BY/by)误差 (%)
                val bcError = buffer.float
                // [23+(n-1)×36:26+(n-1)×36] BC/bc(BY/by)实测变比
                val bcMeasuredRatio = buffer.float
                // [27+(n-1)×36:30+(n-1)×36] BC/bc(BY/by)标称变比
                val bcNominalRatio = buffer.float

                // [31+(n-1)×36:34+(n-1)×36] CA/ca(CZ/cz)误差 (%)
                val caError = buffer.float
                // [35+(n-1)×36:38+(n-1)×36] CA/ca(CZ/cz)实测变比
                val caMeasuredRatio = buffer.float
                // [39+(n-1)×36:42+(n-1)×36] CA/ca(CZ/cz)标称变比
                val caNominalRatio = buffer.float

                // 检查是否为有效数据（非全1填充或NaN）
                // 0xFFFFFFFF 转换为 float 后是 NaN
                val hasValidData = (!abError.isNaN() && abError != Float.NEGATIVE_INFINITY) ||
                                   (!abMeasuredRatio.isNaN() && abMeasuredRatio != Float.NEGATIVE_INFINITY) ||
                                   (!abNominalRatio.isNaN() && abNominalRatio != Float.NEGATIVE_INFINITY) ||
                                   (!bcError.isNaN() && bcError != Float.NEGATIVE_INFINITY) ||
                                   (!bcMeasuredRatio.isNaN() && bcMeasuredRatio != Float.NEGATIVE_INFINITY) ||
                                   (!bcNominalRatio.isNaN() && bcNominalRatio != Float.NEGATIVE_INFINITY) ||
                                   (!caError.isNaN() && caError != Float.NEGATIVE_INFINITY) ||
                                   (!caMeasuredRatio.isNaN() && caMeasuredRatio != Float.NEGATIVE_INFINITY) ||
                                   (!caNominalRatio.isNaN() && caNominalRatio != Float.NEGATIVE_INFINITY)

                if (hasValidData) {
                    println("VoltageRatioTesterParser: 分接$tapIndex 有有效数据")
                    println("  AB: error=$abError, measured=$abMeasuredRatio, nominal=$abNominalRatio")
                    println("  BC: error=$bcError, measured=$bcMeasuredRatio, nominal=$bcNominalRatio")
                    println("  CA: error=$caError, measured=$caMeasuredRatio, nominal=$caNominalRatio")

                    tapPositions.add(
                        VoltageRatioMeasurementData.TapPositionData(
                            position = tapIndex,
                            abError = if (abError.isNaN() || abError.isInfinite()) null else abError,
                            abMeasuredRatio = if (abMeasuredRatio.isNaN() || abMeasuredRatio.isInfinite()) null else abMeasuredRatio,
                            abNominalRatio = if (abNominalRatio.isNaN() || abNominalRatio.isInfinite()) null else abNominalRatio,
                            bcError = if (bcError.isNaN() || bcError.isInfinite()) null else bcError,
                            bcMeasuredRatio = if (bcMeasuredRatio.isNaN() || bcMeasuredRatio.isInfinite()) null else bcMeasuredRatio,
                            bcNominalRatio = if (bcNominalRatio.isNaN() || bcNominalRatio.isInfinite()) null else bcNominalRatio,
                            caError = if (caError.isNaN() || caError.isInfinite()) null else caError,
                            caMeasuredRatio = if (caMeasuredRatio.isNaN() || caMeasuredRatio.isInfinite()) null else caMeasuredRatio,
                            caNominalRatio = if (caNominalRatio.isNaN() || caNominalRatio.isInfinite()) null else caNominalRatio
                        )
                    )
                }
            }

            // 如果没有找到任何分接数据，返回null
            if (tapPositions.isEmpty()) {
                println("VoltageRatioTesterParser: 没有找到有效的分接数据")
                return null
            }

            println("VoltageRatioTesterParser: 找到 ${tapPositions.size} 个有效分接")

            // [43+(n-1)×36] 高压接线方式 1字节
            // 注意：n固定为31，所以位置固定为 7 + 31 * 36 = 1123
            val configPosition = 7 + 31 * 36  // 固定位置1123

            println("VoltageRatioTesterParser: 配置信息位置=$configPosition, 数据总长度=${data.size}")

            // 读取配置信息，不检查长度
            buffer.position(configPosition)
            val highVoltageWiringCode = buffer.get().toInt() and 0xFF
            println("VoltageRatioTesterParser: 高压接线方式代码=0x${highVoltageWiringCode.toString(16)}")
            val highVoltageWiring = VoltageRatioMeasurementData.WiringMode.fromCode(highVoltageWiringCode)

            // [44+(n-1)×36] 低压接线方式 1字节
            val lowVoltageWiringCode = buffer.get().toInt() and 0xFF
            println("VoltageRatioTesterParser: 低压接线方式代码=0x${lowVoltageWiringCode.toString(16)}")
            val lowVoltageWiring = VoltageRatioMeasurementData.WiringMode.fromCode(lowVoltageWiringCode)

            // [45+(n-1)×36] 组别 1字节
            val groupNumber = buffer.get().toInt() and 0xFF
            println("VoltageRatioTesterParser: 组别=$groupNumber")

            // [46+(n-1)×36] 极性 1字节
            val polarityCode = buffer.get().toInt() and 0xFF
            println("VoltageRatioTesterParser: 极性代码=0x${polarityCode.toString(16)}")
            val polarity = VoltageRatioMeasurementData.Polarity.fromCode(polarityCode)

            return VoltageRatioMeasurementData(
                instrumentType = InstrumentType.VOLTAGE_RATIO_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                tapPositions = tapPositions,
                highVoltageWiring = highVoltageWiring,
                lowVoltageWiring = lowVoltageWiring,
                groupNumber = groupNumber,
                polarity = polarity
            )

        } catch (e: Exception) {
            // 解析失败，返回null
            println("VoltageRatioTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 避雷器阻性电流测试仪测量数据
 * 根据表D.3定义
 */
data class ArresterResistiveCurrentMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.ARRESTER_RESISTIVE_CURRENT_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // A相数据
    val phaseA: PhaseData?,

    // B相数据
    val phaseB: PhaseData?,

    // C相数据
    val phaseC: PhaseData?,

    // 单位
    val ixUnit: CurrentUnit,        // 全电流单位
    val irpUnit: CurrentUnit,       // 阻性电流峰值单位
    val irUnit: CurrentUnit,        // 阻性电流有效值单位
    val ir1Unit: CurrentUnit,       // 阻性电流基波分量有效值单位
    val ir1pUnit: CurrentUnit,      // 阻性电流基波分量峰值单位
    val ir3Unit: CurrentUnit,       // 阻性电流3次谐波分量有效值单位
    val ir3pUnit: CurrentUnit,      // 阻性电流3次谐波分量峰值单位
    val icUnit: CurrentUnit,        // 容性电流单位
    val voltageUnit: VoltageUnit,   // 参考电压单位

    // 参考电压获取方式
    val voltageAcquisitionMode: VoltageAcquisitionMode,

    // 测试方式
    val testMode: TestMode,

    // 作业类型
    val workType: WorkType
) : MeasurementData() {

    /**
     * 单相数据
     */
    data class PhaseData(
        val ix: Float?,             // 全电流有效值
        val irp: Float?,            // 阻性电流峰值
        val ir: Float?,             // 阻性电流有效值
        val phaseAngle: Float?,     // 相位角（度）
        val compensationAngle: Float?,  // 补偿角度（度）
        val ixp: Float?,            // 全电流峰值
        val ir1: Float?,            // 阻性电流基波分量有效值
        val ir1p: Float?,           // 阻性电流基波分量峰值
        val ir3: Float?,            // 阻性电流3次谐波分量有效值
        val ir3p: Float?,           // 阻性电流3次谐波分量峰值
        val ic: Float?,             // 容性电流有效值
        val referenceVoltage: Float?,   // 参考电压有效值
        val activePower: Float?     // 有功功率（dBm）
    )

    /**
     * 参考电压获取方式
     */
    enum class VoltageAcquisitionMode(val code: Int, val displayName: String) {
        SECONDARY_VOLTAGE(0x01, "二次电压法"),
        MAINTENANCE_POWER(0x02, "检修电源法"),
        INDUCTION_PLATE(0x03, "感应板法"),
        TAIL_SCREEN_CURRENT(0x04, "末屏电流法"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): VoltageAcquisitionMode {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 测试方式
     */
    enum class TestMode(val code: Int, val displayName: String) {
        NO_COMPENSATION(0x01, "无补偿"),
        WITH_COMPENSATION(0x02, "补偿"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): TestMode {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 作业类型
     */
    enum class WorkType(val code: Int, val displayName: String) {
        LIVE_DETECTION(0x01, "带电检测"),
        POWER_OFF_TEST(0x02, "停电试验"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): WorkType {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 避雷器阻性电流测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("参考电压获取方式: ${voltageAcquisitionMode.displayName}")
            appendLine("测试方式: ${testMode.displayName}")
            appendLine("作业类型: ${workType.displayName}")
            appendLine()

            // 单位信息
            appendLine("单位:")
            appendLine("  Ix单位: ${ixUnit.displayName} (${ixUnit.symbol})")
            appendLine("  Irp单位: ${irpUnit.displayName} (${irpUnit.symbol})")
            appendLine("  Ir单位: ${irUnit.displayName} (${irUnit.symbol})")
            if (ir1Unit != CurrentUnit.UNKNOWN) {
                appendLine("  Ir1单位: ${ir1Unit.displayName} (${ir1Unit.symbol})")
            }
            if (ir1pUnit != CurrentUnit.UNKNOWN) {
                appendLine("  Ir1p单位: ${ir1pUnit.displayName} (${ir1pUnit.symbol})")
            }
            if (ir3Unit != CurrentUnit.UNKNOWN) {
                appendLine("  Ir3单位: ${ir3Unit.displayName} (${ir3Unit.symbol})")
            }
            if (ir3pUnit != CurrentUnit.UNKNOWN) {
                appendLine("  Ir3p单位: ${ir3pUnit.displayName} (${ir3pUnit.symbol})")
            }
            if (icUnit != CurrentUnit.UNKNOWN) {
                appendLine("  Ic单位: ${icUnit.displayName} (${icUnit.symbol})")
            }
            if (voltageUnit != VoltageUnit.UNKNOWN) {
                appendLine("  参考电压单位: ${voltageUnit.displayName} (${voltageUnit.symbol})")
            }
            appendLine()

            // A相数据
            phaseA?.let { phase ->
                appendLine("A相:")
                phase.ix?.let { appendLine("  全电流有效值: $it") }
                phase.irp?.let { appendLine("  阻性电流峰值: $it") }
                phase.ir?.let { appendLine("  阻性电流有效值: $it") }
                phase.phaseAngle?.let { appendLine("  相位角: $it °") }
                phase.compensationAngle?.let { appendLine("  补偿角度: $it °") }
                phase.ixp?.let { appendLine("  全电流峰值: $it") }
                phase.ir1?.let { appendLine("  阻性电流基波分量有效值: $it") }
                phase.ir1p?.let { appendLine("  阻性电流基波分量峰值: $it") }
                phase.ir3?.let { appendLine("  阻性电流3次谐波分量有效值: $it") }
                phase.ir3p?.let { appendLine("  阻性电流3次谐波分量峰值: $it") }
                phase.ic?.let { appendLine("  容性电流有效值: $it") }
                phase.referenceVoltage?.let { appendLine("  参考电压有效值: $it") }
                phase.activePower?.let { appendLine("  有功功率: $it dBm") }
                appendLine()
            }

            // B相数据
            phaseB?.let { phase ->
                appendLine("B相:")
                phase.ix?.let { appendLine("  全电流有效值: $it") }
                phase.irp?.let { appendLine("  阻性电流峰值: $it") }
                phase.ir?.let { appendLine("  阻性电流有效值: $it") }
                phase.phaseAngle?.let { appendLine("  相位角: $it °") }
                phase.compensationAngle?.let { appendLine("  补偿角度: $it °") }
                phase.ixp?.let { appendLine("  全电流峰值: $it") }
                phase.ir1?.let { appendLine("  阻性电流基波分量有效值: $it") }
                phase.ir1p?.let { appendLine("  阻性电流基波分量峰值: $it") }
                phase.ir3?.let { appendLine("  阻性电流3次谐波分量有效值: $it") }
                phase.ir3p?.let { appendLine("  阻性电流3次谐波分量峰值: $it") }
                phase.ic?.let { appendLine("  容性电流有效值: $it") }
                phase.referenceVoltage?.let { appendLine("  参考电压有效值: $it") }
                phase.activePower?.let { appendLine("  有功功率: $it dBm") }
                appendLine()
            }

            // C相数据
            phaseC?.let { phase ->
                appendLine("C相:")
                phase.ix?.let { appendLine("  全电流有效值: $it") }
                phase.irp?.let { appendLine("  阻性电流峰值: $it") }
                phase.ir?.let { appendLine("  阻性电流有效值: $it") }
                phase.phaseAngle?.let { appendLine("  相位角: $it °") }
                phase.compensationAngle?.let { appendLine("  补偿角度: $it °") }
                phase.ixp?.let { appendLine("  全电流峰值: $it") }
                phase.ir1?.let { appendLine("  阻性电流基波分量有效值: $it") }
                phase.ir1p?.let { appendLine("  阻性电流基波分量峰值: $it") }
                phase.ir3?.let { appendLine("  阻性电流3次谐波分量有效值: $it") }
                phase.ir3p?.let { appendLine("  阻性电流3次谐波分量峰值: $it") }
                phase.ic?.let { appendLine("  容性电流有效值: $it") }
                phase.referenceVoltage?.let { appendLine("  参考电压有效值: $it") }
                phase.activePower?.let { appendLine("  有功功率: $it dBm") }
            }
        }
    }

    // 使用基类默认实现，显示formatDisplay()的结果
    // 避雷器阻性电流测试仪数据结构复杂，包含多个可选字段
    // 详细的字段级原始数据实现可根据需要后续添加
}

/**
 * 避雷器阻性电流测试仪解析器
 * 根据表D.3实现
 */
class ArresterResistiveCurrentTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("ArresterResistiveCurrentTesterParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 基本数据
            if (data.size < 60) {
                println("ArresterResistiveCurrentTesterParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("ArresterResistiveCurrentTesterParser: 测试时间=$testTime")

            // [7:10] A相Ix - 全电流有效值
            val aIx = buffer.float
            // [11:14] A相Irp - 阻性电流峰值
            val aIrp = buffer.float
            // [15:18] A相Ir - 阻性电流有效值
            val aIr = buffer.float
            // [19:22] A相相位角
            val aPhaseAngle = buffer.float

            // [23:26] B相Ix
            val bIx = buffer.float
            // [27:30] B相Irp
            val bIrp = buffer.float
            // [31:34] B相Ir
            val bIr = buffer.float
            // [35:38] B相相位角
            val bPhaseAngle = buffer.float

            // [39:42] C相Ix
            val cIx = buffer.float
            // [43:46] C相Irp
            val cIrp = buffer.float
            // [47:50] C相Ir
            val cIr = buffer.float
            // [51:54] C相相位角
            val cPhaseAngle = buffer.float

            // [55:55] Ix单位
            val ixUnitCode = buffer.get().toInt() and 0xFF
            val ixUnit = CurrentUnit.fromCode(ixUnitCode)
            println("ArresterResistiveCurrentTesterParser: Ix单位代码=0x${ixUnitCode.toString(16)}, 单位=$ixUnit")

            // [56:56] Irp单位
            val irpUnitCode = buffer.get().toInt() and 0xFF
            val irpUnit = CurrentUnit.fromCode(irpUnitCode)
            println("ArresterResistiveCurrentTesterParser: Irp单位代码=0x${irpUnitCode.toString(16)}, 单位=$irpUnit")

            // [57:57] Ir单位
            val irUnitCode = buffer.get().toInt() and 0xFF
            val irUnit = CurrentUnit.fromCode(irUnitCode)
            println("ArresterResistiveCurrentTesterParser: Ir单位代码=0x${irUnitCode.toString(16)}, 单位=$irUnit")

            // [58:58] 参考电压获取方式
            val voltageAcquisitionMode = ArresterResistiveCurrentMeasurementData.VoltageAcquisitionMode.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [59:59] 测试方式
            val testMode = ArresterResistiveCurrentMeasurementData.TestMode.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [60:63] A相补偿角度
            val aCompensationAngle = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [64:67] B相补偿角度
            val bCompensationAngle = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [68:71] C相补偿角度
            val cCompensationAngle = if (buffer.position() + 4 <= data.size) buffer.float else null

            // [72:72] 作业类型
            val workType = if (buffer.position() + 1 <= data.size) {
                ArresterResistiveCurrentMeasurementData.WorkType.fromCode(buffer.get().toInt() and 0xFF)
            } else {
                ArresterResistiveCurrentMeasurementData.WorkType.UNKNOWN
            }

            // [73:76] A相Ixp - 全电流峰值
            val aIxp = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [77:80] A相Ir1 - 阻性电流基波分量有效值
            val aIr1 = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [81:84] A相Ir1p - 阻性电流基波分量峰值
            val aIr1p = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [85:88] A相Ir3 - 阻性电流3次谐波分量有效值
            val aIr3 = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [89:92] A相Ir3p - 阻性电流3次谐波分量峰值
            val aIr3p = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [93:96] A相Ic - 容性电流有效值
            val aIc = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [97:100] A相参考电压
            val aReferenceVoltage = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [101:104] A相有功功率
            val aActivePower = if (buffer.position() + 4 <= data.size) buffer.float else null

            // [105:108] B相Ixp
            val bIxp = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [109:112] B相Ir1
            val bIr1 = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [113:116] B相Ir1p
            val bIr1p = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [117:120] B相Ir3
            val bIr3 = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [121:124] B相Ir3p
            val bIr3p = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [125:128] B相Ic
            val bIc = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [129:132] B相参考电压
            val bReferenceVoltage = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [133:136] B相有功功率
            val bActivePower = if (buffer.position() + 4 <= data.size) buffer.float else null

            // [137:140] C相Ixp
            val cIxp = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [141:144] C相Ir1
            val cIr1 = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [145:148] C相Ir1p
            val cIr1p = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [149:152] C相Ir3
            val cIr3 = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [153:156] C相Ir3p
            val cIr3p = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [157:160] C相Ic
            val cIc = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [161:164] C相参考电压
            val cReferenceVoltage = if (buffer.position() + 4 <= data.size) buffer.float else null
            // [165:168] C相有功功率
            val cActivePower = if (buffer.position() + 4 <= data.size) buffer.float else null

            // [169:169] Ir1单位
            val ir1Unit = if (buffer.position() + 1 <= data.size) {
                CurrentUnit.fromCode(buffer.get().toInt() and 0xFF)
            } else {
                CurrentUnit.UNKNOWN
            }
            // [170:170] Ir1p单位
            val ir1pUnit = if (buffer.position() + 1 <= data.size) {
                CurrentUnit.fromCode(buffer.get().toInt() and 0xFF)
            } else {
                CurrentUnit.UNKNOWN
            }
            // [171:171] Ir3单位
            val ir3Unit = if (buffer.position() + 1 <= data.size) {
                CurrentUnit.fromCode(buffer.get().toInt() and 0xFF)
            } else {
                CurrentUnit.UNKNOWN
            }
            // [172:172] Ir3p单位
            val ir3pUnit = if (buffer.position() + 1 <= data.size) {
                CurrentUnit.fromCode(buffer.get().toInt() and 0xFF)
            } else {
                CurrentUnit.UNKNOWN
            }
            // [173:173] Ic单位
            val icUnit = if (buffer.position() + 1 <= data.size) {
                CurrentUnit.fromCode(buffer.get().toInt() and 0xFF)
            } else {
                CurrentUnit.UNKNOWN
            }
            // [174:174] 参考电压单位
            val voltageUnit = if (buffer.position() + 1 <= data.size) {
                VoltageUnit.fromCode(buffer.get().toInt() and 0xFF)
            } else {
                VoltageUnit.UNKNOWN
            }

            // 构建相数据
            val phaseA = if (isValidFloat(aIx) || isValidFloat(aIrp) || isValidFloat(aIr)) {
                ArresterResistiveCurrentMeasurementData.PhaseData(
                    ix = if (isValidFloat(aIx)) aIx else null,
                    irp = if (isValidFloat(aIrp)) aIrp else null,
                    ir = if (isValidFloat(aIr)) aIr else null,
                    phaseAngle = if (isValidFloat(aPhaseAngle)) aPhaseAngle else null,
                    compensationAngle = if (isValidFloat(aCompensationAngle)) aCompensationAngle else null,
                    ixp = if (isValidFloat(aIxp)) aIxp else null,
                    ir1 = if (isValidFloat(aIr1)) aIr1 else null,
                    ir1p = if (isValidFloat(aIr1p)) aIr1p else null,
                    ir3 = if (isValidFloat(aIr3)) aIr3 else null,
                    ir3p = if (isValidFloat(aIr3p)) aIr3p else null,
                    ic = if (isValidFloat(aIc)) aIc else null,
                    referenceVoltage = if (isValidFloat(aReferenceVoltage)) aReferenceVoltage else null,
                    activePower = if (isValidFloat(aActivePower)) aActivePower else null
                )
            } else null

            val phaseB = if (isValidFloat(bIx) || isValidFloat(bIrp) || isValidFloat(bIr)) {
                ArresterResistiveCurrentMeasurementData.PhaseData(
                    ix = if (isValidFloat(bIx)) bIx else null,
                    irp = if (isValidFloat(bIrp)) bIrp else null,
                    ir = if (isValidFloat(bIr)) bIr else null,
                    phaseAngle = if (isValidFloat(bPhaseAngle)) bPhaseAngle else null,
                    compensationAngle = if (isValidFloat(bCompensationAngle)) bCompensationAngle else null,
                    ixp = if (isValidFloat(bIxp)) bIxp else null,
                    ir1 = if (isValidFloat(bIr1)) bIr1 else null,
                    ir1p = if (isValidFloat(bIr1p)) bIr1p else null,
                    ir3 = if (isValidFloat(bIr3)) bIr3 else null,
                    ir3p = if (isValidFloat(bIr3p)) bIr3p else null,
                    ic = if (isValidFloat(bIc)) bIc else null,
                    referenceVoltage = if (isValidFloat(bReferenceVoltage)) bReferenceVoltage else null,
                    activePower = if (isValidFloat(bActivePower)) bActivePower else null
                )
            } else null

            val phaseC = if (isValidFloat(cIx) || isValidFloat(cIrp) || isValidFloat(cIr)) {
                ArresterResistiveCurrentMeasurementData.PhaseData(
                    ix = if (isValidFloat(cIx)) cIx else null,
                    irp = if (isValidFloat(cIrp)) cIrp else null,
                    ir = if (isValidFloat(cIr)) cIr else null,
                    phaseAngle = if (isValidFloat(cPhaseAngle)) cPhaseAngle else null,
                    compensationAngle = if (isValidFloat(cCompensationAngle)) cCompensationAngle else null,
                    ixp = if (isValidFloat(cIxp)) cIxp else null,
                    ir1 = if (isValidFloat(cIr1)) cIr1 else null,
                    ir1p = if (isValidFloat(cIr1p)) cIr1p else null,
                    ir3 = if (isValidFloat(cIr3)) cIr3 else null,
                    ir3p = if (isValidFloat(cIr3p)) cIr3p else null,
                    ic = if (isValidFloat(cIc)) cIc else null,
                    referenceVoltage = if (isValidFloat(cReferenceVoltage)) cReferenceVoltage else null,
                    activePower = if (isValidFloat(cActivePower)) cActivePower else null
                )
            } else null

            // 至少需要一相数据
            if (phaseA == null && phaseB == null && phaseC == null) {
                println("ArresterResistiveCurrentTesterParser: 没有找到有效的相数据")
                return null
            }

            println("ArresterResistiveCurrentTesterParser: 解析成功")
            return ArresterResistiveCurrentMeasurementData(
                instrumentType = InstrumentType.ARRESTER_RESISTIVE_CURRENT_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                phaseA = phaseA,
                phaseB = phaseB,
                phaseC = phaseC,
                ixUnit = ixUnit,
                irpUnit = irpUnit,
                irUnit = irUnit,
                ir1Unit = ir1Unit,
                ir1pUnit = ir1pUnit,
                ir3Unit = ir3Unit,
                ir3pUnit = ir3pUnit,
                icUnit = icUnit,
                voltageUnit = voltageUnit,
                voltageAcquisitionMode = voltageAcquisitionMode,
                testMode = testMode,
                workType = workType
            )

        } catch (e: Exception) {
            println("ArresterResistiveCurrentTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 有载分接开关测试仪测量数据
 * 根据表D.4定义
 */
data class OnLoadTapChangerMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.ON_LOAD_TAP_CHANGER_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 测试类型
    val testType: TestType,

    // 过渡时间（三相）
    val phaseATransitionTime1: Float?,  // A相过渡时间t1
    val phaseBTransitionTime1: Float?,  // B相过渡时间t1
    val phaseCTransitionTime1: Float?,  // C相过渡时间t1
    val phaseATransitionTime2: Float?,  // A相过渡时间t2（双过渡电阻时必备）
    val phaseBTransitionTime2: Float?,  // B相过渡时间t2
    val phaseCTransitionTime2: Float?,  // C相过渡时间t2
    val phaseATransitionTime3: Float?,  // A相过渡时间t3（双/四过渡电阻时必备）
    val phaseBTransitionTime3: Float?,  // B相过渡时间t3
    val phaseCTransitionTime3: Float?,  // C相过渡时间t3

    // 时间单位
    val timeUnit: TimeUnit,

    // 过渡电阻（三相）
    val phaseATransitionResistance1: Float,  // A相过渡电阻1
    val phaseATransitionResistance2: Float?,  // A相过渡电阻2（双过渡电阻时必备）
    val phaseABridgeResistance: Float?,      // A相桥接电阻
    val phaseBTransitionResistance1: Float,  // B相过渡电阻1
    val phaseBTransitionResistance2: Float?,  // B相过渡电阻2
    val phaseBBridgeResistance: Float?,      // B相桥接电阻
    val phaseCTransitionResistance1: Float,  // C相过渡电阻1
    val phaseCTransitionResistance2: Float?,  // C相过渡电阻2
    val phaseCBridgeResistance: Float?,      // C相桥接电阻

    // 电阻单位
    val transitionResistanceUnit: ResistanceUnit,  // 过渡电阻单位
    val bridgeResistanceUnit: ResistanceUnit,      // 桥接电阻单位

    // 过渡波形数据
    val waveformPointCount: Int,  // 过渡波形点数N
    val currentValue: Float,      // 电流值
    val currentUnit: CurrentUnit, // 电流单位

    // 三相切换不同步时间
    val threePhaseAsyncTime: Float?,      // 三相切换不同步时间
    val threePhaseAsyncTimeUnit: TimeUnit?,  // 三相切换不同步时间单位

    // 时间步长
    val timeStep: Float?,          // 时间步长△t
    val timeStepUnit: TimeUnit?,   // 时间步长单位

    // 过渡波形数据序列
    val phaseAWaveformData: List<Float>?,  // A相过渡波形数据序列
    val phaseBWaveformData: List<Float>?,  // B相过渡波形数据序列
    val phaseCWaveformData: List<Float>?,  // C相过渡波形数据序列
    val waveformDataUnit: VoltageUnit?,    // 过渡波形数据单位（直流测试为电压，交流测试为电流）

    // 切换时间T
    val phaseASwitchingTime: Float,  // A相切换时间T
    val phaseBSwitchingTime: Float,  // B相切换时间T
    val phaseCSwitchingTime: Float,  // C相切换时间T

    // 四过渡电阻时的额外电阻
    val phaseATransitionResistance3: Float?,  // A相过渡电阻3（四过渡电阻时必备）
    val phaseATransitionResistance4: Float?,  // A相过渡电阻4
    val phaseBTransitionResistance3: Float?,  // B相过渡电阻3
    val phaseBTransitionResistance4: Float?,  // B相过渡电阻4
    val phaseCTransitionResistance3: Float?,  // C相过渡电阻3
    val phaseCTransitionResistance4: Float?,  // C相过渡电阻4

    // 各相切换时间
    val phaseASwitchTime1: Float?,  // A相第1次切换时间
    val phaseASwitchTime2: Float?,  // A相第2次切换时间
    val phaseASwitchTime3: Float?,  // A相第3次切换时间
    val phaseBSwitchTime1: Float?,  // B相第1次切换时间
    val phaseBSwitchTime2: Float?,  // B相第2次切换时间
    val phaseBSwitchTime3: Float?,  // B相第3次切换时间
    val phaseCSwitchTime1: Float?,  // C相第1次切换时间
    val phaseCSwitchTime2: Float?,  // C相第2次切换时间
    val phaseCSwitchTime3: Float?   // C相第3次切换时间
) : MeasurementData() {

    /**
     * 测试类型枚举
     */
    enum class TestType(val code: Int, val displayName: String) {
        DC_TEST(0x01, "直流测试"),
        AC_TEST(0x02, "交流测试"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): TestType {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 有载分接开关测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("测试类型: ${testType.displayName}")
            appendLine()

            // 过渡时间
            appendLine("过渡时间:")
            phaseATransitionTime1?.let { appendLine("  A相过渡时间t1: $it") }
            phaseBTransitionTime1?.let { appendLine("  B相过渡时间t1: $it") }
            phaseCTransitionTime1?.let { appendLine("  C相过渡时间t1: $it") }
            phaseATransitionTime2?.let { appendLine("  A相过渡时间t2: $it") }
            phaseBTransitionTime2?.let { appendLine("  B相过渡时间t2: $it") }
            phaseCTransitionTime2?.let { appendLine("  C相过渡时间t2: $it") }
            phaseATransitionTime3?.let { appendLine("  A相过渡时间t3: $it") }
            phaseBTransitionTime3?.let { appendLine("  B相过渡时间t3: $it") }
            phaseCTransitionTime3?.let { appendLine("  C相过渡时间t3: $it") }
            appendLine("时间单位: ${timeUnit.symbol}")
            appendLine()

            // 过渡电阻
            appendLine("过渡电阻:")
            appendLine("  A相过渡电阻1: $phaseATransitionResistance1")
            phaseATransitionResistance2?.let { appendLine("  A相过渡电阻2: $it") }
            phaseATransitionResistance3?.let { appendLine("  A相过渡电阻3: $it") }
            phaseATransitionResistance4?.let { appendLine("  A相过渡电阻4: $it") }
            appendLine("  B相过渡电阻1: $phaseBTransitionResistance1")
            phaseBTransitionResistance2?.let { appendLine("  B相过渡电阻2: $it") }
            phaseBTransitionResistance3?.let { appendLine("  B相过渡电阻3: $it") }
            phaseBTransitionResistance4?.let { appendLine("  B相过渡电阻4: $it") }
            appendLine("  C相过渡电阻1: $phaseCTransitionResistance1")
            phaseCTransitionResistance2?.let { appendLine("  C相过渡电阻2: $it") }
            phaseCTransitionResistance3?.let { appendLine("  C相过渡电阻3: $it") }
            phaseCTransitionResistance4?.let { appendLine("  C相过渡电阻4: $it") }
            appendLine("过渡电阻单位: ${transitionResistanceUnit.symbol}")
            appendLine()

            // 桥接电阻
            if (phaseABridgeResistance != null || phaseBBridgeResistance != null || phaseCBridgeResistance != null) {
                appendLine("桥接电阻:")
                phaseABridgeResistance?.let { appendLine("  A相桥接电阻: $it") }
                phaseBBridgeResistance?.let { appendLine("  B相桥接电阻: $it") }
                phaseCBridgeResistance?.let { appendLine("  C相桥接电阻: $it") }
                appendLine("桥接电阻单位: ${bridgeResistanceUnit.symbol}")
                appendLine()
            }

            // 电流值
            appendLine("电流值: $currentValue")
            appendLine("电流单位: ${currentUnit.symbol}")
            appendLine()

            // 三相切换不同步时间
            threePhaseAsyncTime?.let {
                appendLine("三相切换不同步时间: $it")
                threePhaseAsyncTimeUnit?.let { unit -> appendLine("三相切换不同步时间单位: ${unit.symbol}") }
                appendLine()
            }

            // 切换时间T
            appendLine("切换时间T:")
            appendLine("  A相切换时间T: $phaseASwitchingTime")
            appendLine("  B相切换时间T: $phaseBSwitchingTime")
            appendLine("  C相切换时间T: $phaseCSwitchingTime")
            appendLine()

            // 各相切换时间
            if (phaseASwitchTime1 != null || phaseBSwitchTime1 != null || phaseCSwitchTime1 != null) {
                appendLine("各相切换时间:")
                phaseASwitchTime1?.let { appendLine("  A相第1次切换时间: $it") }
                phaseASwitchTime2?.let { appendLine("  A相第2次切换时间: $it") }
                phaseASwitchTime3?.let { appendLine("  A相第3次切换时间: $it") }
                phaseBSwitchTime1?.let { appendLine("  B相第1次切换时间: $it") }
                phaseBSwitchTime2?.let { appendLine("  B相第2次切换时间: $it") }
                phaseBSwitchTime3?.let { appendLine("  B相第3次切换时间: $it") }
                phaseCSwitchTime1?.let { appendLine("  C相第1次切换时间: $it") }
                phaseCSwitchTime2?.let { appendLine("  C相第2次切换时间: $it") }
                phaseCSwitchTime3?.let { appendLine("  C相第3次切换时间: $it") }
                appendLine()
            }

            // 波形数据
            if (waveformPointCount > 0) {
                appendLine("过渡波形数据:")
                appendLine("  波形点数: $waveformPointCount")
                timeStep?.let {
                    appendLine("  时间步长: $it")
                    timeStepUnit?.let { unit -> appendLine("  时间步长单位: ${unit.symbol}") }
                }
                waveformDataUnit?.let { appendLine("  数据单位: ${it.symbol}") }

                // 显示波形数据
                phaseAWaveformData?.let { data ->
                    appendLine("  A相波形数据点数: ${data.size}")
                    if (data.isNotEmpty()) {
                        appendLine("  A相波形数据: ${data.joinToString(", ")}")
                    }
                }
                phaseBWaveformData?.let { data ->
                    appendLine("  B相波形数据点数: ${data.size}")
                    if (data.isNotEmpty()) {
                        appendLine("  B相波形数据: ${data.joinToString(", ")}")
                    }
                }
                phaseCWaveformData?.let { data ->
                    appendLine("  C相波形数据点数: ${data.size}")
                    if (data.isNotEmpty()) {
                        appendLine("  C相波形数据: ${data.joinToString(", ")}")
                    }
                }
            }
        }
    }

    // 使用基类默认实现，显示formatDisplay()的结果
    // 有载分接开关测试仪数据结构复杂，包含多个可选字段和波形数据
    // 详细的字段级原始数据实现可根据需要后续添加
}

/**
 * 有载分接开关测试仪解析器
 * 根据表D.4实现
 */
class OnLoadTapChangerTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("OnLoadTapChangerTesterParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 1字节测试类型 + 基本数据
            if (data.size < 100) {
                println("OnLoadTapChangerTesterParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("OnLoadTapChangerTesterParser: 测试时间=$testTime")

            // [7:7] 测试类型 1字节
            val testTypeCode = buffer.get().toInt() and 0xFF
            val testType = OnLoadTapChangerMeasurementData.TestType.fromCode(testTypeCode)
            println("OnLoadTapChangerTesterParser: 测试类型=$testType")

            // [8:11] A相过渡时间t1
            val phaseATransitionTime1 = buffer.float
            // [12:15] B相过渡时间t1
            val phaseBTransitionTime1 = buffer.float
            // [16:19] C相过渡时间t1
            val phaseCTransitionTime1 = buffer.float

            // [20:23] A相过渡时间t2
            val phaseATransitionTime2 = buffer.float
            // [24:27] B相过渡时间t2
            val phaseBTransitionTime2 = buffer.float
            // [28:31] C相过渡时间t2
            val phaseCTransitionTime2 = buffer.float

            // [32:35] A相过渡时间t3
            val phaseATransitionTime3 = buffer.float
            // [36:39] B相过渡时间t3
            val phaseBTransitionTime3 = buffer.float
            // [40:43] C相过渡时间t3
            val phaseCTransitionTime3 = buffer.float

            // [44:44] 时间单位
            val timeUnitCode = buffer.get().toInt() and 0xFF
            val timeUnit = TimeUnit.fromCode(timeUnitCode)
            println("OnLoadTapChangerTesterParser: 时间单位=$timeUnit")

            // [45:48] A相过渡电阻1
            val phaseATransitionResistance1 = buffer.float
            // [49:52] A相过渡电阻2
            val phaseATransitionResistance2 = buffer.float
            // [53:56] A相桥接电阻
            val phaseABridgeResistance = buffer.float

            // [57:60] B相过渡电阻1
            val phaseBTransitionResistance1 = buffer.float
            // [61:64] B相过渡电阻2
            val phaseBTransitionResistance2 = buffer.float
            // [65:68] B相桥接电阻
            val phaseBBridgeResistance = buffer.float

            // [69:72] C相过渡电阻1
            val phaseCTransitionResistance1 = buffer.float
            // [73:76] C相过渡电阻2
            val phaseCTransitionResistance2 = buffer.float
            // [77:80] C相桥接电阻
            val phaseCBridgeResistance = buffer.float

            // [81:81] 过渡电阻单位
            val transitionResistanceUnitCode = buffer.get().toInt() and 0xFF
            val transitionResistanceUnit = ResistanceUnit.fromCode(transitionResistanceUnitCode)

            // [82:82] 桥接电阻单位
            val bridgeResistanceUnitCode = buffer.get().toInt() and 0xFF
            val bridgeResistanceUnit = ResistanceUnit.fromCode(bridgeResistanceUnitCode)

            // [83:86] 过渡波形点数N
            val waveformPointCount = buffer.int
            println("OnLoadTapChangerTesterParser: 波形点数=$waveformPointCount")

            // [87:90] 电流值
            val currentValue = buffer.float

            // [91:91] 电流单位
            val currentUnitCode = buffer.get().toInt() and 0xFF
            val currentUnit = CurrentUnit.fromCode(currentUnitCode)

            // [92:95] 三相切换不同步时间
            val threePhaseAsyncTime = buffer.float

            // [96:96] 三相切换不同步时间单位
            val threePhaseAsyncTimeUnitCode = buffer.get().toInt() and 0xFF
            val threePhaseAsyncTimeUnit = TimeUnit.fromCode(threePhaseAsyncTimeUnitCode)

            // 解析波形数据（如果N>0）
            var timeStep: Float? = null
            var timeStepUnit: TimeUnit? = null
            var phaseAWaveformData: List<Float>? = null
            var phaseBWaveformData: List<Float>? = null
            var phaseCWaveformData: List<Float>? = null
            var waveformDataUnit: VoltageUnit? = null

            if (waveformPointCount > 0) {
                // [97:100] 时间步长△t
                val timeStepValue = buffer.float
                timeStep = if (isValidFloat(timeStepValue)) timeStepValue else null

                // [101:101] 时间步长单位
                val timeStepUnitCode = buffer.get().toInt() and 0xFF
                timeStepUnit = TimeUnit.fromCode(timeStepUnitCode)

                // [102:(101+4*N)] A相过渡波形数据序列
                phaseAWaveformData = mutableListOf()
                for (i in 0 until waveformPointCount) {
                    val value = buffer.float
                    if (isValidFloat(value)) {
                        phaseAWaveformData.add(value)
                    }
                }

                // [102+4*N:(101+8*N)] B相过渡波形数据序列
                phaseBWaveformData = mutableListOf()
                for (i in 0 until waveformPointCount) {
                    val value = buffer.float
                    if (isValidFloat(value)) {
                        phaseBWaveformData.add(value)
                    }
                }

                // [102+8*N:(101+12*N)] C相过渡波形数据序列
                phaseCWaveformData = mutableListOf()
                for (i in 0 until waveformPointCount) {
                    val value = buffer.float
                    if (isValidFloat(value)) {
                        phaseCWaveformData.add(value)
                    }
                }

                // [102+12*N:102+12*N] 过渡波形数据单位
                val waveformDataUnitCode = buffer.get().toInt() and 0xFF
                waveformDataUnit = VoltageUnit.fromCode(waveformDataUnitCode)
            }

            // 计算切换时间T的位置
            val switchingTimePosition = if (waveformPointCount > 0) {
                103 + 12 * waveformPointCount
            } else {
                97
            }

            // 确保有足够的数据
            if (switchingTimePosition + 12 > data.size) {
                println("OnLoadTapChangerTesterParser: 数据长度不足，无法读取切换时间T")
                return null
            }

            buffer.position(switchingTimePosition)

            // A相切换时间T
            val phaseASwitchingTime = buffer.float
            // B相切换时间T
            val phaseBSwitchingTime = buffer.float
            // C相切换时间T
            val phaseCSwitchingTime = buffer.float

            println("OnLoadTapChangerTesterParser: 切换时间T - A=$phaseASwitchingTime, B=$phaseBSwitchingTime, C=$phaseCSwitchingTime")

            // 读取四过渡电阻（如果有）
            // [115+12*N:118+12*N] A相过渡电阻3
            val resistancePosition = 115 + 12 * waveformPointCount
            var phaseATransitionResistance3: Float? = null
            var phaseATransitionResistance4: Float? = null
            var phaseBTransitionResistance3: Float? = null
            var phaseBTransitionResistance4: Float? = null
            var phaseCTransitionResistance3: Float? = null
            var phaseCTransitionResistance4: Float? = null

            if (resistancePosition + 24 <= data.size) {
                buffer.position(resistancePosition)
                phaseATransitionResistance3 = buffer.float
                phaseATransitionResistance4 = buffer.float
                phaseBTransitionResistance3 = buffer.float
                phaseBTransitionResistance4 = buffer.float
                phaseCTransitionResistance3 = buffer.float
                phaseCTransitionResistance4 = buffer.float
            }

            // 读取各相切换时间（如果有）
            // [139+12*N:142+12*N] A相第1次切换时间
            // 位置从139+12*N开始，一路顺下来
            var phaseASwitchTime1: Float? = null
            var phaseASwitchTime2: Float? = null
            var phaseASwitchTime3: Float? = null
            var phaseBSwitchTime1: Float? = null
            var phaseBSwitchTime2: Float? = null
            var phaseBSwitchTime3: Float? = null
            var phaseCSwitchTime1: Float? = null
            var phaseCSwitchTime2: Float? = null
            var phaseCSwitchTime3: Float? = null

            val switchTimePosition = 139 + 12 * waveformPointCount
            println("OnLoadTapChangerTesterParser: 尝试读取各相切换时间，位置=$switchTimePosition, 数据总长度=${data.size}")

            if (switchTimePosition + 36 <= data.size) {
                buffer.position(switchTimePosition)
                phaseASwitchTime1 = buffer.float
                phaseASwitchTime2 = buffer.float
                phaseASwitchTime3 = buffer.float
                phaseBSwitchTime1 = buffer.float
                phaseBSwitchTime2 = buffer.float
                phaseBSwitchTime3 = buffer.float
                phaseCSwitchTime1 = buffer.float
                phaseCSwitchTime2 = buffer.float
                phaseCSwitchTime3 = buffer.float

                println("OnLoadTapChangerTesterParser: 各相切换时间 - A1=$phaseASwitchTime1, A2=$phaseASwitchTime2, A3=$phaseASwitchTime3")
                println("OnLoadTapChangerTesterParser: 各相切换时间 - B1=$phaseBSwitchTime1, B2=$phaseBSwitchTime2, B3=$phaseBSwitchTime3")
                println("OnLoadTapChangerTesterParser: 各相切换时间 - C1=$phaseCSwitchTime1, C2=$phaseCSwitchTime2, C3=$phaseCSwitchTime3")
            } else {
                println("OnLoadTapChangerTesterParser: 数据长度不足，无法读取各相切换时间")
            }

            println("OnLoadTapChangerTesterParser: 解析成功")
            return OnLoadTapChangerMeasurementData(
                instrumentType = InstrumentType.ON_LOAD_TAP_CHANGER_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                testType = testType,
                phaseATransitionTime1 = if (isValidFloat(phaseATransitionTime1)) phaseATransitionTime1 else null,
                phaseBTransitionTime1 = if (isValidFloat(phaseBTransitionTime1)) phaseBTransitionTime1 else null,
                phaseCTransitionTime1 = if (isValidFloat(phaseCTransitionTime1)) phaseCTransitionTime1 else null,
                phaseATransitionTime2 = if (isValidFloat(phaseATransitionTime2)) phaseATransitionTime2 else null,
                phaseBTransitionTime2 = if (isValidFloat(phaseBTransitionTime2)) phaseBTransitionTime2 else null,
                phaseCTransitionTime2 = if (isValidFloat(phaseCTransitionTime2)) phaseCTransitionTime2 else null,
                phaseATransitionTime3 = if (isValidFloat(phaseATransitionTime3)) phaseATransitionTime3 else null,
                phaseBTransitionTime3 = if (isValidFloat(phaseBTransitionTime3)) phaseBTransitionTime3 else null,
                phaseCTransitionTime3 = if (isValidFloat(phaseCTransitionTime3)) phaseCTransitionTime3 else null,
                timeUnit = timeUnit,
                phaseATransitionResistance1 = phaseATransitionResistance1,
                phaseATransitionResistance2 = if (isValidFloat(phaseATransitionResistance2)) phaseATransitionResistance2 else null,
                phaseABridgeResistance = if (isValidFloat(phaseABridgeResistance)) phaseABridgeResistance else null,
                phaseBTransitionResistance1 = phaseBTransitionResistance1,
                phaseBTransitionResistance2 = if (isValidFloat(phaseBTransitionResistance2)) phaseBTransitionResistance2 else null,
                phaseBBridgeResistance = if (isValidFloat(phaseBBridgeResistance)) phaseBBridgeResistance else null,
                phaseCTransitionResistance1 = phaseCTransitionResistance1,
                phaseCTransitionResistance2 = if (isValidFloat(phaseCTransitionResistance2)) phaseCTransitionResistance2 else null,
                phaseCBridgeResistance = if (isValidFloat(phaseCBridgeResistance)) phaseCBridgeResistance else null,
                transitionResistanceUnit = transitionResistanceUnit,
                bridgeResistanceUnit = bridgeResistanceUnit,
                waveformPointCount = waveformPointCount,
                currentValue = currentValue,
                currentUnit = currentUnit,
                threePhaseAsyncTime = if (isValidFloat(threePhaseAsyncTime)) threePhaseAsyncTime else null,
                threePhaseAsyncTimeUnit = if (isValidFloat(threePhaseAsyncTime)) threePhaseAsyncTimeUnit else null,
                timeStep = timeStep,
                timeStepUnit = timeStepUnit,
                phaseAWaveformData = phaseAWaveformData,
                phaseBWaveformData = phaseBWaveformData,
                phaseCWaveformData = phaseCWaveformData,
                waveformDataUnit = waveformDataUnit,
                phaseASwitchingTime = phaseASwitchingTime,
                phaseBSwitchingTime = phaseBSwitchingTime,
                phaseCSwitchingTime = phaseCSwitchingTime,
                phaseATransitionResistance3 = if (isValidFloat(phaseATransitionResistance3)) phaseATransitionResistance3 else null,
                phaseATransitionResistance4 = if (isValidFloat(phaseATransitionResistance4)) phaseATransitionResistance4 else null,
                phaseBTransitionResistance3 = if (isValidFloat(phaseBTransitionResistance3)) phaseBTransitionResistance3 else null,
                phaseBTransitionResistance4 = if (isValidFloat(phaseBTransitionResistance4)) phaseBTransitionResistance4 else null,
                phaseCTransitionResistance3 = if (isValidFloat(phaseCTransitionResistance3)) phaseCTransitionResistance3 else null,
                phaseCTransitionResistance4 = if (isValidFloat(phaseCTransitionResistance4)) phaseCTransitionResistance4 else null,
                phaseASwitchTime1 = if (isValidFloat(phaseASwitchTime1)) phaseASwitchTime1 else null,
                phaseASwitchTime2 = if (isValidFloat(phaseASwitchTime2)) phaseASwitchTime2 else null,
                phaseASwitchTime3 = if (isValidFloat(phaseASwitchTime3)) phaseASwitchTime3 else null,
                phaseBSwitchTime1 = if (isValidFloat(phaseBSwitchTime1)) phaseBSwitchTime1 else null,
                phaseBSwitchTime2 = if (isValidFloat(phaseBSwitchTime2)) phaseBSwitchTime2 else null,
                phaseBSwitchTime3 = if (isValidFloat(phaseBSwitchTime3)) phaseBSwitchTime3 else null,
                phaseCSwitchTime1 = if (isValidFloat(phaseCSwitchTime1)) phaseCSwitchTime1 else null,
                phaseCSwitchTime2 = if (isValidFloat(phaseCSwitchTime2)) phaseCSwitchTime2 else null,
                phaseCSwitchTime3 = if (isValidFloat(phaseCSwitchTime3)) phaseCSwitchTime3 else null
            )

        } catch (e: Exception) {
            println("OnLoadTapChangerTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 检查Float是否为有效值
     * 0xFFFFFFFF转换为Float后是NaN
     */
    private fun Float.isValidFloat(): Boolean {
        return !this.isNaN() && !this.isInfinite()
    }
}

/**
 * 介质损耗测试仪测量数据
 * 根据表D.1定义
 */
data class DielectricLossMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.DIELECTRIC_LOSS_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 试验测量方法
    val testMethod: TestMethod,

    // 介质损耗% (自激法时为C1介质损耗，非自激法时为介质损耗)
    val dielectricLoss: Float,

    // 电容量 (自激法时为C1电容量，非自激法时为电容量)
    val capacitance: Float,

    // C2介质损耗% (仅自激法有效)
    val c2DielectricLoss: Float?,

    // C2电容量 (仅自激法有效)
    val c2Capacitance: Float?,

    // 电容量单位
    val capacitanceUnit: CapacitanceUnit,

    // 试验电压
    val testVoltage: Float,

    // 电压单位
    val voltageUnit: VoltageUnit,

    // 试验电流
    val testCurrent: Float,

    // 电流单位
    val currentUnit: CurrentUnit,

    // 测试绕组 (仅自激法有效)
    val testWinding: TestWinding?
) : MeasurementData() {

    /**
     * 试验测量方法枚举
     */
    enum class TestMethod(val code: Int, val displayName: String) {
        POSITIVE_CONNECTION(0x01, "正接"),
        REVERSE_CONNECTION(0x02, "反接"),
        SELF_EXCITATION(0x03, "自激法"),
        LOW_VOLTAGE_REVERSE_SHIELD(0x04, "低压反接屏蔽法"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): TestMethod {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 测试绕组枚举 (仅自激法有效)
     */
    enum class TestWinding(val code: Int, val displayName: String) {
        HIGH_VOLTAGE(0x01, "高压绕组"),
        MEDIUM_VOLTAGE(0x02, "中压绕组"),
        LOW_VOLTAGE(0x03, "低压绕组"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): TestWinding {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 介质损耗测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("试验测量方法: ${testMethod.displayName}")
            testWinding?.let { appendLine("测试绕组: ${it.displayName}") }
            appendLine()

            // 介质损耗和电容量
            if (testMethod == TestMethod.SELF_EXCITATION) {
                appendLine("C1介质损耗: $dielectricLoss %")
                appendLine("C1电容量: $capacitance")
                c2DielectricLoss?.let { appendLine("C2介质损耗: $it %") }
                c2Capacitance?.let { appendLine("C2电容量: $it") }
            } else {
                appendLine("介质损耗: ${formatFloatValue(dielectricLoss)} %")
                appendLine("电容量: ${formatFloatValue(capacitance)}")
            }
            appendLine()

            appendLine("试验电压: ${formatFloatValue(testVoltage)}")
            appendLine("试验电流: $testCurrent")
            appendLine()

            // 单位信息单独显示一排
            appendLine("单位:")
            appendLine("  电容量单位: ${capacitanceUnit.displayName} (${capacitanceUnit.symbol})")
            appendLine("  电压单位: ${voltageUnit.displayName} (${voltageUnit.symbol})")
            appendLine("  电流单位: ${currentUnit.displayName} (${currentUnit.symbol})")
        }
    }

    override fun formatDisplayWithRawData(rawData: ByteArray): String {
        return buildString {
            appendLine("=== 介质损耗测试数据 ===")

            // 测试时间 [0:6] 7字节
            testTime?.let {
                appendLine("测试时间: $it")
                if (rawData.size >= 7) {
                    appendLine("  原始数据: ${rawData.sliceArray(0..6).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 试验测量方法 [7:7] 1字节
            appendLine("试验测量方法: ${testMethod.displayName}")
            if (rawData.size >= 8) {
                appendLine("  原始数据: ${rawData.sliceArray(7..7).joinToString(" ") { "%02X".format(it) }}")
            }

            // 介质损耗 [8:11] 4字节
            if (testMethod == TestMethod.SELF_EXCITATION) {
                appendLine("C1介质损耗: $dielectricLoss %")
            } else {
                appendLine("介质损耗: ${formatFloatValue(dielectricLoss)} %")
            }
            if (rawData.size >= 12) {
                appendLine("  原始数据: ${rawData.sliceArray(8..11).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电容量 [12:15] 4字节
            if (testMethod == TestMethod.SELF_EXCITATION) {
                appendLine("C1电容量: $capacitance")
            } else {
                appendLine("电容量: ${formatFloatValue(capacitance)}")
            }
            if (rawData.size >= 16) {
                appendLine("  原始数据: ${rawData.sliceArray(12..15).joinToString(" ") { "%02X".format(it) }}")
            }

            // C2介质损耗 [16:19] 4字节（仅自激法）
            c2DielectricLoss?.let {
                appendLine("C2介质损耗: $it %")
                if (rawData.size >= 20) {
                    appendLine("  原始数据: ${rawData.sliceArray(16..19).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // C2电容量 [20:23] 4字节（仅自激法）
            c2Capacitance?.let {
                appendLine("C2电容量: $it")
                if (rawData.size >= 24) {
                    appendLine("  原始数据: ${rawData.sliceArray(20..23).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 电容量单位 [24:24] 1字节
            appendLine("电容量单位: ${capacitanceUnit.displayName} (${capacitanceUnit.symbol})")
            if (rawData.size >= 25) {
                appendLine("  原始数据: ${rawData.sliceArray(24..24).joinToString(" ") { "%02X".format(it) }}")
            }

            // 试验电压 [25:28] 4字节
            appendLine("试验电压: ${formatFloatValue(testVoltage)}")
            if (rawData.size >= 29) {
                appendLine("  原始数据: ${rawData.sliceArray(25..28).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电压单位 [29:29] 1字节
            appendLine("电压单位: ${voltageUnit.displayName} (${voltageUnit.symbol})")
            if (rawData.size >= 30) {
                appendLine("  原始数据: ${rawData.sliceArray(29..29).joinToString(" ") { "%02X".format(it) }}")
            }

            // 试验电流 [30:33] 4字节
            appendLine("试验电流: $testCurrent")
            if (rawData.size >= 34) {
                appendLine("  原始数据: ${rawData.sliceArray(30..33).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电流单位 [34:34] 1字节
            appendLine("电流单位: ${currentUnit.displayName} (${currentUnit.symbol})")
            if (rawData.size >= 35) {
                appendLine("  原始数据: ${rawData.sliceArray(34..34).joinToString(" ") { "%02X".format(it) }}")
            }

            // 测试绕组 [35:35] 1字节
            testWinding?.let {
                appendLine("测试绕组: ${it.displayName}")
                if (rawData.size >= 36) {
                    appendLine("  原始数据: ${rawData.sliceArray(35..35).joinToString(" ") { "%02X".format(it) }}")
                }
            }
        }
    }
}

/**
 * 介质损耗测试仪解析器
 * 根据表D.1实现
 */
class DielectricLossTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("DielectricLossTesterParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 基本数据
            if (data.size < 35) {
                println("DielectricLossTesterParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("DielectricLossTesterParser: 测试时间=$testTime")

            // [7:7] 试验测量方法 1字节
            val testMethodCode = buffer.get().toInt() and 0xFF
            val testMethod = DielectricLossMeasurementData.TestMethod.fromCode(testMethodCode)
            println("DielectricLossTesterParser: 试验测量方法代码=0x${testMethodCode.toString(16)}, 方法=$testMethod")

            // [8:11] 介质损耗% 4字节 float
            val dielectricLoss = buffer.float
            println("DielectricLossTesterParser: 介质损耗=$dielectricLoss %")

            // [12:15] 电容量 4字节 float
            val capacitance = buffer.float
            println("DielectricLossTesterParser: 电容量=$capacitance")

            // [16:19] C2介质损耗% 4字节 float (非自激法时为0xFFFFFFFF)
            val c2DielectricLoss = buffer.float
            val c2DielectricLossValue = if (isValidFloat(c2DielectricLoss)) c2DielectricLoss else null
            println("DielectricLossTesterParser: C2介质损耗=$c2DielectricLossValue")

            // [20:23] C2电容量 4字节 float (非自激法时为0xFFFFFFFF)
            val c2Capacitance = buffer.float
            val c2CapacitanceValue = if (isValidFloat(c2Capacitance)) c2Capacitance else null
            println("DielectricLossTesterParser: C2电容量=$c2CapacitanceValue")

            // [24:24] 电容量单位 1字节
            val capacitanceUnitCode = buffer.get().toInt() and 0xFF
            val capacitanceUnit = CapacitanceUnit.fromCode(capacitanceUnitCode)
            println("DielectricLossTesterParser: 电容量单位代码=0x${capacitanceUnitCode.toString(16)}, 单位=$capacitanceUnit")

            // [25:28] 试验电压 4字节 float
            val testVoltage = buffer.float
            println("DielectricLossTesterParser: 试验电压=$testVoltage")

            // [29:29] 电压单位 1字节
            val voltageUnitCode = buffer.get().toInt() and 0xFF
            val voltageUnit = VoltageUnit.fromCode(voltageUnitCode)
            println("DielectricLossTesterParser: 电压单位代码=0x${voltageUnitCode.toString(16)}, 单位=$voltageUnit")

            // [30:33] 试验电流 4字节 float
            val testCurrent = buffer.float
            println("DielectricLossTesterParser: 试验电流=$testCurrent")

            // [34:34] 电流单位 1字节
            val currentUnitCode = buffer.get().toInt() and 0xFF
            val currentUnit = CurrentUnit.fromCode(currentUnitCode)
            println("DielectricLossTesterParser: 电流单位代码=0x${currentUnitCode.toString(16)}, 单位=$currentUnit")

            // [35:35] 测试绕组 1字节 (仅自激法有效)
            val testWinding = if (buffer.position() < data.size) {
                val windingCode = buffer.get().toInt() and 0xFF
                if (testMethod == DielectricLossMeasurementData.TestMethod.SELF_EXCITATION) {
                    DielectricLossMeasurementData.TestWinding.fromCode(windingCode)
                } else {
                    null
                }
            } else {
                null
            }
            println("DielectricLossTesterParser: 测试绕组=$testWinding")

            println("DielectricLossTesterParser: 解析成功")
            return DielectricLossMeasurementData(
                instrumentType = InstrumentType.DIELECTRIC_LOSS_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                testMethod = testMethod,
                dielectricLoss = dielectricLoss,
                capacitance = capacitance,
                c2DielectricLoss = c2DielectricLossValue,
                c2Capacitance = c2CapacitanceValue,
                capacitanceUnit = capacitanceUnit,
                testVoltage = testVoltage,
                voltageUnit = voltageUnit,
                testCurrent = testCurrent,
                currentUnit = currentUnit,
                testWinding = testWinding
            )

        } catch (e: Exception) {
            println("DielectricLossTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 回路电阻测试仪测量数据
 * 根据表D.6定义
 */
data class LoopResistanceMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.LOOP_RESISTANCE_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 电流值和单位
    val current: Float,
    val currentUnit: CurrentUnit,

    // 电阻值和单位
    val resistance: Float,
    val resistanceUnit: ResistanceUnit
) : MeasurementData() {

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 回路电阻测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("电流: ${formatFloatValue(current)} ${currentUnit.symbol}")
            appendLine("电阻: ${formatFloatValue(resistance)} ${resistanceUnit.symbol}")
        }
    }

    override fun formatDisplayWithRawData(rawData: ByteArray): String {
        return buildString {
            appendLine("=== 回路电阻测试数据 ===")

            // 测试时间 [0:6] 7字节
            testTime?.let {
                appendLine("测试时间: $it")
                if (rawData.size >= 7) {
                    appendLine("  原始数据: ${rawData.sliceArray(0..6).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 电流 [7:10] 4字节
            appendLine("电流: ${formatFloatValue(current)} ${currentUnit.symbol}")
            if (rawData.size >= 11) {
                appendLine("  原始数据: ${rawData.sliceArray(7..10).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电流单位 [11:11] 1字节
            appendLine("电流单位: ${currentUnit.symbol}")
            if (rawData.size >= 12) {
                appendLine("  原始数据: ${rawData.sliceArray(11..11).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电阻 [12:15] 4字节
            appendLine("电阻: ${formatFloatValue(resistance)} ${resistanceUnit.symbol}")
            if (rawData.size >= 16) {
                appendLine("  原始数据: ${rawData.sliceArray(12..15).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电阻单位 [16:16] 1字节
            appendLine("电阻单位: ${resistanceUnit.symbol}")
            if (rawData.size >= 17) {
                appendLine("  原始数据: ${rawData.sliceArray(16..16).joinToString(" ") { "%02X".format(it) }}")
            }
        }
    }
}

/**
 * 回路电阻测试仪解析器
 * 根据表D.6实现
 */
class LoopResistanceTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("LoopResistanceTesterParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 4字节电流 + 1字节电流单位 + 4字节电阻 + 1字节电阻单位 = 17字节
            if (data.size < 17) {
                println("LoopResistanceTesterParser: 数据长度不足，需要至少17字节")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("LoopResistanceTesterParser: 测试时间=$testTime")

            // [7:10] 电流 4字节 float
            val current = buffer.float
            println("LoopResistanceTesterParser: 电流=$current")

            // [11:11] 电流单位 1字节
            val currentUnitCode = buffer.get().toInt() and 0xFF
            val currentUnit = CurrentUnit.fromCode(currentUnitCode)
            println("LoopResistanceTesterParser: 电流单位代码=0x${currentUnitCode.toString(16)}, 单位=$currentUnit")

            // [12:15] 电阻 4字节 float
            val resistance = buffer.float
            println("LoopResistanceTesterParser: 电阻=$resistance")

            // [16:16] 电阻单位 1字节
            val resistanceUnitCode = buffer.get().toInt() and 0xFF
            val resistanceUnit = ResistanceUnit.fromCode(resistanceUnitCode)
            println("LoopResistanceTesterParser: 电阻单位代码=0x${resistanceUnitCode.toString(16)}, 单位=$resistanceUnit")

            // 验证数据有效性
            if (current.isNaN() || current.isInfinite() || resistance.isNaN() || resistance.isInfinite()) {
                println("LoopResistanceTesterParser: 数据无效（NaN或Infinite）")
                return null
            }

            println("LoopResistanceTesterParser: 解析成功")
            return LoopResistanceMeasurementData(
                instrumentType = InstrumentType.LOOP_RESISTANCE_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                current = current,
                currentUnit = currentUnit,
                resistance = resistance,
                resistanceUnit = resistanceUnit
            )

        } catch (e: Exception) {
            println("LoopResistanceTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 绝缘电阻测试仪测量数据
 * 根据表D.14定义
 */
data class InsulationResistanceMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.INSULATION_RESISTANCE_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 测试电压和单位
    val testVoltage: Float,
    val voltageUnit: VoltageUnit,

    // 绝缘电阻值
    val resistance15s: Float,      // 加压15s绝缘电阻
    val resistance60s: Float,      // 加压60s绝缘电阻
    val resistance10min: Float,    // 加压10min绝缘电阻
    val resistanceUnit: ResistanceUnit,

    // 吸收比和极化指数
    val absorptionRatio: Float,    // 吸收比
    val polarizationIndex: Float   // 极化指数
) : MeasurementData() {

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 绝缘电阻测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("测试电压: $testVoltage ${voltageUnit.symbol}")
            appendLine()
            appendLine("绝缘电阻:")
            appendLine("  加压15s: $resistance15s ${resistanceUnit.symbol}")
            appendLine("  加压60s: $resistance60s ${resistanceUnit.symbol}")
            appendLine("  加压10min: $resistance10min ${resistanceUnit.symbol}")
            appendLine()
            appendLine("吸收比: $absorptionRatio")
            appendLine("极化指数: $polarizationIndex")
        }
    }

    override fun formatDisplayWithRawData(rawData: ByteArray): String {
        return buildString {
            appendLine("=== 绝缘电阻测试数据 ===")

            // 测试时间 [0:6] 7字节
            testTime?.let {
                appendLine("测试时间: $it")
                if (rawData.size >= 7) {
                    appendLine("  原始数据: ${rawData.sliceArray(0..6).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 测试电压 [7:10] 4字节
            appendLine("测试电压: $testVoltage ${voltageUnit.symbol}")
            if (rawData.size >= 11) {
                appendLine("  原始数据: ${rawData.sliceArray(7..10).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电压单位 [11:11] 1字节
            appendLine("电压单位: ${voltageUnit.symbol}")
            if (rawData.size >= 12) {
                appendLine("  原始数据: ${rawData.sliceArray(11..11).joinToString(" ") { "%02X".format(it) }}")
            }

            appendLine()
            appendLine("绝缘电阻:")

            // 加压15s [12:15] 4字节
            appendLine("  加压15s: $resistance15s ${resistanceUnit.symbol}")
            if (rawData.size >= 16) {
                appendLine("    原始数据: ${rawData.sliceArray(12..15).joinToString(" ") { "%02X".format(it) }}")
            }

            // 加压60s [16:19] 4字节
            appendLine("  加压60s: $resistance60s ${resistanceUnit.symbol}")
            if (rawData.size >= 20) {
                appendLine("    原始数据: ${rawData.sliceArray(16..19).joinToString(" ") { "%02X".format(it) }}")
            }

            // 加压10min [20:23] 4字节
            appendLine("  加压10min: $resistance10min ${resistanceUnit.symbol}")
            if (rawData.size >= 24) {
                appendLine("    原始数据: ${rawData.sliceArray(20..23).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电阻单位 [24:24] 1字节
            appendLine("电阻单位: ${resistanceUnit.symbol}")
            if (rawData.size >= 25) {
                appendLine("  原始数据: ${rawData.sliceArray(24..24).joinToString(" ") { "%02X".format(it) }}")
            }

            // 吸收比 [25:28] 4字节
            appendLine("吸收比: $absorptionRatio")
            if (rawData.size >= 29) {
                appendLine("  原始数据: ${rawData.sliceArray(25..28).joinToString(" ") { "%02X".format(it) }}")
            }

            // 极化指数 [29:32] 4字节
            appendLine("极化指数: $polarizationIndex")
            if (rawData.size >= 33) {
                appendLine("  原始数据: ${rawData.sliceArray(29..32).joinToString(" ") { "%02X".format(it) }}")
            }
        }
    }
}

/**
 * 绝缘电阻测试仪解析器
 * 根据表D.14实现
 */
class InsulationResistanceTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("InsulationResistanceTesterParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：
            // 7字节时间 + 4字节电压 + 1字节电压单位 + 3×4字节电阻 + 1字节电阻单位 + 2×4字节比值 = 33字节
            if (data.size < 33) {
                println("InsulationResistanceTesterParser: 数据长度不足，需要至少33字节")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("InsulationResistanceTesterParser: 测试时间=$testTime")

            // [7:10] 测试电压 4字节 float
            val testVoltage = buffer.float
            println("InsulationResistanceTesterParser: 测试电压=$testVoltage")

            // [11:11] 试验电压单位 1字节
            val voltageUnitCode = buffer.get().toInt() and 0xFF
            val voltageUnit = VoltageUnit.fromCode(voltageUnitCode)
            println("InsulationResistanceTesterParser: 电压单位代码=0x${voltageUnitCode.toString(16)}, 单位=$voltageUnit")

            // [12:15] 加压15s绝缘电阻 4字节 float
            val resistance15s = buffer.float
            println("InsulationResistanceTesterParser: 加压15s绝缘电阻=$resistance15s")

            // [16:19] 加压60s绝缘电阻 4字节 float
            val resistance60s = buffer.float
            println("InsulationResistanceTesterParser: 加压60s绝缘电阻=$resistance60s")

            // [20:23] 加压10min绝缘电阻 4字节 float
            val resistance10min = buffer.float
            println("InsulationResistanceTesterParser: 加压10min绝缘电阻=$resistance10min")

            // [24:24] 电阻单位 1字节
            val resistanceUnitCode = buffer.get().toInt() and 0xFF
            val resistanceUnit = ResistanceUnit.fromCode(resistanceUnitCode)
            println("InsulationResistanceTesterParser: 电阻单位代码=0x${resistanceUnitCode.toString(16)}, 单位=$resistanceUnit")

            // [25:28] 吸收比 4字节 float
            val absorptionRatio = buffer.float
            println("InsulationResistanceTesterParser: 吸收比=$absorptionRatio")

            // [29:32] 极化指数 4字节 float
            val polarizationIndex = buffer.float
            println("InsulationResistanceTesterParser: 极化指数=$polarizationIndex")

            // 验证数据有效性
            if (testVoltage.isNaN() || testVoltage.isInfinite() ||
                resistance15s.isNaN() || resistance15s.isInfinite() ||
                resistance60s.isNaN() || resistance60s.isInfinite() ||
                resistance10min.isNaN() || resistance10min.isInfinite() ||
                absorptionRatio.isNaN() || absorptionRatio.isInfinite() ||
                polarizationIndex.isNaN() || polarizationIndex.isInfinite()) {
                println("InsulationResistanceTesterParser: 数据无效（NaN或Infinite）")
                return null
            }

            println("InsulationResistanceTesterParser: 解析成功")
            return InsulationResistanceMeasurementData(
                instrumentType = InstrumentType.INSULATION_RESISTANCE_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                testVoltage = testVoltage,
                voltageUnit = voltageUnit,
                resistance15s = resistance15s,
                resistance60s = resistance60s,
                resistance10min = resistance10min,
                resistanceUnit = resistanceUnit,
                absorptionRatio = absorptionRatio,
                polarizationIndex = polarizationIndex
            )

        } catch (e: Exception) {
            println("InsulationResistanceTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 直流高压发生器测量数据
 * 根据表D.15/D.2定义
 */
data class DcHvGeneratorMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.DC_HV_GENERATOR,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 直流耐压试验数据
    val testVoltage: Float?,           // 试验电压
    val testVoltageUnit: VoltageUnit?,
    val testCurrent: Float?,           // 试验电流
    val testCurrentUnit: CurrentUnit?,

    // 金属氧化物避雷器直流泄漏电流试验数据
    val voltage75Percent: Float?,      // 75%电压值
    val voltage75PercentUnit: VoltageUnit?,
    val current75Percent: Float?,      // 75%电流值
    val current75PercentUnit: CurrentUnit?,

    // 试验维持时间
    val testDuration: Int?,            // 耐压维持时间
    val durationUnit: TimeUnit?        // 时间单位
) : MeasurementData() {

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 直流高压发生器测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine()

            // 直流耐压试验数据
            if (testVoltage != null || testCurrent != null) {
                appendLine("直流耐压试验:")
                testVoltage?.let {
                    appendLine("  试验电压: $it ${testVoltageUnit?.symbol ?: ""}")
                }
                testCurrent?.let {
                    appendLine("  试验电流: $it ${testCurrentUnit?.symbol ?: ""}")
                }
                appendLine()
            }

            // 金属氧化物避雷器直流泄漏电流试验数据
            if (voltage75Percent != null || current75Percent != null) {
                appendLine("金属氧化物避雷器直流泄漏电流试验:")
                voltage75Percent?.let {
                    appendLine("  75%电压值: $it ${voltage75PercentUnit?.symbol ?: ""}")
                }
                current75Percent?.let {
                    appendLine("  75%电流值: $it ${current75PercentUnit?.symbol ?: ""}")
                }
                appendLine()
            }

            // 试验维持时间
            if (testDuration != null) {
                appendLine("试验维持时间: $testDuration ${durationUnit?.symbol ?: ""}")
            }
        }
    }

    override fun formatDisplayWithRawData(rawData: ByteArray): String {
        return buildString {
            appendLine("=== 直流高压发生器测试数据 ===")

            // 测试时间 [0:6] 7字节
            testTime?.let {
                appendLine("测试时间: $it")
                if (rawData.size >= 7) {
                    appendLine("  原始数据: ${rawData.sliceArray(0..6).joinToString(" ") { "%02X".format(it) }}")
                }
            }
            appendLine()

            // 直流耐压试验数据
            if (testVoltage != null || testCurrent != null) {
                appendLine("直流耐压试验:")

                // 试验电压 [7:10] 4字节
                testVoltage?.let {
                    appendLine("  试验电压: $it ${testVoltageUnit?.symbol ?: ""}")
                    if (rawData.size >= 11) {
                        appendLine("    原始数据: ${rawData.sliceArray(7..10).joinToString(" ") { "%02X".format(it) }}")
                    }
                }

                // 电压单位 [11:11] 1字节
                testVoltageUnit?.let {
                    appendLine("  电压单位: ${it.symbol}")
                    if (rawData.size >= 12) {
                        appendLine("    原始数据: ${rawData.sliceArray(11..11).joinToString(" ") { "%02X".format(it) }}")
                    }
                }

                // 试验电流 [12:15] 4字节
                testCurrent?.let {
                    appendLine("  试验电流: $it ${testCurrentUnit?.symbol ?: ""}")
                    if (rawData.size >= 16) {
                        appendLine("    原始数据: ${rawData.sliceArray(12..15).joinToString(" ") { "%02X".format(it) }}")
                    }
                }

                // 电流单位 [16:16] 1字节
                testCurrentUnit?.let {
                    appendLine("  电流单位: ${it.symbol}")
                    if (rawData.size >= 17) {
                        appendLine("    原始数据: ${rawData.sliceArray(16..16).joinToString(" ") { "%02X".format(it) }}")
                    }
                }
                appendLine()
            }

            // 金属氧化物避雷器直流泄漏电流试验数据
            if (voltage75Percent != null || current75Percent != null) {
                appendLine("金属氧化物避雷器直流泄漏电流试验:")

                // 75%电压值 [17:20] 4字节
                voltage75Percent?.let {
                    appendLine("  75%电压值: $it ${voltage75PercentUnit?.symbol ?: ""}")
                    if (rawData.size >= 21) {
                        appendLine("    原始数据: ${rawData.sliceArray(17..20).joinToString(" ") { "%02X".format(it) }}")
                    }
                }

                // 75%电压单位 [21:21] 1字节
                voltage75PercentUnit?.let {
                    appendLine("  75%电压单位: ${it.symbol}")
                    if (rawData.size >= 22) {
                        appendLine("    原始数据: ${rawData.sliceArray(21..21).joinToString(" ") { "%02X".format(it) }}")
                    }
                }

                // 75%电流值 [22:25] 4字节
                current75Percent?.let {
                    appendLine("  75%电流值: $it ${current75PercentUnit?.symbol ?: ""}")
                    if (rawData.size >= 26) {
                        appendLine("    原始数据: ${rawData.sliceArray(22..25).joinToString(" ") { "%02X".format(it) }}")
                    }
                }

                // 75%电流单位 [26:26] 1字节
                current75PercentUnit?.let {
                    appendLine("  75%电流单位: ${it.symbol}")
                    if (rawData.size >= 27) {
                        appendLine("    原始数据: ${rawData.sliceArray(26..26).joinToString(" ") { "%02X".format(it) }}")
                    }
                }
                appendLine()
            }

            // 试验维持时间
            if (testDuration != null) {
                appendLine("试验维持时间: $testDuration ${durationUnit?.symbol ?: ""}")
                if (rawData.size >= 31) {
                    appendLine("  原始数据: ${rawData.sliceArray(27..30).joinToString(" ") { "%02X".format(it) }}")
                }
            }
        }
    }
}

/**
 * 直流高压发生器解析器
 * 根据表D.15/D.2实现
 */
class DcHvGeneratorParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("DcHvGeneratorParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 基本数据
            if (data.size < 30) {
                println("DcHvGeneratorParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("DcHvGeneratorParser: 测试时间=$testTime")

            // [7:10] 试验电压 4字节 float
            val testVoltage = buffer.float
            println("DcHvGeneratorParser: 试验电压=$testVoltage")

            // [11:11] 试验电压单位 1字节
            val testVoltageUnitCode = buffer.get().toInt() and 0xFF
            val testVoltageUnit = VoltageUnit.fromCode(testVoltageUnitCode)
            println("DcHvGeneratorParser: 试验电压单位代码=0x${testVoltageUnitCode.toString(16)}")

            // [12:15] 试验电流 4字节 float
            val testCurrent = buffer.float
            println("DcHvGeneratorParser: 试验电流=$testCurrent")

            // [16:16] 试验电流单位 1字节
            val testCurrentUnitCode = buffer.get().toInt() and 0xFF
            val testCurrentUnit = CurrentUnit.fromCode(testCurrentUnitCode)
            println("DcHvGeneratorParser: 试验电流单位代码=0x${testCurrentUnitCode.toString(16)}")

            // [17:20] 75%电压值 4字节 float
            val voltage75Percent = buffer.float
            println("DcHvGeneratorParser: 75%电压值=$voltage75Percent")

            // [21:21] 75%电压单位 1字节
            val voltage75PercentUnitCode = buffer.get().toInt() and 0xFF
            val voltage75PercentUnit = VoltageUnit.fromCode(voltage75PercentUnitCode)
            println("DcHvGeneratorParser: 75%电压单位代码=0x${voltage75PercentUnitCode.toString(16)}")

            // [22:25] 75%电流值 4字节 float
            val current75Percent = buffer.float
            println("DcHvGeneratorParser: 75%电流值=$current75Percent")

            // [26:26] 75%电流单位 1字节
            val current75PercentUnitCode = buffer.get().toInt() and 0xFF
            val current75PercentUnit = CurrentUnit.fromCode(current75PercentUnitCode)
            println("DcHvGeneratorParser: 75%电流单位代码=0x${current75PercentUnitCode.toString(16)}")

            // [27:28] 试验维持时间 2字节 uint16
            val testDuration = if (buffer.position() + 2 <= data.size) {
                buffer.short.toInt() and 0xFFFF
            } else null
            println("DcHvGeneratorParser: 试验维持时间=$testDuration")

            // [29:29] 时间单位 1字节
            val durationUnit = if (buffer.position() + 1 <= data.size) {
                TimeUnit.fromCode(buffer.get().toInt() and 0xFF)
            } else null
            println("DcHvGeneratorParser: 时间单位=$durationUnit")

            println("DcHvGeneratorParser: 解析成功")
            return DcHvGeneratorMeasurementData(
                instrumentType = InstrumentType.DC_HV_GENERATOR,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                testVoltage = if (testVoltage.isValidFloat()) testVoltage else null,
                testVoltageUnit = if (testVoltage.isValidFloat()) testVoltageUnit else null,
                testCurrent = if (testCurrent.isValidFloat()) testCurrent else null,
                testCurrentUnit = if (testCurrent.isValidFloat()) testCurrentUnit else null,
                voltage75Percent = if (voltage75Percent.isValidFloat()) voltage75Percent else null,
                voltage75PercentUnit = if (voltage75Percent.isValidFloat()) voltage75PercentUnit else null,
                current75Percent = if (current75Percent.isValidFloat()) current75Percent else null,
                current75PercentUnit = if (current75Percent.isValidFloat()) current75PercentUnit else null,
                testDuration = testDuration,
                durationUnit = durationUnit
            )

        } catch (e: Exception) {
            println("DcHvGeneratorParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 检查Float是否为有效数据
     */
    private fun Float.isValidFloat(): Boolean {
        return !this.isNaN() && !this.isInfinite()
    }
}

/**
 * 脉冲电流法局部放电仪测量数据
 * 根据表D.16/D.3定义
 */
data class PulseCurrentPartialDischargeMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.PULSE_CURRENT_PARTIAL_DISCHARGE_DETECTOR,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 电压数据
    val preVoltage: Float,              // 预加电压
    val measureVoltage: Float,          // 测量电压（30分钟或60分钟）
    val voltageUnit: VoltageUnit,

    // 背景噪声
    val backgroundNoise: Float,         // 升压前背景噪声，单位pC

    // 电压频率
    val voltageFrequency: Float?,       // 电压频率，单位Hz

    // 不同时间点的放电量（单位pC）
    val discharge5min: Float,
    val discharge10min: Float,
    val discharge15min: Float,
    val discharge20min: Float,
    val discharge25min: Float,
    val discharge30min: Float,
    val discharge35min: Float,
    val discharge40min: Float,
    val discharge45min: Float,
    val discharge50min: Float,
    val discharge55min: Float,
    val discharge60min: Float,

    // 噪声与放电量单位
    val dischargeUnit: String,          // 默认为pC

    // 起始和熄灭放电电压
    val startDischargeVoltage: Float?,  // 起始放电电压
    val extinctDischargeVoltage: Float?, // 熄灭放电电压

    // 预加电压时间
    val preVoltageDuration: Float?      // 预加电压时间
) : MeasurementData() {

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 脉冲电流法局部放电测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine()

            appendLine("预加电压: $preVoltage ${voltageUnit.symbol}")
            appendLine("测量电压: $measureVoltage ${voltageUnit.symbol}")
            voltageFrequency?.let { appendLine("电压频率: $it Hz") }
            appendLine("升压前背景噪声: $backgroundNoise $dischargeUnit")
            appendLine()

            appendLine("放电量测试数据 ($dischargeUnit):")
            appendLine("  5分钟: $discharge5min")
            appendLine("  10分钟: $discharge10min")
            appendLine("  15分钟: $discharge15min")
            appendLine("  20分钟: $discharge20min")
            appendLine("  25分钟: $discharge25min")
            appendLine("  30分钟: $discharge30min")
            appendLine("  35分钟: $discharge35min")
            appendLine("  40分钟: $discharge40min")
            appendLine("  45分钟: $discharge45min")
            appendLine("  50分钟: $discharge50min")
            appendLine("  55分钟: $discharge55min")
            appendLine("  60分钟: $discharge60min")
            appendLine()

            startDischargeVoltage?.let { appendLine("起始放电电压: $it ${voltageUnit.symbol}") }
            extinctDischargeVoltage?.let { appendLine("熄灭放电电压: $it ${voltageUnit.symbol}") }
            preVoltageDuration?.let { appendLine("预加电压时间: $it") }
        }
    }

    // 使用基类默认实现，显示formatDisplay()的结果
    // 脉冲电流法局放仪数据结构复杂，包含多个时间点的放电量数据
    // 详细的字段级原始数据实现可根据需要后续添加
}

/**
 * 脉冲电流法局部放电仪解析器
 * 根据表D.16/D.3实现
 */
class PulseCurrentPartialDischargeParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("PulseCurrentPartialDischargeParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 基本数据
            if (data.size < 73) {
                println("PulseCurrentPartialDischargeParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("PulseCurrentPartialDischargeParser: 测试时间=$testTime")

            // [7:10] 预加电压 4字节 float
            val preVoltage = buffer.float

            // [11:14] 测量电压 4字节 float
            val measureVoltage = buffer.float

            // [15:15] 电压单位 1字节
            val voltageUnitCode = buffer.get().toInt() and 0xFF
            val voltageUnit = VoltageUnit.fromCode(voltageUnitCode)

            // [16:19] 升压前背景噪声 4字节 float
            val backgroundNoise = buffer.float

            // [20:23] 电压频率 4字节 float
            val voltageFrequency = buffer.float

            // [24:71] 12个时间点的放电量，每个4字节 float
            val discharge5min = buffer.float
            val discharge10min = buffer.float
            val discharge15min = buffer.float
            val discharge20min = buffer.float
            val discharge25min = buffer.float
            val discharge30min = buffer.float
            val discharge35min = buffer.float
            val discharge40min = buffer.float
            val discharge45min = buffer.float
            val discharge50min = buffer.float
            val discharge55min = buffer.float
            val discharge60min = buffer.float

            // [72:72] 噪声与放电量单位 1字节
            val dischargeUnitCode = buffer.get().toInt() and 0xFF
            val dischargeUnit = "pC"  // 默认为pC

            // [73:76] 起始放电电压 4字节 float（可选）
            val startDischargeVoltage = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (value.isValidFloat()) value else null
            } else null

            // [77:80] 熄灭放电电压 4字节 float（可选）
            val extinctDischargeVoltage = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (value.isValidFloat()) value else null
            } else null

            // [81:84] 预加电压时间 4字节 float（可选）
            val preVoltageDuration = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (value.isValidFloat()) value else null
            } else null

            // 验证必选数据有效性
            if (preVoltage.isNaN() || preVoltage.isInfinite() ||
                measureVoltage.isNaN() || measureVoltage.isInfinite() ||
                backgroundNoise.isNaN() || backgroundNoise.isInfinite()) {
                println("PulseCurrentPartialDischargeParser: 必选数据无效")
                return null
            }

            println("PulseCurrentPartialDischargeParser: 解析成功")
            return PulseCurrentPartialDischargeMeasurementData(
                instrumentType = InstrumentType.PULSE_CURRENT_PARTIAL_DISCHARGE_DETECTOR,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                preVoltage = preVoltage,
                measureVoltage = measureVoltage,
                voltageUnit = voltageUnit,
                backgroundNoise = backgroundNoise,
                voltageFrequency = if (voltageFrequency.isValidFloat()) voltageFrequency else null,
                discharge5min = discharge5min,
                discharge10min = discharge10min,
                discharge15min = discharge15min,
                discharge20min = discharge20min,
                discharge25min = discharge25min,
                discharge30min = discharge30min,
                discharge35min = discharge35min,
                discharge40min = discharge40min,
                discharge45min = discharge45min,
                discharge50min = discharge50min,
                discharge55min = discharge55min,
                discharge60min = discharge60min,
                dischargeUnit = dischargeUnit,
                startDischargeVoltage = startDischargeVoltage,
                extinctDischargeVoltage = extinctDischargeVoltage,
                preVoltageDuration = preVoltageDuration
            )

        } catch (e: Exception) {
            println("PulseCurrentPartialDischargeParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 检查Float是否为有效数据
     */
    private fun Float.isValidFloat(): Boolean {
        return !this.isNaN() && !this.isInfinite()
    }
}

/**
 * 油中溶解气体检测仪测量数据
 * 根据表D.17/D.4定义
 */
data class DissolvedGasInOilMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.DISSOLVED_GAS_IN_OIL_DETECTOR,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 气体含量（必选）
    val h2: Float,          // 氢气H2
    val ch4: Float,         // 甲烷CH4
    val c2h4: Float,        // 乙烯C2H4
    val c2h6: Float,        // 乙烷C2H6
    val c2h2: Float,        // 乙炔C2H2
    val co: Float,          // 一氧化碳CO
    val co2: Float,         // 二氧化碳CO2
    val totalHydrocarbon: Float,  // 总烃

    // 气体含量单位
    val gasUnit: RatioUnit,  // 默认为微升每升（μL/L）

    // 可选气体含量
    val o2: Float?,         // 氧气O2
    val n2: Float?          // 氮气N2
) : MeasurementData() {

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 油中溶解气体测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine()

            appendLine("气体含量 (${gasUnit.symbol}):")
            appendLine("  氢气 H2: $h2")
            appendLine("  甲烷 CH4: $ch4")
            appendLine("  乙烯 C2H4: $c2h4")
            appendLine("  乙烷 C2H6: $c2h6")
            appendLine("  乙炔 C2H2: $c2h2")
            appendLine("  一氧化碳 CO: $co")
            appendLine("  二氧化碳 CO2: $co2")
            appendLine("  总烃: $totalHydrocarbon")

            if (o2 != null || n2 != null) {
                appendLine()
                o2?.let { appendLine("  氧气 O2: $it") }
                n2?.let { appendLine("  氮气 N2: $it") }
            }
        }
    }

    override fun formatDisplayWithRawData(rawData: ByteArray): String {
        return buildString {
            appendLine("=== 油中溶解气体测试数据 ===")

            // 测试时间 [0:6] 7字节
            testTime?.let {
                appendLine("测试时间: $it")
                if (rawData.size >= 7) {
                    appendLine("  原始数据: ${rawData.sliceArray(0..6).joinToString(" ") { "%02X".format(it) }}")
                }
            }
            appendLine()

            appendLine("气体含量 (${gasUnit.symbol}):")

            // 氢气H2 [7:10] 4字节
            appendLine("  氢气 H2: $h2")
            if (rawData.size >= 11) {
                appendLine("    原始数据: ${rawData.sliceArray(7..10).joinToString(" ") { "%02X".format(it) }}")
            }

            // 甲烷CH4 [11:14] 4字节
            appendLine("  甲烷 CH4: $ch4")
            if (rawData.size >= 15) {
                appendLine("    原始数据: ${rawData.sliceArray(11..14).joinToString(" ") { "%02X".format(it) }}")
            }

            // 乙烯C2H4 [15:18] 4字节
            appendLine("  乙烯 C2H4: $c2h4")
            if (rawData.size >= 19) {
                appendLine("    原始数据: ${rawData.sliceArray(15..18).joinToString(" ") { "%02X".format(it) }}")
            }

            // 乙烷C2H6 [19:22] 4字节
            appendLine("  乙烷 C2H6: $c2h6")
            if (rawData.size >= 23) {
                appendLine("    原始数据: ${rawData.sliceArray(19..22).joinToString(" ") { "%02X".format(it) }}")
            }

            // 乙炔C2H2 [23:26] 4字节
            appendLine("  乙炔 C2H2: $c2h2")
            if (rawData.size >= 27) {
                appendLine("    原始数据: ${rawData.sliceArray(23..26).joinToString(" ") { "%02X".format(it) }}")
            }

            // 一氧化碳CO [27:30] 4字节
            appendLine("  一氧化碳 CO: $co")
            if (rawData.size >= 31) {
                appendLine("    原始数据: ${rawData.sliceArray(27..30).joinToString(" ") { "%02X".format(it) }}")
            }

            // 二氧化碳CO2 [31:34] 4字节
            appendLine("  二氧化碳 CO2: $co2")
            if (rawData.size >= 35) {
                appendLine("    原始数据: ${rawData.sliceArray(31..34).joinToString(" ") { "%02X".format(it) }}")
            }

            // 总烃 [35:38] 4字节
            appendLine("  总烃: $totalHydrocarbon")
            if (rawData.size >= 39) {
                appendLine("    原始数据: ${rawData.sliceArray(35..38).joinToString(" ") { "%02X".format(it) }}")
            }

            // 气体单位 [39:39] 1字节
            appendLine("气体单位: ${gasUnit.symbol}")
            if (rawData.size >= 40) {
                appendLine("  原始数据: ${rawData.sliceArray(39..39).joinToString(" ") { "%02X".format(it) }}")
            }

            if (o2 != null || n2 != null) {
                appendLine()

                // 氧气O2 [40:43] 4字节（可选）
                o2?.let {
                    appendLine("  氧气 O2: $it")
                    if (rawData.size >= 44) {
                        appendLine("    原始数据: ${rawData.sliceArray(40..43).joinToString(" ") { "%02X".format(it) }}")
                    }
                }

                // 氮气N2 [44:47] 4字节（可选）
                n2?.let {
                    appendLine("  氮气 N2: $it")
                    if (rawData.size >= 48) {
                        appendLine("    原始数据: ${rawData.sliceArray(44..47).joinToString(" ") { "%02X".format(it) }}")
                    }
                }
            }
        }
    }
}

/**
 * 油中溶解气体检测仪解析器
 * 根据表D.17/D.4实现
 */
class DissolvedGasInOilParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("DissolvedGasInOilParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 8×4字节气体 + 1字节单位 = 40字节
            if (data.size < 40) {
                println("DissolvedGasInOilParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("DissolvedGasInOilParser: 测试时间=$testTime")

            // [7:10] 氢气H2 4字节 float
            val h2 = buffer.float

            // [11:14] 甲烷CH4 4字节 float
            val ch4 = buffer.float

            // [15:18] 乙烯C2H4 4字节 float
            val c2h4 = buffer.float

            // [19:22] 乙烷C2H6 4字节 float
            val c2h6 = buffer.float

            // [23:26] 乙炔C2H2 4字节 float
            val c2h2 = buffer.float

            // [27:30] 一氧化碳CO 4字节 float
            val co = buffer.float

            // [31:34] 二氧化碳CO2 4字节 float
            val co2 = buffer.float

            // [35:38] 总烃 4字节 float
            val totalHydrocarbon = buffer.float

            // [39:39] 气体含量单位 1字节
            val gasUnitCode = buffer.get().toInt() and 0xFF
            val gasUnit = RatioUnit.fromCode(gasUnitCode)
            println("DissolvedGasInOilParser: 气体含量单位代码=0x${gasUnitCode.toString(16)}")

            // [40:43] 氧气O2 4字节 float（可选）
            val o2 = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (value.isValidFloat()) value else null
            } else null

            // [44:47] 氮气N2 4字节 float（可选）
            val n2 = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (value.isValidFloat()) value else null
            } else null

            // 验证必选数据有效性
            if (h2.isNaN() || h2.isInfinite() ||
                ch4.isNaN() || ch4.isInfinite() ||
                c2h4.isNaN() || c2h4.isInfinite() ||
                c2h6.isNaN() || c2h6.isInfinite() ||
                c2h2.isNaN() || c2h2.isInfinite() ||
                co.isNaN() || co.isInfinite() ||
                co2.isNaN() || co2.isInfinite() ||
                totalHydrocarbon.isNaN() || totalHydrocarbon.isInfinite()) {
                println("DissolvedGasInOilParser: 必选数据无效")
                return null
            }

            println("DissolvedGasInOilParser: 解析成功")
            return DissolvedGasInOilMeasurementData(
                instrumentType = InstrumentType.DISSOLVED_GAS_IN_OIL_DETECTOR,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                h2 = h2,
                ch4 = ch4,
                c2h4 = c2h4,
                c2h6 = c2h6,
                c2h2 = c2h2,
                co = co,
                co2 = co2,
                totalHydrocarbon = totalHydrocarbon,
                gasUnit = gasUnit,
                o2 = o2,
                n2 = n2
            )

        } catch (e: Exception) {
            println("DissolvedGasInOilParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 检查Float是否为有效数据
     */
    private fun Float.isValidFloat(): Boolean {
        return !this.isNaN() && !this.isInfinite()
    }
}

/**
 * 电容电感测试仪测量数据
 * 根据表D.18/D.5定义
 */
data class CapacitanceInductanceMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.CAPACITANCE_INDUCTANCE_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 测试类型
    val testType: TestType,

    // 电容量测试数据
    val capacitance: Float?,
    val capacitanceUnit: CapacitanceUnit?,

    // 电感测试数据
    val inductance: Float?,
    val inductanceUnit: InductanceUnit?
) : MeasurementData() {

    /**
     * 测试类型枚举
     */
    enum class TestType(val code: Int, val displayName: String) {
        CAPACITANCE(0x01, "电容量测试"),
        INDUCTANCE(0x02, "电感测试"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): TestType {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 电容电感测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("测试类型: ${testType.displayName}")
            appendLine()

            when (testType) {
                TestType.CAPACITANCE -> {
                    capacitance?.let {
                        appendLine("电容量: $it ${capacitanceUnit?.symbol ?: ""}")
                    }
                }
                TestType.INDUCTANCE -> {
                    inductance?.let {
                        appendLine("电感值: $it ${inductanceUnit?.symbol ?: ""}")
                    }
                }
                else -> {
                    appendLine("未知测试类型")
                }
            }
        }
    }

    override fun formatDisplayWithRawData(rawData: ByteArray): String {
        return buildString {
            appendLine("=== 电容电感测试数据 ===")

            // 测试时间 [0:6] 7字节
            testTime?.let {
                appendLine("测试时间: $it")
                if (rawData.size >= 7) {
                    appendLine("  原始数据: ${rawData.sliceArray(0..6).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 测试类型 [7:7] 1字节
            appendLine("测试类型: ${testType.displayName}")
            if (rawData.size >= 8) {
                appendLine("  原始数据: ${rawData.sliceArray(7..7).joinToString(" ") { "%02X".format(it) }}")
            }
            appendLine()

            when (testType) {
                TestType.CAPACITANCE -> {
                    capacitance?.let {
                        appendLine("电容量: $it ${capacitanceUnit?.symbol ?: ""}")
                        if (rawData.size >= 12) {
                            appendLine("  原始数据: ${rawData.sliceArray(8..11).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                    capacitanceUnit?.let {
                        appendLine("电容单位: ${it.symbol}")
                        if (rawData.size >= 13) {
                            appendLine("  原始数据: ${rawData.sliceArray(12..12).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                }
                TestType.INDUCTANCE -> {
                    inductance?.let {
                        appendLine("电感值: $it ${inductanceUnit?.symbol ?: ""}")
                        if (rawData.size >= 12) {
                            appendLine("  原始数据: ${rawData.sliceArray(8..11).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                    inductanceUnit?.let {
                        appendLine("电感单位: ${it.symbol}")
                        if (rawData.size >= 13) {
                            appendLine("  原始数据: ${rawData.sliceArray(12..12).joinToString(" ") { "%02X".format(it) }}")
                        }
                    }
                }
                else -> {
                    appendLine("未知测试类型")
                }
            }
        }
    }
}

/**
 * 电容电感测试仪解析器
 * 根据表D.18/D.5实现
 */
class CapacitanceInductanceParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("CapacitanceInductanceParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 1字节测试类型 = 8字节
            if (data.size < 8) {
                println("CapacitanceInductanceParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("CapacitanceInductanceParser: 测试时间=$testTime")

            // [7:7] 测试类型 1字节
            val testTypeCode = buffer.get().toInt() and 0xFF
            val testType = CapacitanceInductanceMeasurementData.TestType.fromCode(testTypeCode)
            println("CapacitanceInductanceParser: 测试类型代码=0x${testTypeCode.toString(16)}, 类型=$testType")

            var capacitance: Float? = null
            var capacitanceUnit: CapacitanceUnit? = null
            var inductance: Float? = null
            var inductanceUnit: InductanceUnit? = null

            when (testType) {
                CapacitanceInductanceMeasurementData.TestType.CAPACITANCE -> {
                    // [8:11] 电容量值 4字节 float
                    if (buffer.position() + 4 <= data.size) {
                        capacitance = buffer.float
                        println("CapacitanceInductanceParser: 电容量=$capacitance")
                    }

                    // [12:12] 电容量单位 1字节
                    if (buffer.position() + 1 <= data.size) {
                        val unitCode = buffer.get().toInt() and 0xFF
                        capacitanceUnit = CapacitanceUnit.fromCode(unitCode)
                        println("CapacitanceInductanceParser: 电容量单位代码=0x${unitCode.toString(16)}")
                    }

                    // 验证数据有效性
                    if (capacitance == null || capacitance.isNaN() || capacitance.isInfinite()) {
                        println("CapacitanceInductanceParser: 电容量数据无效")
                        return null
                    }
                }

                CapacitanceInductanceMeasurementData.TestType.INDUCTANCE -> {
                    // 跳过电容量字段 [8:12]
                    if (buffer.position() + 5 <= data.size) {
                        buffer.position(buffer.position() + 5)
                    }

                    // [13:16] 电感值 4字节 float
                    if (buffer.position() + 4 <= data.size) {
                        inductance = buffer.float
                        println("CapacitanceInductanceParser: 电感值=$inductance")
                    }

                    // [17:17] 电感单位 1字节
                    if (buffer.position() + 1 <= data.size) {
                        val unitCode = buffer.get().toInt() and 0xFF
                        inductanceUnit = InductanceUnit.fromCode(unitCode)
                        println("CapacitanceInductanceParser: 电感单位代码=0x${unitCode.toString(16)}")
                    }

                    // 验证数据有效性
                    if (inductance == null || inductance.isNaN() || inductance.isInfinite()) {
                        println("CapacitanceInductanceParser: 电感数据无效")
                        return null
                    }
                }

                else -> {
                    println("CapacitanceInductanceParser: 未知测试类型")
                    return null
                }
            }

            println("CapacitanceInductanceParser: 解析成功")
            return CapacitanceInductanceMeasurementData(
                instrumentType = InstrumentType.CAPACITANCE_INDUCTANCE_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                testType = testType,
                capacitance = capacitance,
                capacitanceUnit = capacitanceUnit,
                inductance = inductance,
                inductanceUnit = inductanceUnit
            )

        } catch (e: Exception) {
            println("CapacitanceInductanceParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 高压开关机械特性测试仪测量数据
 * 根据表D.7定义
 */
data class HvSwitchMechanicalMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.HV_SWITCH_MECHANICAL_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 断路器断口类型
    val breakerContactType: BreakerContactType,

    // 开关行程
    val switchStroke: Float,  // 单位：mm

    // 测试类型
    val testType: TestType,

    // 各断口数据
    val a1Contact: ContactData?,
    val b1Contact: ContactData?,
    val c1Contact: ContactData?,
    val a2Contact: ContactData?,
    val b2Contact: ContactData?,
    val c2Contact: ContactData?,

    // 线圈电流（三相）
    val phaseACoilCurrent: Float?,  // 单位：A
    val phaseBCoilCurrent: Float?,
    val phaseCCoilCurrent: Float?,

    // 同相同期（三相）
    val phaseASynchronization: Float?,  // 单位：ms
    val phaseBSynchronization: Float?,
    val phaseCSynchronization: Float?,

    // 相间同期
    val interPhaseSynchronization: Float?,  // 单位：ms

    // 线圈电流波形数据
    val waveformPointCount: Int,  // 采样点数N
    val timeStep: Float?,  // 时间步长△t
    val timeStepUnit: TimeUnit?,  // 时间步长单位
    val phaseACoilCurrentWaveform: List<Int>?,  // A相线圈电流波形，单位：mA
    val phaseBCoilCurrentWaveform: List<Int>?,  // B相线圈电流波形
    val phaseCCoilCurrentWaveform: List<Int>?,  // C相线圈电流波形

    // 储能电流（三相）
    val phaseAStorageCurrent: Float?,  // 单位：A
    val phaseBStorageCurrent: Float?,
    val phaseCStorageCurrent: Float?,

    // 储能时间（三相）
    val phaseAStorageTime: Float?,  // 单位：s
    val phaseBStorageTime: Float?,
    val phaseCStorageTime: Float?,

    // 合闸动作电压（三相）
    val phaseAClosingVoltage: Float?,  // 单位：V
    val phaseBClosingVoltage: Float?,
    val phaseCClosingVoltage: Float?,

    // 分闸动作电压（三相）
    val phaseAOpeningVoltage: Float?,  // 单位：V
    val phaseBOpeningVoltage: Float?,
    val phaseCOpeningVoltage: Float?,

    // 分闸反弹幅值（三相）
    val phaseAOpeningRebound: Float?,  // 单位：mm
    val phaseBOpeningRebound: Float?,
    val phaseCOpeningRebound: Float?
) : MeasurementData() {

    /**
     * 单个断口的数据
     */
    data class ContactData(
        val coilType: CoilType,  // 线圈类型
        val actionTime: Float?,  // 动作时间，单位：ms
        val bounceTime: Float?,  // 弹跳时间，单位：ms
        val bounceCount: Int?,  // 弹跳次数
        val metalShortCircuitTime: Float?,  // 金属短路时间，单位：ms（重合闸测试时有效）
        val noCurrentTime: Float?,  // 无电流时间，单位：ms（重合闸测试时有效）
        val closingResistance: Int?,  // 合闸电阻值，单位：欧姆（断口类型是合闸电阻时有效）
        val closingResistanceSwitchTime: Float?,  // 合闸电阻投切时间，单位：ms（断口类型是合闸电阻时有效）
        val speed: Float?,  // 速度，单位：m/s
        val overTravel: Float?  // 超程，单位：mm
    )

    /**
     * 断路器断口类型
     */
    enum class BreakerContactType(val code: Int, val displayName: String) {
        METAL_CONTACT(0x00, "金属断口"),
        CLOSING_RESISTOR(0x01, "合闸电阻"),
        GRAPHITE_CONTACT(0x02, "石墨触头"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): BreakerContactType {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 测试类型
     */
    enum class TestType(val code: Int, val displayName: String) {
        OPENING_TEST(0x01, "分闸测试"),
        CLOSING_TEST(0x02, "合闸测试"),
        OPENING_CLOSING_TEST(0x03, "分合测试"),
        CLOSING_OPENING_TEST(0x04, "合分测试"),
        OPENING_CLOSING_OPENING_TEST(0x05, "分合分测试"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): TestType {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 线圈类型
     */
    enum class CoilType(val code: Int, val displayName: String) {
        OPENING_COIL_1(0x01, "分闸线圈1"),
        OPENING_COIL_2(0x02, "分闸线圈2"),
        CLOSING_COIL(0x03, "合闸线圈"),
        NOT_MEASURED(0x55, "未测量"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): CoilType {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 高压开关机械特性测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("断路器断口类型: ${breakerContactType.displayName}")
            appendLine("开关行程: $switchStroke mm")
            appendLine("测试类型: ${testType.displayName}")
            appendLine()

            // A1断口
            a1Contact?.let { contact ->
                appendLine("A1断口:")
                appendLine("  线圈类型: ${contact.coilType.displayName}")
                contact.actionTime?.let { appendLine("  动作时间: $it ms") }
                contact.bounceTime?.let { appendLine("  弹跳时间: $it ms") }
                contact.bounceCount?.let { appendLine("  弹跳次数: $it") }
                contact.metalShortCircuitTime?.let { appendLine("  金属短路时间: $it ms") }
                contact.noCurrentTime?.let { appendLine("  无电流时间: $it ms") }
                contact.closingResistance?.let { appendLine("  合闸电阻值: $it Ω") }
                contact.closingResistanceSwitchTime?.let { appendLine("  合闸电阻投切时间: $it ms") }
                contact.speed?.let { appendLine("  速度: $it m/s") }
                contact.overTravel?.let { appendLine("  超程: $it mm") }
                appendLine()
            }

            // B1断口
            b1Contact?.let { contact ->
                appendLine("B1断口:")
                appendLine("  线圈类型: ${contact.coilType.displayName}")
                contact.actionTime?.let { appendLine("  动作时间: $it ms") }
                contact.bounceTime?.let { appendLine("  弹跳时间: $it ms") }
                contact.bounceCount?.let { appendLine("  弹跳次数: $it") }
                contact.metalShortCircuitTime?.let { appendLine("  金属短路时间: $it ms") }
                contact.noCurrentTime?.let { appendLine("  无电流时间: $it ms") }
                contact.closingResistance?.let { appendLine("  合闸电阻值: $it Ω") }
                contact.closingResistanceSwitchTime?.let { appendLine("  合闸电阻投切时间: $it ms") }
                contact.speed?.let { appendLine("  速度: $it m/s") }
                contact.overTravel?.let { appendLine("  超程: $it mm") }
                appendLine()
            }

            // C1断口
            c1Contact?.let { contact ->
                appendLine("C1断口:")
                appendLine("  线圈类型: ${contact.coilType.displayName}")
                contact.actionTime?.let { appendLine("  动作时间: $it ms") }
                contact.bounceTime?.let { appendLine("  弹跳时间: $it ms") }
                contact.bounceCount?.let { appendLine("  弹跳次数: $it") }
                contact.metalShortCircuitTime?.let { appendLine("  金属短路时间: $it ms") }
                contact.noCurrentTime?.let { appendLine("  无电流时间: $it ms") }
                contact.closingResistance?.let { appendLine("  合闸电阻值: $it Ω") }
                contact.closingResistanceSwitchTime?.let { appendLine("  合闸电阻投切时间: $it ms") }
                contact.speed?.let { appendLine("  速度: $it m/s") }
                contact.overTravel?.let { appendLine("  超程: $it mm") }
                appendLine()
            }

            // A2断口
            a2Contact?.let { contact ->
                appendLine("A2断口:")
                appendLine("  线圈类型: ${contact.coilType.displayName}")
                contact.actionTime?.let { appendLine("  动作时间: $it ms") }
                contact.bounceTime?.let { appendLine("  弹跳时间: $it ms") }
                contact.bounceCount?.let { appendLine("  弹跳次数: $it") }
                contact.metalShortCircuitTime?.let { appendLine("  金属短路时间: $it ms") }
                contact.noCurrentTime?.let { appendLine("  无电流时间: $it ms") }
                contact.closingResistance?.let { appendLine("  合闸电阻值: $it Ω") }
                contact.closingResistanceSwitchTime?.let { appendLine("  合闸电阻投切时间: $it ms") }
                contact.speed?.let { appendLine("  速度: $it m/s") }
                contact.overTravel?.let { appendLine("  超程: $it mm") }
                appendLine()
            }

            // B2断口
            b2Contact?.let { contact ->
                appendLine("B2断口:")
                appendLine("  线圈类型: ${contact.coilType.displayName}")
                contact.actionTime?.let { appendLine("  动作时间: $it ms") }
                contact.bounceTime?.let { appendLine("  弹跳时间: $it ms") }
                contact.bounceCount?.let { appendLine("  弹跳次数: $it") }
                contact.metalShortCircuitTime?.let { appendLine("  金属短路时间: $it ms") }
                contact.noCurrentTime?.let { appendLine("  无电流时间: $it ms") }
                contact.closingResistance?.let { appendLine("  合闸电阻值: $it Ω") }
                contact.closingResistanceSwitchTime?.let { appendLine("  合闸电阻投切时间: $it ms") }
                contact.speed?.let { appendLine("  速度: $it m/s") }
                contact.overTravel?.let { appendLine("  超程: $it mm") }
                appendLine()
            }

            // C2断口
            c2Contact?.let { contact ->
                appendLine("C2断口:")
                appendLine("  线圈类型: ${contact.coilType.displayName}")
                contact.actionTime?.let { appendLine("  动作时间: $it ms") }
                contact.bounceTime?.let { appendLine("  弹跳时间: $it ms") }
                contact.bounceCount?.let { appendLine("  弹跳次数: $it") }
                contact.metalShortCircuitTime?.let { appendLine("  金属短路时间: $it ms") }
                contact.noCurrentTime?.let { appendLine("  无电流时间: $it ms") }
                contact.closingResistance?.let { appendLine("  合闸电阻值: $it Ω") }
                contact.closingResistanceSwitchTime?.let { appendLine("  合闸电阻投切时间: $it ms") }
                contact.speed?.let { appendLine("  速度: $it m/s") }
                contact.overTravel?.let { appendLine("  超程: $it mm") }
                appendLine()
            }

            // 线圈电流
            if (phaseACoilCurrent != null || phaseBCoilCurrent != null || phaseCCoilCurrent != null) {
                appendLine("线圈电流:")
                phaseACoilCurrent?.let { appendLine("  A相: $it A") }
                phaseBCoilCurrent?.let { appendLine("  B相: $it A") }
                phaseCCoilCurrent?.let { appendLine("  C相: $it A") }
                appendLine()
            }

            // 同相同期
            if (phaseASynchronization != null || phaseBSynchronization != null || phaseCSynchronization != null) {
                appendLine("同相同期:")
                phaseASynchronization?.let { appendLine("  A相: $it ms") }
                phaseBSynchronization?.let { appendLine("  B相: $it ms") }
                phaseCSynchronization?.let { appendLine("  C相: $it ms") }
                appendLine()
            }

            // 相间同期
            interPhaseSynchronization?.let {
                appendLine("相间同期: $it ms")
                appendLine()
            }

            // 波形数据信息
            if (waveformPointCount > 0) {
                appendLine("线圈电流波形:")
                appendLine("  采样点数: $waveformPointCount")
                timeStep?.let { appendLine("  时间步长: $it ${timeStepUnit?.symbol ?: ""}") }

                // A相波形数据
                phaseACoilCurrentWaveform?.let { waveform ->
                    appendLine("  A相波形数据 (单位: mA):")
                    appendLine("    ${waveform.joinToString(", ")}")
                }

                // B相波形数据
                phaseBCoilCurrentWaveform?.let { waveform ->
                    appendLine("  B相波形数据 (单位: mA):")
                    appendLine("    ${waveform.joinToString(", ")}")
                }

                // C相波形数据
                phaseCCoilCurrentWaveform?.let { waveform ->
                    appendLine("  C相波形数据 (单位: mA):")
                    appendLine("    ${waveform.joinToString(", ")}")
                }
                appendLine()
            }

            // 储能电流
            if (phaseAStorageCurrent != null || phaseBStorageCurrent != null || phaseCStorageCurrent != null) {
                appendLine("储能电流:")
                phaseAStorageCurrent?.let { appendLine("  A相: $it A") }
                phaseBStorageCurrent?.let { appendLine("  B相: $it A") }
                phaseCStorageCurrent?.let { appendLine("  C相: $it A") }
                appendLine()
            }

            // 储能时间
            if (phaseAStorageTime != null || phaseBStorageTime != null || phaseCStorageTime != null) {
                appendLine("储能时间:")
                phaseAStorageTime?.let { appendLine("  A相: $it s") }
                phaseBStorageTime?.let { appendLine("  B相: $it s") }
                phaseCStorageTime?.let { appendLine("  C相: $it s") }
                appendLine()
            }

            // 合闸动作电压
            if (phaseAClosingVoltage != null || phaseBClosingVoltage != null || phaseCClosingVoltage != null) {
                appendLine("合闸动作电压:")
                phaseAClosingVoltage?.let { appendLine("  A相: $it V") }
                phaseBClosingVoltage?.let { appendLine("  B相: $it V") }
                phaseCClosingVoltage?.let { appendLine("  C相: $it V") }
                appendLine()
            }

            // 分闸动作电压
            if (phaseAOpeningVoltage != null || phaseBOpeningVoltage != null || phaseCOpeningVoltage != null) {
                appendLine("分闸动作电压:")
                phaseAOpeningVoltage?.let { appendLine("  A相: $it V") }
                phaseBOpeningVoltage?.let { appendLine("  B相: $it V") }
                phaseCOpeningVoltage?.let { appendLine("  C相: $it V") }
                appendLine()
            }

            // 分闸反弹幅值
            if (phaseAOpeningRebound != null || phaseBOpeningRebound != null || phaseCOpeningRebound != null) {
                appendLine("分闸反弹幅值:")
                phaseAOpeningRebound?.let { appendLine("  A相: $it mm") }
                phaseBOpeningRebound?.let { appendLine("  B相: $it mm") }
                phaseCOpeningRebound?.let { appendLine("  C相: $it mm") }
            }
        }
    }

    // 使用基类默认实现，显示formatDisplay()的结果
    // 高压开关机械特性测试仪数据结构复杂，包含多个断口数据和波形数据
    // 详细的字段级原始数据实现可根据需要后续添加
}

/**
 * 高压开关机械特性测试仪解析器
 * 根据表D.7实现
 */
class HvSwitchMechanicalTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("HvSwitchMechanicalTesterParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 1字节断口类型 + 4字节行程 + 1字节测试类型 = 13字节
            if (data.size < 13) {
                println("HvSwitchMechanicalTesterParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("HvSwitchMechanicalTesterParser: 测试时间=$testTime")

            // [7:7] 断路器断口类型 1字节
            val breakerContactTypeCode = buffer.get().toInt() and 0xFF
            val breakerContactType = HvSwitchMechanicalMeasurementData.BreakerContactType.fromCode(breakerContactTypeCode)
            println("HvSwitchMechanicalTesterParser: 断路器断口类型代码=0x${breakerContactTypeCode.toString(16)}, 类型=$breakerContactType")

            // [8:11] 开关行程 4字节 float
            val switchStroke = buffer.float
            println("HvSwitchMechanicalTesterParser: 开关行程=$switchStroke mm")

            // [12:12] 测试类型 1字节
            val testTypeCode = buffer.get().toInt() and 0xFF
            val testType = HvSwitchMechanicalMeasurementData.TestType.fromCode(testTypeCode)
            println("HvSwitchMechanicalTesterParser: 测试类型代码=0x${testTypeCode.toString(16)}, 类型=$testType")

            // 解析各断口数据
            // A1断口 [13:44] 32字节
            val a1Contact = parseContactData(buffer, "A1")

            // B1断口 [45:76] 32字节
            val b1Contact = parseContactData(buffer, "B1")

            // C1断口 [77:108] 32字节
            val c1Contact = parseContactData(buffer, "C1")

            // A2断口 [109:140] 32字节
            val a2Contact = parseContactData(buffer, "A2")

            // B2断口 [141:172] 32字节
            val b2Contact = parseContactData(buffer, "B2")

            // C2断口 [173:204] 32字节
            val c2Contact = parseContactData(buffer, "C2")

            // 至少需要一个断口数据
            if (a1Contact == null && b1Contact == null && c1Contact == null &&
                a2Contact == null && b2Contact == null && c2Contact == null) {
                println("HvSwitchMechanicalTesterParser: 没有找到有效的断口数据")
                return null
            }

            // [205:208] A相线圈电流 4字节 float
            val phaseACoilCurrent = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [209:212] B相线圈电流 4字节 float
            val phaseBCoilCurrent = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [213:216] C相线圈电流 4字节 float
            val phaseCCoilCurrent = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [217:220] A相同相同期 4字节 float
            val phaseASynchronization = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [221:224] B相同相同期 4字节 float
            val phaseBSynchronization = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [225:228] C相同相同期 4字节 float
            val phaseCSynchronization = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [229:232] 相间同期 4字节 float
            val interPhaseSynchronization = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [233:236] 线圈电流波形采样点数N 4字节 int32
            val waveformPointCount = if (buffer.position() + 4 <= data.size) {
                buffer.int
            } else 0
            println("HvSwitchMechanicalTesterParser: 波形采样点数=$waveformPointCount")

            // 解析波形数据（如果N>0）
            var timeStep: Float? = null
            var timeStepUnit: TimeUnit? = null
            var phaseACoilCurrentWaveform: List<Int>? = null
            var phaseBCoilCurrentWaveform: List<Int>? = null
            var phaseCCoilCurrentWaveform: List<Int>? = null

            if (waveformPointCount > 0) {
                // [237:240] 时间步长△t 4字节 float
                timeStep = if (buffer.position() + 4 <= data.size) {
                    val value = buffer.float
                    if (isValidFloat(value)) value else null
                } else null

                // [241:241] 时间步长单位 1字节
                timeStepUnit = if (buffer.position() + 1 <= data.size) {
                    TimeUnit.fromCode(buffer.get().toInt() and 0xFF)
                } else null

                // [242:241+2*N] A相线圈电流波形 2*N字节
                phaseACoilCurrentWaveform = if (buffer.position() + 2 * waveformPointCount <= data.size) {
                    List(waveformPointCount) { buffer.short.toInt() }
                } else null

                // [242+2*N:241+4*N] B相线圈电流波形 2*N字节
                phaseBCoilCurrentWaveform = if (buffer.position() + 2 * waveformPointCount <= data.size) {
                    List(waveformPointCount) { buffer.short.toInt() }
                } else null

                // [242+4*N:241+6*N] C相线圈电流波形 2*N字节
                phaseCCoilCurrentWaveform = if (buffer.position() + 2 * waveformPointCount <= data.size) {
                    List(waveformPointCount) { buffer.short.toInt() }
                } else null
            }

            // 计算后续字段的偏移量
            val baseOffset = 242 + 6 * waveformPointCount

            // [242+6*N:245+6*N] A相储能电流 4字节 float
            val phaseAStorageCurrent = if (baseOffset + 4 <= data.size) {
                buffer.position(baseOffset)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [246+6*N:249+6*N] B相储能电流 4字节 float
            val phaseBStorageCurrent = if (baseOffset + 8 <= data.size) {
                buffer.position(baseOffset + 4)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [250+6*N:253+6*N] C相储能电流 4字节 float
            val phaseCStorageCurrent = if (baseOffset + 12 <= data.size) {
                buffer.position(baseOffset + 8)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [254+6*N:257+6*N] A相储能时间 4字节 float
            val phaseAStorageTime = if (baseOffset + 16 <= data.size) {
                buffer.position(baseOffset + 12)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [258+6*N:261+6*N] B相储能时间 4字节 float
            val phaseBStorageTime = if (baseOffset + 20 <= data.size) {
                buffer.position(baseOffset + 16)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [262+6*N:265+6*N] C相储能时间 4字节 float
            val phaseCStorageTime = if (baseOffset + 24 <= data.size) {
                buffer.position(baseOffset + 20)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [266+6*N:269+6*N] A相合闸动作电压 4字节 float
            val phaseAClosingVoltage = if (baseOffset + 28 <= data.size) {
                buffer.position(baseOffset + 24)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [270+6*N:273+6*N] B相合闸动作电压 4字节 float
            val phaseBClosingVoltage = if (baseOffset + 32 <= data.size) {
                buffer.position(baseOffset + 28)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [274+6*N:277+6*N] C相合闸动作电压 4字节 float
            val phaseCClosingVoltage = if (baseOffset + 36 <= data.size) {
                buffer.position(baseOffset + 32)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [278+6*N:281+6*N] A相分闸动作电压 4字节 float
            val phaseAOpeningVoltage = if (baseOffset + 40 <= data.size) {
                buffer.position(baseOffset + 36)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [282+6*N:285+6*N] B相分闸动作电压 4字节 float
            val phaseBOpeningVoltage = if (baseOffset + 44 <= data.size) {
                buffer.position(baseOffset + 40)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [286+6*N:289+6*N] C相分闸动作电压 4字节 float
            val phaseCOpeningVoltage = if (baseOffset + 48 <= data.size) {
                buffer.position(baseOffset + 44)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [290+6*N:293+6*N] A相分闸反弹幅值 4字节 float
            val phaseAOpeningRebound = if (baseOffset + 52 <= data.size) {
                buffer.position(baseOffset + 48)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [294+6*N:297+6*N] B相分闸反弹幅值 4字节 float
            val phaseBOpeningRebound = if (baseOffset + 56 <= data.size) {
                buffer.position(baseOffset + 52)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [298+6*N:301+6*N] C相分闸反弹幅值 4字节 float
            val phaseCOpeningRebound = if (baseOffset + 60 <= data.size) {
                buffer.position(baseOffset + 56)
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            println("HvSwitchMechanicalTesterParser: 解析成功")
            return HvSwitchMechanicalMeasurementData(
                instrumentType = InstrumentType.HV_SWITCH_MECHANICAL_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                breakerContactType = breakerContactType,
                switchStroke = switchStroke,
                testType = testType,
                a1Contact = a1Contact,
                b1Contact = b1Contact,
                c1Contact = c1Contact,
                a2Contact = a2Contact,
                b2Contact = b2Contact,
                c2Contact = c2Contact,
                phaseACoilCurrent = phaseACoilCurrent,
                phaseBCoilCurrent = phaseBCoilCurrent,
                phaseCCoilCurrent = phaseCCoilCurrent,
                phaseASynchronization = phaseASynchronization,
                phaseBSynchronization = phaseBSynchronization,
                phaseCSynchronization = phaseCSynchronization,
                interPhaseSynchronization = interPhaseSynchronization,
                waveformPointCount = waveformPointCount,
                timeStep = timeStep,
                timeStepUnit = timeStepUnit,
                phaseACoilCurrentWaveform = phaseACoilCurrentWaveform,
                phaseBCoilCurrentWaveform = phaseBCoilCurrentWaveform,
                phaseCCoilCurrentWaveform = phaseCCoilCurrentWaveform,
                phaseAStorageCurrent = phaseAStorageCurrent,
                phaseBStorageCurrent = phaseBStorageCurrent,
                phaseCStorageCurrent = phaseCStorageCurrent,
                phaseAStorageTime = phaseAStorageTime,
                phaseBStorageTime = phaseBStorageTime,
                phaseCStorageTime = phaseCStorageTime,
                phaseAClosingVoltage = phaseAClosingVoltage,
                phaseBClosingVoltage = phaseBClosingVoltage,
                phaseCClosingVoltage = phaseCClosingVoltage,
                phaseAOpeningVoltage = phaseAOpeningVoltage,
                phaseBOpeningVoltage = phaseBOpeningVoltage,
                phaseCOpeningVoltage = phaseCOpeningVoltage,
                phaseAOpeningRebound = phaseAOpeningRebound,
                phaseBOpeningRebound = phaseBOpeningRebound,
                phaseCOpeningRebound = phaseCOpeningRebound
            )

        } catch (e: Exception) {
            println("HvSwitchMechanicalTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析单个断口数据
     * 每个断口占32字节
     */
    private fun parseContactData(buffer: ByteBuffer, contactName: String): HvSwitchMechanicalMeasurementData.ContactData? {
        val startPosition = buffer.position()

        // 检查是否有足够的数据
        if (startPosition + 32 > buffer.capacity()) {
            println("HvSwitchMechanicalTesterParser: ${contactName}断口数据不足")
            return null
        }

        // [0:0] 线圈类型 1字节
        val coilTypeCode = buffer.get().toInt() and 0xFF
        val coilType = HvSwitchMechanicalMeasurementData.CoilType.fromCode(coilTypeCode)

        // 如果是未测量，则跳过该断口
        if (coilType == HvSwitchMechanicalMeasurementData.CoilType.NOT_MEASURED) {
            println("HvSwitchMechanicalTesterParser: ${contactName}断口未测量")
            buffer.position(startPosition + 32)  // 跳过32字节
            return null
        }

        // [1:4] 动作时间 4字节 float
        val actionTime = buffer.float
        // [5:8] 弹跳时间 4字节 float
        val bounceTime = buffer.float
        // [9:9] 弹跳次数 1字节 int8
        val bounceCount = buffer.get().toInt() and 0xFF
        // [10:13] 金属短路时间 4字节 float
        val metalShortCircuitTime = buffer.float
        // [14:17] 无电流时间 4字节 float
        val noCurrentTime = buffer.float
        // [18:19] 合闸电阻值 2字节 int16
        val closingResistance = buffer.short.toInt() and 0xFFFF
        // [20:23] 合闸电阻投切时间 4字节 float
        val closingResistanceSwitchTime = buffer.float
        // [24:27] 速度 4字节 float
        val speed = buffer.float
        // [28:31] 超程 4字节 float
        val overTravel = buffer.float

        println("HvSwitchMechanicalTesterParser: ${contactName}断口 - 线圈类型=${coilType.displayName}, 动作时间=$actionTime ms")

        return HvSwitchMechanicalMeasurementData.ContactData(
            coilType = coilType,
            actionTime = if (isValidFloat(actionTime)) actionTime else null,
            bounceTime = if (isValidFloat(bounceTime)) bounceTime else null,
            bounceCount = if (bounceCount == 0xFF) null else bounceCount,
            metalShortCircuitTime = if (isValidFloat(metalShortCircuitTime)) metalShortCircuitTime else null,
            noCurrentTime = if (isValidFloat(noCurrentTime)) noCurrentTime else null,
            closingResistance = if (closingResistance == 0xFFFF) null else closingResistance,
            closingResistanceSwitchTime = if (isValidFloat(closingResistanceSwitchTime)) closingResistanceSwitchTime else null,
            speed = if (isValidFloat(speed)) speed else null,
            overTravel = if (isValidFloat(overTravel)) overTravel else null
        )
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 绕组综合变形测试仪频率响应测试数据
 * 根据表D.1定义
 */
data class WindingDeformationFrequencyResponseMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.WINDING_DEFORMATION_COMPREHENSIVE_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 测试方法
    val testMethod: TestMethod,

    // 扫描方式
    val scanMode: ScanMode,

    // 测试绕组
    val testWinding: Char,  // H=高压, M=中压, L=低压

    // 分接位置
    val tapPosition: Int?,  // 0xFF表示无分接

    // 激励端与响应端（三条曲线）
    val curve1Excitation: Char,  // 激励端：A、B、C、X、Y、Z、O
    val curve1Response: Char,    // 响应端：A、B、C、X、Y、Z、O
    val curve2Excitation: Char,
    val curve2Response: Char,
    val curve3Excitation: Char,
    val curve3Response: Char,

    // 频响曲线点数N
    val frequencyPointCount: Int,

    // 扫描频点序列（单位：Hz）
    val frequencySequence: List<Float>?,

    // 扫频幅值曲线（单位：dB）
    val amplitudeCurve1: List<Float>?,
    val amplitudeCurve2: List<Float>?,
    val amplitudeCurve3: List<Float>?,

    // 低频段相关系数
    val lowFreqCorrelation12: Float,
    val lowFreqCorrelation12Deformation: DeformationLevel?,
    val lowFreqCorrelation13: Float,
    val lowFreqCorrelation13Deformation: DeformationLevel?,
    val lowFreqCorrelation23: Float,
    val lowFreqCorrelation23Deformation: DeformationLevel?,

    // 中频段相关系数
    val midFreqCorrelation12: Float,
    val midFreqCorrelation12Deformation: DeformationLevel?,
    val midFreqCorrelation13: Float,
    val midFreqCorrelation13Deformation: DeformationLevel?,
    val midFreqCorrelation23: Float,
    val midFreqCorrelation23Deformation: DeformationLevel?,

    // 高频段相关系数
    val highFreqCorrelation12: Float,
    val highFreqCorrelation12Deformation: DeformationLevel?,
    val highFreqCorrelation13: Float,
    val highFreqCorrelation13Deformation: DeformationLevel?,
    val highFreqCorrelation23: Float,
    val highFreqCorrelation23Deformation: DeformationLevel?,

    // 全频段相关系数
    val fullFreqCorrelation12: Float,
    val fullFreqCorrelation12Deformation: DeformationLevel?,
    val fullFreqCorrelation13: Float,
    val fullFreqCorrelation13Deformation: DeformationLevel?,
    val fullFreqCorrelation23: Float,
    val fullFreqCorrelation23Deformation: DeformationLevel?
) : MeasurementData() {

    /**
     * 测试方法枚举
     */
    enum class TestMethod(val code: Int, val displayName: String) {
        FREQUENCY_RESPONSE(0x00, "频率响应法"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): TestMethod {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 扫描方式枚举
     */
    enum class ScanMode(val code: Int, val displayName: String) {
        LINEAR(0x01, "线性扫描"),
        LOGARITHMIC(0x02, "对数扫描"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): ScanMode {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 变形程度枚举
     */
    enum class DeformationLevel(val code: Int, val displayName: String) {
        NORMAL(0x00, "正常"),
        SLIGHT(0x01, "轻度变形"),
        OBVIOUS(0x02, "明显变形"),
        SEVERE(0x03, "严重变形"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): DeformationLevel {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 绕组综合变形测试仪频率响应测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("测试方法: ${testMethod.displayName}")
            appendLine("扫描方式: ${scanMode.displayName}")
            appendLine("测试绕组: $testWinding")
            tapPosition?.let {
                if (it != 0xFF) appendLine("分接位置: $it")
                else appendLine("分接位置: 无分接")
            }
            appendLine()

            appendLine("激励端与响应端:")
            appendLine("  曲线1: $curve1Excitation → $curve1Response")
            appendLine("  曲线2: $curve2Excitation → $curve2Response")
            appendLine("  曲线3: $curve3Excitation → $curve3Response")
            appendLine()

            appendLine("频响曲线点数: $frequencyPointCount")

            // 输出所有频率点和幅值数据
            if (frequencyPointCount > 0 && frequencySequence != null &&
                amplitudeCurve1 != null && amplitudeCurve2 != null && amplitudeCurve3 != null) {

                appendLine()
                appendLine("扫描频点序列和幅值曲线数据:")
                appendLine("序号\t频率(Hz)\t\t幅值1(dB)\t\t幅值2(dB)\t\t幅值3(dB)")

                for (i in 0 until frequencyPointCount) {
                    val freq = frequencySequence.getOrNull(i)
                    val amp1 = amplitudeCurve1.getOrNull(i)
                    val amp2 = amplitudeCurve2.getOrNull(i)
                    val amp3 = amplitudeCurve3.getOrNull(i)

                    appendLine("${i + 1}\t${freq ?: "N/A"}\t\t${amp1 ?: "N/A"}\t\t${amp2 ?: "N/A"}\t\t${amp3 ?: "N/A"}")
                }
            } else if (frequencyPointCount == 0) {
                appendLine("无频响曲线数据")
            }
            appendLine()

            // 低频段相关系数
            appendLine("低频段相关系数:")
            appendLine("  曲线1&2: $lowFreqCorrelation12 ${lowFreqCorrelation12Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine("  曲线1&3: $lowFreqCorrelation13 ${lowFreqCorrelation13Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine("  曲线2&3: $lowFreqCorrelation23 ${lowFreqCorrelation23Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine()

            // 中频段相关系数
            appendLine("中频段相关系数:")
            appendLine("  曲线1&2: $midFreqCorrelation12 ${midFreqCorrelation12Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine("  曲线1&3: $midFreqCorrelation13 ${midFreqCorrelation13Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine("  曲线2&3: $midFreqCorrelation23 ${midFreqCorrelation23Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine()

            // 高频段相关系数
            appendLine("高频段相关系数:")
            appendLine("  曲线1&2: $highFreqCorrelation12 ${highFreqCorrelation12Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine("  曲线1&3: $highFreqCorrelation13 ${highFreqCorrelation13Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine("  曲线2&3: $highFreqCorrelation23 ${highFreqCorrelation23Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine()

            // 全频段相关系数
            appendLine("全频段相关系数:")
            appendLine("  曲线1&2: $fullFreqCorrelation12 ${fullFreqCorrelation12Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine("  曲线1&3: $fullFreqCorrelation13 ${fullFreqCorrelation13Deformation?.let { "(${it.displayName})" } ?: ""}")
            appendLine("  曲线2&3: $fullFreqCorrelation23 ${fullFreqCorrelation23Deformation?.let { "(${it.displayName})" } ?: ""}")
        }
    }

    // 使用基类默认实现，显示formatDisplay()的结果
    // 绕组变形频率响应测试仪数据结构复杂，包含多条频响曲线和相关系数数据
    // 详细的字段级原始数据实现可根据需要后续添加
}

/**
 * 绕组综合变形测试仪解析器
 * 根据表D.1（频率响应法）实现
 */
class WindingDeformationComprehensiveTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("WindingDeformationComprehensiveTesterParser: 开始解析，数据长度=${data.size}")
            println("WindingDeformationComprehensiveTesterParser: 数据区前100字节: ${data.take(100).joinToString(" ") { "%02X".format(it) }}")

            // 最小数据长度检查：7字节时间 + 基本数据
            if (data.size < 21) {
                val errorMsg = "数据长度不足，需要至少21字节，实际${data.size}字节"
                println("WindingDeformationComprehensiveTesterParser: ❌ $errorMsg")
                return ParseFailedMeasurementData(
                    instrumentType = InstrumentType.WINDING_DEFORMATION_COMPREHENSIVE_TESTER,
                    rawData = data,
                    errorMessage = errorMsg
                )
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("WindingDeformationComprehensiveTesterParser: 测试时间=$testTime")

            // [7:7] 测试方法 1字节
            val testMethodCode = buffer.get().toInt() and 0xFF
            val testMethod = WindingDeformationFrequencyResponseMeasurementData.TestMethod.fromCode(testMethodCode)
            println("WindingDeformationComprehensiveTesterParser: 测试方法代码=0x${testMethodCode.toString(16)}, 方法=$testMethod")

            // [8:8] 扫描方式 1字节
            val scanModeCode = buffer.get().toInt() and 0xFF
            val scanMode = WindingDeformationFrequencyResponseMeasurementData.ScanMode.fromCode(scanModeCode)
            println("WindingDeformationComprehensiveTesterParser: 扫描方式代码=0x${scanModeCode.toString(16)}, 方式=$scanMode")

            // [9:9] 测试绕组 1字节 char
            val testWinding = buffer.get().toInt().toChar()
            println("WindingDeformationComprehensiveTesterParser: 测试绕组=$testWinding")

            // [10:10] 分接位置 1字节
            val tapPositionByte = buffer.get().toInt() and 0xFF
            val tapPosition = if (tapPositionByte == 0xFF) null else tapPositionByte
            println("WindingDeformationComprehensiveTesterParser: 分接位置=$tapPosition")

            // [11:12] 激励端与响应端（曲线1）2字节
            val curve1Excitation = buffer.get().toInt().toChar()
            val curve1Response = buffer.get().toInt().toChar()
            println("WindingDeformationComprehensiveTesterParser: 曲线1: $curve1Excitation → $curve1Response")

            // [13:14] 激励端与响应端（曲线2）2字节
            val curve2Excitation = buffer.get().toInt().toChar()
            val curve2Response = buffer.get().toInt().toChar()
            println("WindingDeformationComprehensiveTesterParser: 曲线2: $curve2Excitation → $curve2Response")

            // [15:16] 激励端与响应端（曲线3）2字节
            val curve3Excitation = buffer.get().toInt().toChar()
            val curve3Response = buffer.get().toInt().toChar()
            println("WindingDeformationComprehensiveTesterParser: 曲线3: $curve3Excitation → $curve3Response")

            // [17:20] 频响曲线点数N 4字节 float
            val frequencyPointCountFloat = buffer.float
            val frequencyPointCount = frequencyPointCountFloat.toInt()
            println("WindingDeformationComprehensiveTesterParser: 频响曲线点数(float)=$frequencyPointCountFloat, (int)=$frequencyPointCount")
            println("WindingDeformationComprehensiveTesterParser: 当前buffer位置=${buffer.position()}")

            // 解析频率序列和幅值曲线（如果N>0）
            var frequencySequence: List<Float>? = null
            var amplitudeCurve1: List<Float>? = null
            var amplitudeCurve2: List<Float>? = null
            var amplitudeCurve3: List<Float>? = null

            if (frequencyPointCount > 0) {
                println("WindingDeformationComprehensiveTesterParser: 开始读取频率和幅值数据，当前buffer位置=${buffer.position()}, 数据总长度=${data.size}")

                // [21:20+4*N] 扫描频点序列 4*N字节
                val freqSeqNeeded = buffer.position() + 4 * frequencyPointCount
                println("WindingDeformationComprehensiveTesterParser: 频率序列需要: $freqSeqNeeded 字节")
                frequencySequence = if (freqSeqNeeded <= data.size) {
                    List(frequencyPointCount) {
                        val value = buffer.float
                        if (isValidFloat(value)) value else null
                    }.filterNotNull()
                } else {
                    println("WindingDeformationComprehensiveTesterParser: ❌ 频率序列数据不足，需要$freqSeqNeeded，实际${data.size}")
                    null
                }

                // [21+4*N:20+8*N] 扫频幅值曲线1 4*N字节
                val amp1Needed = buffer.position() + 4 * frequencyPointCount
                println("WindingDeformationComprehensiveTesterParser: 幅值曲线1需要: $amp1Needed 字节")
                amplitudeCurve1 = if (amp1Needed <= data.size) {
                    List(frequencyPointCount) {
                        val value = buffer.float
                        if (isValidFloat(value)) value else null
                    }.filterNotNull()
                } else {
                    println("WindingDeformationComprehensiveTesterParser: ❌ 幅值曲线1数据不足，需要$amp1Needed，实际${data.size}")
                    null
                }

                // [21+8*N:20+12*N] 扫频幅值曲线2 4*N字节
                val amp2Needed = buffer.position() + 4 * frequencyPointCount
                println("WindingDeformationComprehensiveTesterParser: 幅值曲线2需要: $amp2Needed 字节")
                amplitudeCurve2 = if (amp2Needed <= data.size) {
                    List(frequencyPointCount) {
                        val value = buffer.float
                        if (isValidFloat(value)) value else null
                    }.filterNotNull()
                } else {
                    println("WindingDeformationComprehensiveTesterParser: ❌ 幅值曲线2数据不足，需要$amp2Needed，实际${data.size}")
                    null
                }

                // [21+12*N:20+16*N] 扫频幅值曲线3 4*N字节
                val amp3Needed = buffer.position() + 4 * frequencyPointCount
                println("WindingDeformationComprehensiveTesterParser: 幅值曲线3需要: $amp3Needed 字节")
                amplitudeCurve3 = if (amp3Needed <= data.size) {
                    List(frequencyPointCount) {
                        val value = buffer.float
                        if (isValidFloat(value)) value else null
                    }.filterNotNull()
                } else {
                    println("WindingDeformationComprehensiveTesterParser: ❌ 幅值曲线3数据不足，需要$amp3Needed，实际${data.size}")
                    null
                }
            } else {
                println("WindingDeformationComprehensiveTesterParser: 频率点数为0，跳过频率和幅值数据读取")
            }

            // 计算相关系数数据的起始位置
            val correlationBaseOffset = 21 + 16 * frequencyPointCount
            println("WindingDeformationComprehensiveTesterParser: 相关系数起始位置=$correlationBaseOffset, 需要总长度=${correlationBaseOffset + 80}")
            println("WindingDeformationComprehensiveTesterParser: 当前buffer位置=${buffer.position()}, 数据总长度=${data.size}")

            // 检查是否有足够的数据读取相关系数
            val hasCorrelationData = correlationBaseOffset + 80 <= data.size
            if (!hasCorrelationData) {
                val errorMsg = "相关系数数据不足，需要${correlationBaseOffset + 80}字节，实际${data.size}字节"
                println("WindingDeformationComprehensiveTesterParser: ❌ $errorMsg")
                return ParseFailedMeasurementData(
                    instrumentType = InstrumentType.WINDING_DEFORMATION_COMPREHENSIVE_TESTER,
                    rawData = data,
                    errorMessage = errorMsg
                )
            }

            buffer.position(correlationBaseOffset)

            // [21+16*N:24+16*N] 低频段相关系数（1&2）4字节 float
            val lowFreqCorrelation12 = buffer.float
            // [25+16*N:25+16*N] 低频段相关系数（1&2）变形程度 1字节
            val lowFreqCorrelation12Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [26+16*N:29+16*N] 低频段相关系数（1&3）4字节 float
            val lowFreqCorrelation13 = buffer.float
            // [30+16*N:30+16*N] 低频段相关系数（1&3）变形程度 1字节
            val lowFreqCorrelation13Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [31+16*N:34+16*N] 低频段相关系数（2&3）4字节 float
            val lowFreqCorrelation23 = buffer.float
            // [35+16*N:35+16*N] 低频段相关系数（2&3）变形程度 1字节
            val lowFreqCorrelation23Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [36+16*N:39+16*N] 中频段相关系数（1&2）4字节 float
            val midFreqCorrelation12 = buffer.float
            // [40+16*N:40+16*N] 中频段相关系数（1&2）变形程度 1字节
            val midFreqCorrelation12Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [41+16*N:44+16*N] 中频段相关系数（1&3）4字节 float
            val midFreqCorrelation13 = buffer.float
            // [45+16*N:45+16*N] 中频段相关系数（1&3）变形程度 1字节
            val midFreqCorrelation13Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [46+16*N:49+16*N] 中频段相关系数（2&3）4字节 float
            val midFreqCorrelation23 = buffer.float
            // [50+16*N:50+16*N] 中频段相关系数（2&3）变形程度 1字节
            val midFreqCorrelation23Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [51+16*N:54+16*N] 高频段相关系数（1&2）4字节 float
            val highFreqCorrelation12 = buffer.float
            // [55+16*N:55+16*N] 高频段相关系数（1&2）变形程度 1字节
            val highFreqCorrelation12Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [56+16*N:59+16*N] 高频段相关系数（1&3）4字节 float
            val highFreqCorrelation13 = buffer.float
            // [60+16*N:60+16*N] 高频段相关系数（1&3）变形程度 1字节
            val highFreqCorrelation13Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [61+16*N:64+16*N] 高频段相关系数（2&3）4字节 float
            val highFreqCorrelation23 = buffer.float
            // [65+16*N:65+16*N] 高频段相关系数（2&3）变形程度 1字节
            val highFreqCorrelation23Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [66+16*N:69+16*N] 全频段相关系数（1&2）4字节 float
            val fullFreqCorrelation12 = buffer.float
            // [70+16*N:70+16*N] 全频段相关系数（1&2）变形程度 1字节
            val fullFreqCorrelation12Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [71+16*N:74+16*N] 全频段相关系数（1&3）4字节 float
            val fullFreqCorrelation13 = buffer.float
            // [75+16*N:75+16*N] 全频段相关系数（1&3）变形程度 1字节
            val fullFreqCorrelation13Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [76+16*N:79+16*N] 全频段相关系数（2&3）4字节 float
            val fullFreqCorrelation23 = buffer.float
            // [80+16*N:80+16*N] 全频段相关系数（2&3）变形程度 1字节
            val fullFreqCorrelation23Deformation = WindingDeformationFrequencyResponseMeasurementData.DeformationLevel.fromCode(
                buffer.get().toInt() and 0xFF
            )

            // [81+16*N:112+16*N] 预留 32字节（忽略）

            println("WindingDeformationComprehensiveTesterParser: 解析成功")
            return WindingDeformationFrequencyResponseMeasurementData(
                instrumentType = InstrumentType.WINDING_DEFORMATION_COMPREHENSIVE_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                testMethod = testMethod,
                scanMode = scanMode,
                testWinding = testWinding,
                tapPosition = tapPosition,
                curve1Excitation = curve1Excitation,
                curve1Response = curve1Response,
                curve2Excitation = curve2Excitation,
                curve2Response = curve2Response,
                curve3Excitation = curve3Excitation,
                curve3Response = curve3Response,
                frequencyPointCount = frequencyPointCount,
                frequencySequence = frequencySequence,
                amplitudeCurve1 = amplitudeCurve1,
                amplitudeCurve2 = amplitudeCurve2,
                amplitudeCurve3 = amplitudeCurve3,
                lowFreqCorrelation12 = lowFreqCorrelation12,
                lowFreqCorrelation12Deformation = lowFreqCorrelation12Deformation,
                lowFreqCorrelation13 = lowFreqCorrelation13,
                lowFreqCorrelation13Deformation = lowFreqCorrelation13Deformation,
                lowFreqCorrelation23 = lowFreqCorrelation23,
                lowFreqCorrelation23Deformation = lowFreqCorrelation23Deformation,
                midFreqCorrelation12 = midFreqCorrelation12,
                midFreqCorrelation12Deformation = midFreqCorrelation12Deformation,
                midFreqCorrelation13 = midFreqCorrelation13,
                midFreqCorrelation13Deformation = midFreqCorrelation13Deformation,
                midFreqCorrelation23 = midFreqCorrelation23,
                midFreqCorrelation23Deformation = midFreqCorrelation23Deformation,
                highFreqCorrelation12 = highFreqCorrelation12,
                highFreqCorrelation12Deformation = highFreqCorrelation12Deformation,
                highFreqCorrelation13 = highFreqCorrelation13,
                highFreqCorrelation13Deformation = highFreqCorrelation13Deformation,
                highFreqCorrelation23 = highFreqCorrelation23,
                highFreqCorrelation23Deformation = highFreqCorrelation23Deformation,
                fullFreqCorrelation12 = fullFreqCorrelation12,
                fullFreqCorrelation12Deformation = fullFreqCorrelation12Deformation,
                fullFreqCorrelation13 = fullFreqCorrelation13,
                fullFreqCorrelation13Deformation = fullFreqCorrelation13Deformation,
                fullFreqCorrelation23 = fullFreqCorrelation23,
                fullFreqCorrelation23Deformation = fullFreqCorrelation23Deformation
            )

        } catch (e: Exception) {
            val errorMsg = "解析异常: ${e.message}"
            println("WindingDeformationComprehensiveTesterParser: ❌ $errorMsg")
            e.printStackTrace()
            return ParseFailedMeasurementData(
                instrumentType = InstrumentType.WINDING_DEFORMATION_COMPREHENSIVE_TESTER,
                rawData = message.data,
                errorMessage = errorMsg
            )
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 绕组变形阻抗测试仪测量数据
 * 根据表D.2定义
 */
data class WindingDeformationImpedanceMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.WINDING_DEFORMATION_IMPEDANCE_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 测试方法
    val testMethod: TestMethod,

    // 测试方式
    val testMode: TestMode,

    // 加压绕组
    val voltageWinding: Char,  // H=高压, M=中压, L=低压

    // 短接绕组
    val shortCircuitWinding: Char,  // H=高压, M=中压, L=低压

    // 加压绕组分接位置
    val tapPosition: Int?,  // 0xFF表示无分接

    // 频率（Hz）
    val frequency: Float?,

    // A相数据
    val phaseA: PhaseData?,

    // B相数据
    val phaseB: PhaseData?,

    // C相数据
    val phaseC: PhaseData?,

    // 三相数据（三相测试时必备）
    val threePhaseShortCircuitLoss: Float?,  // 三相短路损耗（W）
    val threePhaseImpedanceVoltagePercent: Float?,  // 三相阻抗电压%
    val threePhaseShortCircuitImpedance: Float?,  // 三相短路阻抗（Ω）

    // 各相短路损耗（W）
    val phaseAShortCircuitLoss: Float?,
    val phaseBShortCircuitLoss: Float?,
    val phaseCShortCircuitLoss: Float?
) : MeasurementData() {

    /**
     * 单相数据
     */
    data class PhaseData(
        val voltage: Float?,  // 电压有效值（V）
        val current: Float?,  // 电流有效值（A）
        val power: Float?,  // 有功功率（W）
        val reactance: Float?,  // 短路电抗（Ω）
        val impedance: Float?,  // 短路阻抗（Ω）
        val phase: Float?,  // 电流相位（°）
        val impedancePercent: Float?  // 短路阻抗百分比
    )

    /**
     * 测试方法枚举
     */
    enum class TestMethod(val code: Int, val displayName: String) {
        IMPEDANCE_TEST(0x01, "阻抗测试法"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): TestMethod {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 测试方式枚举
     */
    enum class TestMode(val code: Int, val displayName: String) {
        SINGLE_PHASE(0x01, "单相测试"),
        THREE_PHASE(0x02, "三相测试"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): TestMode {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 绕组变形阻抗测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("测试方法: ${testMethod.displayName}")
            appendLine("测试方式: ${testMode.displayName}")
            appendLine("加压绕组: $voltageWinding")
            appendLine("短接绕组: $shortCircuitWinding")
            tapPosition?.let {
                if (it != 0xFF) appendLine("加压绕组分接位置: $it")
                else appendLine("加压绕组分接位置: 无分接")
            }
            frequency?.let { appendLine("频率: $it Hz") }
            appendLine()

            // A相数据
            phaseA?.let { phase ->
                appendLine("A相:")
                phase.voltage?.let { appendLine("  电压: $it V") }
                phase.current?.let { appendLine("  电流: $it A") }
                phase.power?.let { appendLine("  功率: $it W") }
                phase.reactance?.let { appendLine("  电抗: $it Ω") }
                phase.impedance?.let { appendLine("  阻抗: $it Ω") }
                phase.phase?.let { appendLine("  相位: $it °") }
                phase.impedancePercent?.let { appendLine("  短路阻抗百分比: ${it * 100} %") }
                phaseAShortCircuitLoss?.let { appendLine("  短路损耗: $it W") }
                appendLine()
            }

            // B相数据
            phaseB?.let { phase ->
                appendLine("B相:")
                phase.voltage?.let { appendLine("  电压: $it V") }
                phase.current?.let { appendLine("  电流: $it A") }
                phase.power?.let { appendLine("  功率: $it W") }
                phase.reactance?.let { appendLine("  电抗: $it Ω") }
                phase.impedance?.let { appendLine("  阻抗: $it Ω") }
                phase.phase?.let { appendLine("  相位: $it °") }
                phase.impedancePercent?.let { appendLine("  短路阻抗百分比: ${it * 100} %") }
                phaseBShortCircuitLoss?.let { appendLine("  短路损耗: $it W") }
                appendLine()
            }

            // C相数据
            phaseC?.let { phase ->
                appendLine("C相:")
                phase.voltage?.let { appendLine("  电压: $it V") }
                phase.current?.let { appendLine("  电流: $it A") }
                phase.power?.let { appendLine("  功率: $it W") }
                phase.reactance?.let { appendLine("  电抗: $it Ω") }
                phase.impedance?.let { appendLine("  阻抗: $it Ω") }
                phase.phase?.let { appendLine("  相位: $it °") }
                phase.impedancePercent?.let { appendLine("  短路阻抗百分比: ${it * 100} %") }
                phaseCShortCircuitLoss?.let { appendLine("  短路损耗: $it W") }
                appendLine()
            }

            // 三相数据
            if (testMode == TestMode.THREE_PHASE) {
                appendLine("三相数据:")
                threePhaseShortCircuitLoss?.let { appendLine("  三相短路损耗: $it W") }
                threePhaseImpedanceVoltagePercent?.let { appendLine("  三相阻抗电压: ${it * 100} %") }
                threePhaseShortCircuitImpedance?.let { appendLine("  三相短路阻抗: $it Ω") }
            }
        }
    }

    // 使用基类默认实现，显示formatDisplay()的结果
    // 绕组变形阻抗测试仪数据结构复杂，包含多相数据和可选的三相数据
    // 详细的字段级原始数据实现可根据需要后续添加
}

/**
 * 绕组变形阻抗测试仪解析器
 * 根据表D.2实现
 */
class WindingDeformationImpedanceTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("WindingDeformationImpedanceTesterParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 基本数据
            if (data.size < 16) {
                println("WindingDeformationImpedanceTesterParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("WindingDeformationImpedanceTesterParser: 测试时间=$testTime")

            // [7:7] 测试方法 1字节
            val testMethodCode = buffer.get().toInt() and 0xFF
            val testMethod = WindingDeformationImpedanceMeasurementData.TestMethod.fromCode(testMethodCode)
            println("WindingDeformationImpedanceTesterParser: 测试方法代码=0x${testMethodCode.toString(16)}, 方法=$testMethod")

            // [8:8] 测试方式 1字节
            val testModeCode = buffer.get().toInt() and 0xFF
            val testMode = WindingDeformationImpedanceMeasurementData.TestMode.fromCode(testModeCode)
            println("WindingDeformationImpedanceTesterParser: 测试方式代码=0x${testModeCode.toString(16)}, 方式=$testMode")

            // [9:9] 加压绕组 1字节 char
            val voltageWinding = buffer.get().toInt().toChar()
            println("WindingDeformationImpedanceTesterParser: 加压绕组=$voltageWinding")

            // [10:10] 短接绕组 1字节 char
            val shortCircuitWinding = buffer.get().toInt().toChar()
            println("WindingDeformationImpedanceTesterParser: 短接绕组=$shortCircuitWinding")

            // [11:11] 加压绕组分接位置 1字节
            val tapPositionByte = buffer.get().toInt() and 0xFF
            val tapPosition = if (tapPositionByte == 0xFF) null else tapPositionByte
            println("WindingDeformationImpedanceTesterParser: 加压绕组分接位置=$tapPosition")

            // [12:15] 频率 4字节 float
            val frequency = if (buffer.position() + 4 <= data.size) {
                val freq = buffer.float
                if (isValidFloat(freq)) freq else null
            } else null
            println("WindingDeformationImpedanceTesterParser: 频率=$frequency Hz")

            // 解析A相数据 [16:43] 28字节
            val phaseA = parsePhaseData(buffer, "A")

            // 解析B相数据 [44:71] 28字节
            val phaseB = parsePhaseData(buffer, "B")

            // 解析C相数据 [72:99] 28字节
            val phaseC = parsePhaseData(buffer, "C")

            // 至少需要一相数据
            if (phaseA == null && phaseB == null && phaseC == null) {
                println("WindingDeformationImpedanceTesterParser: 没有找到有效的相数据")
                return null
            }

            // [100:103] 三相短路损耗 4字节 float（三相测试时必备）
            val threePhaseShortCircuitLoss = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [104:107] 三相阻抗电压% 4字节 float（三相测试时必备）
            val threePhaseImpedanceVoltagePercent = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [108:111] 三相短路阻抗 4字节 float（三相测试时必备）
            val threePhaseShortCircuitImpedance = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [112:115] A相短路损耗 4字节 float
            val phaseAShortCircuitLoss = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [116:119] B相短路损耗 4字节 float
            val phaseBShortCircuitLoss = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [120:123] C相短路损耗 4字节 float
            val phaseCShortCircuitLoss = if (buffer.position() + 4 <= data.size) {
                val value = buffer.float
                if (isValidFloat(value)) value else null
            } else null

            // [124:143] 预留 20字节（忽略）

            println("WindingDeformationImpedanceTesterParser: 解析成功")
            return WindingDeformationImpedanceMeasurementData(
                instrumentType = InstrumentType.WINDING_DEFORMATION_IMPEDANCE_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                testMethod = testMethod,
                testMode = testMode,
                voltageWinding = voltageWinding,
                shortCircuitWinding = shortCircuitWinding,
                tapPosition = tapPosition,
                frequency = frequency,
                phaseA = phaseA,
                phaseB = phaseB,
                phaseC = phaseC,
                threePhaseShortCircuitLoss = threePhaseShortCircuitLoss,
                threePhaseImpedanceVoltagePercent = threePhaseImpedanceVoltagePercent,
                threePhaseShortCircuitImpedance = threePhaseShortCircuitImpedance,
                phaseAShortCircuitLoss = phaseAShortCircuitLoss,
                phaseBShortCircuitLoss = phaseBShortCircuitLoss,
                phaseCShortCircuitLoss = phaseCShortCircuitLoss
            )

        } catch (e: Exception) {
            println("WindingDeformationImpedanceTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析单相数据
     * 每相占28字节
     */
    private fun parsePhaseData(buffer: ByteBuffer, phaseName: String): WindingDeformationImpedanceMeasurementData.PhaseData? {
        val startPosition = buffer.position()

        // 检查是否有足够的数据
        if (startPosition + 28 > buffer.capacity()) {
            println("WindingDeformationImpedanceTesterParser: ${phaseName}相数据不足")
            return null
        }

        // [0:3] 电压 4字节 float
        val voltage = buffer.float
        // [4:7] 电流 4字节 float
        val current = buffer.float
        // [8:11] 功率 4字节 float
        val power = buffer.float
        // [12:15] 电抗 4字节 float
        val reactance = buffer.float
        // [16:19] 阻抗 4字节 float
        val impedance = buffer.float
        // [20:23] 相位 4字节 float
        val phase = buffer.float
        // [24:27] 短路阻抗百分比 4字节 float
        val impedancePercent = buffer.float

        // 检查是否为有效数据
        val hasValidData = !voltage.isNaN() || !current.isNaN() || !power.isNaN() ||
                           !reactance.isNaN() || !impedance.isNaN() || !phase.isNaN() ||
                           !impedancePercent.isNaN()

        if (!hasValidData) {
            println("WindingDeformationImpedanceTesterParser: ${phaseName}相无有效数据")
            return null
        }

        println("WindingDeformationImpedanceTesterParser: ${phaseName}相 - 电压=$voltage V, 电流=$current A, 功率=$power W")

        return WindingDeformationImpedanceMeasurementData.PhaseData(
            voltage = if (isValidFloat(voltage)) voltage else null,
            current = if (isValidFloat(current)) current else null,
            power = if (isValidFloat(power)) power else null,
            reactance = if (isValidFloat(reactance)) reactance else null,
            impedance = if (isValidFloat(impedance)) impedance else null,
            phase = if (isValidFloat(phase)) phase else null,
            impedancePercent = if (isValidFloat(impedancePercent)) impedancePercent else null
        )
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 相对介质损耗及电容测试仪测量数据
 * 根据表D.1定义
 */
data class RelativeDielectricLossCapacitanceMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.RELATIVE_DIELECTRIC_LOSS_CAPACITANCE_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 参考端取样方式
    val referenceSamplingMode: ReferenceSamplingMode,

    // 参考端电流/电压
    val referenceValue: Float,
    val referenceUnit: String,  // 根据取样方式，可能是电流单位或电压单位

    // 试品端电流
    val testCurrent: Float,
    val testCurrentUnit: CurrentUnit,

    // 电容量
    val capacitance: Float,
    val capacitanceUnit: CapacitanceUnit,

    // 介质损耗角差
    val dielectricLossAngleDifference: Float,
    val angleDifferenceUnit: AngleUnit,

    // 介质损耗
    val dielectricLoss: Float,
    val dielectricLossUnit: PercentageUnit,

    // 作业类型
    val workType: WorkType
) : MeasurementData() {

    /**
     * 参考端取样方式
     */
    enum class ReferenceSamplingMode(val code: Int, val displayName: String) {
        CURRENT(0x00, "电流方式"),
        VOLTAGE(0x01, "电压方式"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): ReferenceSamplingMode {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 作业类型
     */
    enum class WorkType(val code: Int, val displayName: String) {
        LIVE_DETECTION(0x01, "带电检测"),
        POWER_OFF_TEST(0x02, "停电试验"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): WorkType {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 相对介质损耗及电容测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("参考端取样方式: ${referenceSamplingMode.displayName}")
            appendLine("参考端${if (referenceSamplingMode == ReferenceSamplingMode.CURRENT) "电流" else "电压"}: $referenceValue $referenceUnit")
            appendLine("试品端电流: $testCurrent ${testCurrentUnit.symbol}")
            appendLine("电容量: $capacitance ${capacitanceUnit.symbol}")
            appendLine("介质损耗角差: $dielectricLossAngleDifference ${angleDifferenceUnit.symbol}")
            appendLine("介质损耗: $dielectricLoss ${dielectricLossUnit.symbol}")
            appendLine("作业类型: ${workType.displayName}")
        }
    }

    // 使用基类默认实现，显示formatDisplay()的结果
    // 相对介质损耗及电容测试仪数据结构相对简单，但包含多个单位字段
    // 详细的字段级原始数据实现可根据需要后续添加
}

/**
 * 相对介质损耗及电容测试仪解析器
 * 根据表D.1实现
 */
class RelativeDielectricLossCapacitanceTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("RelativeDielectricLossCapacitanceTesterParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 基本数据
            if (data.size < 33) {
                println("RelativeDielectricLossCapacitanceTesterParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("RelativeDielectricLossCapacitanceTesterParser: 测试时间=$testTime")

            // [7:7] 参考端取样方式 1字节
            val referenceSamplingModeCode = buffer.get().toInt() and 0xFF
            val referenceSamplingMode = RelativeDielectricLossCapacitanceMeasurementData.ReferenceSamplingMode.fromCode(referenceSamplingModeCode)
            println("RelativeDielectricLossCapacitanceTesterParser: 参考端取样方式=$referenceSamplingMode")

            // [8:11] 参考端电流/电压 4字节 float
            val referenceValue = buffer.float

            // [12:12] 参考端电流/电压单位 1字节
            val referenceUnitCode = buffer.get().toInt() and 0xFF
            val referenceUnit = if (referenceSamplingMode == RelativeDielectricLossCapacitanceMeasurementData.ReferenceSamplingMode.CURRENT) {
                CurrentUnit.fromCode(referenceUnitCode).symbol
            } else {
                VoltageUnit.fromCode(referenceUnitCode).symbol
            }

            // [13:16] 试品端电流 4字节 float
            val testCurrent = buffer.float

            // [17:17] 试品端电流单位 1字节
            val testCurrentUnitCode = buffer.get().toInt() and 0xFF
            val testCurrentUnit = CurrentUnit.fromCode(testCurrentUnitCode)

            // [18:21] 电容量 4字节 float
            val capacitance = buffer.float

            // [22:22] 电容量单位 1字节
            val capacitanceUnitCode = buffer.get().toInt() and 0xFF
            val capacitanceUnit = CapacitanceUnit.fromCode(capacitanceUnitCode)

            // [23:26] 介质损耗角差 4字节 float
            val dielectricLossAngleDifference = buffer.float

            // [27:27] 角差单位 1字节
            val angleDifferenceUnitCode = buffer.get().toInt() and 0xFF
            val angleDifferenceUnit = AngleUnit.fromCode(angleDifferenceUnitCode)

            // [28:31] 介质损耗 4字节 float
            val dielectricLoss = buffer.float

            // [32:32] 介质损耗单位 1字节
            val dielectricLossUnitCode = buffer.get().toInt() and 0xFF
            val dielectricLossUnit = PercentageUnit.fromCode(dielectricLossUnitCode)

            // [33:33] 作业类型 1字节
            val workTypeCode = if (buffer.position() < data.size) {
                buffer.get().toInt() and 0xFF
            } else {
                0xFF
            }
            val workType = RelativeDielectricLossCapacitanceMeasurementData.WorkType.fromCode(workTypeCode)

            println("RelativeDielectricLossCapacitanceTesterParser: 解析成功")
            return RelativeDielectricLossCapacitanceMeasurementData(
                instrumentType = InstrumentType.RELATIVE_DIELECTRIC_LOSS_CAPACITANCE_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                referenceSamplingMode = referenceSamplingMode,
                referenceValue = referenceValue,
                referenceUnit = referenceUnit,
                testCurrent = testCurrent,
                testCurrentUnit = testCurrentUnit,
                capacitance = capacitance,
                capacitanceUnit = capacitanceUnit,
                dielectricLossAngleDifference = dielectricLossAngleDifference,
                angleDifferenceUnit = angleDifferenceUnit,
                dielectricLoss = dielectricLoss,
                dielectricLossUnit = dielectricLossUnit,
                workType = workType
            )

        } catch (e: Exception) {
            println("RelativeDielectricLossCapacitanceTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * SF6综合检测仪测量数据
 * 根据表D.2定义
 * 适用于所有SF6检测仪类型
 * 注意：所有数据字段都会被解析，无效数据会自动转为null
 */
data class SF6DetectorMeasurementData(
    override val instrumentType: InstrumentType,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 仪器类型
    val detectorType: SF6DetectorType,

    // 分解产物数据（无效数据为null）
    val so2: Float?,           // SO2含量 μL/L
    val h2s: Float?,           // H2S含量 μL/L
    val co: Float?,            // CO含量 μL/L
    val hf: Float?,            // HF含量 μL/L
    val h2: Float?,            // H2含量 μL/L
    val cf4: Float?,           // CF4含量 μL/L
    val cs2: Float?,           // CS2含量 μL/L
    val o2: Float?,            // O2含量 %

    // 微水数据（无效数据为null）
    val dewPoint: Float?,      // 露点 ℃
    val humidity: Float?,      // 湿度 μL/L
    val humidity20C: Float?,   // 20℃湿度 μL/L

    // 纯度数据（无效数据为null）
    val sf6PurityV: Float?,    // SF6纯度体积比 V%
    val sf6PurityW: Float?,    // SF6纯度质量比 W%
    val cf4VolumeRatio: Float?,    // CF4体积比 V%
    val cf4MassRatio: Float?,      // CF4质量比 W%
    val n2VolumeRatio: Float?,     // N2体积比 V%
    val n2MassRatio: Float?,       // N2质量比 W%
    val airVolumeRatio: Float?,    // 空气体积比 V%
    val airMassRatio: Float?,      // 空气质量比 W%
    val sf6Cf4PurityV: Float?,     // SF6+CF4纯度体积比 V%
    val sf6Cf4PurityW: Float?,     // SF6+CF4纯度质量比 W%
    val sf6N2PurityV: Float?,      // SF6+N2纯度体积比 V%
    val sf6N2PurityW: Float?,      // SF6+N2纯度质量比 W%

    // 环境数据（无效数据为null）
    val temperature: Float?,       // 温度 ℃
    val environmentHumidity: Float?,  // 环境湿度 %
    val pressure20C: Float?,       // 20℃压力值

    // 作业类型
    val workType: WorkType
) : MeasurementData() {

    /**
     * SF6检测仪类型
     */
    enum class SF6DetectorType(val code: Int, val displayName: String) {
        COMPREHENSIVE(0x10, "SF6综合测试仪"),
        MOISTURE(0x11, "SF6微水检测仪"),
        PURITY(0x12, "SF6纯度检测仪"),
        DECOMPOSITION(0x13, "SF6分解产物检测仪"),
        MOISTURE_PURITY(0x14, "SF6微水纯度检测仪"),
        MOISTURE_DECOMPOSITION(0x15, "SF6微水分解产物检测仪"),
        PURITY_DECOMPOSITION(0x16, "SF6纯度分解产物检测仪"),
        DENSITY_RELAY_TESTER(0x1E, "SF6密度继电器校验仪"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): SF6DetectorType {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 作业类型
     */
    enum class WorkType(val code: Int, val displayName: String) {
        LIVE_DETECTION(0x01, "带电检测"),
        POWER_OFF_TEST(0x02, "停电试验"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): WorkType {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== SF6检测数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("仪器类型: ${detectorType.displayName}")
            appendLine()

            // 分解产物数据
            if (so2 != null || h2s != null || co != null || hf != null ||
                h2 != null || cf4 != null || cs2 != null || o2 != null) {
                appendLine("--- 分解产物 ---")
                so2?.let { appendLine("SO2: $it μL/L") }
                h2s?.let { appendLine("H2S: $it μL/L") }
                co?.let { appendLine("CO: $it μL/L") }
                hf?.let { appendLine("HF: $it μL/L") }
                h2?.let { appendLine("H2: $it μL/L") }
                cf4?.let { appendLine("CF4: $it μL/L") }
                cs2?.let { appendLine("CS2: $it μL/L") }
                o2?.let { appendLine("O2: $it %") }
                appendLine()
            }

            // 微水数据
            if (dewPoint != null || humidity != null || humidity20C != null) {
                appendLine("--- 微水 ---")
                dewPoint?.let { appendLine("露点: $it ℃") }
                humidity?.let { appendLine("湿度: $it μL/L") }
                humidity20C?.let { appendLine("20℃湿度: $it μL/L") }
                appendLine()
            }

            // 纯度数据
            if (sf6PurityV != null || sf6PurityW != null || cf4VolumeRatio != null ||
                n2VolumeRatio != null || airVolumeRatio != null) {
                appendLine("--- 纯度 ---")
                sf6PurityV?.let { appendLine("SF6纯度(V): $it %") }
                sf6PurityW?.let { appendLine("SF6纯度(W): $it %") }
                cf4VolumeRatio?.let { appendLine("CF4体积比(V): $it %") }
                cf4MassRatio?.let { appendLine("CF4质量比(W): $it %") }
                n2VolumeRatio?.let { appendLine("N2体积比(V): $it %") }
                n2MassRatio?.let { appendLine("N2质量比(W): $it %") }
                airVolumeRatio?.let { appendLine("空气体积比(V): $it %") }
                airMassRatio?.let { appendLine("空气质量比(W): $it %") }
                sf6Cf4PurityV?.let { appendLine("SF6+CF4纯度(V): $it %") }
                sf6Cf4PurityW?.let { appendLine("SF6+CF4纯度(W): $it %") }
                sf6N2PurityV?.let { appendLine("SF6+N2纯度(V): $it %") }
                sf6N2PurityW?.let { appendLine("SF6+N2纯度(W): $it %") }
                appendLine()
            }

            // 环境数据
            if (temperature != null || environmentHumidity != null || pressure20C != null) {
                appendLine("--- 环境 ---")
                temperature?.let { appendLine("温度: $it ℃") }
                environmentHumidity?.let { appendLine("环境湿度: $it %") }
                pressure20C?.let { appendLine("20℃压力: $it") }
                appendLine()
            }

            appendLine("作业类型: ${workType.displayName}")
        }
    }

    // 使用基类默认实现，显示formatDisplay()的结果
    // SF6检测仪数据结构复杂，包含多种可选的分解产物、微水、纯度和环境数据
    // 详细的字段级原始数据实现可根据需要后续添加
}

/**
 * SF6检测仪解析器
 * 根据表D.2实现
 * 适用于所有SF6检测仪类型
 */
class SF6DetectorParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("SF6DetectorParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：7字节时间 + 1字节仪器类型 + 基本数据
            if (data.size < 113) {
                println("SF6DetectorParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("SF6DetectorParser: 测试时间=$testTime")

            // [7:7] 仪器类型 1字节
            val detectorTypeCode = buffer.get().toInt() and 0xFF
            val detectorType = SF6DetectorMeasurementData.SF6DetectorType.fromCode(detectorTypeCode)
            println("SF6DetectorParser: 仪器类型=$detectorType")

            // [8:11] SO2 μL/L 4字节 float
            val so2 = buffer.float
            // [12:15] H2S μL/L 4字节 float
            val h2s = buffer.float
            // [16:19] CO μL/L 4字节 float
            val co = buffer.float
            // [20:23] HF μL/L 4字节 float
            val hf = buffer.float
            // [24:27] H2 μL/L 4字节 float
            val h2 = buffer.float
            // [28:31] CF4 μL/L 4字节 float
            val cf4 = buffer.float
            // [32:35] CS2 μL/L 4字节 float
            val cs2 = buffer.float
            // [36:39] O2 % 4字节 float
            val o2 = buffer.float

            // [40:43] 露点 ℃ 4字节 float
            val dewPoint = buffer.float
            // [44:47] 湿度 μL/L 4字节 float
            val humidity = buffer.float
            // [48:51] 20℃湿度 μL/L 4字节 float
            val humidity20C = buffer.float

            // [52:55] SF6纯度 V% 4字节 float
            val sf6PurityV = buffer.float
            // [56:59] SF6纯度 W% 4字节 float
            val sf6PurityW = buffer.float
            // [60:63] CF4体积比 V% 4字节 float
            val cf4VolumeRatio = buffer.float
            // [64:67] CF4质量比 W% 4字节 float
            val cf4MassRatio = buffer.float
            // [68:71] N2体积比 V% 4字节 float
            val n2VolumeRatio = buffer.float
            // [72:75] N2质量比 W% 4字节 float
            val n2MassRatio = buffer.float
            // [76:79] 空气体积比 V% 4字节 float
            val airVolumeRatio = buffer.float
            // [80:83] 空气质量比 W% 4字节 float
            val airMassRatio = buffer.float
            // [84:87] SF6+CF4纯度 V% 4字节 float
            val sf6Cf4PurityV = buffer.float
            // [88:91] SF6+CF4纯度 W% 4字节 float
            val sf6Cf4PurityW = buffer.float
            // [92:95] SF6+N2纯度 V% 4字节 float
            val sf6N2PurityV = buffer.float
            // [96:99] SF6+N2纯度 W% 4字节 float
            val sf6N2PurityW = buffer.float

            // [100:103] 温度 ℃ 4字节 float
            val temperature = buffer.float
            // [104:107] 环境湿度 % 4字节 float
            val environmentHumidity = buffer.float
            // [108:111] 20℃压力 4字节 float
            val pressure20C = buffer.float

            // [112:112] 作业类型 1字节
            val workTypeCode = buffer.get().toInt() and 0xFF
            val workType = SF6DetectorMeasurementData.WorkType.fromCode(workTypeCode)

            println("SF6DetectorParser: 解析成功")
            return SF6DetectorMeasurementData(
                instrumentType = InstrumentType.fromCode(detectorTypeCode),
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                detectorType = detectorType,
                // 分解产物数据 - 全部解析，无效数据自动转为null
                so2 = if (so2.isValidFloat()) so2 else null,
                h2s = if (h2s.isValidFloat()) h2s else null,
                co = if (co.isValidFloat()) co else null,
                hf = if (hf.isValidFloat()) hf else null,
                h2 = if (h2.isValidFloat()) h2 else null,
                cf4 = if (cf4.isValidFloat()) cf4 else null,
                cs2 = if (cs2.isValidFloat()) cs2 else null,
                o2 = if (o2.isValidFloat()) o2 else null,
                // 微水数据 - 全部解析，无效数据自动转为null
                dewPoint = if (dewPoint.isValidFloat()) dewPoint else null,
                humidity = if (humidity.isValidFloat()) humidity else null,
                humidity20C = if (humidity20C.isValidFloat()) humidity20C else null,
                // 纯度数据 - 全部解析，无效数据自动转为null
                sf6PurityV = if (sf6PurityV.isValidFloat()) sf6PurityV else null,
                sf6PurityW = if (sf6PurityW.isValidFloat()) sf6PurityW else null,
                cf4VolumeRatio = if (cf4VolumeRatio.isValidFloat()) cf4VolumeRatio else null,
                cf4MassRatio = if (cf4MassRatio.isValidFloat()) cf4MassRatio else null,
                n2VolumeRatio = if (n2VolumeRatio.isValidFloat()) n2VolumeRatio else null,
                n2MassRatio = if (n2MassRatio.isValidFloat()) n2MassRatio else null,
                airVolumeRatio = if (airVolumeRatio.isValidFloat()) airVolumeRatio else null,
                airMassRatio = if (airMassRatio.isValidFloat()) airMassRatio else null,
                sf6Cf4PurityV = if (sf6Cf4PurityV.isValidFloat()) sf6Cf4PurityV else null,
                sf6Cf4PurityW = if (sf6Cf4PurityW.isValidFloat()) sf6Cf4PurityW else null,
                sf6N2PurityV = if (sf6N2PurityV.isValidFloat()) sf6N2PurityV else null,
                sf6N2PurityW = if (sf6N2PurityW.isValidFloat()) sf6N2PurityW else null,
                // 环境数据 - 全部解析，无效数据自动转为null
                temperature = if (temperature.isValidFloat()) temperature else null,
                environmentHumidity = if (environmentHumidity.isValidFloat()) environmentHumidity else null,
                pressure20C = if (pressure20C.isValidFloat()) pressure20C else null,
                workType = workType
            )

        } catch (e: Exception) {
            println("SF6DetectorParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 检查Float是否为有效数据
     */
    private fun Float.isValidFloat(): Boolean {
        return !this.isNaN() && !this.isInfinite()
    }
}

// ============================================================================
// 互感器综合特性测试仪
// ============================================================================

/**
 * 互感器综合特性测试仪测量数据（基类）
 * 根据表D.1定义
 */
sealed class TransformerComprehensiveMeasurementData : MeasurementData() {
    abstract val testTime: LocalDateTime?
}

/**
 * 电流互感器特性测试数据
 * 根据表D.1定义
 */
data class CurrentTransformerMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.CURRENT_TRANSFORMER_CHARACTERISTIC_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间 [0:6]
    override val testTime: LocalDateTime?,

    // CT类型 [8:8]
    val ctType: CTType,

    // 额定参数 [9:20]
    val ratedPrimaryCurrent: Float?,      // 额定一次电流 (A)
    val ratedSecondaryCurrent: Float?,    // 额定二次电流 (A)
    val ratedCompositeError: Int?,        // 额定复合误差 (%)
    val ratedALF: Int?,                   // 额定准确限制系数
    val accuracyClass: AccuracyClass?,    // 准确级
    val ratedFS: Int?,                    // 额定仪表保安系数

    // 测试结果 [21:52]
    val kneePointVoltage: Float?,         // 拐点电压 (V)
    val kneePointCurrent: Float?,         // 拐点电流 (A)
    val compositeError: Float?,           // 复合误差 (%)
    val alf: Float?,                      // 准确限制系数
    val fs: Float?,                       // 仪表保安系数
    val remanenceCoefficient: Float?,     // 剩磁系数 (%)
    val peakInstantaneousError: Float?,   // 峰值瞬时误差 (%)
    val turnRatioError: Float?,           // 匝数比误差 (%)

    // 励磁特性曲线数据 [53:212] (20个点)
    val excitationData: List<ExcitationPoint>,

    // 5%误差数据 [213:612] (50个点)
    val error5Data: List<ErrorPoint>,

    // 10%误差数据 [613:1012] (50个点)
    val error10Data: List<ErrorPoint>,

    // 比值差和相位差数据 [1013:1108]
    val ratioPhaseData: RatioPhaseData?,

    // 负荷数据 [1109:1132]
    val loadData: LoadData?,

    // 绕组数据 [1133:1141]
    val windingResistance: Float?,        // 绕组直流电阻 (mΩ)
    val windingRatio: Float?,             // 绕组变比
    val windingPolarity: Polarity?        // 绕组极性
) : TransformerComprehensiveMeasurementData() {

    /**
     * CT类型枚举
     */
    enum class CTType(val code: Int, val displayName: String) {
        P(0x01, "P"),
        PR(0x02, "PR"),
        PX(0x03, "PX"),
        PXR(0x04, "PXR"),
        TPX(0x05, "TPX"),
        TPY(0x06, "TPY"),
        TPZ(0x07, "TPZ"),
        TPS(0x08, "TPS"),
        M(0x09, "M"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): CTType {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 准确级枚举
     */
    enum class AccuracyClass(val code: Int, val displayName: String) {
        CLASS_0_1(0x01, "0.1级"),
        CLASS_0_2(0x02, "0.2级"),
        CLASS_0_5(0x03, "0.5级"),
        CLASS_1_0(0x04, "1.0级"),
        CLASS_0_2S(0x05, "0.2S级"),
        CLASS_0_5S(0x06, "0.5S级"),
        CLASS_3(0x07, "3级"),
        CLASS_5(0x08, "5级"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): AccuracyClass {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 极性枚举
     */
    enum class Polarity(val code: Int, val displayName: String) {
        SUBTRACTIVE(0x01, "减极性"),
        ADDITIVE(0x02, "加极性"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): Polarity {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 励磁特性点
     */
    data class ExcitationPoint(
        val current: Float,  // 励磁电流 (A)
        val voltage: Float   // 励磁电压 (V)
    )

    /**
     * 误差点
     */
    data class ErrorPoint(
        val multiple: Float,   // 误差倍数
        val impedance: Float   // 误差阻抗 (Ω)
    )

    /**
     * 比值差和相位差数据
     */
    data class RatioPhaseData(
        // 额定负荷下
        val ratedLoad1PercentRatioDiff: Float?,
        val ratedLoad5PercentRatioDiff: Float?,
        val ratedLoad20PercentRatioDiff: Float?,
        val ratedLoad50PercentRatioDiff: Float?,
        val ratedLoad100PercentRatioDiff: Float?,
        val ratedLoad120PercentRatioDiff: Float?,
        val ratedLoad1PercentPhaseDiff: Float?,
        val ratedLoad5PercentPhaseDiff: Float?,
        val ratedLoad20PercentPhaseDiff: Float?,
        val ratedLoad50PercentPhaseDiff: Float?,
        val ratedLoad100PercentPhaseDiff: Float?,
        val ratedLoad120PercentPhaseDiff: Float?,
        // 下限负荷下
        val lowerLoad1PercentRatioDiff: Float?,
        val lowerLoad5PercentRatioDiff: Float?,
        val lowerLoad20PercentRatioDiff: Float?,
        val lowerLoad50PercentRatioDiff: Float?,
        val lowerLoad100PercentRatioDiff: Float?,
        val lowerLoad120PercentRatioDiff: Float?,
        val lowerLoad1PercentPhaseDiff: Float?,
        val lowerLoad5PercentPhaseDiff: Float?,
        val lowerLoad20PercentPhaseDiff: Float?,
        val lowerLoad50PercentPhaseDiff: Float?,
        val lowerLoad100PercentPhaseDiff: Float?,
        val lowerLoad120PercentPhaseDiff: Float?
    )

    /**
     * 负荷数据
     */
    data class LoadData(
        val ratedSecondaryLoadPowerFactorSet: Float?,      // 额定二次负荷功率因数设定值
        val ratedSecondaryLoadSet: Float?,                 // 额定二次负荷设定值 (VA)
        val lowerSecondaryLoadPowerFactorSet: Float?,      // 下限二次负荷功率因数设定值
        val lowerSecondaryLoadSet: Float?,                 // 下限二次负荷设定值 (VA)
        val secondaryLoadPowerFactorMeasured: Float?,      // 二次负荷功率因数测量值
        val secondaryLoadMeasured: Float?                  // 二次负荷测量值 (VA)
    )

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 电流互感器特性测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("CT类型: ${ctType.displayName}")
            ratedPrimaryCurrent?.let { appendLine("额定一次电流: $it A") }
            ratedSecondaryCurrent?.let { appendLine("额定二次电流: $it A") }
            ratedCompositeError?.let { appendLine("额定复合误差: $it %") }
            ratedALF?.let { appendLine("额定ALF: $it") }
            accuracyClass?.let { appendLine("准确级: ${it.displayName}") }
            ratedFS?.let { appendLine("额定FS: $it") }
            appendLine()

            kneePointVoltage?.let { appendLine("拐点电压: $it V") }
            kneePointCurrent?.let { appendLine("拐点电流: $it A") }
            compositeError?.let { appendLine("复合误差: $it %") }
            alf?.let { appendLine("ALF: $it") }
            fs?.let { appendLine("FS: $it") }
            remanenceCoefficient?.let { appendLine("剩磁系数: $it %") }
            peakInstantaneousError?.let { appendLine("峰值瞬时误差: $it %") }
            turnRatioError?.let { appendLine("匝数比误差: $it %") }
            appendLine()

            // 励磁特性曲线数据 - 显示所有点
            if (excitationData.isNotEmpty()) {
                appendLine("励磁特性曲线数据 (${excitationData.size}个点):")
                excitationData.forEachIndexed { index, point ->
                    appendLine("  点${index + 1}: 电流=${point.current} A, 电压=${point.voltage} V")
                }
                appendLine()
            }

            // 5%误差曲线数据 - 显示所有点
            if (error5Data.isNotEmpty()) {
                appendLine("5%误差曲线数据 (${error5Data.size}个点):")
                error5Data.forEachIndexed { index, point ->
                    appendLine("  点${index + 1}: 倍数=${point.multiple}, 阻抗=${point.impedance} Ω")
                }
                appendLine()
            }

            // 10%误差曲线数据 - 显示所有点
            if (error10Data.isNotEmpty()) {
                appendLine("10%误差曲线数据 (${error10Data.size}个点):")
                error10Data.forEachIndexed { index, point ->
                    appendLine("  点${index + 1}: 倍数=${point.multiple}, 阻抗=${point.impedance} Ω")
                }
                appendLine()
            }

            // 比值差和相位差数据 - 显示所有点
            ratioPhaseData?.let { data ->
                appendLine("比值差和相位差数据:")
                appendLine("  额定负荷:")
                data.ratedLoad1PercentRatioDiff?.let { appendLine("    1%比值差: $it %") }
                data.ratedLoad5PercentRatioDiff?.let { appendLine("    5%比值差: $it %") }
                data.ratedLoad20PercentRatioDiff?.let { appendLine("    20%比值差: $it %") }
                data.ratedLoad50PercentRatioDiff?.let { appendLine("    50%比值差: $it %") }
                data.ratedLoad100PercentRatioDiff?.let { appendLine("    100%比值差: $it %") }
                data.ratedLoad120PercentRatioDiff?.let { appendLine("    120%比值差: $it %") }
                data.ratedLoad1PercentPhaseDiff?.let { appendLine("    1%相位差: $it 分") }
                data.ratedLoad5PercentPhaseDiff?.let { appendLine("    5%相位差: $it 分") }
                data.ratedLoad20PercentPhaseDiff?.let { appendLine("    20%相位差: $it 分") }
                data.ratedLoad50PercentPhaseDiff?.let { appendLine("    50%相位差: $it 分") }
                data.ratedLoad100PercentPhaseDiff?.let { appendLine("    100%相位差: $it 分") }
                data.ratedLoad120PercentPhaseDiff?.let { appendLine("    120%相位差: $it 分") }
                appendLine("  下限负荷:")
                data.lowerLoad1PercentRatioDiff?.let { appendLine("    1%比值差: $it %") }
                data.lowerLoad5PercentRatioDiff?.let { appendLine("    5%比值差: $it %") }
                data.lowerLoad20PercentRatioDiff?.let { appendLine("    20%比值差: $it %") }
                data.lowerLoad50PercentRatioDiff?.let { appendLine("    50%比值差: $it %") }
                data.lowerLoad100PercentRatioDiff?.let { appendLine("    100%比值差: $it %") }
                data.lowerLoad120PercentRatioDiff?.let { appendLine("    120%比值差: $it %") }
                data.lowerLoad1PercentPhaseDiff?.let { appendLine("    1%相位差: $it 分") }
                data.lowerLoad5PercentPhaseDiff?.let { appendLine("    5%相位差: $it 分") }
                data.lowerLoad20PercentPhaseDiff?.let { appendLine("    20%相位差: $it 分") }
                data.lowerLoad50PercentPhaseDiff?.let { appendLine("    50%相位差: $it 分") }
                data.lowerLoad100PercentPhaseDiff?.let { appendLine("    100%相位差: $it 分") }
                data.lowerLoad120PercentPhaseDiff?.let { appendLine("    120%相位差: $it 分") }
                appendLine()
            }

            // 负荷数据
            loadData?.let { data ->
                appendLine("负荷数据:")
                data.ratedSecondaryLoadPowerFactorSet?.let { appendLine("  额定二次负荷功率因数设定: $it") }
                data.ratedSecondaryLoadSet?.let { appendLine("  额定二次负荷设定: $it VA") }
                data.lowerSecondaryLoadPowerFactorSet?.let { appendLine("  下限二次负荷功率因数设定: $it") }
                data.lowerSecondaryLoadSet?.let { appendLine("  下限二次负荷设定: $it VA") }
                data.secondaryLoadPowerFactorMeasured?.let { appendLine("  二次负荷功率因数测量: $it") }
                data.secondaryLoadMeasured?.let { appendLine("  二次负荷测量: $it VA") }
                appendLine()
            }

            // 绕组数据
            windingResistance?.let { appendLine("绕组直流电阻: $it mΩ") }
            windingRatio?.let { appendLine("绕组变比: $it") }
            windingPolarity?.let { appendLine("绕组极性: ${it.displayName}") }
        }
    }

    // 使用基类默认实现，显示formatDisplay()的结果
    // 电流互感器特性测试仪数据结构复杂，包含多条曲线数据和比值差相位差数据
    // 详细的字段级原始数据实现可根据需要后续添加
}



/**
 * 电压互感器特性测试数据
 * 根据表D.1定义
 */
data class VoltageTransformerMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.VOLTAGE_TRANSFORMER_EXCITATION_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间 [0:6]
    override val testTime: LocalDateTime?,

    // 额定参数 [8:15]
    val ratedPrimaryVoltage: Float?,      // 额定一次电压 (kV)
    val ratedSecondaryVoltage: Float?,    // 额定二次电压 (V)

    // 励磁特性曲线数据 [16:95] (10个点)
    val excitationData: List<ExcitationPoint>,

    // 比值差和相位差数据 [96:159]
    val ratioPhaseData: RatioPhaseData?,

    // 测量频率 [160:163]
    val measurementFrequency: Float?,     // 测量频率 (Hz)

    // 负荷数据 [164:187]
    val loadData: LoadData?,

    // 绕组数据 [188:196]
    val windingResistance: Float?,        // 绕组直流电阻 (mΩ)
    val windingRatio: Float?,             // 绕组变比
    val windingPolarity: Polarity?        // 绕组极性
) : TransformerComprehensiveMeasurementData() {

    /**
     * 极性枚举
     */
    enum class Polarity(val code: Int, val displayName: String) {
        SUBTRACTIVE(0x01, "减极性"),
        ADDITIVE(0x02, "加极性"),
        UNKNOWN(0xFF, "未知");

        companion object {
            fun fromCode(code: Int): Polarity {
                return values().find { it.code == code } ?: UNKNOWN
            }
        }
    }

    /**
     * 励磁特性点
     */
    data class ExcitationPoint(
        val voltage: Float,  // 励磁电压 (V)
        val current: Float   // 励磁电流 (A)
    )

    /**
     * 比值差和相位差数据
     */
    data class RatioPhaseData(
        // 额定负荷下
        val ratedLoad80PercentRatioDiff: Float?,
        val ratedLoad100PercentRatioDiff: Float?,
        val ratedLoad110PercentRatioDiff: Float?,
        val ratedLoad115PercentRatioDiff: Float?,
        val ratedLoad80PercentPhaseDiff: Float?,
        val ratedLoad100PercentPhaseDiff: Float?,
        val ratedLoad110PercentPhaseDiff: Float?,
        val ratedLoad115PercentPhaseDiff: Float?,
        // 下限负荷下
        val lowerLoad80PercentRatioDiff: Float?,
        val lowerLoad100PercentRatioDiff: Float?,
        val lowerLoad110PercentRatioDiff: Float?,
        val lowerLoad115PercentRatioDiff: Float?,
        val lowerLoad80PercentPhaseDiff: Float?,
        val lowerLoad100PercentPhaseDiff: Float?,
        val lowerLoad110PercentPhaseDiff: Float?,
        val lowerLoad115PercentPhaseDiff: Float?
    )

    /**
     * 负荷数据
     */
    data class LoadData(
        val ratedSecondaryLoadSet: Float?,                 // 额定二次负荷设定值 (VA)
        val ratedSecondaryLoadPowerFactorSet: Float?,      // 额定二次负荷功率因数设定值
        val lowerSecondaryLoadSet: Float?,                 // 下限二次负荷设定值 (VA)
        val lowerSecondaryLoadPowerFactorSet: Float?,      // 下限二次负荷功率因数设定值
        val secondaryLoadMeasured: Float?,                 // 二次负荷测量值 (VA)
        val secondaryLoadPowerFactorMeasured: Float?       // 二次负荷功率因数测量值
    )

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 电压互感器特性测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            ratedPrimaryVoltage?.let { appendLine("额定一次电压: $it kV") }
            ratedSecondaryVoltage?.let { appendLine("额定二次电压: $it V") }
            measurementFrequency?.let { appendLine("测量频率: $it Hz") }
            appendLine()

            // 励磁特性曲线数据 - 显示所有点
            if (excitationData.isNotEmpty()) {
                appendLine("励磁特性曲线数据 (${excitationData.size}个点):")
                excitationData.forEachIndexed { index, point ->
                    appendLine("  点${index + 1}: 电压=${point.voltage} V, 电流=${point.current} mA")
                }
                appendLine()
            }

            // 比值差和相位差数据 - 显示所有点
            ratioPhaseData?.let { data ->
                appendLine("比值差和相位差数据:")
                appendLine("  额定负荷:")
                data.ratedLoad80PercentRatioDiff?.let { appendLine("    80%比值差: $it %") }
                data.ratedLoad100PercentRatioDiff?.let { appendLine("    100%比值差: $it %") }
                data.ratedLoad110PercentRatioDiff?.let { appendLine("    110%比值差: $it %") }
                data.ratedLoad115PercentRatioDiff?.let { appendLine("    115%比值差: $it %") }
                data.ratedLoad80PercentPhaseDiff?.let { appendLine("    80%相位差: $it 分") }
                data.ratedLoad100PercentPhaseDiff?.let { appendLine("    100%相位差: $it 分") }
                data.ratedLoad110PercentPhaseDiff?.let { appendLine("    110%相位差: $it 分") }
                data.ratedLoad115PercentPhaseDiff?.let { appendLine("    115%相位差: $it 分") }
                appendLine("  下限负荷:")
                data.lowerLoad80PercentRatioDiff?.let { appendLine("    80%比值差: $it %") }
                data.lowerLoad100PercentRatioDiff?.let { appendLine("    100%比值差: $it %") }
                data.lowerLoad110PercentRatioDiff?.let { appendLine("    110%比值差: $it %") }
                data.lowerLoad115PercentRatioDiff?.let { appendLine("    115%比值差: $it %") }
                data.lowerLoad80PercentPhaseDiff?.let { appendLine("    80%相位差: $it 分") }
                data.lowerLoad100PercentPhaseDiff?.let { appendLine("    100%相位差: $it 分") }
                data.lowerLoad110PercentPhaseDiff?.let { appendLine("    110%相位差: $it 分") }
                data.lowerLoad115PercentPhaseDiff?.let { appendLine("    115%相位差: $it 分") }
                appendLine()
            }

            // 负荷数据
            loadData?.let { data ->
                appendLine("负荷数据:")
                data.ratedSecondaryLoadSet?.let { appendLine("  额定二次负荷设定: $it VA") }
                data.ratedSecondaryLoadPowerFactorSet?.let { appendLine("  额定二次负荷功率因数设定: $it") }
                data.lowerSecondaryLoadSet?.let { appendLine("  下限二次负荷设定: $it VA") }
                data.lowerSecondaryLoadPowerFactorSet?.let { appendLine("  下限二次负荷功率因数设定: $it") }
                data.secondaryLoadMeasured?.let { appendLine("  二次负荷测量: $it VA") }
                data.secondaryLoadPowerFactorMeasured?.let { appendLine("  二次负荷功率因数测量: $it") }
                appendLine()
            }

            // 绕组数据
            windingResistance?.let { appendLine("绕组直流电阻: $it mΩ") }
            windingRatio?.let { appendLine("绕组变比: $it") }
            windingPolarity?.let { appendLine("绕组极性: ${it.displayName}") }
        }
    }

    // 使用基类默认实现，显示formatDisplay()的结果
    // 电压互感器励磁特性测试仪数据结构复杂，包含励磁特性曲线和比值差相位差数据
    // 详细的字段级原始数据实现可根据需要后续添加
}


/**
 * 互感器综合特性测试仪解析器
 * 根据表D.1实现
 * 支持两种报文类型：
 * - 0x01：电流互感器特性测试数据
 * - 0x02：电压互感器特性测试数据
 */
class TransformerComprehensiveTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("TransformerComprehensiveTesterParser: 开始解析，数据长度=${data.size}")

            if (data.size < 8) {
                println("TransformerComprehensiveTesterParser: 数据长度不足")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("TransformerComprehensiveTesterParser: 测试时间=$testTime")

            // [7:7] 测试设备 1字节
            val deviceType = buffer.get().toInt() and 0xFF
            println("TransformerComprehensiveTesterParser: 测试设备类型=0x${deviceType.toString(16)}")

            return when (deviceType) {
                0x01 -> parseCurrentTransformerData(buffer, testTime, data)
                0x02 -> parseVoltageTransformerData(buffer, testTime, data)
                else -> {
                    println("TransformerComprehensiveTesterParser: 未知的测试设备类型")
                    null
                }
            }

        } catch (e: Exception) {
            println("TransformerComprehensiveTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析电流互感器特性测试数据
     */
    private fun parseCurrentTransformerData(
        buffer: ByteBuffer,
        testTime: LocalDateTime?,
        data: ByteArray
    ): CurrentTransformerMeasurementData? {
        try {
            println("TransformerComprehensiveTesterParser: 解析电流互感器数据")

            // [8:8] CT类型
            val ctTypeCode = buffer.get().toInt() and 0xFF
            val ctType = CurrentTransformerMeasurementData.CTType.fromCode(ctTypeCode)
            println("TransformerComprehensiveTesterParser: CT类型=0x${ctTypeCode.toString(16)}, ${ctType.displayName}")

            // [9:12] 额定一次电流
            val ratedPrimaryCurrent = buffer.float.takeIf { it.isValidFloat() }

            // [13:16] 额定二次电流
            val ratedSecondaryCurrent = buffer.float.takeIf { it.isValidFloat() }

            // [17:17] 额定复合误差
            val ratedCompositeError = (buffer.get().toInt() and 0xFF).takeIf { it != 0xFF }

            // [18:18] 额定ALF
            val ratedALF = (buffer.get().toInt() and 0xFF).takeIf { it != 0xFF }

            // [19:19] 准确级
            val accuracyClassCode = buffer.get().toInt() and 0xFF
            val accuracyClass = CurrentTransformerMeasurementData.AccuracyClass.fromCode(accuracyClassCode)

            // [20:20] 额定FS
            val ratedFS = (buffer.get().toInt() and 0xFF).takeIf { it != 0xFF }

            // [21:24] 拐点电压
            val kneePointVoltage = buffer.float.takeIf { it.isValidFloat() }

            // [25:28] 拐点电流
            val kneePointCurrent = buffer.float.takeIf { it.isValidFloat() }

            // [29:32] 复合误差
            val compositeError = buffer.float.takeIf { it.isValidFloat() }

            // [33:36] ALF
            val alf = buffer.float.takeIf { it.isValidFloat() }

            // [37:40] FS
            val fs = buffer.float.takeIf { it.isValidFloat() }

            // [41:44] 剩磁系数
            val remanenceCoefficient = buffer.float.takeIf { it.isValidFloat() }

            // [45:48] 峰值瞬时误差
            val peakInstantaneousError = buffer.float.takeIf { it.isValidFloat() }

            // [49:52] 匝数比误差
            val turnRatioError = buffer.float.takeIf { it.isValidFloat() }

            // [53:212] 励磁特性曲线数据 (20个点，每个点8字节)
            val excitationData = mutableListOf<CurrentTransformerMeasurementData.ExcitationPoint>()
            for (i in 1..20) {
                if (buffer.position() + 8 > data.size) break
                val current = buffer.float
                val voltage = buffer.float
                if (current.isValidFloat() && voltage.isValidFloat()) {
                    excitationData.add(
                        CurrentTransformerMeasurementData.ExcitationPoint(current, voltage)
                    )
                }
            }
            println("TransformerComprehensiveTesterParser: 励磁特性点数=${excitationData.size}")

            // [213:612] 5%误差数据 (50个点，每个点8字节)
            val error5Data = mutableListOf<CurrentTransformerMeasurementData.ErrorPoint>()
            for (i in 1..50) {
                if (buffer.position() + 8 > data.size) break
                val multiple = buffer.float
                val impedance = buffer.float
                if (multiple.isValidFloat() && impedance.isValidFloat()) {
                    error5Data.add(
                        CurrentTransformerMeasurementData.ErrorPoint(multiple, impedance)
                    )
                }
            }
            println("TransformerComprehensiveTesterParser: 5%误差点数=${error5Data.size}")

            // [613:1012] 10%误差数据 (50个点，每个点8字节)
            val error10Data = mutableListOf<CurrentTransformerMeasurementData.ErrorPoint>()
            for (i in 1..50) {
                if (buffer.position() + 8 > data.size) break
                val multiple = buffer.float
                val impedance = buffer.float
                if (multiple.isValidFloat() && impedance.isValidFloat()) {
                    error10Data.add(
                        CurrentTransformerMeasurementData.ErrorPoint(multiple, impedance)
                    )
                }
            }
            println("TransformerComprehensiveTesterParser: 10%误差点数=${error10Data.size}")

            // [1013:1108] 比值差和相位差数据
            val ratioPhaseData = if (buffer.position() + 96 <= data.size) {
                CurrentTransformerMeasurementData.RatioPhaseData(
                    ratedLoad1PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad5PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad20PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad50PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad100PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad120PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad1PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad5PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad20PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad50PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad100PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad120PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad1PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad5PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad20PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad50PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad100PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad120PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad1PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad5PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad20PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad50PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad100PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad120PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() }
                )
            } else null

            // [1109:1132] 负荷数据
            val loadData = if (buffer.position() + 24 <= data.size) {
                CurrentTransformerMeasurementData.LoadData(
                    ratedSecondaryLoadPowerFactorSet = buffer.float.takeIf { it.isValidFloat() },
                    ratedSecondaryLoadSet = buffer.float.takeIf { it.isValidFloat() },
                    lowerSecondaryLoadPowerFactorSet = buffer.float.takeIf { it.isValidFloat() },
                    lowerSecondaryLoadSet = buffer.float.takeIf { it.isValidFloat() },
                    secondaryLoadPowerFactorMeasured = buffer.float.takeIf { it.isValidFloat() },
                    secondaryLoadMeasured = buffer.float.takeIf { it.isValidFloat() }
                )
            } else null

            // [1133:1136] 绕组直流电阻
            val windingResistance = if (buffer.position() + 4 <= data.size) {
                buffer.float.takeIf { it.isValidFloat() }
            } else null

            // [1137:1140] 绕组变比
            val windingRatio = if (buffer.position() + 4 <= data.size) {
                buffer.float.takeIf { it.isValidFloat() }
            } else null

            // [1141:1141] 绕组极性
            val windingPolarity = if (buffer.position() + 1 <= data.size) {
                val polarityCode = buffer.get().toInt() and 0xFF
                CurrentTransformerMeasurementData.Polarity.fromCode(polarityCode)
            } else null

            return CurrentTransformerMeasurementData(
                testTime = testTime,
                ctType = ctType,
                ratedPrimaryCurrent = ratedPrimaryCurrent,
                ratedSecondaryCurrent = ratedSecondaryCurrent,
                ratedCompositeError = ratedCompositeError,
                ratedALF = ratedALF,
                accuracyClass = accuracyClass,
                ratedFS = ratedFS,
                kneePointVoltage = kneePointVoltage,
                kneePointCurrent = kneePointCurrent,
                compositeError = compositeError,
                alf = alf,
                fs = fs,
                remanenceCoefficient = remanenceCoefficient,
                peakInstantaneousError = peakInstantaneousError,
                turnRatioError = turnRatioError,
                excitationData = excitationData,
                error5Data = error5Data,
                error10Data = error10Data,
                ratioPhaseData = ratioPhaseData,
                loadData = loadData,
                windingResistance = windingResistance,
                windingRatio = windingRatio,
                windingPolarity = windingPolarity
            )

        } catch (e: Exception) {
            println("TransformerComprehensiveTesterParser: 解析电流互感器数据失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析电压互感器特性测试数据
     */
    private fun parseVoltageTransformerData(
        buffer: ByteBuffer,
        testTime: LocalDateTime?,
        data: ByteArray
    ): VoltageTransformerMeasurementData? {
        try {
            println("TransformerComprehensiveTesterParser: 解析电压互感器数据")

            // [8:11] 额定一次电压
            val ratedPrimaryVoltage = buffer.float.takeIf { it.isValidFloat() }

            // [12:15] 额定二次电压
            val ratedSecondaryVoltage = buffer.float.takeIf { it.isValidFloat() }

            // [16:95] 励磁特性曲线数据 (10个点，每个点8字节)
            val excitationData = mutableListOf<VoltageTransformerMeasurementData.ExcitationPoint>()
            for (i in 1..10) {
                if (buffer.position() + 8 > data.size) break
                val voltage = buffer.float
                val current = buffer.float
                if (voltage.isValidFloat() && current.isValidFloat()) {
                    excitationData.add(
                        VoltageTransformerMeasurementData.ExcitationPoint(voltage, current)
                    )
                }
            }
            println("TransformerComprehensiveTesterParser: 励磁特性点数=${excitationData.size}")

            // [96:159] 比值差和相位差数据
            val ratioPhaseData = if (buffer.position() + 64 <= data.size) {
                VoltageTransformerMeasurementData.RatioPhaseData(
                    ratedLoad80PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad100PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad110PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad115PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad80PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad100PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad110PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    ratedLoad115PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad80PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad100PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad110PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad115PercentRatioDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad80PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad100PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad110PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() },
                    lowerLoad115PercentPhaseDiff = buffer.float.takeIf { it.isValidFloat() }
                )
            } else null

            // [160:163] 测量频率
            val measurementFrequency = if (buffer.position() + 4 <= data.size) {
                buffer.float.takeIf { it.isValidFloat() }
            } else null

            // [164:187] 负荷数据
            val loadData = if (buffer.position() + 24 <= data.size) {
                VoltageTransformerMeasurementData.LoadData(
                    ratedSecondaryLoadSet = buffer.float.takeIf { it.isValidFloat() },
                    ratedSecondaryLoadPowerFactorSet = buffer.float.takeIf { it.isValidFloat() },
                    lowerSecondaryLoadSet = buffer.float.takeIf { it.isValidFloat() },
                    lowerSecondaryLoadPowerFactorSet = buffer.float.takeIf { it.isValidFloat() },
                    secondaryLoadMeasured = buffer.float.takeIf { it.isValidFloat() },
                    secondaryLoadPowerFactorMeasured = buffer.float.takeIf { it.isValidFloat() }
                )
            } else null

            // [188:191] 绕组直流电阻
            val windingResistance = if (buffer.position() + 4 <= data.size) {
                buffer.float.takeIf { it.isValidFloat() }
            } else null

            // [192:195] 绕组变比
            val windingRatio = if (buffer.position() + 4 <= data.size) {
                buffer.float.takeIf { it.isValidFloat() }
            } else null

            // [196:196] 绕组极性
            val windingPolarity = if (buffer.position() + 1 <= data.size) {
                val polarityCode = buffer.get().toInt() and 0xFF
                VoltageTransformerMeasurementData.Polarity.fromCode(polarityCode)
            } else null

            return VoltageTransformerMeasurementData(
                testTime = testTime,
                ratedPrimaryVoltage = ratedPrimaryVoltage,
                ratedSecondaryVoltage = ratedSecondaryVoltage,
                excitationData = excitationData,
                ratioPhaseData = ratioPhaseData,
                measurementFrequency = measurementFrequency,
                loadData = loadData,
                windingResistance = windingResistance,
                windingRatio = windingRatio,
                windingPolarity = windingPolarity
            )

        } catch (e: Exception) {
            println("TransformerComprehensiveTesterParser: 解析电压互感器数据失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 检查Float是否为有效数据
     */
    private fun Float.isValidFloat(): Boolean {
        return !this.isNaN() && !this.isInfinite()
    }
}

/**
 * 接地导通电阻测试仪测量数据
 * 根据表D.13定义
 */
data class GroundingContinuityResistanceMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.GROUNDING_CONTINUITY_RESISTANCE_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 电流值和单位
    val current: Float,
    val currentUnit: CurrentUnit,

    // 电阻值和单位
    val resistance: Float,
    val resistanceUnit: ResistanceUnit,

    // 测量位置描述
    val measurementLocation: String?
) : MeasurementData() {

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 接地导通电阻测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("电流: ${formatFloatValue(current)} ${UniversalUnitMapper.getSymbol(currentUnit.code)}")
            appendLine("电阻: ${formatFloatValue(resistance)} ${UniversalUnitMapper.getSymbol(resistanceUnit.code)}")
            measurementLocation?.let { appendLine("测量位置: $it") }
        }
    }

    override fun formatDisplayWithRawData(rawData: ByteArray): String {
        return buildString {
            appendLine("=== 接地导通电阻测试数据 ===")

            // 测试时间 [0:6] 7字节
            testTime?.let {
                appendLine("测试时间: $it")
                if (rawData.size >= 7) {
                    appendLine("  原始数据: ${rawData.sliceArray(0..6).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 电流 [7:10] 4字节
            appendLine("电流: ${formatFloatValue(current)} ${UniversalUnitMapper.getSymbol(currentUnit.code)}")
            if (rawData.size >= 11) {
                appendLine("  原始数据: ${rawData.sliceArray(7..10).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电流单位 [11:11] 1字节
            appendLine("电流单位: ${UniversalUnitMapper.getSymbol(currentUnit.code)}")
            if (rawData.size >= 12) {
                appendLine("  原始数据: ${rawData.sliceArray(11..11).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电阻 [12:15] 4字节
            appendLine("电阻: ${formatFloatValue(resistance)} ${UniversalUnitMapper.getSymbol(resistanceUnit.code)}")
            if (rawData.size >= 16) {
                appendLine("  原始数据: ${rawData.sliceArray(12..15).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电阻单位 [16:16] 1字节
            appendLine("电阻单位: ${UniversalUnitMapper.getSymbol(resistanceUnit.code)}")
            if (rawData.size >= 17) {
                appendLine("  原始数据: ${rawData.sliceArray(16..16).joinToString(" ") { "%02X".format(it) }}")
            }

            // 测量位置 [17:...] 可变长度字符串
            measurementLocation?.let {
                appendLine("测量位置: $it")
                if (rawData.size > 17) {
                    val locationBytes = rawData.sliceArray(17 until rawData.size)
                    appendLine("  原始数据: ${locationBytes.joinToString(" ") { "%02X".format(it) }}")
                }
            }
        }
    }
}

/**
 * 接地导通电阻测试仪解析器
 * 根据表D.13实现
 */
class GroundingContinuityResistanceTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("GroundingContinuityResistanceTesterParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：
            // 7字节时间 + 4字节电流 + 1字节电流单位 + 4字节电阻 + 1字节电阻单位 = 17字节
            if (data.size < 17) {
                println("GroundingContinuityResistanceTesterParser: 数据长度不足，需要至少17字节")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("GroundingContinuityResistanceTesterParser: 测试时间=$testTime")

            // [7:10] 电流 4字节 float
            val current = buffer.float
            println("GroundingContinuityResistanceTesterParser: 电流=$current")

            // [11:11] 电流单位 1字节
            val currentUnitCode = buffer.get().toInt() and 0xFF
            val currentUnit = CurrentUnit.fromCode(currentUnitCode)
            println("GroundingContinuityResistanceTesterParser: 电流单位代码=0x${currentUnitCode.toString(16)}, 单位=$currentUnit")

            // [12:15] 电阻 4字节 float
            val resistance = buffer.float
            println("GroundingContinuityResistanceTesterParser: 电阻=$resistance")

            // [16:16] 电阻单位 1字节
            val resistanceUnitCode = buffer.get().toInt() and 0xFF
            val resistanceUnit = ResistanceUnit.fromCode(resistanceUnitCode)
            println("GroundingContinuityResistanceTesterParser: 电阻单位代码=0x${resistanceUnitCode.toString(16)}, 单位=$resistanceUnit")

            // [17:36] 测量位置 20字节 char（可选）
            val measurementLocation = if (data.size >= 37) {
                buffer.position(17)
                val locationBytes = ByteArray(20)
                buffer.get(locationBytes)
                // 转换为字符串，去除填充字符
                val locationStr = String(locationBytes, Charsets.UTF_8).trim('\u0000', ' ')
                if (locationStr.isEmpty()) null else locationStr
            } else {
                null
            }
            println("GroundingContinuityResistanceTesterParser: 测量位置=$measurementLocation")

            // 验证数据有效性
            if (current.isNaN() || current.isInfinite() ||
                resistance.isNaN() || resistance.isInfinite()) {
                println("GroundingContinuityResistanceTesterParser: 数据无效（NaN或Infinite）")
                return null
            }

            println("GroundingContinuityResistanceTesterParser: 解析成功")
            return GroundingContinuityResistanceMeasurementData(
                instrumentType = InstrumentType.GROUNDING_CONTINUITY_RESISTANCE_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                current = current,
                currentUnit = currentUnit,
                resistance = resistance,
                resistanceUnit = resistanceUnit,
                measurementLocation = measurementLocation
            )

        } catch (e: Exception) {
            println("GroundingContinuityResistanceTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 地网电阻测试仪测量数据
 * 根据表D.14定义
 */
data class GroundGridResistanceMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.GROUND_GRID_RESISTANCE_TESTER,
    override val timestamp: Long = System.currentTimeMillis(),

    // 测试时间
    val testTime: LocalDateTime?,

    // 电压值和单位
    val voltage: Float,
    val voltageUnit: VoltageUnit,

    // 频率（单位：Hz）
    val frequency: Float,

    // 电流值和单位
    val currentI0: Float,        // 正向电流值
    val currentI1: Float?,       // 反向电流值（可选）
    val currentI2: Float?,       // 干扰电流值（可选）
    val currentUnit: CurrentUnit,

    // 电阻值和单位
    val resistance: Float,
    val resistanceUnit: ResistanceUnit,

    // 电抗值和单位
    val reactance: Float,
    val reactanceUnit: ResistanceUnit,

    // 阻抗值和单位
    val impedance: Float,
    val impedanceUnit: ResistanceUnit
) : MeasurementData() {

    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 地网电阻测试数据 ===")
            testTime?.let { appendLine("测试时间: $it") }
            appendLine("电压: $voltage ${UniversalUnitMapper.getSymbol(voltageUnit.code)}")
            appendLine("频率: $frequency Hz")
            appendLine("正向电流I0: $currentI0 ${UniversalUnitMapper.getSymbol(currentUnit.code)}")
            currentI1?.let { appendLine("反向电流I1: $it ${UniversalUnitMapper.getSymbol(currentUnit.code)}") }
            currentI2?.let { appendLine("干扰电流I2: $it ${UniversalUnitMapper.getSymbol(currentUnit.code)}") }
            appendLine("电阻: ${formatFloatValue(resistance)} ${UniversalUnitMapper.getSymbol(resistanceUnit.code)}")
            appendLine("电抗: ${formatFloatValue(reactance)} ${UniversalUnitMapper.getSymbol(reactanceUnit.code)}")
            appendLine("阻抗: $impedance ${UniversalUnitMapper.getSymbol(impedanceUnit.code)}")
        }
    }

    override fun formatDisplayWithRawData(rawData: ByteArray): String {
        return buildString {
            appendLine("=== 地网电阻测试数据 ===")

            // 测试时间 [0:6] 7字节
            testTime?.let {
                appendLine("测试时间: $it")
                if (rawData.size >= 7) {
                    appendLine("  原始数据: ${rawData.sliceArray(0..6).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 电压 [7:10] 4字节
            appendLine("电压: $voltage ${UniversalUnitMapper.getSymbol(voltageUnit.code)}")
            if (rawData.size >= 11) {
                appendLine("  原始数据: ${rawData.sliceArray(7..10).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电压单位 [11:11] 1字节
            appendLine("电压单位: ${UniversalUnitMapper.getSymbol(voltageUnit.code)}")
            if (rawData.size >= 12) {
                appendLine("  原始数据: ${rawData.sliceArray(11..11).joinToString(" ") { "%02X".format(it) }}")
            }

            // 频率 [12:15] 4字节
            appendLine("频率: $frequency Hz")
            if (rawData.size >= 16) {
                appendLine("  原始数据: ${rawData.sliceArray(12..15).joinToString(" ") { "%02X".format(it) }}")
            }

            // 正向电流I0 [16:19] 4字节
            appendLine("正向电流I0: $currentI0 ${UniversalUnitMapper.getSymbol(currentUnit.code)}")
            if (rawData.size >= 20) {
                appendLine("  原始数据: ${rawData.sliceArray(16..19).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电流单位 [20:20] 1字节
            appendLine("电流单位: ${UniversalUnitMapper.getSymbol(currentUnit.code)}")
            if (rawData.size >= 21) {
                appendLine("  原始数据: ${rawData.sliceArray(20..20).joinToString(" ") { "%02X".format(it) }}")
            }

            // 反向电流I1 [21:24] 4字节（可选）
            currentI1?.let {
                appendLine("反向电流I1: $it ${UniversalUnitMapper.getSymbol(currentUnit.code)}")
                if (rawData.size >= 25) {
                    appendLine("  原始数据: ${rawData.sliceArray(21..24).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 干扰电流I2 [25:28] 4字节（可选）
            currentI2?.let {
                appendLine("干扰电流I2: $it ${UniversalUnitMapper.getSymbol(currentUnit.code)}")
                if (rawData.size >= 29) {
                    appendLine("  原始数据: ${rawData.sliceArray(25..28).joinToString(" ") { "%02X".format(it) }}")
                }
            }

            // 电阻 [29:32] 4字节
            appendLine("电阻: ${formatFloatValue(resistance)} ${UniversalUnitMapper.getSymbol(resistanceUnit.code)}")
            if (rawData.size >= 33) {
                appendLine("  原始数据: ${rawData.sliceArray(29..32).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电阻单位 [33:33] 1字节
            appendLine("电阻单位: ${UniversalUnitMapper.getSymbol(resistanceUnit.code)}")
            if (rawData.size >= 34) {
                appendLine("  原始数据: ${rawData.sliceArray(33..33).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电抗 [34:37] 4字节
            appendLine("电抗: ${formatFloatValue(reactance)} ${UniversalUnitMapper.getSymbol(reactanceUnit.code)}")
            if (rawData.size >= 38) {
                appendLine("  原始数据: ${rawData.sliceArray(34..37).joinToString(" ") { "%02X".format(it) }}")
            }

            // 电抗单位 [38:38] 1字节
            appendLine("电抗单位: ${UniversalUnitMapper.getSymbol(reactanceUnit.code)}")
            if (rawData.size >= 39) {
                appendLine("  原始数据: ${rawData.sliceArray(38..38).joinToString(" ") { "%02X".format(it) }}")
            }

            // 阻抗 [39:42] 4字节
            appendLine("阻抗: $impedance ${UniversalUnitMapper.getSymbol(impedanceUnit.code)}")
            if (rawData.size >= 43) {
                appendLine("  原始数据: ${rawData.sliceArray(39..42).joinToString(" ") { "%02X".format(it) }}")
            }

            // 阻抗单位 [43:43] 1字节
            appendLine("阻抗单位: ${UniversalUnitMapper.getSymbol(impedanceUnit.code)}")
            if (rawData.size >= 44) {
                appendLine("  原始数据: ${rawData.sliceArray(43..43).joinToString(" ") { "%02X".format(it) }}")
            }
        }
    }
}

/**
 * 地网电阻测试仪解析器
 * 根据表D.14实现
 */
class GroundGridResistanceTesterParser : MeasurementDataParser {

    override fun parse(message: ProtocolMessage): MeasurementData? {
        try {
            val data = message.data
            println("GroundGridResistanceTesterParser: 开始解析，数据长度=${data.size}")

            // 最小数据长度检查：
            // 7字节时间 + 4字节电压 + 1字节电压单位 + 4字节频率 + 4字节I0 + 1字节电流单位 + 4字节电阻 + 1字节电阻单位 + 4字节电抗 + 1字节电抗单位 + 4字节阻抗 + 1字节阻抗单位 = 36字节
            // 如果包含I1和I2，则需要 36 + 4 + 4 = 44字节
            if (data.size < 36) {
                println("GroundGridResistanceTesterParser: 数据长度不足，需要至少36字节")
                return null
            }

            val buffer = ByteBuffer.wrap(data)
            buffer.order(ByteOrder.LITTLE_ENDIAN)

            // [0:6] 测试时间 7字节
            val testTime = parseTestTime(buffer)
            println("GroundGridResistanceTesterParser: 测试时间=$testTime")

            // [7:10] 电压 4字节 float
            val voltage = buffer.float
            println("GroundGridResistanceTesterParser: 电压=$voltage")

            // [11:11] 电压单位 1字节
            val voltageUnitCode = buffer.get().toInt() and 0xFF
            val voltageUnit = VoltageUnit.fromCode(voltageUnitCode)
            println("GroundGridResistanceTesterParser: 电压单位代码=0x${voltageUnitCode.toString(16)}, 单位=$voltageUnit")

            // [12:15] 频率 4字节 float
            val frequency = buffer.float
            println("GroundGridResistanceTesterParser: 频率=$frequency Hz")

            // [16:19] 正向电流I0 4字节 float
            val currentI0 = buffer.float
            println("GroundGridResistanceTesterParser: 正向电流I0=$currentI0")

            // [20:23] 反向电流I1 4字节 float（可选）
            val currentI1 = if (data.size >= 24) {
                val i1 = buffer.float
                if (isValidFloat(i1)) i1 else null
            } else {
                null
            }
            println("GroundGridResistanceTesterParser: 反向电流I1=$currentI1")

            // [24:27] 干扰电流I2 4字节 float（可选）
            val currentI2 = if (data.size >= 28) {
                val i2 = buffer.float
                if (isValidFloat(i2)) i2 else null
            } else {
                null
            }
            println("GroundGridResistanceTesterParser: 干扰电流I2=$currentI2")

            // [28:28] 电流单位 1字节
            val currentUnitCode = buffer.get().toInt() and 0xFF
            val currentUnit = CurrentUnit.fromCode(currentUnitCode)
            println("GroundGridResistanceTesterParser: 电流单位代码=0x${currentUnitCode.toString(16)}, 单位=$currentUnit")

            // [29:32] 电阻 4字节 float
            val resistance = buffer.float
            println("GroundGridResistanceTesterParser: 电阻=$resistance")

            // [33:33] 电阻单位 1字节
            val resistanceUnitCode = buffer.get().toInt() and 0xFF
            val resistanceUnit = ResistanceUnit.fromCode(resistanceUnitCode)
            println("GroundGridResistanceTesterParser: 电阻单位代码=0x${resistanceUnitCode.toString(16)}, 单位=$resistanceUnit")

            // [34:37] 电抗 4字节 float
            val reactance = buffer.float
            println("GroundGridResistanceTesterParser: 电抗=$reactance")

            // [38:38] 电抗单位 1字节
            val reactanceUnitCode = buffer.get().toInt() and 0xFF
            val reactanceUnit = ResistanceUnit.fromCode(reactanceUnitCode)
            println("GroundGridResistanceTesterParser: 电抗单位代码=0x${reactanceUnitCode.toString(16)}, 单位=$reactanceUnit")

            // [39:42] 阻抗 4字节 float
            val impedance = buffer.float
            println("GroundGridResistanceTesterParser: 阻抗=$impedance")

            // [43:43] 阻抗单位 1字节
            val impedanceUnitCode = buffer.get().toInt() and 0xFF
            val impedanceUnit = ResistanceUnit.fromCode(impedanceUnitCode)
            println("GroundGridResistanceTesterParser: 阻抗单位代码=0x${impedanceUnitCode.toString(16)}, 单位=$impedanceUnit")

            // 验证数据有效性
            if (voltage.isNaN() || voltage.isInfinite() ||
                frequency.isNaN() || frequency.isInfinite() ||
                currentI0.isNaN() || currentI0.isInfinite() ||
                resistance.isNaN() || resistance.isInfinite() ||
                reactance.isNaN() || reactance.isInfinite() ||
                impedance.isNaN() || impedance.isInfinite()) {
                println("GroundGridResistanceTesterParser: 数据无效（NaN或Infinite）")
                return null
            }

            println("GroundGridResistanceTesterParser: 解析成功")
            return GroundGridResistanceMeasurementData(
                instrumentType = InstrumentType.GROUND_GRID_RESISTANCE_TESTER,
                timestamp = System.currentTimeMillis(),
                testTime = testTime,
                voltage = voltage,
                voltageUnit = voltageUnit,
                frequency = frequency,
                currentI0 = currentI0,
                currentI1 = currentI1,
                currentI2 = currentI2,
                currentUnit = currentUnit,
                resistance = resistance,
                resistanceUnit = resistanceUnit,
                reactance = reactance,
                reactanceUnit = reactanceUnit,
                impedance = impedance,
                impedanceUnit = impedanceUnit
            )

        } catch (e: Exception) {
            println("GroundGridResistanceTesterParser: 解析失败 - ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 解析测试时间
     * [0:6] 年(2byte) 月(1byte) 日(1byte) 时(1byte) 分(1byte) 秒(1byte)
     */
    private fun parseTestTime(buffer: ByteBuffer): LocalDateTime? {
        return try {
            val year = buffer.short.toInt() and 0xFFFF
            val month = buffer.get().toInt() and 0xFF
            val day = buffer.get().toInt() and 0xFF
            val hour = buffer.get().toInt() and 0xFF
            val minute = buffer.get().toInt() and 0xFF
            val second = buffer.get().toInt() and 0xFF

            // 验证时间有效性
            if (year in 2000..2100 && month in 1..12 && day in 1..31 &&
                hour in 0..23 && minute in 0..59 && second in 0..59) {
                LocalDateTime.of(year, month, day, hour, minute, second)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}

// TODO: 根据需要添加其他仪器类型的测量数据类


