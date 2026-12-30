package com.stepbeat.app.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/**
 * 双轨轮转 MODE_STATIC AudioTrack 低延迟播放器：
 * - 支持左右脚交替鼓点（音游电子鼓点）、整层和弦琶音、丧尸警报、高空风声与拉伸颂钵
 * - 使用 USAGE_MEDIA 走媒体音量且不抢占永久音频焦点
 */
class MetronomeAudioPlayer {

    private class TrackPair(rawPcm: ShortArray) {
        private val paddedPcm: ShortArray = padToMinBuffer(rawPcm)
        private val tracks: Array<AudioTrack> = Array(2) { createStaticTrack(paddedPcm) }
        private var cursor = 0

        fun trigger() {
            val idx = cursor
            cursor = (cursor + 1) % tracks.size
            var track = tracks[idx]
            try {
                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    track.release()
                    track = createStaticTrack(paddedPcm)
                    tracks[idx] = track
                }
                if (track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                    track.stop()
                }
                track.reloadStaticData()
                track.setPlaybackHeadPosition(0)
                track.setVolume(AudioTrack.getMaxVolume())
                track.play()
            } catch (_: Exception) {
                try {
                    track.release()
                    val fresh = createStaticTrack(paddedPcm)
                    tracks[idx] = fresh
                    fresh.setVolume(AudioTrack.getMaxVolume())
                    fresh.play()
                } catch (_: Exception) {
                }
            }
        }

        fun release() {
            tracks.forEach { track ->
                try {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.stop()
                    }
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private val lock = Any()
    private val sampleCache: Map<SoundTimbre, BeatSoundSynthesizer.TimbreSamples> =
        SoundTimbre.entries.associateWith { BeatSoundSynthesizer.synthesize(it) }
    private var currentTimbre: SoundTimbre = SoundTimbre.ELECTRONIC
    private var leftPool: TrackPair? = null
    private var rightPool: TrackPair? = null
    private var accentPool: TrackPair? = null
    private var countdownBeepPool: TrackPair? = null
    private var zombieAlarmPool: TrackPair? = null
    private var altitudeWindPool: TrackPair? = null
    private var stretchChimePool: TrackPair? = null

    init {
        loadTimbreLocked(SoundTimbre.ELECTRONIC)
        countdownBeepPool = TrackPair(BeatSoundSynthesizer.synthesizeCountdownBeep())
        zombieAlarmPool = TrackPair(BeatSoundSynthesizer.synthesizeZombieAlarm())
        altitudeWindPool = TrackPair(BeatSoundSynthesizer.synthesizeAltitudeWindBurst())
        stretchChimePool = TrackPair(BeatSoundSynthesizer.synthesizeStretchChime())
    }

    fun setTimbre(timbre: SoundTimbre) {
        synchronized(lock) {
            if (timbre == currentTimbre && leftPool != null) return
            loadTimbreLocked(timbre)
        }
    }

    fun playBeat(isFloorAccent: Boolean, isRightFoot: Boolean = false) {
        synchronized(lock) {
            when {
                isFloorAccent -> accentPool?.trigger()
                isRightFoot -> rightPool?.trigger()
                else -> leftPool?.trigger()
            }
        }
    }

    fun playCountdownBeep() {
        synchronized(lock) { countdownBeepPool?.trigger() }
    }

    fun playZombieAlarm() {
        synchronized(lock) { zombieAlarmPool?.trigger() }
    }

    fun playAltitudeWind() {
        synchronized(lock) { altitudeWindPool?.trigger() }
    }

    fun playStretchChime() {
        synchronized(lock) { stretchChimePool?.trigger() }
    }

    fun previewTimbre(timbre: SoundTimbre, isFloorAccent: Boolean = false) {
        synchronized(lock) {
            if (timbre != currentTimbre) {
                loadTimbreLocked(timbre)
            }
            if (isFloorAccent) {
                accentPool?.trigger()
            } else {
                leftPool?.trigger()
            }
        }
    }

    fun release() {
        synchronized(lock) {
            leftPool?.release()
            rightPool?.release()
            accentPool?.release()
            countdownBeepPool?.release()
            zombieAlarmPool?.release()
            altitudeWindPool?.release()
            stretchChimePool?.release()
            leftPool = null
            rightPool = null
            accentPool = null
        }
    }

    private fun loadTimbreLocked(timbre: SoundTimbre) {
        leftPool?.release()
        rightPool?.release()
        accentPool?.release()
        val samples = sampleCache.getValue(timbre)
        leftPool = TrackPair(samples.leftBeat)
        rightPool = TrackPair(samples.rightBeat)
        accentPool = TrackPair(samples.floorAccent)
        currentTimbre = timbre
    }

    companion object {
        private val minBufferBytes: Int by lazy {
            AudioTrack.getMinBufferSize(
                BeatSoundSynthesizer.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)
        }

        private fun padToMinBuffer(pcm: ShortArray): ShortArray {
            val minShorts = (minBufferBytes / 2).coerceAtLeast(2205)
            if (pcm.size >= minShorts) return pcm
            return ShortArray(minShorts).also { pcm.copyInto(it, 0) }
        }

        private fun createStaticTrack(pcm: ShortArray): AudioTrack {
            val byteLength = pcm.size * 2
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(BeatSoundSynthesizer.SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            return AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteLength)
                .build().apply {
                    write(pcm, 0, pcm.size)
                }
        }
    }
}
