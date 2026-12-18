// トップレベル。miuix 0.9.x（Compose Multiplatform 1.12 系）が要求する
// AGP 9 / Kotlin 2.4 系に合わせたバージョンをここで宣言する。
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // AGP 9 は Kotlin を内蔵していて、何も指定しないと AGP 同梱の既定バージョンを使ってしまう。
        // Compose コンパイラ/KSP と揃えるため、ここで Kotlin 2.4.20 に固定する。
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.20")
    }
}

plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    id("com.google.devtools.ksp") version "2.3.12" apply false
}
