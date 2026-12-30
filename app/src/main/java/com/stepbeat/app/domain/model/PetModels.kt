package com.stepbeat.app.domain.model

import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class PetSpecies(val code: String, val displayName: String) {
    DOG("DOG", "线条小狗"),
    CAT("CAT", "线条小猫");

    companion object {
        fun fromCode(code: String?): PetSpecies = entries.firstOrNull { it.code == code } ?: DOG
    }
}

enum class PetAccessory(
    val id: String,
    val label: String,
    val unlockMeters: Int,
    val isEventLimited: Boolean = false,
) {
    HEADBAND("HEADBAND", "运动发带", 100),
    HEADPHONES("HEADPHONES", "蓝牙耳机", 200),
    SUNGLASSES("SUNGLASSES", "酷黑墨镜", 300),
    CAPE("CAPE", "超人披风", 400),
    TROPHY("TROPHY", "冠军奖杯", 500),
    ASTRONAUT_HELMET("ASTRONAUT_HELMET", "宇航员头盔（周末限定）", 0, isEventLimited = true);

    companion object {
        fun parseEquipped(csv: String): Set<PetAccessory> {
            if (csv.isBlank()) return emptySet()
            val ids = csv.split(",").map { it.trim() }.toSet()
            return entries.filter { it.id in ids }.toSet()
        }

        fun serializeEquipped(set: Set<PetAccessory>): String = set.joinToString(",") { it.id }
    }
}

enum class TerrariumAltitudeLayer(val label: String, val minMeters: Int) {
    ROOFTOP("城市屋顶", 0),
    CLOUDS("柔软云层", 100),
    STARRY("璀璨星空", 300),
    AURORA("梦幻极光", 600);

    companion object {
        fun forElevation(totalMeters: Double): TerrariumAltitudeLayer {
            return entries.lastOrNull { totalMeters >= it.minMeters } ?: ROOFTOP
        }
    }
}

enum class PetMood(val badge: String, val bubbleText: String) {
    CELEBRATING("今日已打卡 🎉", "今天超棒！汗巾戴好，明天继续一起冲！"),
    STRETCHING("热身等你中 🤸", "来活动一下脚踝，今天爬 5 层也不错哦~"),
    MISSING_YOU("委屈巴巴 🥺", "楼梯间在想你了…陪我爬几层嘛"),
}

data class PetCompanionState(
    val species: PetSpecies,
    val totalElevationMeters: Double,
    val mood: PetMood,
    val altitudeLayer: TerrariumAltitudeLayer,
    val unlockedAccessories: Set<PetAccessory>,
    val equippedAccessories: Set<PetAccessory>,
) {
    companion object {
        fun compute(
            speciesCode: String,
            equippedCsv: String,
            records: List<WorkoutRecordEntity>,
            astronautHelmetUnlocked: Boolean = false,
        ): PetCompanionState {
            val totalMeters = records.sumOf { it.elevationMeters }
            val species = PetSpecies.fromCode(speciesCode)
            val unlocked = PetAccessory.entries.filter { acc ->
                if (acc.isEventLimited) astronautHelmetUnlocked else totalMeters >= acc.unlockMeters
            }.toSet()
            val equipped = PetAccessory.parseEquipped(equippedCsv).intersect(unlocked)
            val layer = TerrariumAltitudeLayer.forElevation(totalMeters)

            val mood = if (records.isEmpty()) {
                PetMood.STRETCHING
            } else {
                val zone = ZoneId.systemDefault()
                val latestDate = Instant.ofEpochMilli(records.maxOf { it.startedAtMillis }).atZone(zone).toLocalDate()
                val daysAgo = ChronoUnit.DAYS.between(latestDate, LocalDate.now(zone)).coerceAtLeast(0L)
                when {
                    daysAgo == 0L -> PetMood.CELEBRATING
                    daysAgo in 1L..2L -> PetMood.STRETCHING
                    else -> PetMood.MISSING_YOU
                }
            }

            return PetCompanionState(
                species = species,
                totalElevationMeters = totalMeters,
                mood = mood,
                altitudeLayer = layer,
                unlockedAccessories = unlocked,
                equippedAccessories = equipped,
            )
        }
    }
}
