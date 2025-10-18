# 蓝牙设备管理应用

这是一个用于管理和通信电气试验仪器的Android应用，通过蓝牙连接设备并获取测量数据。

## 功能特性

### 已实现功能

1. **蓝牙设备管理**
   - 扫描和显示已配对的蓝牙设备
   - 连接/断开蓝牙设备
   - 实时显示连接状态

2. **设备通信协议**
   - 实现完整的报文结构（报文头、长度、命令字、数据区、CRC16校验）
   - 支持三个核心命令：
     - 请求连接仪器（0x0001）
     - 获取仪器基础信息（0x0005）
     - 获取仪器当前测量数据（0x0003）

3. **数据解析**
   - 解析仪器基础信息（126字节）
     - 仪器类型、厂家、型号、出厂编号
     - 规程版本号
     - 环境参数（温度、湿度、经纬度、海拔）
   - 根据设备类型识别仪器（支持29种仪器类型）

4. **原始报文导出**
   - 可开关的报文记录功能
   - 记录所有发送和接收的原始报文
   - 支持导出为文本文件，方便问题排查
   - 显示时间戳、方向、HEX格式数据

5. **用户界面**
   - 设备列表对话框（显示已配对/未配对状态）
   - 连接状态显示
   - 操作按钮区域
   - 数据显示区域（滚动显示完整信息）
   - 状态栏（显示当前操作和错误信息）

### 预留功能

1. **测量数据解析接口**
   - 已创建 `MeasurementDataParser` 接口
   - 已创建 `MeasurementDataParserFactory` 工厂类
   - 预留了各类仪器的测量数据类定义
   - 后续可根据具体设备类型添加专用解析器

## 项目结构

```
app/src/main/java/com/example/myapplication/
├── MainActivity.kt                          # 主Activity，处理权限请求
├── bluetooth/
│   └── BluetoothManager.kt                  # 蓝牙管理器，负责设备连接和数据收发
├── model/
│   ├── BluetoothDeviceInfo.kt               # 蓝牙设备信息
│   ├── CommandType.kt                       # 命令字类型枚举
│   ├── InstrumentBasicInfo.kt               # 仪器基础信息数据类
│   ├── InstrumentType.kt                    # 仪器类型枚举（29种）
│   └── ProtocolMessage.kt                   # 协议报文结构
├── protocol/
│   ├── CRC16.kt                             # CRC16校验算法
│   ├── MessageBuilder.kt                    # 报文构建器
│   └── MessageParser.kt                     # 报文解析器
├── service/
│   └── InstrumentCommandService.kt          # 仪器命令服务，封装三个核心命令
├── parser/
│   └── MeasurementDataParser.kt             # 测量数据解析器接口（预留）
├── util/
│   └── RawDataLogger.kt                     # 原始报文记录和导出工具
├── viewmodel/
│   └── MainViewModel.kt                     # 主界面ViewModel
└── ui/
    ├── MainScreen.kt                        # 主界面UI
    └── theme/                               # 主题配置
```

## 使用说明

### 1. 连接设备

1. 启动应用后，会自动请求蓝牙和位置权限
2. 点击"连接设备"按钮
3. 在弹出的设备列表中选择要连接的设备
4. 等待连接成功

### 2. 获取数据

连接成功后，点击"获取信息"按钮，应用会自动执行以下流程：

1. 发送请求连接报文（0x0001）
2. 接收连接确认，检查设备状态
3. 发送获取基础信息报文（0x0005）
4. 接收并解析仪器基础信息
5. 发送获取当前测量数据报文（0x0003）
6. 接收测量数据（根据设备类型解析）

### 3. 原始报文导出

1. 打开"原始报文导出"开关
2. 执行通信操作
3. 点击"查看记录"查看所有收发报文
4. 点击"导出文件"将报文保存到文件
5. 导出的文件位于：`/Android/data/com.example.myapplication/files/Documents/BluetoothLogs/`

