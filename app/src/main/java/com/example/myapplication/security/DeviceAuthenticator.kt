package com.example.myapplication.security

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.security.MessageDigest

/**
 * 设备认证器
 * 基于 Android ID 的设备白名单验证
 */
object DeviceAuthenticator {
    
    /**
     * 授权设备的 Android ID 白名单（加密后的哈希值）
     * 
     * 如何添加新设备：
     * 1. 运行应用，在弹窗中获取设备的 Android ID
     * 2. 调用 hashAndroidId(androidId) 获取哈希值
     * 3. 将哈希值添加到下面的列表中
     * 4. 重新编译应用
     */
    private val AUTHORIZED_DEVICE_HASHES = setOf(
        // 将测试设备的 Android ID 哈希值添加到这里
        "b1718ee5ed2ed073d88da59113256ee73b9daeb60b066968f87ea4f0d24a667a",  // 汪平跃的研发机
        "84dae901594e9520dcf62315f382d71d1430d7a8470019b01ce55114e27fca8d",  // 杨磊
        "84843483e746900e074a1f7c9587fdcae57b53a9166a55d2f04f7c24401fb97d",   //白佳龙
        "0d0ced66985c2bba45c4e04dda69c4b32b50c484cc6a50ac85288f063c278c32" // 山西送试验人员
    )
    
    /**
     * 验证当前设备是否在白名单中
     * @param context 上下文
     * @return 验证结果
     */
    fun verifyDevice(context: Context): AuthResult {
        val androidId = getAndroidId(context)
        
        if (androidId.isEmpty()) {
            return AuthResult.Failed(
                androidId = "无法获取",
                reason = "无法获取设备 Android ID"
            )
        }
        
        val deviceHash = hashAndroidId(androidId)
        
        return if (AUTHORIZED_DEVICE_HASHES.contains(deviceHash)) {
            AuthResult.Success(androidId)
        } else {
            AuthResult.Failed(
                androidId = androidId,
                reason = "设备未授权"
            )
        }
    }
    
    /**
     * 获取设备的 Android ID
     * @param context 上下文
     * @return Android ID 字符串
     */
    @SuppressLint("HardwareIds")
    fun getAndroidId(context: Context): String {
        return try {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ANDROID_ID
            ) ?: ""
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }
    
    /**
     * 对 Android ID 进行 SHA-256 哈希加密
     * 用于生成白名单中的哈希值
     * @param androidId 原始 Android ID
     * @return 哈希值（十六进制字符串）
     */
    fun hashAndroidId(androidId: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(androidId.toByteArray())
            hashBytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }
    
    /**
     * 认证结果密封类
     */
    sealed class AuthResult {
        /**
         * 认证成功
         * @param androidId 设备的 Android ID
         */
        data class Success(val androidId: String) : AuthResult()
        
        /**
         * 认证失败
         * @param androidId 设备的 Android ID
         * @param reason 失败原因
         */
        data class Failed(val androidId: String, val reason: String) : AuthResult()
    }
}

