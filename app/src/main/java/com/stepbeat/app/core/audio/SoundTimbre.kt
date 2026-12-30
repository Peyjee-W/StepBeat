package com.stepbeat.app.core.audio

enum class SoundTimbre(val displayName: String, val subtitle: String, val shortLabel: String) {
    ELECTRONIC("电子清脆滴声", "700Hz 纯净电子滴声", "电子滴声"),
    ELECTRO_GROOVE("音游电子鼓点", "左脚底鼓 / 右脚军鼓（试听连奏两拍）", "电子鼓点"),
    WOODBLOCK("木鱼敲击声", "温润木腔敲击节奏", "木鱼声"),
    MECHANICAL("机械节拍器", "干脆利落发条咔嗒声", "机械节拍");

    fun next(): SoundTimbre {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromName(name: String?): SoundTimbre {
            return entries.firstOrNull { it.name == name } ?: ELECTRONIC
        }
    }
}
