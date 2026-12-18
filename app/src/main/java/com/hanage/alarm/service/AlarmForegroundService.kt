package com.hanage.alarm.service

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.hanage.alarm.HanageApp
import com.hanage.alarm.R
import com.hanage.alarm.data.Alarm
import com.hanage.alarm.data.AlarmRepository
import com.hanage.alarm.data.DismissStage
import com.hanage.alarm.receiver.AlarmReceiver
import com.hanage.alarm.sensor.ShakeDetector
import com.hanage.alarm.ui.AlarmRingActivity
import com.hanage.alarm.util.AlarmScheduler
import com.hanage.alarm.util.RingState
import com.hanage.alarm.util.VolumeLockManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AlarmForegroundService : Service() {

    private lateinit var prefs: SharedPreferences
    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaPlayer: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var volumeLockManager: VolumeLockManager? = null
    private var shakeDetector: ShakeDetector? = null

    private var currentAlarm: Alarm? = null

    /** このアラームで解除に必要なステージ（MATH → SHAKE → QR の順）と、現在のステージ番号 */
    private var stages: List<DismissStage> = emptyList()
    private var stageIndex = 0

    /** 「他のアプリの上に重ねて表示」権限があるとき、画面起動の直前だけ出す1x1の透明ウィンドウ */
    private var overlayAnchor: View? = null
    private val removeOverlayRunnable = Runnable { removeOverlayAnchor() }

    /** 鳴動画面が見えていなければ、一定間隔で前面に出し直す */
    private val watchdog = object : Runnable {
        override fun run() {
            val alarm = currentAlarm ?: return
            if (!RingState.activityVisible) launchRingActivity(alarm.id)
            mainHandler.postDelayed(this, WATCHDOG_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(RingState.PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val alarmIdFromIntent = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L

        when (action) {
            ACTION_RING -> startRinging(
                alarmIdFromIntent,
                resume = intent?.getBooleanExtra(EXTRA_RESUME, false) == true
            )
            ACTION_STAGE_CLEARED -> onStageCleared(intent?.getStringExtra(EXTRA_STAGE))
            ACTION_STOP -> stopRinging()
            null -> {
                // システムに殺された後、START_STICKY により intent=null で再起動されたケース。
                // 直前まで鳴動していたアラームIDと解除の進み具合を復元して鳴動を再開する。
                val savedId = prefs.getLong(RingState.KEY_RINGING_ALARM_ID, -1L)
                if (savedId != -1L) startRinging(savedId, resume = true) else stopSelf()
            }
        }
        return START_STICKY
    }

    private fun startRinging(alarmId: Long, resume: Boolean) {
        if (alarmId == -1L) {
            stopSelf()
            return
        }

        // startForegroundService() の直後は必ず 5〜10 秒以内に startForeground() を呼ぶ必要がある
        startForeground(NOTIF_ID, buildNotification(alarmId))

        // すでに同じアラームを鳴動中（タスクキル直後の自己再起動など）なら、音をやり直さず画面だけ前面に戻す
        if (currentAlarm?.id == alarmId) {
            launchRingActivity(alarmId)
            return
        }

        prefs.edit().putLong(RingState.KEY_RINGING_ALARM_ID, alarmId).apply()
        if (!resume) prefs.edit().putInt(RingState.KEY_STAGE_INDEX, 0).apply()

        serviceScope.launch {
            val alarm = AlarmRepository(applicationContext).getById(alarmId)
            withContext(Dispatchers.Main) {
                if (alarm == null) abortRinging() else beginRinging(alarm, resume)
            }
        }
    }

    private fun beginRinging(alarm: Alarm, resume: Boolean) {
        currentAlarm = alarm
        stages = alarm.stages()
        stageIndex = if (resume) {
            prefs.getInt(RingState.KEY_STAGE_INDEX, 0).coerceIn(0, stages.lastIndex)
        } else 0
        prefs.edit().putInt(RingState.KEY_STAGE_INDEX, stageIndex).apply()

        acquireWakeLock()
        startPlayback(alarm)
        volumeLockManager = VolumeLockManager(applicationContext).also { it.lock() }
        enterStage()
        launchRingActivity(alarm.id)

        mainHandler.removeCallbacks(watchdog)
        mainHandler.postDelayed(watchdog, WATCHDOG_INTERVAL_MS)
    }

    /** 対象のアラームが見つからない（削除済み等）場合に、通知だけが残らないよう片付ける */
    private fun abortRinging() {
        prefs.edit().remove(RingState.KEY_RINGING_ALARM_ID).remove(RingState.KEY_STAGE_INDEX).apply()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * 鳴動画面を前面に出す。
     * Android 10+ はバックグラウンドからの Activity 起動が制限されるが、
     * 「他のアプリの上に重ねて表示」権限があり、かつ自アプリのオーバーレイウィンドウが
     * 表示されている間は起動が許可されるため、起動の直前に透明な1x1ウィンドウを出す。
     */
    private fun launchRingActivity(alarmId: Long) {
        mainHandler.post {
            addOverlayAnchor()
            mainHandler.postDelayed({
                val intent = Intent(applicationContext, AlarmRingActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                }
                try {
                    startActivity(intent)
                } catch (_: Exception) {
                    // 起動が拒否された場合は、通知の fullScreenIntent がロック画面上への表示を担う。
                }
            }, ANCHOR_LAUNCH_DELAY_MS)
            mainHandler.removeCallbacks(removeOverlayRunnable)
            mainHandler.postDelayed(removeOverlayRunnable, ANCHOR_LIFETIME_MS)
        }
    }

    private fun addOverlayAnchor() {
        if (overlayAnchor != null) return
        if (!Settings.canDrawOverlays(this)) return
        try {
            val view = View(this)
            val params = WindowManager.LayoutParams(
                1, 1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            )
            (getSystemService(Context.WINDOW_SERVICE) as WindowManager).addView(view, params)
            overlayAnchor = view
        } catch (_: Exception) { /* 権限が無い・追加に失敗した場合は通常の起動にフォールバック */ }
    }

    private fun removeOverlayAnchor() {
        val view = overlayAnchor ?: return
        overlayAnchor = null
        try {
            (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(view)
        } catch (_: Exception) { }
    }

    private fun startPlayback(alarm: Alarm) {
        val uri = resolveSoundUri(alarm)
        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            try {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(applicationContext, uri)
                isLooping = true
                prepare()
                start()
            } catch (e: Exception) {
                // カスタム音源の権限切れ等で再生できない場合はプリセットにフォールバック
                try {
                    reset()
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(applicationContext, presetSoundUri())
                    isLooping = true
                    prepare()
                    start()
                } catch (_: Exception) { /* 再生自体を諦める（バイブ・画面表示は継続） */ }
            }
        }
    }

    private fun resolveSoundUri(alarm: Alarm): Uri =
        if (alarm.soundUri == Alarm.PRESET_DISSONANCE_URI) presetSoundUri() else Uri.parse(alarm.soundUri)

    private fun presetSoundUri(): Uri =
        Uri.parse("android.resource://$packageName/${R.raw.alarm_preset_dissonance}")

    /** 現在のステージに入る。シェイクのステージならセンサーを開始する。 */
    private fun enterStage() {
        shakeDetector?.stop()
        shakeDetector = null

        val alarm = currentAlarm ?: return
        if (stages.getOrNull(stageIndex) == DismissStage.SHAKE) {
            shakeDetector = ShakeDetector(
                context = applicationContext,
                onCountChanged = { count -> broadcastShakeCount(count, alarm.shakeThreshold) },
                onThresholdReached = { mainHandler.post { onStageCleared(DismissStage.SHAKE.name) } },
                threshold = alarm.shakeThreshold
            ).also { it.start() }
        }
    }

    private fun broadcastShakeCount(count: Int, threshold: Int) {
        val intent = Intent(ACTION_SHAKE_UPDATE).apply {
            setPackage(packageName)
            putExtra(EXTRA_SHAKE_COUNT, count)
            putExtra(EXTRA_SHAKE_THRESHOLD, threshold)
        }
        sendBroadcast(intent)
    }

    /** AlarmRingActivity から「このステージをクリアした」と通知された時に呼ばれる */
    private fun onStageCleared(stageName: String?) {
        if (currentAlarm == null) return
        // 二重送信（QRを連続検出した等）で、2つ先のステージまで飛ばないよう現在のステージと照合する
        if (stages.getOrNull(stageIndex)?.name != stageName) return
        advanceStage()
    }

    private fun advanceStage() {
        if (currentAlarm == null) return
        val next = stageIndex + 1
        if (next >= stages.size) {
            stopRinging()
            return
        }
        stageIndex = next
        prefs.edit().putInt(RingState.KEY_STAGE_INDEX, next).apply()
        enterStage()
        sendBroadcast(Intent(ACTION_STAGE_CHANGED).apply { setPackage(packageName) })
    }

    private fun stopRinging() {
        prefs.edit()
            .remove(RingState.KEY_RINGING_ALARM_ID)
            .remove(RingState.KEY_STAGE_INDEX)
            .apply()

        mainHandler.removeCallbacks(watchdog)
        mainHandler.removeCallbacks(removeOverlayRunnable)
        removeOverlayAnchor()

        shakeDetector?.stop()
        shakeDetector = null

        mediaPlayer?.let {
            try { it.stop() } catch (_: Exception) { }
            it.release()
        }
        mediaPlayer = null

        volumeLockManager?.unlock()
        volumeLockManager = null

        releaseWakeLock()

        // 次回に備えて繰り返しなしアラームは無効化し、繰り返しアラームは次回分を再スケジュールする
        currentAlarm?.let { alarm ->
            serviceScope.launch {
                val repository = AlarmRepository(applicationContext)
                if (alarm.hasAnyRepeatDay()) {
                    AlarmScheduler.schedule(applicationContext, alarm)
                } else {
                    repository.update(alarm.copy(enabled = false))
                }
            }
        }
        currentAlarm = null
        stages = emptyList()

        val stopActivityIntent = Intent(AlarmRingActivity.ACTION_FINISH).apply { setPackage(packageName) }
        sendBroadcast(stopActivityIntent)

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // タスクキル（最近使ったアプリからのスワイプ）された際、まだ鳴動中であれば
        // AlarmManager 経由で即座に自分自身（AlarmReceiver）を再起動し、鳴動を継続させる。
        val ringingId = prefs.getLong(RingState.KEY_RINGING_ALARM_ID, -1L)
        if (ringingId != -1L) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val restartIntent = Intent(applicationContext, AlarmReceiver::class.java).apply {
                action = AlarmScheduler.ACTION_RING
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, ringingId)
                putExtra(EXTRA_RESUME, true) // 解除の進み具合は保持する
            }
            val pi = PendingIntent.getBroadcast(
                applicationContext, RESTART_REQUEST_CODE, restartIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = SystemClock.elapsedRealtime() + 500
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } catch (_: SecurityException) {
                // 正確なアラームの許可が外されている場合は、精度の低い予約で代替する
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            }
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "HanageAlarm:RingWakeLock"
        ).apply { acquire(10 * 60 * 1000L /*最大10分の保険*/) }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun buildNotification(alarmId: Long): Notification {
        val fullScreenIntent = Intent(applicationContext, AlarmRingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            applicationContext, alarmId.toInt(), fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(applicationContext, HanageApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(getString(R.string.notif_ringing_title))
            .setContentText(getString(R.string.notif_ringing_text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacks(watchdog)
        mainHandler.removeCallbacks(removeOverlayRunnable)
        removeOverlayAnchor()
        // serviceScope は stopRinging() 内で起動した DB 更新が完了できるよう、あえてキャンセルしない
    }

    companion object {
        const val ACTION_RING = "com.hanage.alarm.action.SERVICE_RING"
        const val ACTION_STOP = "com.hanage.alarm.action.SERVICE_STOP"
        const val ACTION_STAGE_CLEARED = "com.hanage.alarm.action.STAGE_CLEARED"
        const val ACTION_STAGE_CHANGED = "com.hanage.alarm.action.STAGE_CHANGED"
        const val ACTION_SHAKE_UPDATE = "com.hanage.alarm.action.SHAKE_UPDATE"
        const val EXTRA_SHAKE_COUNT = "extra_shake_count"
        const val EXTRA_SHAKE_THRESHOLD = "extra_shake_threshold"
        const val EXTRA_STAGE = "extra_stage"
        const val EXTRA_RESUME = "extra_resume"

        private const val NOTIF_ID = 42
        private const val RESTART_REQUEST_CODE = 9911
        private const val WATCHDOG_INTERVAL_MS = 3000L
        private const val ANCHOR_LAUNCH_DELAY_MS = 150L
        private const val ANCHOR_LIFETIME_MS = 3000L

        fun stopIntent(context: Context): Intent =
            Intent(context, AlarmForegroundService::class.java).apply { action = ACTION_STOP }

        fun stageClearedIntent(context: Context, stage: DismissStage): Intent =
            Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_STAGE_CLEARED
                putExtra(EXTRA_STAGE, stage.name)
            }
    }
}
