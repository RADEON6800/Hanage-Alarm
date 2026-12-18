package com.hanage.alarm.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.hanage.alarm.R
import com.hanage.alarm.data.Alarm
import com.hanage.alarm.data.AlarmRepository
import com.hanage.alarm.ui.theme.HanageTheme
import com.hanage.alarm.util.AlarmScheduler
import com.hanage.alarm.util.PermissionHelper
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : ComponentActivity() {

    private lateinit var repository: AlarmRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        repository = AlarmRepository(applicationContext)

        setContent {
            HanageTheme {
                val flow = remember { repository.observeAlarms() }
                val alarms by flow.collectAsState(initial = emptyList())
                MainScreen(
                    alarms = alarms,
                    onAdd = { openEditor(null) },
                    onEdit = { openEditor(it.id) },
                    onToggle = { alarm, checked -> onToggleAlarm(alarm, checked) },
                    onDelete = { onDeleteAlarm(it) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // 案内の内容を増やしたとき（バージョンを上げたとき）は、既存ユーザーにも1度だけ再表示する
        val onboardingDone = prefs.getInt(KEY_ONBOARDING_VERSION, 0) >= CURRENT_ONBOARDING_VERSION
        val allGranted = PermissionHelper.hasNotificationPermission(this) &&
            PermissionHelper.hasExactAlarmPermission(this)
        if (!onboardingDone || !allGranted) {
            startActivity(Intent(this, OnboardingActivity::class.java))
        }
    }

    private fun openEditor(alarmId: Long?) {
        val intent = Intent(this, EditAlarmActivity::class.java)
        if (alarmId != null) intent.putExtra(EditAlarmActivity.EXTRA_ALARM_ID, alarmId)
        startActivity(intent)
    }

    private fun onToggleAlarm(alarm: Alarm, checked: Boolean) {
        lifecycleScope.launch {
            val updated = alarm.copy(enabled = checked)
            repository.update(updated)
            if (checked) {
                AlarmScheduler.schedule(applicationContext, updated)
            } else {
                AlarmScheduler.cancel(applicationContext, updated)
            }
        }
    }

    private fun onDeleteAlarm(alarm: Alarm) {
        lifecycleScope.launch {
            AlarmScheduler.cancel(applicationContext, alarm)
            repository.delete(alarm)
        }
    }

    companion object {
        const val PREFS_NAME = "hanage_main_prefs"
        const val KEY_ONBOARDING_VERSION = "onboarding_version"
        const val CURRENT_ONBOARDING_VERSION = 2
    }
}

@Composable
private fun MainScreen(
    alarms: List<Alarm>,
    onAdd: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onToggle: (Alarm, Boolean) -> Unit,
    onDelete: (Alarm) -> Unit
) {
    // 長押しした（削除の確認中の）アラームのID
    var confirmingDeleteId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = { SmallTopAppBar(title = stringResource(R.string.main_title)) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAdd,
                modifier = Modifier.padding(end = 20.dp, bottom = 20.dp)
            ) {
                Text(
                    text = "＋",
                    fontSize = 28.sp,
                    color = MiuixTheme.colorScheme.onPrimary
                )
            }
        }
    ) { padding ->
        if (alarms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.no_alarms),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(alarms, key = { it.id }) { alarm ->
                    AlarmCard(
                        alarm = alarm,
                        confirmingDelete = confirmingDeleteId == alarm.id,
                        onEdit = { onEdit(alarm) },
                        onToggle = { onToggle(alarm, it) },
                        onAskDelete = { confirmingDeleteId = alarm.id },
                        onCancelDelete = { confirmingDeleteId = null },
                        onConfirmDelete = {
                            confirmingDeleteId = null
                            onDelete(alarm)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: Alarm,
    confirmingDelete: Boolean,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onAskDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val timeColor = if (alarm.enabled) MiuixTheme.colorScheme.onSurface else summaryColor

    val repeatText = when {
        !alarm.hasAnyRepeatDay() -> stringResource(R.string.alarm_repeat_once)
        Alarm.daysFromMask(alarm.daysOfWeekMask).size == 7 -> stringResource(R.string.alarm_repeat_everyday)
        else -> DayLabels
            .filter { (day, _) -> alarm.isRepeatingOn(day) }
            .map { (_, res) -> stringResource(res) } // map は inline なので Composable を呼べる
            .joinToString(" ")
    }
    val summary = if (alarm.label.isBlank()) repeatText else "$repeatText ・ ${alarm.label}"

    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onEdit,
        onLongPress = onAskDelete
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = String.format("%02d:%02d", alarm.hour, alarm.minute),
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Medium,
                    color = timeColor
                )
                Text(text = summary, fontSize = 14.sp, color = summaryColor)
            }
            Switch(checked = alarm.enabled, onCheckedChange = onToggle)
        }

        if (confirmingDelete) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = onCancelDelete, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.btn_cancel))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onConfirmDelete,
                    modifier = Modifier.weight(1f),
                    colors = dangerButtonColors()
                ) {
                    Text(stringResource(R.string.delete))
                }
            }
        }
    }
}
