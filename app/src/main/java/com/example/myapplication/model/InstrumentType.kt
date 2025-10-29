package com.example.myapplication.model

/**
 * 仪器类型枚举
 * 根据文档"仪器类型编码表.txt"定义
 */
enum class InstrumentType(val code: Int, val displayName: String) {
    DC_RESISTANCE_TESTER(0x01, "直流电阻测试仪"),
    VOLTAGE_RATIO_TESTER(0x02, "电压比测试仪"),
    ARRESTER_RESISTIVE_CURRENT_TESTER(0x03, "避雷器阻性电流测试仪"),
    ON_LOAD_TAP_CHANGER_TESTER(0x04, "有载分接开关测试仪"),
    DIELECTRIC_LOSS_TESTER(0x05, "介质损耗测试仪"),
    LOOP_RESISTANCE_TESTER(0x06, "回路电阻测试仪"),
    HV_SWITCH_MECHANICAL_TESTER(0x07, "高压开关机械特性测试仪"),
    WINDING_DEFORMATION_COMPREHENSIVE_TESTER(0x08, "绕组变形综合测试仪"),
    WINDING_DEFORMATION_FREQUENCY_RESPONSE_TESTER(0x09, "绕组变形频率响应测试仪"),
    WINDING_DEFORMATION_IMPEDANCE_TESTER(0x0A, "绕组变形阻抗测试仪"),
    CURRENT_TRANSFORMER_CHARACTERISTIC_TESTER(0x0B, "电流互感器特性测试仪"),
    VOLTAGE_TRANSFORMER_EXCITATION_TESTER(0x0C, "电压互感器励磁特性测试仪"),
    RELATIVE_DIELECTRIC_LOSS_CAPACITANCE_TESTER(0x0D, "相对介质损耗及电容测试仪"),
    GROUNDING_CONTINUITY_RESISTANCE_TESTER(0x0E, "接地导通电阻测试仪"),
    GROUND_GRID_RESISTANCE_TESTER(0x0F, "地网电阻测试仪"),
    SF6_COMPREHENSIVE_DETECTOR(0x10, "SF6综合检测仪"),
    SF6_MOISTURE_DETECTOR(0x11, "SF6微水检测仪"),
    SF6_PURITY_DETECTOR(0x12, "SF6纯度检测仪"),
    SF6_DECOMPOSITION_PRODUCT_DETECTOR(0x13, "SF6分解产物检测仪"),
    SF6_MOISTURE_PURITY_DETECTOR(0x14, "SF6微水纯度检测仪"),
    SF6_MOISTURE_DECOMPOSITION_DETECTOR(0x15, "SF6微水分解产物检测仪"),
    SF6_PURITY_DECOMPOSITION_DETECTOR(0x16, "SF6纯度分解产物检测仪"),
    INSULATION_RESISTANCE_TESTER(0x17, "绝缘电阻测试仪"),
    DC_HV_GENERATOR(0x18, "直流高压发生器"),
    PULSE_CURRENT_PARTIAL_DISCHARGE_DETECTOR(0x19, "脉冲电流法局放仪"),
    CABLE_OSCILLATING_WAVE_TESTER(0x1A, "电缆振荡波测试仪"),
    DISSOLVED_GAS_IN_OIL_DETECTOR(0x1B, "油中溶解气体检测仪"),
    THYRISTOR_TESTER(0x1C, "晶闸管测试仪"),
    CAPACITANCE_INDUCTANCE_TESTER(0x1D, "电容电感测试仪"),
    SF6_DENSITY_RELAY_TESTER(0x1E, "SF6密度继电器校验仪"),

    UNKNOWN(0xFF, "未知设备");

    companion object {
        fun fromCode(code: Int): InstrumentType {
            return values().find { it.code == code } ?: UNKNOWN
        }
    }
}

