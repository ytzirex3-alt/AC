package com.example.engine

import com.example.data.AutoWritePhase
import com.example.data.AutoWriteSnapshot
import com.example.data.RepeatSeparator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Precision coroutine auto-writer engine with real measured throughput (chars/sec),
 * exact final-character completion, and a capped rolling UI display buffer so even
 * 100,000+ character runs stay completely lag-free.
 */
class AutoWriterEngine(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val nanoTimeProvider: () -> Long = { System.nanoTime() },
    private val onSessionRecorded: suspend (charsWritten: Long, peakCps: Double) -> Unit = { _, _ -> }
) {
    private val _snapshot = MutableStateFlow(AutoWriteSnapshot())
    val snapshot: StateFlow<AutoWriteSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var paused: Boolean = false

    @Volatile
    private var sessionJob: Job? = null

    fun start(
        text: String,
        repeatCount: Int,
        speedCps: Int,
        intervalDelayMs: Long,
        separator: RepeatSeparator
    ) {
        stopImmediately(recordPartial = false)
        if (text.isEmpty() || repeatCount <= 0) return

        val clampedRepeat = repeatCount.coerceIn(1, 1000)
        val clampedSpeed = speedCps.coerceIn(1, 1000)
        val clampedInterval = intervalDelayMs.coerceIn(0L, 10000L)
        val sepToken = separator.token
        val totalTarget = (text.length.toLong() * clampedRepeat +
            if (clampedRepeat > 1) sepToken.length.toLong() * (clampedRepeat - 1) else 0L)
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

        paused = false
        val displayTail = StringBuilder(totalTarget.coerceAtMost(MAX_DISPLAY_CHARS))

        _snapshot.value = AutoWriteSnapshot(
            phase = AutoWritePhase.RUNNING,
            outputText = "",
            writtenChars = 0,
            totalTargetChars = totalTarget,
            currentRepeat = 1,
            totalRepeats = clampedRepeat,
            targetCps = clampedSpeed,
            measuredCps = 0.0,
            peakCps = 0.0,
            elapsedMs = 0L,
            nextRepeatInMs = 0L,
            throttledToStableMax = false
        )

        sessionJob = scope.launch {
            var totalWritten = 0
            var activeTypingNanos = 0L
            var sessionPeakCps = 0.0
            var throttled = false
            val sessionStartNanos = nanoTimeProvider()
            var lastUiEmitNanos = sessionStartNanos

            var windowStartNanos = sessionStartNanos
            var windowChars = 0
            var latestMeasuredCps = 0.0

            val frameTickMs = when {
                clampedSpeed <= 25 -> max(16L, (1000L / clampedSpeed).coerceAtMost(250L))
                else -> 16L
            }

            try {
                for (repeatIndex in 0 until clampedRepeat) {
                    if (!isActive) break

                    if (repeatIndex > 0 && clampedInterval > 0L) {
                        var remainingMs = clampedInterval
                        while (remainingMs > 0L && isActive) {
                            while (paused && isActive) {
                                delay(40L)
                            }
                            if (!isActive) break
                            _snapshot.value = _snapshot.value.copy(
                                phase = AutoWritePhase.INTERVAL_WAIT,
                                currentRepeat = repeatIndex + 1,
                                nextRepeatInMs = remainingMs,
                                elapsedMs = (nanoTimeProvider() - sessionStartNanos) / 1_000_000L
                            )
                            val step = minOf(50L, remainingMs)
                            delay(step)
                            remainingMs -= step
                        }
                    }

                    val chunkSource = if (repeatIndex > 0 && sepToken.isNotEmpty()) {
                        sepToken + text
                    } else {
                        text
                    }

                    var cursor = 0
                    var carryChars = 0.0
                    var lastTickNanos = nanoTimeProvider()

                    while (cursor < chunkSource.length && isActive) {
                        if (paused) {
                            _snapshot.value = _snapshot.value.copy(
                                phase = AutoWritePhase.PAUSED,
                                measuredCps = 0.0
                            )
                            while (paused && isActive) {
                                delay(40L)
                            }
                            if (!isActive) break
                            lastTickNanos = nanoTimeProvider()
                            windowStartNanos = lastTickNanos
                            windowChars = 0
                            _snapshot.value = _snapshot.value.copy(phase = AutoWritePhase.RUNNING)
                        }

                        delay(frameTickMs)
                        val nowNanos = nanoTimeProvider()
                        val deltaNanos = (nowNanos - lastTickNanos).coerceAtLeast(1_000_000L)
                        lastTickNanos = nowNanos
                        activeTypingNanos += deltaNanos

                        val deltaSec = deltaNanos / 1_000_000_000.0
                        carryChars += clampedSpeed * deltaSec

                        val maxBurst = max(1, (clampedSpeed * 0.12).roundToInt().coerceAtLeast(1))
                        if (carryChars > maxBurst * 1.5) {
                            throttled = true
                            carryChars = maxBurst.toDouble()
                        }

                        val emitCount = carryChars.toInt().coerceAtLeast(0)
                            .coerceAtMost(chunkSource.length - cursor)

                        if (emitCount > 0) {
                            carryChars -= emitCount
                            val slice = chunkSource.substring(cursor, cursor + emitCount)
                            appendRollingTail(displayTail, slice)
                            cursor += emitCount
                            totalWritten += emitCount
                            windowChars += emitCount

                            val windowSec = (nowNanos - windowStartNanos) / 1_000_000_000.0
                            if (windowSec >= 0.08 || cursor >= chunkSource.length) {
                                val avgCps = if (activeTypingNanos > 0L) {
                                    totalWritten / (activeTypingNanos / 1_000_000_000.0)
                                } else {
                                    0.0
                                }
                                latestMeasuredCps = if (windowSec > 0.02) {
                                    (windowChars / windowSec).coerceAtMost(clampedSpeed * 1.25)
                                } else {
                                    avgCps
                                }
                                if (latestMeasuredCps > sessionPeakCps) {
                                    sessionPeakCps = latestMeasuredCps
                                }
                                if (windowSec >= 0.25) {
                                    windowStartNanos = nowNanos
                                    windowChars = 0
                                }
                            }

                            val isChunkDone = cursor >= chunkSource.length
                            if (isChunkDone || nowNanos - lastUiEmitNanos >= UI_EMIT_INTERVAL_NANOS) {
                                lastUiEmitNanos = nowNanos
                                _snapshot.value = AutoWriteSnapshot(
                                    phase = AutoWritePhase.RUNNING,
                                    outputText = displayTail.toString(),
                                    writtenChars = totalWritten,
                                    totalTargetChars = totalTarget,
                                    currentRepeat = repeatIndex + 1,
                                    totalRepeats = clampedRepeat,
                                    targetCps = clampedSpeed,
                                    measuredCps = latestMeasuredCps,
                                    peakCps = sessionPeakCps,
                                    elapsedMs = (nowNanos - sessionStartNanos) / 1_000_000L,
                                    nextRepeatInMs = 0L,
                                    throttledToStableMax = throttled
                                )
                            }
                        }
                    }
                }

                val totalElapsedMs = (nanoTimeProvider() - sessionStartNanos) / 1_000_000L
                val overallCps = if (activeTypingNanos > 0L) {
                    totalWritten / (activeTypingNanos / 1_000_000_000.0)
                } else {
                    0.0
                }
                if (overallCps > sessionPeakCps) sessionPeakCps = overallCps

                _snapshot.value = AutoWriteSnapshot(
                    phase = AutoWritePhase.COMPLETED,
                    outputText = displayTail.toString(),
                    writtenChars = totalWritten,
                    totalTargetChars = totalTarget,
                    currentRepeat = clampedRepeat,
                    totalRepeats = clampedRepeat,
                    targetCps = clampedSpeed,
                    measuredCps = overallCps,
                    peakCps = sessionPeakCps,
                    elapsedMs = totalElapsedMs,
                    nextRepeatInMs = 0L,
                    throttledToStableMax = throttled
                )
                onSessionRecorded(totalWritten.toLong(), sessionPeakCps)
            } catch (_: CancellationException) {
                val partialWritten = totalWritten
                val partialPeak = sessionPeakCps
                _snapshot.value = _snapshot.value.copy(
                    phase = AutoWritePhase.STOPPED,
                    outputText = displayTail.toString(),
                    writtenChars = partialWritten,
                    measuredCps = 0.0,
                    nextRepeatInMs = 0L
                )
                if (partialWritten > 0) {
                    onSessionRecorded(partialWritten.toLong(), partialPeak)
                }
            }
        }
    }

    fun pause() {
        if (_snapshot.value.phase == AutoWritePhase.RUNNING ||
            _snapshot.value.phase == AutoWritePhase.INTERVAL_WAIT
        ) {
            paused = true
            _snapshot.value = _snapshot.value.copy(
                phase = AutoWritePhase.PAUSED,
                measuredCps = 0.0
            )
        }
    }

    fun resume() {
        if (_snapshot.value.phase == AutoWritePhase.PAUSED) {
            paused = false
            _snapshot.value = _snapshot.value.copy(phase = AutoWritePhase.RUNNING)
        }
    }

    fun stopImmediately(recordPartial: Boolean = true) {
        val currentJob = sessionJob
        sessionJob = null
        paused = false
        if (currentJob != null && currentJob.isActive) {
            currentJob.cancel()
            if (!recordPartial) {
                _snapshot.value = _snapshot.value.copy(
                    phase = AutoWritePhase.STOPPED,
                    measuredCps = 0.0,
                    nextRepeatInMs = 0L
                )
            }
        }
    }

    fun clearOutput() {
        stopImmediately(recordPartial = false)
        _snapshot.value = AutoWriteSnapshot()
    }

    companion object {
        const val MAX_DISPLAY_CHARS = 8_000
        private const val UI_EMIT_INTERVAL_NANOS = 50_000_000L

        internal fun appendRollingTail(builder: StringBuilder, addition: String) {
            if (addition.length >= MAX_DISPLAY_CHARS) {
                builder.setLength(0)
                builder.append(addition, addition.length - MAX_DISPLAY_CHARS, addition.length)
                return
            }
            val overflow = builder.length + addition.length - MAX_DISPLAY_CHARS
            if (overflow > 0) {
                builder.delete(0, overflow)
            }
            builder.append(addition)
        }
    }
}
