package com.example.myapplication.model

/**
 * 仪器基础信息
 * 根据文档"仪器基础信息格式.md"定义
 * 总长度126字节
 */
data class InstrumentBasicInfo(
    // 试验仪器类型 [0:0] 1字节
    val instrumentType: InstrumentType,
    
    // 仪器厂家 [1:32] 32字节 UCS-2编码
    val manufacturer: String,
    
    // 仪器型号 [33:64] 32字节 ASCII编码
    val model: String,
    
    // 仪器出厂编号 [65:96] 32字节 ASCII编码
    val serialNumber: String,
    
    // 规程版本号 [97:100] 4字节
    val protocolVersion: ProtocolVersion,
    
    // 温度 [101:104] 4字节 float 单位:摄氏度
    val temperature: Float?,
    
    // 湿度 [105:105] 1字节 int8 单位:百分比
    val humidity: Int?,
    
    // 经度 [106:113] 8字节 double 东经为正值，西经为负值
    val longitude: Double?,
    
    // 纬度 [114:121] 8字节 double 北纬为正值，南纬为负值
    val latitude: Double?,
    
    // 海拔 [122:125] 4字节 int32 单位:米
    val altitude: Int?
)

/**
 * 规程版本号
 * 版本号有4个部分，形如X.X.X.X
 */
data class ProtocolVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val build: Int
) {
    override fun toString(): String = "$major.$minor.$patch.$build"
}

