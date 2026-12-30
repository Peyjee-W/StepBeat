package com.stepbeat.app.core.engine

import kotlin.math.roundToInt

/**
 * Level 1 (24 SPM) - Level 20 (155 SPM) 精确线性映射，
 * Level 8 严格等于 72 SPM（对齐图 2 仪表盘设计）。
 */
data class LevelSpec(
    val level: Int,
    val spm: Int,
    val zoneLabel: String,
) {
    val intervalNanos: Long
        get() = 60_000_000_000L / spm

    val isPeakIntensity: Boolean
        get() = level >= 12

    companion object {
        const val MIN_LEVEL = 1
        const val MAX_LEVEL = 20

        val ALL: List<LevelSpec> = (MIN_LEVEL..MAX_LEVEL).map { lvl ->
            val spm = (24.0 + (lvl - 1) * (155.0 - 24.0) / 19.0).roundToInt()
            val zone = when (lvl) {
                in 1..3 -> "热身恢复"
                in 4..7 -> "稳态燃脂"
                in 8..10 -> "有氧耐力"
                11 -> "进阶强化"
                in 12..13 -> "高强峰值"
                in 14..15 -> "乳酸阈值"
                in 16..18 -> "极速冲刺"
                else -> "极限冲刺"
            }
            LevelSpec(level = lvl, spm = spm, zoneLabel = zone)
        }

        fun of(level: Int): LevelSpec {
            return ALL[(level.coerceIn(MIN_LEVEL, MAX_LEVEL)) - 1]
        }
    }
}
