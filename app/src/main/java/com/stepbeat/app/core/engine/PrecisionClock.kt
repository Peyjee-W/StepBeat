package com.stepbeat.app.core.engine

import android.os.Process
import android.os.SystemClock
import java.util.concurrent.locks.LockSupport

/**
 * 基于 SystemClock.elapsedRealtimeNanos() 的零累计漂移高精度节拍调度器。
 * 连续运行 1 小时以上保持绝对时间锚点，消除线程唤醒抖动导致的累计漂移。
 */
class PrecisionClock(
    private val onBeat: () -> Unit,
) {
    @Volatile
    private var running = false

    @Volatile
    private var intervalNanos: Long = LevelSpec.of(8).intervalNanos

    @Volatile
    private var anchorResetRequested = false

    private var workerThread: Thread? = null

    fun start(initialIntervalNanos: Long) {
        stop()
        intervalNanos = initialIntervalNanos
        running = true
        anchorResetRequested = false
        workerThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            var nextBeatNanos = SystemClock.elapsedRealtimeNanos()

            while (running) {
                val now = SystemClock.elapsedRealtimeNanos()
                if (anchorResetRequested) {
                    anchorResetRequested = false
                    nextBeatNanos = now + intervalNanos
                }

                val remaining = nextBeatNanos - now
                if (remaining <= 0L) {
                    onBeat()
                    nextBeatNanos += intervalNanos
                    // 若系统极端卡顿导致落后超过 2 拍，重置锚点防止连发爆音
                    val after = SystemClock.elapsedRealtimeNanos()
                    if (after - nextBeatNanos > intervalNanos * 2) {
                        nextBeatNanos = after + intervalNanos
                    }
                } else if (remaining > 3_000_000L) {
                    LockSupport.parkNanos(remaining - 2_000_000L)
                } else {
                    Thread.yield()
                }
            }
        }, "StepBeat-Metronome").apply {
            isDaemon = true
            start()
        }
    }

    fun updateIntervalNanos(newIntervalNanos: Long) {
        intervalNanos = newIntervalNanos
        anchorResetRequested = true
        workerThread?.let { LockSupport.unpark(it) }
    }

    fun stop() {
        running = false
        workerThread?.let { LockSupport.unpark(it) }
        workerThread = null
    }
}
