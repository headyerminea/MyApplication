package com.example.myapplication.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapplication.model.BluetoothDeviceInfo
import com.example.myapplication.model.ConnectionState
import com.example.myapplication.model.InstrumentBasicInfo
import com.example.myapplication.parser.MeasurementData
import com.example.myapplication.viewmodel.MainViewModel
import com.example.myapplication.viewmodel.OperationStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val deviceList by viewModel.deviceList.collectAsState()
    val connectionState by viewModel.connectionState.collectAsState()
    val connectedDevice by viewModel.connectedDevice.collectAsState()
    val basicInfo by viewModel.basicInfo.collectAsState()
    val measurementData by viewModel.measurementData.collectAsState()
    val operationStatus by viewModel.operationStatus.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val isHexFormat by viewModel.isHexFormat.collectAsState()

    var showDeviceDialog by remember { mutableStateOf(false) }
    var showRawDataDialog by remember { mutableStateOf(false) }
    var showFullScreenData by remember { mutableStateOf(false) }
    
    // 显示错误消息
    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            // 错误消息会在Snackbar中显示
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("仪器报文解析") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 连接区域
            ConnectionSection(
                connectionState = connectionState,
                connectedDevice = connectedDevice,
                onConnectClick = { showDeviceDialog = true },
                onDisconnectClick = { viewModel.disconnect() }
            )
            
            // 操作按钮区域
            if (connectionState == ConnectionState.CONNECTED) {
                OperationSection(
                    operationStatus = operationStatus,
                    isHexFormat = isHexFormat,
                    onGetDataClick = { viewModel.executeDataAcquisition() },
                    onExportClick = { viewModel.exportRawData() },
                    onViewLogsClick = { showRawDataDialog = true },
                    onClearLogsClick = { viewModel.clearRawDataLogs() },
                    onToggleFormat = { viewModel.toggleDataFormat() }
                )
            }

            // 数据显示区域
            DataDisplaySection(
                basicInfo = basicInfo,
                measurementData = measurementData,
                isHexFormat = isHexFormat,
                onFullScreenClick = { showFullScreenData = true },
                modifier = Modifier.weight(1f)
            )
            
            // 状态栏
            StatusBar(operationStatus = operationStatus, errorMessage = errorMessage)
        }
    }
    
    // 设备选择对话框
    if (showDeviceDialog) {
        DeviceSelectionDialog(
            devices = deviceList,
            onDeviceSelected = { device ->
                viewModel.connectDevice(device)
                showDeviceDialog = false
            },
            onDismiss = { showDeviceDialog = false },
            onRefresh = { viewModel.refreshDeviceList() }
        )
    }
    
    // 原始报文查看对话框
    if (showRawDataDialog) {
        RawDataDialog(
            logs = viewModel.getRawDataLogs(),
            isHexFormat = isHexFormat,
            onDismiss = { showRawDataDialog = false }
        )
    }

    if (showFullScreenData) {
        FullScreenDataDialog(
            basicInfo = basicInfo,
            measurementData = measurementData,
            isHexFormat = isHexFormat,
            onDismiss = { showFullScreenData = false }
        )
    }
}

@Composable
fun ConnectionSection(
    connectionState: ConnectionState,
    connectedDevice: BluetoothDeviceInfo?,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "连接状态",
                style = MaterialTheme.typography.titleMedium
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = when (connectionState) {
                            ConnectionState.DISCONNECTED -> "未连接"
                            ConnectionState.CONNECTING -> "连接中..."
                            ConnectionState.CONNECTED -> "已连接"
                            ConnectionState.DISCONNECTING -> "断开中..."
                        },
                        style = MaterialTheme.typography.bodyLarge
                    )
                    
                    connectedDevice?.let {
                        Text(
                            text = "${it.displayName} (${it.address})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                
                if (connectionState == ConnectionState.CONNECTED) {
                    Button(onClick = onDisconnectClick) {
                        Text("断开连接")
                    }
                } else {
                    Button(
                        onClick = onConnectClick,
                        enabled = connectionState == ConnectionState.DISCONNECTED
                    ) {
                        Text("连接设备")
                    }
                }
            }
        }
    }
}

@Composable
fun OperationSection(
    operationStatus: OperationStatus,
    isHexFormat: Boolean,
    onGetDataClick: () -> Unit,
    onExportClick: () -> Unit,
    onViewLogsClick: () -> Unit,
    onClearLogsClick: () -> Unit,
    onToggleFormat: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "操作",
                    style = MaterialTheme.typography.titleMedium
                )

                // 格式切换按钮
                OutlinedButton(
                    onClick = onToggleFormat,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isHexFormat)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Text(if (isHexFormat) "16进制" else "10进制")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onGetDataClick,
                    enabled = operationStatus is OperationStatus.Idle,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("获取信息")
                }
            }

            HorizontalDivider()

            Text(
                text = "原始报文记录",
                style = MaterialTheme.typography.titleSmall
            )

            // 原始报文操作按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onViewLogsClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("查看记录")
                }

                Button(
                    onClick = onExportClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("导出文件")
                }
            }

            // 清空记录按钮
            OutlinedButton(
                onClick = onClearLogsClick,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("清空记录")
            }
        }
    }
}

