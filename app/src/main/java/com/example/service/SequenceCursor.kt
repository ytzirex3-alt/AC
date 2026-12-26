package com.example.service

import com.example.data.SpeedUnit

/**
 * Pure cursor tracker for both SINGLE and SERIES (one-shot) auto-writing.
 *
 * Crucially, it separates [peekNext] from [commit] so a transient write refusal
 * (e.g., busy target app or brief focus shift) NEVER skips or drops the last step.
 */
internal class SequenceCursor(
    private val sequence: List<String>,
    private val separatorToken: String,
    private val speedUnit: SpeedUnit,
    private val runOnce: Boolean
) {
    private val rotatingStream: String = buildString {
        sequence.forEachIndexed { idx, item ->
            if (idx > 0 && separatorToken.isNotEmpty()) append(separatorToken)
            append(item)
        }
        if (!runOnce && separatorToken.isNotEmpty()) append(separatorToken)
    }.ifEmpty { sequence.firstOrNull().orEmpty() }

    private var seqIndex: Int = 0
    private var charIndex: Int = 0
    private var firstWordEmitted: Boolean = false

    data class PendingChunk(
        val text: String,
        val nextSeqIndex: Int,
        val nextCharIndex: Int,
        val nextFirstWordEmitted: Boolean
    )

    fun isFinished(): Boolean {
        if (!runOnce) return false
        if (sequence.isEmpty()) return true
        return when (speedUnit) {
            SpeedUnit.WORDS_PER_SEC -> seqIndex >= sequence.size
            SpeedUnit.CHARS_PER_SEC -> charIndex >= rotatingStream.length
        }
    }

    fun peekNext(count: Int, maxChars: Int = Int.MAX_VALUE): PendingChunk? {
        if (sequence.isEmpty() || count <= 0 || isFinished()) return null
        return when (speedUnit) {
            SpeedUnit.WORDS_PER_SEC -> {
                val batch = StringBuilder()
                var idx = seqIndex
                var firstDone = firstWordEmitted
                var emitted = 0
                while (emitted < count) {
                    if (runOnce && idx >= sequence.size) break
                    val nextStep = sequence[idx]
                    val prefix = if (firstDone && separatorToken.isNotEmpty()) separatorToken else ""
                    if (emitted > 0 && batch.length + prefix.length + nextStep.length > maxChars) {
                        break
                    }
                    batch.append(prefix)
                    batch.append(nextStep)
                    firstDone = true
                    emitted += 1
                    idx += 1
                    if (!runOnce) {
                        idx %= sequence.size
                    }
                }
                if (batch.isEmpty()) null
                else PendingChunk(
                    text = batch.toString(),
                    nextSeqIndex = idx,
                    nextCharIndex = charIndex,
                    nextFirstWordEmitted = firstDone
                )
            }

            SpeedUnit.CHARS_PER_SEC -> {
                if (rotatingStream.isEmpty()) return null
                val remaining = if (runOnce) {
                    (rotatingStream.length - charIndex).coerceAtLeast(0)
                } else {
                    maxChars
                }
                val safeCount = count.coerceAtMost(minOf(remaining, maxChars).coerceAtLeast(0))
                if (safeCount <= 0) return null
                val batch = StringBuilder(safeCount)
                var idx = charIndex
                repeat(safeCount) {
                    batch.append(rotatingStream[idx])
                    idx += 1
                    if (!runOnce) {
                        idx %= rotatingStream.length
                    }
                }
                PendingChunk(
                    text = batch.toString(),
                    nextSeqIndex = seqIndex,
                    nextCharIndex = idx,
                    nextFirstWordEmitted = firstWordEmitted
                )
            }
        }
    }

    fun commit(chunk: PendingChunk) {
        seqIndex = chunk.nextSeqIndex
        charIndex = chunk.nextCharIndex
        firstWordEmitted = chunk.nextFirstWordEmitted
    }
}
