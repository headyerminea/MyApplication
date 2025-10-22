# ================================================================================================
# ProGuard/R8 混淆配置
# ================================================================================================

# ------------------------------------------------------------------------------------------------
# 基础配置
# ------------------------------------------------------------------------------------------------

# 保留行号信息，方便调试崩溃日志
-keepattributes SourceFile,LineNumberTable

# 保留泛型信息
-keepattributes Signature

# 保留注解
-keepattributes *Annotation*

# 保留异常信息
-keepattributes Exceptions

# 优化次数
-optimizationpasses 5

# 不使用大小写混合的类名
-dontusemixedcaseclassnames

# 不跳过非公共的库的类
-dontskipnonpubliclibraryclasses

# 混淆时记录日志
-verbose

# ------------------------------------------------------------------------------------------------
# Android 基础组件保留规则
# ------------------------------------------------------------------------------------------------

# 保留 Activity、Service、BroadcastReceiver、ContentProvider
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider

# 保留 View 的构造方法
-keepclasseswithmembers class * {
    public <init>(android.content.Context, android.util.AttributeSet);
}
-keepclasseswithmembers class * {
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# 保留 View 的 set/get 方法（用于属性动画）
-keepclassmembers public class * extends android.view.View {
    void set*(***);
    *** get*();
}

# 保留 Parcelable 序列化类
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# 保留 Serializable 序列化类
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# 保留枚举类
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# 保留 native 方法
-keepclasseswithmembernames class * {
    native <methods>;
}

# ------------------------------------------------------------------------------------------------
# Kotlin 相关
# ------------------------------------------------------------------------------------------------

# 保留 Kotlin 元数据
-keep class kotlin.Metadata { *; }

# 保留 Kotlin 协程
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# 保留 Kotlin 反射
-keep class kotlin.reflect.** { *; }

# ------------------------------------------------------------------------------------------------
# Jetpack Compose 相关
# ------------------------------------------------------------------------------------------------

# 保留 Composable 函数
-keep @androidx.compose.runtime.Composable class * { *; }
-keep class androidx.compose.** { *; }

# 保留 Compose 运行时
-dontwarn androidx.compose.**

# ------------------------------------------------------------------------------------------------
# 项目特定规则
# ------------------------------------------------------------------------------------------------

# 保留数据模型类（如果使用了反射或序列化）
-keep class com.example.myapplication.model.** { *; }

# 保留蓝牙相关类（系统回调需要）
-keep class com.example.myapplication.bluetooth.** { *; }

# 保留协议相关类（字节操作需要精确的类结构）
-keep class com.example.myapplication.protocol.** { *; }
-keep class com.example.myapplication.parser.** { *; }

# 保留 ViewModel（Jetpack 需要反射创建）
-keep class * extends androidx.lifecycle.ViewModel {
    <init>();
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
}

# 保留设备认证类（安全相关，避免混淆导致验证失败）
-keep class com.example.myapplication.security.DeviceAuthenticator { *; }
-keep class com.example.myapplication.security.DeviceAuthenticator$** { *; }

# ------------------------------------------------------------------------------------------------
# 第三方库规则
# ------------------------------------------------------------------------------------------------

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# AndroidX
-keep class androidx.** { *; }
-dontwarn androidx.**

# ------------------------------------------------------------------------------------------------
# 调试和日志
# ------------------------------------------------------------------------------------------------

# 移除日志（可选，生产环境建议启用）
# -assumenosideeffects class android.util.Log {
#     public static *** d(...);
#     public static *** v(...);
#     public static *** i(...);
#     public static *** w(...);
#     public static *** e(...);
# }

# 移除 println（可选）
# -assumenosideeffects class kotlin.io.ConsoleKt {
#     public static *** println(...);
# }

# ------------------------------------------------------------------------------------------------
# 警告处理
# ------------------------------------------------------------------------------------------------

# 忽略警告（谨慎使用）
-dontwarn javax.annotation.**
-dontwarn org.jetbrains.annotations.**

# ================================================================================================
# 说明：
# 1. 混淆后如果出现崩溃，查看 app/build/outputs/mapping/release/mapping.txt 文件
# 2. 该文件记录了混淆前后的类名和方法名映射关系
# 3. 使用 retrace 工具可以还原混淆后的堆栈信息
# ================================================================================================