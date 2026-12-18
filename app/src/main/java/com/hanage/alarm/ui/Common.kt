package com.hanage.alarm.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanage.alarm.R
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Calendar

/** 曜日ボタンの並び（日曜始まり）と、その表示文字列 */
val DayLabels: List<Pair<Int, Int>> = listOf(
    Calendar.SUNDAY to R.string.day_sun,
    Calendar.MONDAY to R.string.day_mon,
    Calendar.TUESDAY to R.string.day_tue,
    Calendar.WEDNESDAY to R.string.day_wed,
    Calendar.THURSDAY to R.string.day_thu,
    Calendar.FRIDAY to R.string.day_fri,
    Calendar.SATURDAY to R.string.day_sat
)

/** 主要アクション用（テーマの primary 色）のボタン配色 */
@Composable
fun primaryButtonColors(): ButtonColors = ButtonColors(
    color = MiuixTheme.colorScheme.primary,
    disabledColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.4f),
    contentColor = MiuixTheme.colorScheme.onPrimary,
    disabledContentColor = MiuixTheme.colorScheme.onPrimary.copy(alpha = 0.6f)
)

/** 削除など破壊的アクション用のボタン配色 */
@Composable
fun dangerButtonColors(): ButtonColors = ButtonColors(
    color = MiuixTheme.colorScheme.error,
    disabledColor = MiuixTheme.colorScheme.error.copy(alpha = 0.4f),
    contentColor = MiuixTheme.colorScheme.onError,
    disabledContentColor = MiuixTheme.colorScheme.onError.copy(alpha = 0.6f)
)

/** カードの外に置く小さな見出し */
@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 12.dp, top = 20.dp, bottom = 8.dp),
        fontSize = 14.sp,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
    )
}

/** タイトル + チェックボックスの1行（行全体をタップして切り替え可能） */
@Composable
fun CheckRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null
) {
    BasicComponent(
        title = title,
        summary = summary,
        endActions = {
            Checkbox(
                state = if (checked) ToggleableState.On else ToggleableState.Off,
                onClick = { onCheckedChange(!checked) }
            )
        },
        onClick = { onCheckedChange(!checked) }
    )
}
