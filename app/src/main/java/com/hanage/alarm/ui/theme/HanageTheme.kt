package com.hanage.alarm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * アプリ全体のテーマ。Xiaomi HyperOS 風のデザイン言語を提供する miuix をそのまま使う。
 * （Material You の動的カラーは使わず、miuix 標準の配色。ダーク/ライトは端末設定に追従する）
 */
@Composable
fun HanageTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    MiuixTheme(colors = colors, content = content)
}
