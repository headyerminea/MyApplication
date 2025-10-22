package com.example.myapplication

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.myapplication.security.DeviceAuthenticator
import com.example.myapplication.ui.MainScreen
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.viewmodel.MainViewModel
import kotlin.system.exitProcess

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    // 设备认证状态
    private var showAuthFailedDialog by mutableStateOf(false)
    private var authFailedMessage by mutableStateOf("")

    // 权限请求启动器
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            // 权限已授予，刷新设备列表
            viewModel.refreshDeviceList()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 验证设备授权
        val authResult = DeviceAuthenticator.verifyDevice(this)

        when (authResult) {
            is DeviceAuthenticator.AuthResult.Success -> {
                // 设备已授权，正常启动应用
                initializeApp()
            }
            is DeviceAuthenticator.AuthResult.Failed -> {
                // 设备未授权，显示提示对话框
                authFailedMessage = authResult.androidId
                showAuthFailedDialog = true

                // 仍然初始化界面，但会显示对话框
                initializeApp()
            }
        }
    }

    /**
     * 初始化应用
     */
    private fun initializeApp() {
        // 请求必要的权限
        requestBluetoothPermissions()

        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(viewModel = viewModel)

                    // 显示未授权对话框
                    if (showAuthFailedDialog) {
                        UnauthorizedDeviceDialog(
                            androidId = authFailedMessage,
                            onDismiss = {
                                // 用户点击确定后退出应用
                                finish()
                                exitProcess(0)
                            }
                        )
                    }
                }
            }
        }
    }

    /**
     * 请求蓝牙权限
     */
    private fun requestBluetoothPermissions() {
        val permissions = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12及以上
            permissions.add(Manifest.permission.BLUETOOTH_SCAN)
            permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            // Android 12以下
            permissions.add(Manifest.permission.BLUETOOTH)
            permissions.add(Manifest.permission.BLUETOOTH_ADMIN)
        }

        // 位置权限（蓝牙扫描需要）
        permissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
        permissions.add(Manifest.permission.ACCESS_COARSE_LOCATION)

        // 检查哪些权限未授予
        val permissionsToRequest = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (permissionsToRequest.isNotEmpty()) {
            requestPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            // 权限已授予，刷新设备列表
            viewModel.refreshDeviceList()
        }
    }
}

/**
 * 未授权设备对话框
 */
@androidx.compose.runtime.Composable
private fun UnauthorizedDeviceDialog(
    androidId: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* 不允许通过点击外部关闭 */ },
        title = {
            Text(text = "设备未授权")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = "该设备不在白名单范围内，请联系研发人员添加白名单。",
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "您的 Android ID：",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                // 可选中复制的 Android ID
                SelectionContainer {
                    Text(
                        text = androidId,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "长按上方 ID 可复制",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("确定")
            }
        }
    )
}