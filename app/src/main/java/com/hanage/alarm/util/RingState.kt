package com.hanage.alarm.util

import android.content.Context

/**
 * 鳴動中の状態（どのアラームが鳴っているか／何番目の解除ステージか）を
 * Service と Activity で共有するための入れ物。
 * プロセスごとキルされても復元できるよう SharedPreferences に保存する。
 */
object RingState {
    const val PREFS_NAME = "hanage_alarm_service_prefs"
    const val KEY_RINGING_ALARM_ID = "ringing_alarm_id"
    const val KEY_STAGE_INDEX = "ringing_stage_index"

    /** 鳴動画面が現在見えているか（見えていなければ Service が前面に出し直す） */
    @Volatile var activityVisible: Boolean = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ringingAlarmId(context: Context): Long = prefs(context).getLong(KEY_RINGING_ALARM_ID, -1L)

    fun stageIndex(context: Context): Int = prefs(context).getInt(KEY_STAGE_INDEX, 0)
}
