plugins {
    id("com.android.application")
    // AGP 9 は Kotlin 対応を内蔵しているため org.jetbrains.kotlin.android は不要（入れるとエラーになる）
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.hanage.alarm"
    // Compose 1.12 系（miuix 0.9.x が依存）は compileSdk 37 + AGP 9 が必須
    compileSdk = 37

    defaultConfig {
        applicationId = "com.hanage.alarm"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.2"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-compose:1.12.4")

    // UI：miuix（Xiaomi HyperOS 風 Compose UI ライブラリ）。Compose 本体は推移的に入る。
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.4")

    // Room（アラーム・カスタム音源の永続化）。Kotlin 2 / KSP2 には Room 2.7 以降が必要
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // QRコード読み取り：CameraX（プレビュー/解析）+ ZXing（デコード）。
    // Google Play 開発者サービスに依存しないので LineageOS 等でも動く。
    implementation("androidx.camera:camera-core:1.3.4")
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    implementation("com.google.zxing:core:3.5.3")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
