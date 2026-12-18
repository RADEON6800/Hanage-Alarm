package com.hanage.alarm.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.hanage.alarm.R
import com.hanage.alarm.data.Alarm
import com.hanage.alarm.data.AlarmRepository
import com.hanage.alarm.data.DismissStage
import com.hanage.alarm.service.AlarmForegroundService
import com.hanage.alarm.ui.theme.HanageTheme
import com.hanage.alarm.util.AlarmScheduler
import com.hanage.alarm.util.MathChallenge
import com.hanage.alarm.util.RingState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * アラーム発動時にロック画面上へ全画面表示される解除画面。
 * 音の再生・音量固定・シェイク検出は AlarmForegroundService 側が担っており、
 * このActivityは「解除条件が満たされたかどうか」を判定してサービスに伝えるUIに徹する。
 * 何番目のステージか（計算 → シェイク → QR）はサービスが保持し、ここはそれを表示する。
 */
class AlarmRingActivity : ComponentActivity() {

    // ---- Compose から読む状態
    private var alarm by mutableStateOf<Alarm?>(null)
    private var stageIndex by mutableIntStateOf(0)
    private var shakeCount by mutableIntStateOf(0)
    private var shakeThreshold by mutableIntStateOf(30)
    private var qrStatusRes by mutableIntStateOf(R.string.ring_qr_scanning)

    // ---- QR
    private var qrScanner: QrScanner? = null
    private var pendingPreview: PreviewView? = null
    private var cameraPermissionRequested = false

