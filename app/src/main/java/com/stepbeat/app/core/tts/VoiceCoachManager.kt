package com.stepbeat.app.core.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/**
 * Android 原生离线 TextToSpeech 播报器：
 * 仅在语音播报瞬间向系统申请 AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK 短时闪避，
 * 播报结束立刻释放，让网易云/QQ音乐/播客丝滑恢复音量。
 */
class VoiceCoachManager(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready: Boolean = false

    private val focusRequest: AudioFocusRequest = AudioFocusRequest.Builder(
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
    ).setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    ).setAcceptsDelayedFocusGain(false)
        .build()

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val langResult = engine.setLanguage(Locale.CHINA)
                ready = langResult != TextToSpeech.LANG_MISSING_DATA &&
                    langResult != TextToSpeech.LANG_NOT_SUPPORTED
                engine.setSpeechRate(1.08f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit

                    override fun onDone(utteranceId: String?) {
                        abandonDuckFocus()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        abandonDuckFocus()
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        abandonDuckFocus()
                    }
                })
            }
        }
    }

    fun speak(message: String) {
        if (!ready) return
        val engine = tts ?: return
        try {
            audioManager.requestAudioFocus(focusRequest)
            val id = UUID.randomUUID().toString()
            engine.speak(message, TextToSpeech.QUEUE_FLUSH, null, id)
        } catch (_: Exception) {
            abandonDuckFocus()
        }
    }

    private fun abandonDuckFocus() {
        try {
            audioManager.abandonAudioFocusRequest(focusRequest)
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        abandonDuckFocus()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
    }
}
