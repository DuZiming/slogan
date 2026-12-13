plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose) apply true
}

android {
    namespace = "com.slogan.tv.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.slogan.tv"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        ndk {
            abiFilters += listOf("armeabi-v7a") // A55 实测是 32 位系统
        }
    }

    buildFeatures {
        compose = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    packaging {
        jniLibs {
            // 压缩打包 .so（A55 Android 9 支持；下载体积优先，安装时解压到本地）
            useLegacyPackaging = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests {
            // android.util.Log 鍦?JVM 鍗曟祴閲岃繑鍥為粯璁ゅ€硷紙PlaybackSession 鎵撶偣鏃ュ織锛?
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    implementation(project(":player"))
    implementation(project(":core-library"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.activity.compose)

    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.foundation)
    implementation(libs.navigation.compose)
    implementation(libs.coil.compose)

    implementation(libs.smbj)

    testImplementation(kotlin("test"))
    testImplementation(libs.coroutines.test)
}
