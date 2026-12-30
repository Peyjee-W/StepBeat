package com.stepbeat.app.core.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * 纯 Kotlin 内存中合成 44.1kHz 16-bit Mono PCM 节拍与互动音效，零外部音频文件依赖。
 * - 支持常规滴声 / 木鱼 / 机械节拍器
 * - 支持「音游电子鼓点」：左脚底鼓、右脚军鼓+沙锤、整层清脆和弦琶音
 * - 支持「丧尸逃生警报」「高空风声」「练后拉伸柔和提示音」
 */
object BeatSoundSynthesizer {
    const val SAMPLE_RATE = 44_100
    private const val TWO_PI = 2.0 * PI

    data class TimbreSamples(
        val leftBeat: ShortArray,
        val rightBeat: ShortArray,
        val floorAccent: ShortArray,
    )

    fun synthesize(timbre: SoundTimbre): TimbreSamples {
        return when (timbre) {
            SoundTimbre.ELECTRONIC -> {
                val reg = renderRichTone(freqHz = 700.0, durationMs = 65, decayTauSec = 0.020, gain = 0.95)
                TimbreSamples(
                    leftBeat = reg,
                    rightBeat = reg,
                    floorAccent = buildElectronicAccent(),
                )
            }
            SoundTimbre.ELECTRO_GROOVE -> TimbreSamples(
                leftBeat = buildGrooveKick(),
                rightBeat = buildGrooveSnareHat(),
                floorAccent = buildFloorChordArpeggio(),
            )
            SoundTimbre.WOODBLOCK -> {
                val reg = renderWoodblockHit(baseFreqHz = 520.0, durationMs = 70, gain = 0.96)
                TimbreSamples(
                    leftBeat = reg,
                    rightBeat = renderWoodblockHit(baseFreqHz = 560.0, durationMs = 65, gain = 0.94),
                    floorAccent = buildWoodblockAccent(),
                )
            }
            SoundTimbre.MECHANICAL -> {
                val reg = buildMechanicalRegular()
                TimbreSamples(
                    leftBeat = reg,
                    rightBeat = reg,
                    floorAccent = buildMechanicalAccent(),
                )
            }
        }
    }

    /** 乘梯缓冲 / 换档最后 3 秒倒计时提示音 */
    fun synthesizeCountdownBeep(): ShortArray {
        return renderRichTone(freqHz = 960.0, durationMs = 55, decayTauSec = 0.018, gain = 0.80)
    }

    /** 丧尸逃生冲刺警报：低沉急促双警报 + 逼近脚步声 */
    fun synthesizeZombieAlarm(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 650) / 1000
        val out = ShortArray(totalSamples)
        var seed = 0x13579bdfL
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            // 急促双音警报扫频 (520Hz <-> 760Hz)
            val lfo = if ((t * 6.0).toInt() % 2 == 0) 520.0 else 760.0
            val alarmEnv = exp(-((t % 0.16) / 0.09)) * 0.70
            val alarm = (sin(TWO_PI * lfo * t) * 0.7 + sin(TWO_PI * lfo * 1.5 * t) * 0.3) * alarmEnv

            // 身后急促脚步低频闷响
            val stepPhase = t % 0.18
            seed = seed * 6364136223846793005L + 1442695040888963407L
            val noise = ((seed ushr 33).toInt() / Int.MAX_VALUE.toDouble()) * 2.0 - 1.0
            val footstep = (sin(TWO_PI * 110.0 * stepPhase) * 0.6 + noise * 0.4) * exp(-stepPhase / 0.025) * 0.45

