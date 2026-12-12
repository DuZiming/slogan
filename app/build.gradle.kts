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

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests {
            // android.util.Log 在 JVM 单测里返回默认值（PlaybackSession 打点日志）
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
