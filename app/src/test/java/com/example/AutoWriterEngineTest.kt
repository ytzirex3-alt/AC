package com.example

import com.example.data.AutoWritePhase
import com.example.data.ButtonPalette
import com.example.data.FloatingButtonProfile
import com.example.data.FloatingPosition
import com.example.data.RepeatSeparator
import com.example.engine.AutoWriterEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoWriterEngineTest {

    @Test
    fun profilePayload_handlesAllSeparators() {
        val base = FloatingButtonProfile(
            label = "1",
            text = "مرحبا",
            repeatCount = 3,
            separator = RepeatSeparator.NEWLINE,
            colorHex = ButtonPalette.CYAN
        )
        assertEquals("مرحبا\nمرحبا\nمرحبا", base.buildRepeatedPayload())
        assertEquals(base.buildRepeatedPayload().length, base.estimatedTotalChars())

        val spaced = base.copy(separator = RepeatSeparator.SPACE)
        assertEquals("مرحبا مرحبا مرحبا", spaced.buildRepeatedPayload())

        val joined = base.copy(separator = RepeatSeparator.NONE)
        assertEquals("مرحبامرحبامرحبا", joined.buildRepeatedPayload())
    }

    @Test
    fun floatingPosition_clampsWithinSafeScreenBounds() {
        val tooHigh = FloatingPosition(xFraction = 1.5f, yFraction = -0.2f).clamped()
        assertEquals(0.94f, tooHigh.xFraction, 0.0001f)
        assertEquals(0.10f, tooHigh.yFraction, 0.0001f)

        val tooLow = FloatingPosition(xFraction = -1f, yFraction = 2f).clamped()
        assertEquals(0.06f, tooLow.xFraction, 0.0001f)
        assertEquals(0.88f, tooLow.yFraction, 0.0001f)
    }

    @Test
    fun engine_repeatsTextAndMeasuresRealSpeed() = runBlocking {
        var recordedChars = 0L
        var recordedPeak = 0.0
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val engine = AutoWriterEngine(
            scope = scope,
            onSessionRecorded = { chars, peak ->
                recordedChars = chars
                recordedPeak = peak
            }
        )

        val unit = "ABCDEFGH01234567"
        engine.start(
            text = unit,
            repeatCount = 3,
            speedCps = 1000,
            intervalDelayMs = 0L,
            separator = RepeatSeparator.NEWLINE
        )

        val deadline = System.currentTimeMillis() + 5000L
        while (engine.snapshot.value.phase != AutoWritePhase.COMPLETED && System.currentTimeMillis() < deadline) {
            delay(20L)
        }

        val snap = engine.snapshot.value
        assertEquals(AutoWritePhase.COMPLETED, snap.phase)
        assertEquals("$unit\n$unit\n$unit", snap.outputText)
        assertEquals(3, snap.currentRepeat)
        assertEquals(snap.outputText.length, snap.writtenChars)
        assertTrue("Expected measured CPS > 0, got ${snap.measuredCps}", snap.measuredCps > 0.0)
        assertEquals(snap.outputText.length.toLong(), recordedChars)
        assertTrue("Expected peak CPS > 0, got $recordedPeak", recordedPeak > 0.0)
        scope.cancel()
    }

    @Test
    fun engine_stopsImmediatelyWhenCancelled() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val engine = AutoWriterEngine(scope = scope)

        engine.start(
            text = "X".repeat(500),
            repeatCount = 5,
            speedCps = 40,
            intervalDelayMs = 0L,
            separator = RepeatSeparator.NONE
        )

        delay(120L)
        engine.stopImmediately(recordPartial = true)
        delay(80L)

        val snap = engine.snapshot.value
        assertEquals(AutoWritePhase.STOPPED, snap.phase)
        assertTrue("Should stop before completing all 2500 chars", snap.writtenChars < 2500)
        scope.cancel()
    }

    @Test
    fun engine_pausesAndResumesCleanly() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val engine = AutoWriterEngine(scope = scope)

        engine.start(
            text = "0123456789".repeat(6),
            repeatCount = 1,
            speedCps = 200,
            intervalDelayMs = 0L,
            separator = RepeatSeparator.NONE
        )

        delay(60L)
        engine.pause()
        delay(80L)
        val pausedChars = engine.snapshot.value.writtenChars
        assertEquals(AutoWritePhase.PAUSED, engine.snapshot.value.phase)
        delay(100L)
        assertEquals(pausedChars, engine.snapshot.value.writtenChars)

        engine.resume()
        val deadline = System.currentTimeMillis() + 3000L
        while (engine.snapshot.value.phase != AutoWritePhase.COMPLETED && System.currentTimeMillis() < deadline) {
            delay(20L)
        }
        assertEquals(AutoWritePhase.COMPLETED, engine.snapshot.value.phase)
        assertEquals(60, engine.snapshot.value.writtenChars)
        scope.cancel()
    }
}
