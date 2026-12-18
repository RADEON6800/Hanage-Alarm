package com.hanage.alarm.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanage.alarm.R
import com.hanage.alarm.ui.theme.HanageTheme
import com.hanage.alarm.util.PermissionHelper
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class Step {
    NOTIFICATION, EXACT_ALARM, BATTERY, AUTOSTART, OVERLAY, FULL_SCREEN, XIAOMI_POPUP, DONE
}

class OnboardingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            HanageTheme {
                OnboardingScreen(onFinished = { finishOnboarding() })
            }
        }
    }

    private fun finishOnboarding() {
        getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt(MainActivity.KEY_ONBOARDING_VERSION, MainActivity.CURRENT_ONBOARDING_VERSION)
            .apply()
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}

/** 端末のOSバージョン・メーカーに応じて、必要なステップだけを並べる */
private fun buildSteps(): List<Step> = buildList {
    add(Step.NOTIFICATION)
    add(Step.EXACT_ALARM)
    add(Step.BATTERY)
    add(Step.AUTOSTART)
    add(Step.OVERLAY)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) add(Step.FULL_SCREEN)
    if (PermissionHelper.isXiaomi()) add(Step.XIAOMI_POPUP)
    add(Step.DONE)
}

private fun isAlreadyGranted(context: Context, step: Step): Boolean = when (step) {
    Step.NOTIFICATION -> PermissionHelper.hasNotificationPermission(context)
    Step.EXACT_ALARM -> PermissionHelper.hasExactAlarmPermission(context)
    Step.BATTERY -> PermissionHelper.isIgnoringBatteryOptimizations(context)
    Step.AUTOSTART -> false // OS標準の判定方法が無いため常に案内する（「スキップ」可能）
    Step.OVERLAY -> PermissionHelper.hasOverlayPermission(context)
    Step.FULL_SCREEN -> PermissionHelper.hasFullScreenIntentPermission(context)
    Step.XIAOMI_POPUP -> false // Xiaomi 独自の権限は状態を取得できないため常に案内する
    Step.DONE -> false
}

@Composable
private fun OnboardingScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val steps = remember { buildSteps() }
    var stepIndex by remember { mutableIntStateOf(0) }

    fun advance() {
        if (stepIndex < steps.lastIndex) stepIndex++
    }

    // 既に許可済みのステップは自動でスキップする（設定画面から戻ってきた時もここで進む）
    LaunchedEffect(stepIndex) {
        var i = stepIndex
        while (i < steps.lastIndex && isAlreadyGranted(context, steps[i])) i++
        if (i != stepIndex) stepIndex = i
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { advance() }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { advance() }

    /** 設定画面を開く。開けない端末ではアプリ情報画面にフォールバックする。 */
    fun launchFirstAvailable(intents: List<Intent>) {
        for (intent in intents) {
            try {
                settingsLauncher.launch(intent)
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        try {
            settingsLauncher.launch(PermissionHelper.appDetailsIntent(context))
        } catch (_: Exception) {
            advance()
        }
    }

    val step = steps[stepIndex.coerceIn(0, steps.lastIndex)]

    val title: String
    val desc: String
    val buttonText: String
    val onPrimary: () -> Unit
    when (step) {
        Step.NOTIFICATION -> {
            title = stringResource(R.string.onboarding_notification_title)
            desc = stringResource(R.string.onboarding_notification_desc)
            buttonText = stringResource(R.string.btn_next)
            onPrimary = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else advance()
            }
        }
        Step.EXACT_ALARM -> {
            title = stringResource(R.string.onboarding_exact_alarm_title)
            desc = stringResource(R.string.onboarding_exact_alarm_desc)
            buttonText = stringResource(R.string.btn_open_settings)
            onPrimary = {
                val intent = PermissionHelper.exactAlarmSettingsIntent(context)
                if (intent != null) launchFirstAvailable(listOf(intent)) else advance()
            }
        }
        Step.BATTERY -> {
            title = stringResource(R.string.onboarding_battery_title)
            desc = stringResource(R.string.onboarding_battery_desc)
            buttonText = stringResource(R.string.btn_open_settings)
            onPrimary = { launchFirstAvailable(listOf(PermissionHelper.batteryOptimizationIntent(context))) }
        }
        Step.AUTOSTART -> {
            title = stringResource(R.string.onboarding_autostart_title)
            desc = stringResource(R.string.onboarding_autostart_desc)
            buttonText = stringResource(R.string.btn_open_settings)
            onPrimary = { launchFirstAvailable(listOf(PermissionHelper.autoStartIntent(context))) }
        }
        Step.OVERLAY -> {
            title = stringResource(R.string.onboarding_overlay_title)
            desc = stringResource(R.string.onboarding_overlay_desc)
            buttonText = stringResource(R.string.btn_open_settings)
            onPrimary = { launchFirstAvailable(listOf(PermissionHelper.overlaySettingsIntent(context))) }
        }
        Step.FULL_SCREEN -> {
            title = stringResource(R.string.onboarding_fullscreen_title)
            desc = stringResource(R.string.onboarding_fullscreen_desc)
            buttonText = stringResource(R.string.btn_open_settings)
            onPrimary = {
                val intent = PermissionHelper.fullScreenIntentSettingsIntent(context)
                if (intent != null) launchFirstAvailable(listOf(intent)) else advance()
            }
        }
        Step.XIAOMI_POPUP -> {
            title = stringResource(R.string.onboarding_xiaomi_title)
            desc = stringResource(R.string.onboarding_xiaomi_desc)
            buttonText = stringResource(R.string.btn_open_settings)
            onPrimary = { launchFirstAvailable(PermissionHelper.xiaomiPermissionEditorIntents(context)) }
        }
        Step.DONE -> {
            title = stringResource(R.string.onboarding_title)
            desc = ""
            buttonText = stringResource(R.string.btn_finish)
            onPrimary = onFinished
        }
    }

    Scaffold(
        topBar = { SmallTopAppBar(title = stringResource(R.string.onboarding_title)) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "${stepIndex + 1} / ${steps.size}",
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(text = title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        if (desc.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = desc,
                                fontSize = 16.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onPrimary,
                    modifier = Modifier.fillMaxWidth(),
                    colors = primaryButtonColors()
                ) {
                    Text(text = buttonText, fontSize = 17.sp)
                }
                if (step != Step.DONE) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = { advance() }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.btn_skip))
                    }
                }
            }
        }
    }
}