            val fadeOut = if (t > 0.58) ((0.65 - t) / 0.07).coerceIn(0.0, 1.0) else 1.0
            out[i] = floatToPcm16((alarm + footstep) * fadeOut * 0.92)
        }
        return out
    }

    /** 拟真高空风声轻拂（随海拔升高触发氛围声景） */
    fun synthesizeAltitudeWindBurst(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 900) / 1000
        val out = ShortArray(totalSamples)
        var seed = 0x2468ace1L
        var lp = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            seed = seed * 6364136223846793005L + 1442695040888963407L
            val white = ((seed ushr 33).toInt() / Int.MAX_VALUE.toDouble()) * 2.0 - 1.0
            // 简单一阶低通模拟柔和风声
            lp = lp * 0.92 + white * 0.08
            val env = sin(PI * (t / 0.90)).coerceAtLeast(0.0)
            val whistle = sin(TWO_PI * (340.0 + 45.0 * sin(TWO_PI * 1.4 * t)) * t) * 0.12
            out[i] = floatToPcm16((lp * 1.8 + whistle) * env * 0.55)
        }
        return out
    }

    /** 练后 3 分钟拉伸柔和颂钵切换提示音 */
    fun synthesizeStretchChime(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 420) / 1000
        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = min(1.0, t / 0.010)
            val env = exp(-t / 0.14)
            val bell = sin(TWO_PI * 528.0 * t) * 0.65 +
                sin(TWO_PI * 792.0 * t) * 0.25 +
                sin(TWO_PI * 1056.0 * t) * 0.10
            out[i] = floatToPcm16(bell * attack * env * 0.85)
        }
        return out
    }

    /** 音游电子鼓点 - 左脚弹性 808 底鼓 */
    private fun buildGrooveKick(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 115) / 1000
        val out = ShortArray(totalSamples)
        var phase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 52.0 + 145.0 * exp(-t / 0.022)
            phase += TWO_PI * freq / SAMPLE_RATE
            val env = exp(-t / 0.042)
            val click = sin(TWO_PI * 1100.0 * t) * exp(-t / 0.004) * 0.35
            val body = sin(phase) * env * 0.92 + sin(phase * 2.0) * env * 0.22
            out[i] = floatToPcm16((body + click) * 0.96)
        }
        return out
    }

    /** 音游电子鼓点 - 右脚清脆军鼓 + 沙锤 Hi-Hat */
    private fun buildGrooveSnareHat(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 95) / 1000
        val out = ShortArray(totalSamples)
        var seed = 0x9e3779b9L
        var prevNoise = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            seed = seed * 6364136223846793005L + 1442695040888963407L
            val rawNoise = ((seed ushr 33).toInt() / Int.MAX_VALUE.toDouble()) * 2.0 - 1.0
            val hpNoise = rawNoise - prevNoise * 0.72
            prevNoise = rawNoise

            val body = sin(TWO_PI * 220.0 * t) * exp(-t / 0.018) * 0.52
            val snare = hpNoise * exp(-t / 0.026) * 0.55
            val hat = sin(TWO_PI * 6400.0 * t) * exp(-t / 0.014) * 0.16
            out[i] = floatToPcm16((body + snare + hat) * 0.95)
        }
        return out
    }

    /** 音游电子鼓点 - 整层完成清脆大九和弦琶音 (C5-E5-G5-B5) */
    private fun buildFloorChordArpeggio(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 987.77)
        val noteLenMs = 75
        val strideMs = 52
        val totalMs = strideMs * (notes.size - 1) + noteLenMs + 40
        val totalSamples = (SAMPLE_RATE * totalMs) / 1000
        val mix = DoubleArray(totalSamples)

        notes.forEachIndexed { idx, freq ->
            val startSample = (SAMPLE_RATE * idx * strideMs) / 1000
            val lenSamples = (SAMPLE_RATE * noteLenMs) / 1000
            for (j in 0 until lenSamples) {
                val pos = startSample + j
                if (pos >= totalSamples) break
                val t = j.toDouble() / SAMPLE_RATE
                val attack = min(1.0, t / 0.003)
                val env = exp(-t / 0.032)
                val tone = sin(TWO_PI * freq * t) * 0.75 + sin(TWO_PI * freq * 2.0 * t) * 0.25
                mix[pos] += tone * attack * env * 0.55
            }
        }
        return ShortArray(totalSamples) { i -> floatToPcm16(mix[i]) }
    }

    private fun buildElectronicAccent(): ShortArray {
        val tone1 = renderRichTone(freqHz = 1050.0, durationMs = 55, decayTauSec = 0.020, gain = 0.94)
        val gapSamples = (SAMPLE_RATE * 16) / 1000
        val tone2 = renderRichTone(freqHz = 1480.0, durationMs = 80, decayTauSec = 0.026, gain = 0.98)
        val out = ShortArray(tone1.size + gapSamples + tone2.size)
        tone1.copyInto(out, 0)
        tone2.copyInto(out, tone1.size + gapSamples)
        return out
    }

    private fun buildWoodblockAccent(): ShortArray {
        val hit1 = renderWoodblockHit(baseFreqHz = 620.0, durationMs = 60, gain = 0.92)
        val gapSamples = (SAMPLE_RATE * 14) / 1000
        val hit2 = renderWoodblockHit(baseFreqHz = 780.0, durationMs = 75, gain = 0.98)
        val out = ShortArray(hit1.size + gapSamples + hit2.size)
        hit1.copyInto(out, 0)
        hit2.copyInto(out, hit1.size + gapSamples)
        return out
    }

    private fun buildMechanicalRegular(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 38) / 1000
        val out = ShortArray(totalSamples)
        var seed = 0x517cc1b7L
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = min(1.0, t / 0.0008)
            val bodyEnv = exp(-t / 0.007)
            val clickEnv = exp(-t / 0.0018)
            seed = seed * 6364136223846793005L + 1442695040888963407L
            val noise = ((seed ushr 33).toInt() / Int.MAX_VALUE.toDouble()) * 2.0 - 1.0
            val tone = sin(TWO_PI * 1800.0 * t) * 0.72 + sin(TWO_PI * 3200.0 * t) * 0.28
            val sample = (tone * bodyEnv * 0.85 + noise * clickEnv * 0.35) * attack * 0.96
            out[i] = floatToPcm16(sample)
        }
        return out
    }

    private fun buildMechanicalAccent(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 115) / 1000
        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = min(1.0, t / 0.0012)
            val env = exp(-t / 0.032)
            val bell = sin(TWO_PI * 2400.0 * t) * 0.65 +
                sin(TWO_PI * 3600.0 * t) * 0.25 +
                sin(TWO_PI * 4800.0 * t) * 0.10
            out[i] = floatToPcm16(bell * env * attack * 0.96)
        }
        return out
    }

    private fun renderRichTone(
        freqHz: Double,
        durationMs: Int,
        decayTauSec: Double,
        gain: Double,
    ): ShortArray {
        val totalSamples = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(totalSamples)
        val attackSec = 0.002
        val releaseStart = (totalSamples * 0.85).toInt()
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = min(1.0, t / attackSec)
            val decay = exp(-t / decayTauSec)
            val tailFade = if (i >= releaseStart) {
                (totalSamples - i).toDouble() / (totalSamples - releaseStart).coerceAtLeast(1)
            } else {
                1.0
            }
            val wave = sin(TWO_PI * freqHz * t) * 0.78 + sin(TWO_PI * freqHz * 2.0 * t) * 0.22
            out[i] = floatToPcm16(wave * attack * decay * tailFade * gain)
        }
        return out
    }

    private fun renderWoodblockHit(
        baseFreqHz: Double,
        durationMs: Int,
        gain: Double,
    ): ShortArray {
        val totalSamples = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = min(1.0, t / 0.0015)
            val mainEnv = exp(-t / 0.018)
            val overtoneEnv = exp(-t / 0.008)
            val transient = sin(TWO_PI * baseFreqHz * 3.1 * t) * exp(-t / 0.0025) * 0.32
            val fundamental = sin(TWO_PI * baseFreqHz * t) * mainEnv * 0.70
            val harmonic = sin(TWO_PI * (baseFreqHz * 2.02) * t) * overtoneEnv * 0.30
            out[i] = floatToPcm16((fundamental + harmonic + transient) * attack * gain)
        }
        return out
    }

    private fun floatToPcm16(value: Double): Short {
        val clamped = value.coerceIn(-1.0, 1.0)
        return (clamped * Short.MAX_VALUE).toInt().toShort()
    }
}
