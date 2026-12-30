package com.stepbeat.app.core.media

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.view.KeyEvent

/**
 * 蓝牙耳机盲操控制器（基于 MediaSessionCompat）：
 * - 下一曲 (KEYCODE_MEDIA_NEXT) -> 加速升 1 档
 * - 上一曲 (KEYCODE_MEDIA_PREVIOUS) -> 降速降 1 档
 * - 播放/暂停键或线控键 600ms 内快速三连击 -> 开启/提前结束乘梯缓冲
 * - 仅在运动活跃且开关打开时激活；关闭或结束运动立即释放，无痕交还音乐控制权
 */
class BluetoothMediaControlManager(
    context: Context,
    private val onStepUp: () -> Unit,
    private val onStepDown: () -> Unit,
    private val onToggleElevatorBuffer: () -> Unit,
) {
    private val session = MediaSessionCompat(context.applicationContext, "StepBeatBlindControl")
    private var active = false
    private var playPauseTapCount = 0
    private var firstTapElapsedMs = 0L

    private val playbackActions = PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
        PlaybackStateCompat.ACTION_PLAY_PAUSE or
        PlaybackStateCompat.ACTION_PLAY or
        PlaybackStateCompat.ACTION_PAUSE

    init {
        session.setCallback(
            object : MediaSessionCompat.Callback() {
                override fun onSkipToNext() {
                    if (!active) return
                    onStepUp()
                }

                override fun onSkipToPrevious() {
                    if (!active) return
                    onStepDown()
                }

                override fun onPlay() {
                    if (!active) return
                    registerPlayPauseTap()
                }

                override fun onPause() {
                    if (!active) return
                    registerPlayPauseTap()
                }

                override fun onMediaButtonEvent(mediaButtonEvent: Intent?): Boolean {
                    if (!active || mediaButtonEvent == null) return false
                    val keyEvent: KeyEvent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        mediaButtonEvent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        mediaButtonEvent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                    }
                    if (keyEvent == null || keyEvent.action != KeyEvent.ACTION_DOWN || keyEvent.repeatCount > 0) {
                        return super.onMediaButtonEvent(mediaButtonEvent)
                    }
                    return when (keyEvent.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_NEXT -> {
                            onStepUp()
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                            onStepDown()
                            true
                        }
                        KeyEvent.KEYCODE_HEADSETHOOK,
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                        KeyEvent.KEYCODE_MEDIA_PLAY,
                        KeyEvent.KEYCODE_MEDIA_PAUSE,
                        -> {
                            registerPlayPauseTap()
                            true
                        }
                        else -> super.onMediaButtonEvent(mediaButtonEvent)
                    }
                }
            },
        )
    }

    fun setActive(shouldActivate: Boolean) {
        if (active == shouldActivate) return
        active = shouldActivate
        playPauseTapCount = 0
        firstTapElapsedMs = 0L

        val stateCode = if (shouldActivate) {
            PlaybackStateCompat.STATE_PLAYING
        } else {
            PlaybackStateCompat.STATE_STOPPED
        }
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(if (shouldActivate) playbackActions else 0L)
                .setState(stateCode, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1.0f)
                .build(),
        )
        session.isActive = shouldActivate
    }

    fun release() {
        setActive(false)
        session.release()
    }

    private fun registerPlayPauseTap() {
        val now = SystemClock.elapsedRealtime()
        if (playPauseTapCount == 0 || now - firstTapElapsedMs > TRIPLE_TAP_WINDOW_MS) {
            firstTapElapsedMs = now
            playPauseTapCount = 1
        } else {
            playPauseTapCount++
            if (playPauseTapCount >= 3) {
                playPauseTapCount = 0
                firstTapElapsedMs = 0L
                onToggleElevatorBuffer()
            }
        }
    }

    companion object {
        private const val TRIPLE_TAP_WINDOW_MS = 650L
    }
}
