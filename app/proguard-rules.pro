# ---- Slogan release keep 规则 ----

# MpvCore：JNI 按 Java_com_slogan_tv_player_core_MpvCore_nativeXxx 名字解析；
# native 事件分发按 GetMethodID 查 eventProperty/logMessage/mpvEvent 重载。
-keep class com.slogan.tv.player.core.MpvCore { *; }
-keep interface com.slogan.tv.player.core.MpvCore$EventListener { *; }

# smbj / bcpg 等库走反射
-keep class com.hierynomus.** { *; }
-dontwarn com.hierynomus.**
# MBassador 事件总线（smbj 内部依赖，包名是 net.engio.mbassy）：@Handler
# 反射解析构造器，R8 剪掉后扫描必挂（A55 实证 "did not specify the necessary
# constructor(SubscriptionContext)"）
-keep class net.engio.mbassy.** { *; }
-dontwarn net.engio.mbassy.**
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# Coil（OkHttp/Coroutines 内部）
-dontwarn okhttp3.**
-dontwarn org.conscrypt.**

# smbj 依赖的 javax.el（仅编译期引用）
-dontwarn javax.el.**