    private val shakeUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            shakeCount = intent.getIntExtra(AlarmForegroundService.EXTRA_SHAKE_COUNT, 0)
            shakeThreshold = intent.getIntExtra(AlarmForegroundService.EXTRA_SHAKE_THRESHOLD, 30)
        }
    }

    private val stageChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshStage()
        }
    }

    private val finishReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            finish()
        }
    }

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val preview = pendingPreview
        if (granted && preview != null) startQrScan(preview) else onQrUnavailable()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setupLockScreenFlags()

        // 誤ってバックジェスチャーでアラームを放置できないよう、戻る操作は無効化する
        onBackPressedDispatcher.addCallback(this) { /* 解除条件を満たすまで閉じられない */ }

        val repository = AlarmRepository(applicationContext)
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        lifecycleScope.launch {
            alarm = repository.getById(alarmId)
            refreshStage()
        }

        setContent {
            HanageTheme {
                val currentAlarm = alarm
                val stages = currentAlarm?.stages().orEmpty()
                val index = stageIndex.coerceIn(0, (stages.size - 1).coerceAtLeast(0))
                RingScreen(
                    label = currentAlarm?.label.orEmpty(),
                    stage = stages.getOrNull(index),
                    stepIndex = index,
                    stepTotal = stages.size,
                    mathTypes = currentAlarm?.mathTypes ?: 1,
                    shakeCount = shakeCount,
                    shakeThreshold = currentAlarm?.shakeThreshold ?: shakeThreshold,
                    qrStatus = stringResource(qrStatusRes),
                    onMathSolved = {
                        startService(
                            AlarmForegroundService.stageClearedIntent(applicationContext, DismissStage.MATH)
                        )
                        // 次のステージへの切り替え／鳴動停止は service 側が行い、ブロードキャストで本画面に反映される
                    },
                    onQrPreviewReady = { onQrPreviewReady(it) },
                    onQrPreviewDisposed = { stopQrScan() }
                )
            }
        }
    }

    private fun setupLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        )
    }

    /** サービスが保持している現在のステージ番号を読み直す。鳴動が既に終わっていたら画面を閉じる。 */
    private fun refreshStage() {
        // 鳴動が終わっているのに古い通知などから開かれた場合は、何も出さずに閉じる
        if (RingState.ringingAlarmId(applicationContext) == -1L) {
            finish()
            return
        }
        stageIndex = RingState.stageIndex(applicationContext)
    }

    // ---------------------------------------------------------------- QR

    private fun hasCameraPermission() = ContextCompat.checkSelfPermission(
        this, Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    /** QR のプレビュー View が画面に出たら呼ばれる。カメラ許可を確認してから読み取りを始める。 */
    private fun onQrPreviewReady(preview: PreviewView) {
        pendingPreview = preview
        when {
            hasCameraPermission() -> startQrScan(preview)
            !cameraPermissionRequested -> {
                cameraPermissionRequested = true
                requestCameraPermission.launch(Manifest.permission.CAMERA)
            }
            else -> onQrUnavailable()
        }
    }

    private fun startQrScan(preview: PreviewView) {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) return
        qrStatusRes = R.string.ring_qr_scanning
        qrScanner?.shutdown()
        qrScanner = QrScanner(
            activity = this,
            previewView = preview,
            onResult = { onQrDetected() },
            onError = { onQrUnavailable() }
        ).also { it.start() }
    }

    private fun stopQrScan() {
        qrScanner?.shutdown()
        qrScanner = null
        pendingPreview = null
    }

    private fun onQrDetected() {
        qrScanner?.stop()
        qrStatusRes = R.string.ring_qr_detected
        startService(AlarmForegroundService.stageClearedIntent(applicationContext, DismissStage.QR))
    }

    /**
     * カメラの許可が無い／カメラを開けない場合。
     * 完全にQR必須にすると、カメラ故障時にアラームを止める手段が無くなって詰むため、
     * ALLOW_SKIP_WHEN_CAMERA_UNAVAILABLE が true の間は QR ステージを免除する。
     */
    private fun onQrUnavailable() {
        if (ALLOW_SKIP_WHEN_CAMERA_UNAVAILABLE) {
            Toast.makeText(this, R.string.ring_qr_camera_unavailable, Toast.LENGTH_LONG).show()
            startService(AlarmForegroundService.stageClearedIntent(applicationContext, DismissStage.QR))
        } else {
            qrStatusRes = R.string.ring_qr_camera_unavailable_strict
        }
    }

    // ---------------------------------------------------------------- lifecycle

    override fun onStart() {
        super.onStart()
        RingState.activityVisible = true
        registerReceiverCompat(shakeUpdateReceiver, IntentFilter(AlarmForegroundService.ACTION_SHAKE_UPDATE))
        registerReceiverCompat(stageChangedReceiver, IntentFilter(AlarmForegroundService.ACTION_STAGE_CHANGED))
        registerReceiverCompat(finishReceiver, IntentFilter(ACTION_FINISH))
        // 画面を離れている間にステージが進んでいる場合もあるので、戻ってきたら読み直す
        if (alarm != null) refreshStage()
    }

    private fun registerReceiverCompat(receiver: BroadcastReceiver, filter: IntentFilter) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }
    }

    override fun onStop() {
        super.onStop()
        RingState.activityVisible = false
        try { unregisterReceiver(shakeUpdateReceiver) } catch (_: Exception) { }
        try { unregisterReceiver(stageChangedReceiver) } catch (_: Exception) { }
        try { unregisterReceiver(finishReceiver) } catch (_: Exception) { }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopQrScan()
    }

    companion object {
        const val ACTION_FINISH = "com.hanage.alarm.action.RING_FINISH"

        /** カメラが使えないとき QR ステージを免除するか。完全にQR必須にしたい場合は false にする。 */
        const val ALLOW_SKIP_WHEN_CAMERA_UNAVAILABLE = true
    }
}

// ====================================================================== Compose UI

