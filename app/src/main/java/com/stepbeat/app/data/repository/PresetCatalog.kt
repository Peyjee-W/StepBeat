package com.stepbeat.app.data.repository

import kotlin.math.roundToInt

enum class PresetCourseCategory(val label: String) {
    FAT_BURN("燃脂"),
    HIIT("HIIT"),
    CLIMB("登山"),
    STORY("剧情"),
}

data class PresetCourseSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: PresetCourseCategory,
    val levelRangeLabel: String,
    val defaultDurationMinutes: Int,
    val isZombieMode: Boolean = false,
    private val curveGenerator: (Int) -> List<Int>,
) {
    fun generateMinuteLevels(durationMinutes: Int): List<Int> = curveGenerator(durationMinutes)
}

data class LandmarkSpec(
    val id: String,
    val name: String,
    val city: String,
    val heightMeters: Int,
    val targetFloors: Int,
    val defaultLevel: Int,
    val isFantasyWorld: Boolean = false,
)

object PresetCatalog {

    const val DEFAULT_LANDMARK_ID = "oriental_pearl"

    val PRESET_COURSES: List<PresetCourseSpec> = listOf(
        PresetCourseSpec(
            id = "fat_burn_wave",
            name = "燃脂波浪",
            subtitle = "波浪式稳态燃脂，兼顾心率与耐力",
            category = PresetCourseCategory.FAT_BURN,
            levelRangeLabel = "Level 4-10",
            defaultDurationMinutes = 20,
            curveGenerator = { minutes ->
                val wave = listOf(4, 6, 8, 10, 8, 6, 5, 7, 9, 10, 8, 6)
                List(minutes) { idx ->
                    when {
                        idx == 0 -> 4
                        idx == minutes - 1 -> 4
                        else -> wave[idx % wave.size]
                    }
                }
            },
        ),
        PresetCourseSpec(
            id = "zombie_escape",
            name = "🧟 丧尸逃生 HIIT",
            subtitle = "楼梯间沉浸剧情：每 90 秒触发 30 秒丧尸追逐冲刺警报！",
            category = PresetCourseCategory.STORY,
            levelRangeLabel = "Level 6-16",
            defaultDurationMinutes = 15,
            isZombieMode = true,
            curveGenerator = { minutes ->
                List(minutes) { idx ->
                    when {
                        idx == 0 -> 6
                        idx == minutes - 1 -> 5
                        else -> 7 + (idx % 3)
                    }
                }
            },
        ),
        PresetCourseSpec(
            id = "hiit_sprint",
            name = "HIIT 间歇冲刺",
            subtitle = "高强冲刺与低速恢复交替，高效后燃",
            category = PresetCourseCategory.HIIT,
            levelRangeLabel = "Level 5-15",
            defaultDurationMinutes = 15,
            curveGenerator = { minutes ->
                List(minutes) { idx ->
                    when {
                        idx == 0 -> 5
                        idx == minutes - 1 -> 4
                        idx % 3 == 1 -> 14 + ((idx / 3) % 2)
                        idx % 3 == 2 -> 6
                        else -> 8
                    }
                }
            },
        ),
        PresetCourseSpec(
            id = "mountain_climb",
            name = "登山爬坡",
            subtitle = "阶梯式逐级攀升登顶，最后 2 分钟缓降",
            category = PresetCourseCategory.CLIMB,
            levelRangeLabel = "Level 4-14",
            defaultDurationMinutes = 20,
            curveGenerator = { minutes ->
                List(minutes) { idx ->
                    val peakIdx = (minutes - 3).coerceAtLeast(1)
                    if (idx <= peakIdx) {
                        val ratio = idx.toDouble() / peakIdx.toDouble()
                        (4 + ratio * 10.0).roundToInt().coerceIn(4, 14)
                    } else {
                        (8 - (idx - peakIdx) * 2).coerceAtLeast(4)
                    }
                }
            },
        ),
    )

    val LANDMARKS: List<LandmarkSpec> = listOf(
        LandmarkSpec(
            id = "oriental_pearl",
            name = "东方明珠",
            city = "上海",
            heightMeters = 468,
            targetFloors = 120,
            defaultLevel = 8,
        ),
        LandmarkSpec(
            id = "taipei_101",
            name = "台北 101",
            city = "台北",
            heightMeters = 508,
            targetFloors = 130,
            defaultLevel = 8,
        ),
        LandmarkSpec(
            id = "eiffel_tower",
            name = "埃菲尔铁塔",
            city = "巴黎",
            heightMeters = 330,
            targetFloors = 85,
            defaultLevel = 7,
        ),
        LandmarkSpec(
            id = "burj_khalifa",
            name = "哈利法塔",
            city = "迪拜",
            heightMeters = 828,
            targetFloors = 212,
            defaultLevel = 9,
        ),
        LandmarkSpec(
            id = "mount_everest",
            name = "珠穆朗玛峰",
            city = "世界之巅 · 支持好友组队",
            heightMeters = 8848,
            targetFloors = 2270,
            defaultLevel = 8,
            isFantasyWorld = true,
        ),
        LandmarkSpec(
            id = "mariana_trench",
            name = "马里亚纳海沟",
            city = "深渊逃生至海面",
            heightMeters = 10984,
            targetFloors = 2816,
            defaultLevel = 8,
            isFantasyWorld = true,
        ),
        LandmarkSpec(
            id = "space_elevator",
            name = "太空电梯",
            city = "直通近地轨道空间站",
            heightMeters = 35786,
            targetFloors = 9176,
            defaultLevel = 9,
            isFantasyWorld = true,
        ),
    )

    fun landmarkById(id: String): LandmarkSpec {
        return LANDMARKS.firstOrNull { it.id == id } ?: LANDMARKS.first()
    }
}