### 4. 断开连接

点击"断开连接"按钮即可断开当前连接。

## 协议说明

### 报文结构

| 字段 | 长度 | 说明 |
|------|------|------|
| 报文头 | 3字节 | 固定为"BEG" (0x42 0x45 0x47) |
| 报文长度 | 4字节 | 从报文头到校验码的总长度（小端序） |
| 控制命令字 | 2字节 | 命令类型（小端序） |
| 数据区长度 | 4字节 | 数据区字节数（小端序） |
| 数据区 | N字节 | 具体数据内容 |
| 校验码 | 2字节 | CRC16校验码（小端序） |

**注意：除报文头外，所有多字节字段均使用小端序（Little Endian）**

### 支持的命令

| 命令字 | 说明 | 状态 |
|--------|------|------|
| 0x0001 | 请求连接仪器/请求连接确认 | ✅ 已实现 |
| 0x0002 | 获取仪器历史测量数据 | ⏸️ 预留 |
| 0x0003 | 获取仪器当前测量数据 | ✅ 已实现 |
| 0x0004 | 接收数据确认 | ✅ 已实现 |
| 0x0005 | 获取仪器基础信息 | ✅ 已实现 |

### 支持的仪器类型

应用支持识别29种电气试验仪器类型，包括：

- 直流电阻测试仪 (0x01)
- 电压比测试仪 (0x02)
- 避雷器阻性电流测试仪 (0x03)
- 有载分接开关测试仪 (0x04)
- 介质损耗测试仪 (0x05)
- 回路电阻测试仪 (0x06)
- 高压开关机械特性测试仪 (0x07)
- 绕组变形综合测试仪 (0x08)
- ... 等29种类型

详见 `InstrumentType.kt`

## 后续扩展

### 添加新的测量数据解析器

1. 在 `MeasurementDataParser.kt` 中创建新的数据类：

```kotlin
data class YourInstrumentMeasurementData(
    override val instrumentType: InstrumentType = InstrumentType.YOUR_TYPE,
    override val timestamp: Long = System.currentTimeMillis(),
    // 添加具体测量字段
    val field1: Double? = null,
    val field2: String? = null
) : MeasurementData() {
    override fun formatDisplay(): String {
        return buildString {
            appendLine("=== 您的仪器测试数据 ===")
            field1?.let { appendLine("字段1: $it") }
            field2?.let { appendLine("字段2: $it") }
        }
    }
}
```

2. 创建对应的解析器：

```kotlin
class YourInstrumentParser : MeasurementDataParser {
    override fun parse(message: ProtocolMessage): MeasurementData? {
        // 解析逻辑
        val buffer = ByteBuffer.wrap(message.data)
        // ... 解析字段
        return YourInstrumentMeasurementData(...)
    }
}
```

3. 在 `MeasurementDataParserFactory` 中注册：

```kotlin
fun getParser(instrumentType: InstrumentType): MeasurementDataParser {
    return when (instrumentType) {
        InstrumentType.YOUR_TYPE -> YourInstrumentParser()
        // ...
        else -> DefaultMeasurementDataParser(instrumentType)
    }
}
```

## 技术栈

- **语言**: Kotlin
- **UI框架**: Jetpack Compose
- **架构**: MVVM
- **异步处理**: Kotlin Coroutines + Flow
- **蓝牙通信**: Android Bluetooth API
- **最低SDK**: 28 (Android 9.0)
- **目标SDK**: 35 (Android 15)

## 参考文档

项目实现参考了以下文档（位于 `documents/` 目录）：

- `报文结构和命令字类型.md` - 协议报文结构定义
- `常用命令.md` - 常用命令详细说明
- `仪器基础信息格式.md` - 基础信息数据格式
- `仪器类型编码表.txt` - 仪器类型编码对照表
- `crc参考代码.txt` - CRC16校验算法参考

## 许可证

[添加您的许可证信息]