@Composable
private fun RingScreen(
    label: String,
    stage: DismissStage?,
    stepIndex: Int,
    stepTotal: Int,
    mathTypes: Int,
    shakeCount: Int,
    shakeThreshold: Int,
    qrStatus: String,
    onMathSolved: () -> Unit,
    onQrPreviewReady: (PreviewView) -> Unit,
    onQrPreviewDisposed: () -> Unit
) {
    val onRed = Color.White

    var timeText by remember { mutableStateOf(currentTimeText()) }
    LaunchedEffect(Unit) {
        while (true) {
            timeText = currentTimeText()
            delay(1000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.brand_red))
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = timeText,
                fontSize = 72.sp,
                fontWeight = FontWeight.Bold,
                color = onRed
            )
            if (label.isNotBlank()) {
                Text(text = label, fontSize = 22.sp, color = onRed, textAlign = TextAlign.Center)
            }
            if (stepTotal > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.ring_step_format, stepIndex + 1, stepTotal),
                    fontSize = 15.sp,
                    color = onRed.copy(alpha = 0.85f)
                )
            }
            Spacer(modifier = Modifier.height(28.dp))

            when (stage) {
                DismissStage.MATH -> MathSection(mathTypes = mathTypes, onSolved = onMathSolved)
                DismissStage.SHAKE -> ShakeSection(count = shakeCount, threshold = shakeThreshold)
                DismissStage.QR -> QrSection(
                    status = qrStatus,
                    onPreviewReady = onQrPreviewReady,
                    onPreviewDisposed = onQrPreviewDisposed
                )
                null -> Unit
            }
        }
    }
}

@Composable
private fun MathSection(mathTypes: Int, onSolved: () -> Unit) {
    val context = LocalContext.current
    var seed by remember { mutableIntStateOf(0) }
    val challenge = remember(seed) { MathChallenge.generate(mathTypes) }
    val answer = rememberTextFieldState()

    Text(
        text = stringResource(R.string.ring_solve_math),
        fontSize = 16.sp,
        color = Color.White,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = challenge.question,
        fontSize = 44.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White
    )
    Spacer(modifier = Modifier.height(16.dp))
    TextField(
        state = answer,
        label = stringResource(R.string.ring_answer_hint),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(16.dp))
    Button(
        onClick = {
            val value = answer.text.toString().trim().toIntOrNull()
            if (value != null && value == challenge.answer) {
                onSolved()
            } else {
                Toast.makeText(context, R.string.ring_answer_wrong, Toast.LENGTH_SHORT).show()
                answer.clearText()
                seed++ // 間違えたら別の問題に差し替える
            }
        },
        modifier = Modifier.fillMaxWidth(),
        colors = primaryButtonColors()
    ) {
        Text(text = stringResource(R.string.ring_answer_submit), fontSize = 17.sp)
    }
}

@Composable
private fun ShakeSection(count: Int, threshold: Int) {
    Text(
        text = stringResource(R.string.ring_shake_instruction),
        fontSize = 20.sp,
        color = Color.White,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(20.dp))
    Text(
        text = stringResource(R.string.ring_shake_progress, count, threshold),
        fontSize = 34.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White
    )
    Spacer(modifier = Modifier.height(16.dp))
    LinearProgressIndicator(
        progress = (count.toFloat() / threshold.coerceAtLeast(1)).coerceIn(0f, 1f),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun QrSection(
    status: String,
    onPreviewReady: (PreviewView) -> Unit,
    onPreviewDisposed: () -> Unit
) {
    // QR のステージを抜ける（または画面が破棄される）時にカメラを解放する
    DisposableEffect(Unit) {
        onDispose { onPreviewDisposed() }
    }

    Text(
        text = stringResource(R.string.ring_qr_instruction),
        fontSize = 18.sp,
        color = Color.White,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(16.dp))
    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                // 角丸でクリップできるよう TextureView ベースにする
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }.also(onPreviewReady)
        },
        modifier = Modifier
            .size(260.dp)
            .clip(RoundedCornerShape(20.dp))
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(text = status, fontSize = 16.sp, color = Color.White, textAlign = TextAlign.Center)
}

private fun currentTimeText(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
