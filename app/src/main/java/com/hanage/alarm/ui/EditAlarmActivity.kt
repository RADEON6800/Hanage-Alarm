package com.hanage.alarm.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.hanage.alarm.R
import com.hanage.alarm.data.Alarm
import com.hanage.alarm.data.AlarmRepository
import com.hanage.alarm.data.CustomSound
import com.hanage.alarm.data.DismissMethod
import com.hanage.alarm.ui.theme.HanageTheme
import com.hanage.alarm.util.AlarmScheduler
import com.hanage.alarm.util.MathType
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Calendar
import kotlin.math.roundToInt

class EditAlarmActivity : ComponentActivity() {

    private lateinit var repository: AlarmRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        repository = AlarmRepository(applicationContext)
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)

        setContent {
            HanageTheme {
                // 既存アラームの編集時は DB から読み込み終わるまで何も出さない
                var ready by remember { mutableStateOf(alarmId == -1L) }
                var initial by remember { mutableStateOf<Alarm?>(null) }
                LaunchedEffect(alarmId) {
                    if (alarmId != -1L) initial = repository.getById(alarmId)
                    ready = true
                }
                if (ready) {
                    EditAlarmScreen(
                        initial = initial,
                        repository = repository,
                        onClose = { finish() }
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_ALARM_ID = "extra_alarm_id"
    }
}

@Composable
private fun EditAlarmScreen(
    initial: Alarm?,
    repository: AlarmRepository,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // ---------------------------------------------------------------- 入力状態
    val now = remember { Calendar.getInstance() }
    var hour by remember { mutableIntStateOf(initial?.hour ?: now.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(initial?.minute ?: now.get(Calendar.MINUTE)) }
    var days by remember {
        mutableStateOf(initial?.let { Alarm.daysFromMask(it.daysOfWeekMask) } ?: emptySet())
    }
    val labelState = rememberTextFieldState(initial?.label ?: "")

    val methods = initial?.dismissMethods ?: DismissMethod.MATH
    var useMath by remember { mutableStateOf((methods and DismissMethod.MATH) != 0) }
    var useShake by remember { mutableStateOf((methods and DismissMethod.SHAKE) != 0) }
    var useQr by remember { mutableStateOf((methods and DismissMethod.QR) != 0) }

    val mathTypes = initial?.mathTypes ?: MathType.ADD_1_1.bit
    var mathAdd11 by remember { mutableStateOf((mathTypes and MathType.ADD_1_1.bit) != 0) }
    var mathAdd21 by remember { mutableStateOf((mathTypes and MathType.ADD_2_1.bit) != 0) }
    var mathMul21 by remember { mutableStateOf((mathTypes and MathType.MUL_2_1.bit) != 0) }

    var shakeThreshold by remember { mutableIntStateOf(initial?.shakeThreshold ?: 30) }
    var soundUri by remember { mutableStateOf(initial?.soundUri ?: Alarm.PRESET_DISSONANCE_URI) }

    val soundsFlow = remember { repository.observeCustomSounds() }
    val customSounds by soundsFlow.collectAsState(initial = emptyList())

    // ---------------------------------------------------------------- 権限・ファイル選択
    fun hasCameraPermission() = ContextCompat.checkSelfPermission(
        context, Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            useQr = false
            Toast.makeText(context, R.string.qr_camera_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            val name = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "カスタム音源"
            scope.launch {
                repository.addCustomSound(CustomSound(uri = uri.toString(), displayName = name))
                soundUri = uri.toString()
            }
        }
    }

    // ---------------------------------------------------------------- 保存
    fun save() {
        var methodMask = 0
        if (useMath) methodMask = methodMask or DismissMethod.MATH
        if (useShake) methodMask = methodMask or DismissMethod.SHAKE
        if (useQr) methodMask = methodMask or DismissMethod.QR
        if (methodMask == 0) {
            Toast.makeText(context, R.string.error_select_dismiss_method, Toast.LENGTH_SHORT).show()
            return
        }

        var mathMask = 0
        if (mathAdd11) mathMask = mathMask or MathType.ADD_1_1.bit
        if (mathAdd21) mathMask = mathMask or MathType.ADD_2_1.bit
        if (mathMul21) mathMask = mathMask or MathType.MUL_2_1.bit
        if (useMath && mathMask == 0) {
            Toast.makeText(context, R.string.error_select_math_type, Toast.LENGTH_SHORT).show()
            return
        }
        if (useQr && !hasCameraPermission()) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }

        scope.launch {
            val base = initial ?: Alarm(hour = hour, minute = minute)
            val alarm = base.copy(
                hour = hour,
                minute = minute,
                daysOfWeekMask = Alarm.maskOf(days),
                label = labelState.text.toString(),
                dismissMethods = methodMask,
                mathTypes = if (mathMask == 0) MathType.ADD_1_1.bit else mathMask,
                shakeThreshold = shakeThreshold,
                soundUri = soundUri,
                enabled = true
            )
            val newId = repository.save(alarm)
            val saved = if (alarm.id == 0L) alarm.copy(id = newId) else alarm
            AlarmScheduler.schedule(context.applicationContext, saved)
            onClose()
        }
    }

    // ---------------------------------------------------------------- UI
    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = stringResource(R.string.edit_alarm_title),
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.padding(start = 12.dp)) {
                        Text(text = "✕", fontSize = 20.sp)
                    }
                }
            )
        }
    ) { padding ->
        // Scaffold の仕様どおり、padding はスクロール領域本体ではなくその子に適用する
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .padding(horizontal = 16.dp)
            ) {
                // ---- 時刻（iPhone のアラームのようなホイール式）
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NumberPicker(
                            value = hour,
                            onValueChange = { hour = it },
                            range = 0..23,
                            label = { String.format("%02d", it) },
                            wrapAround = true,
                            modifier = Modifier.width(96.dp)
                        )
                        Text(
                            text = ":",
                            fontSize = 36.sp,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        NumberPicker(
                            value = minute,
                            onValueChange = { minute = it },
                            range = 0..59,
                            label = { String.format("%02d", it) },
                            wrapAround = true,
                            modifier = Modifier.width(96.dp)
                        )
                    }
                }

                // ---- ラベル
                Spacer(modifier = Modifier.height(12.dp))
                TextField(
                    state = labelState,
                    label = stringResource(R.string.label_hint),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth()
                )

                // ---- 繰り返す曜日
                SectionTitle(stringResource(R.string.repeat_days))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DayLabels.forEach { (day, labelRes) ->
                        val selected = day in days
                        Button(
                            onClick = { days = if (selected) days - day else days + day },
                            modifier = Modifier.weight(1f),
                            minWidth = 0.dp,
                            minHeight = 44.dp,
                            cornerRadius = 12.dp,
                            insideMargin = PaddingValues(0.dp),
                            colors = if (selected) primaryButtonColors() else ButtonDefaults.buttonColors()
                        ) {
                            Text(text = stringResource(labelRes), fontSize = 15.sp)
                        }
                    }
                }

                // ---- 解除方法
                SectionTitle(stringResource(R.string.dismiss_method))
                Card(modifier = Modifier.fillMaxWidth()) {
                    CheckRow(
                        title = stringResource(R.string.dismiss_math),
                        checked = useMath,
                        onCheckedChange = { useMath = it }
                    )
                    if (useMath) {
                        Column(modifier = Modifier.padding(start = 16.dp)) {
                            Text(
                                text = stringResource(R.string.math_types_hint),
                                fontSize = 13.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(start = 16.dp, bottom = 4.dp)
                            )
                            CheckRow(
                                title = stringResource(R.string.math_add_1_1),
                                checked = mathAdd11,
                                onCheckedChange = { mathAdd11 = it }
                            )
                            CheckRow(
                                title = stringResource(R.string.math_add_2_1),
                                checked = mathAdd21,
                                onCheckedChange = { mathAdd21 = it }
                            )
                            CheckRow(
                                title = stringResource(R.string.math_mul_2_1),
                                checked = mathMul21,
                                onCheckedChange = { mathMul21 = it }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    CheckRow(
                        title = stringResource(R.string.dismiss_shake),
                        checked = useShake,
                        onCheckedChange = { useShake = it }
                    )
                    if (useShake) {
                        Column(modifier = Modifier.padding(start = 32.dp, end = 16.dp, bottom = 12.dp)) {
                            Text(
                                text = stringResource(R.string.shake_threshold_label, shakeThreshold),
                                fontSize = 14.sp
                            )
                            Slider(
                                value = shakeThreshold.toFloat(),
                                onValueChange = { shakeThreshold = it.roundToInt() },
                                valueRange = 5f..100f,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    CheckRow(
                        title = stringResource(R.string.dismiss_qr),
                        summary = stringResource(R.string.dismiss_qr_desc),
                        checked = useQr,
                        onCheckedChange = { checked ->
                            useQr = checked
                            // QR を選んだ瞬間にカメラの許可を求める
                            if (checked && !hasCameraPermission()) {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                    )
                }
                Text(
                    text = stringResource(R.string.dismiss_hint),
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)
                )

                // ---- アラーム音
                SectionTitle(stringResource(R.string.sound_label))
                Card(modifier = Modifier.fillMaxWidth()) {
                    SoundRow(
                        title = stringResource(R.string.sound_preset_dissonance),
                        selected = soundUri == Alarm.PRESET_DISSONANCE_URI,
                        onSelect = { soundUri = Alarm.PRESET_DISSONANCE_URI }
                    )
                    customSounds.forEach { sound ->
                        SoundRow(
                            title = sound.displayName,
                            selected = soundUri == sound.uri,
                            onSelect = { soundUri = sound.uri }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { openDocumentLauncher.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.add_custom_sound))
                }

                // ---- 保存
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { save() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = primaryButtonColors()
                ) {
                    Text(text = stringResource(R.string.save), fontSize = 17.sp)
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun SoundRow(title: String, selected: Boolean, onSelect: () -> Unit) {
    BasicComponent(
        title = title,
        endActions = { RadioButton(selected = selected, onClick = onSelect) },
        onClick = onSelect
    )
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
        }
    }
    return null
}
