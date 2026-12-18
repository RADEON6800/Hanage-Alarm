package com.hanage.alarm.data

/**
 * アラームの解除ステージ。複数選択した場合は MATH → SHAKE → QR の順に1つずつクリアしていく。
 */
enum class DismissStage { MATH, SHAKE, QR }

/** Alarm.dismissMethods に保存するビットマスクの定義 */
object DismissMethod {
    const val MATH = 1
    const val SHAKE = 2
    const val QR = 4

    fun stagesOf(mask: Int): List<DismissStage> {
        val list = mutableListOf<DismissStage>()
        if ((mask and MATH) != 0) list.add(DismissStage.MATH)
        if ((mask and SHAKE) != 0) list.add(DismissStage.SHAKE)
        if ((mask and QR) != 0) list.add(DismissStage.QR)
        // 何も選ばれていない異常データでも解除不能にならないよう、計算問題にフォールバックする
        return list.ifEmpty { listOf(DismissStage.MATH) }
    }
}