@Composable
fun DataDisplaySection(
    basicInfo: InstrumentBasicInfo?,
    measurementData: MeasurementData?,
    isHexFormat: Boolean,
    onFullScreenClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "数据显示",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "格式: ${if (isHexFormat) "16进制 (HEX)" else "10进制 (DEC)"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                TextButton(onClick = onFullScreenClick) {
                    Text("全屏")
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 基础信息
                basicInfo?.let { info ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "仪器基础信息",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )

                                HorizontalDivider()

                                DataItem(label = "仪器类型", value = info.instrumentType.displayName)
                                DataItem(label = "厂家", value = info.manufacturer)
                                DataItem(label = "型号", value = info.model)
                                DataItem(label = "出厂编号", value = info.serialNumber)
                                DataItem(label = "规程版本", value = info.protocolVersion.toString())

                                info.temperature?.let {
                                    DataItem(label = "温度", value = "$it ℃")
                                }
                                info.humidity?.let {
                                    DataItem(label = "湿度", value = "$it %")
                                }
                                info.longitude?.let {
                                    DataItem(label = "经度", value = it.toString())
                                }
                                info.latitude?.let {
                                    DataItem(label = "纬度", value = it.toString())
                                }
                                info.altitude?.let {
                                    DataItem(label = "海拔", value = "$it m")
                                }
                            }
                        }
                    }
                }

                // 测量数据
                measurementData?.let { data ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = data.formatDisplay(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    lineHeight = 24.sp
                                )
                            }
                        }
                    }
                }

                if (basicInfo == null && measurementData == null) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "暂无数据，请点击\"获取信息\"按钮",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DataItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(0.6f)
        )
    }
}

@Composable
fun StatusBar(
    operationStatus: OperationStatus,
    errorMessage: String?
) {
    val statusText = when (operationStatus) {
        is OperationStatus.Idle -> errorMessage ?: "就绪"
        is OperationStatus.Connecting -> "正在连接..."
        is OperationStatus.RequestingConnect -> "正在请求连接..."
        is OperationStatus.GettingBasicInfo -> "正在获取基础信息..."
        is OperationStatus.GettingMeasurementData -> "正在获取测量数据..."
        is OperationStatus.Exporting -> "正在导出..."
    }

    Surface(
        color = if (errorMessage != null)
            MaterialTheme.colorScheme.errorContainer
        else
            MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = statusText,
            modifier = Modifier.padding(8.dp),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
fun DeviceSelectionDialog(
    devices: List<BluetoothDeviceInfo>,
    onDeviceSelected: (BluetoothDeviceInfo) -> Unit,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择蓝牙设备") },
        text = {
            Column {
                Button(
                    onClick = onRefresh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("刷新设备列表")
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (devices.isEmpty()) {
                    Text("未找到已配对的设备")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(devices) { device ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onDeviceSelected(device) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Text(
                                        text = device.displayName,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = device.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (device.isPaired) "已配对" else "未配对",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (device.isPaired)
                                            MaterialTheme.colorScheme.primary
                                        else
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
fun RawDataDialog(
    logs: String,
    isHexFormat: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("原始报文记录")
                Text(
                    text = "当前格式: ${if (isHexFormat) "16进制 (HEX)" else "10进制 (DEC)"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)
            ) {
                item {
                    Text(
                        text = logs,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenDataDialog(
    basicInfo: InstrumentBasicInfo?,
    measurementData: MeasurementData?,
    isHexFormat: Boolean,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // 顶部栏
                TopAppBar(
                    title = {
                        Column {
                            Text("数据显示")
                            Text(
                                text = "格式: ${if (isHexFormat) "16进制 (HEX)" else "10进制 (DEC)"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "关闭"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )

                // 数据内容
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 基础信息
                    basicInfo?.let { info ->
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "仪器基础信息",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )

                                    HorizontalDivider()

                                    DataItem(label = "仪器类型", value = info.instrumentType.displayName)
                                    DataItem(label = "厂家", value = info.manufacturer)
                                    DataItem(label = "型号", value = info.model)
                                    DataItem(label = "出厂编号", value = info.serialNumber)
                                    DataItem(label = "规程版本", value = info.protocolVersion.toString())

                                    info.temperature?.let {
                                        DataItem(label = "温度", value = "$it ℃")
                                    }
                                    info.humidity?.let {
                                        DataItem(label = "湿度", value = "$it %")
                                    }
                                    info.longitude?.let {
                                        DataItem(label = "经度", value = it.toString())
                                    }
                                    info.latitude?.let {
                                        DataItem(label = "纬度", value = it.toString())
                                    }
                                    info.altitude?.let {
                                        DataItem(label = "海拔", value = "$it m")
                                    }
                                }
                            }
                        }
                    }

                    // 测量数据
                    measurementData?.let { data ->
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp)
                                ) {
                                    Text(
                                        text = data.formatDisplay(),
                                        style = MaterialTheme.typography.bodyLarge,
                                        lineHeight = 28.sp
                                    )
                                }
                            }
                        }
                    }

                    if (basicInfo == null && measurementData == null) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "暂无数据",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

