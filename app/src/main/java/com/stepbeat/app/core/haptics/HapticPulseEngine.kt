package com.stepbeat.app.core.haptics

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * 精准触觉反馈引擎：
 * - 普通步 30ms 干脆短震，整层重音 65ms 强震
 * - 显式指定 USAGE_ALARM / USAGE_MEDIA 震动属性，防止 Android 13+ 与国产 ROM 在关闭触摸反馈或锁屏时静默拦截震动
 */
class HapticPulseEngine(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val regularEffect = VibrationEffect.createOneShot(30L, 210)
    private val accentEffect = VibrationEffect.createOneShot(65L, 255)
    private val doublePatEffect = VibrationEffect.createWaveform(
        longArrayOf(0L, 45L, 70L, 55L),
        intArrayOf(0, 190, 0, 230),
        -1,
    )

    private val legacyAudioAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun pulse(isFloorAccent: Boolean) {
        vibrateWithAttributes(if (isFloorAccent) accentEffect else regularEffect)
    }

    /** 搭子在共爬房间「拍一拍加油」时的轻微双震动反馈 */
    fun doublePatPulse() {
        vibrateWithAttributes(doublePatEffect)
    }

    private fun vibrateWithAttributes(effect: VibrationEffect) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                v.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(effect, legacyAudioAttrs)
            }
        } catch (_: Exception) {
        }
    }
}
