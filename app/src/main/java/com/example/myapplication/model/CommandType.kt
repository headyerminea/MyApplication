package com.example.myapplication.model

/**
 * 命令字类型
 * 根据文档"报文结构和命令字类型.md"定义
 */
enum class CommandType(val code: Int, val description: String) {
    REQUEST_CONNECT(0x0001, "请求连接仪器/请求连接确认"),
    GET_HISTORY_DATA(0x0002, "获取仪器历史测量数据/返回仪器历史测量数据"),
    GET_CURRENT_DATA(0x0003, "获取仪器当前测量数据/返回仪器当前测量数据"),
    RECEIVE_CONFIRM(0x0004, "接收数据确认"),
    GET_BASIC_INFO(0x0005, "获取仪器基础信息/返回仪器基础信息");

    companion object {
        fun fromCode(code: Int): CommandType? {
            return values().find { it.code == code }
        }
    }
}

