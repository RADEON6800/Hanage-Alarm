package com.hanage.alarm.util

import kotlin.random.Random

/** 計算問題の種類。bit は Alarm.mathTypes のビットマスクに対応する。 */
enum class MathType(val bit: Int) {
    /** 1桁 + 1桁 の足し算 */
    ADD_1_1(1),
    /** 2桁 + 1桁 の足し算 */
    ADD_2_1(2),
    /** 2桁 × 1桁 の掛け算 */
    MUL_2_1(4);

    companion object {
        fun fromMask(mask: Int): List<MathType> = values().filter { (mask and it.bit) != 0 }
    }
}

data class MathChallenge(val question: String, val answer: Int) {
    companion object {
        /** 選択された種類（ビットマスク）の中からランダムに1種類を選んで出題する */
        fun generate(typesMask: Int): MathChallenge {
            val types = MathType.fromMask(typesMask).ifEmpty { listOf(MathType.ADD_1_1) }
            return when (types.random()) {
                MathType.ADD_1_1 -> {
                    val a = Random.nextInt(0, 10)
                    val b = Random.nextInt(0, 10)
                    MathChallenge("$a + $b = ?", a + b)
                }
                MathType.ADD_2_1 -> {
                    val a = Random.nextInt(10, 100)
                    val b = Random.nextInt(1, 10)
                    MathChallenge("$a + $b = ?", a + b)
                }
                MathType.MUL_2_1 -> {
                    val a = Random.nextInt(10, 100)
                    val b = Random.nextInt(2, 10)
                    MathChallenge("$a × $b = ?", a * b)
                }
            }
        }
    }
}
