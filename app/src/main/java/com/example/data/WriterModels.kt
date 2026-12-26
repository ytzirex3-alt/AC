package com.example.data

import java.util.UUID

enum class RepeatSeparator(val token: String) {
    NEWLINE("\n"),
    SPACE(" "),
    NONE("")
}

enum class SpeedUnit(val shortTag: String) {
    WORDS_PER_SEC("w/s"),
    CHARS_PER_SEC("c/s")
}

enum class ServiceStatus {
    STOPPED,
    ACTIVE_VISIBLE,
    ACTIVE_HIDDEN
}

enum class AutoWritePhase {
    IDLE,
    RUNNING,
    PAUSED,
    INTERVAL_WAIT,
    COMPLETED,
    STOPPED
}

data class FloatingPosition(
    val xFraction: Float = 0.88f,
    val yFraction: Float = 0.56f
) {
    fun clamped(): FloatingPosition = FloatingPosition(
        xFraction = xFraction.coerceIn(0.06f, 0.94f),
        yFraction = yFraction.coerceIn(0.10f, 0.88f)
    )
}

object ButtonPalette {
    const val CYAN: Long = 0xFF22D3EE
    const val EMERALD: Long = 0xFF10B981
    const val AMBER: Long = 0xFFF59E0B
    const val VIOLET: Long = 0xFFA78BFA
    const val CORAL: Long = 0xFFF43F5E
    const val SKY: Long = 0xFF38BDF8

    val all: List<Long> = listOf(CYAN, EMERALD, AMBER, VIOLET, CORAL, SKY)
}

data class FloatingButtonProfile(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "1",
    val text: String = "",
    val repeatCount: Int = 1,
    val speedCps: Int = 30,
    val speedUnit: SpeedUnit = SpeedUnit.WORDS_PER_SEC,
    val intervalDelayMs: Long = 0L,
    val separator: RepeatSeparator = RepeatSeparator.SPACE,
    val position: FloatingPosition = FloatingPosition(),
    val colorHex: Long = ButtonPalette.CYAN,
    val enabled: Boolean = true,
    val appendMode: Boolean = true,
    val pressEnterAfter: Boolean = false
) {
    fun buildRepeatedPayload(): String {
        if (text.isEmpty() || repeatCount <= 0) return ""
        return buildString {
            repeat(repeatCount) { index ->
                if (index > 0 && separator.token.isNotEmpty()) {
                    append(separator.token)
                }
                append(text)
            }
        }
    }

    fun estimatedTotalChars(): Int {
        if (text.isEmpty() || repeatCount <= 0) return 0
        val sepLen = if (repeatCount > 1) separator.token.length * (repeatCount - 1) else 0
        return (text.length.toLong() * repeatCount + sepLen)
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun effectiveCharsPerSecond(): Int {
        val safeSpeed = speedCps.coerceIn(1, MAX_SPEED_VALUE)
        return when (speedUnit) {
            SpeedUnit.CHARS_PER_SEC -> safeSpeed
            SpeedUnit.WORDS_PER_SEC -> {
                val unitLen = (text.length + separator.token.length).coerceAtLeast(1)
                (safeSpeed.toLong() * unitLen).coerceAtMost(200_000L).toInt()
            }
        }
    }

    fun speedBadge(): String = "$speedCps ${speedUnit.shortTag}"

    fun displayBadge(): String = label.trim().take(3).ifEmpty { "A" }

    companion object {
        const val MAX_SPEED_VALUE = 2000

        fun defaultProfile(): FloatingButtonProfile = FloatingButtonProfile(
            id = "default_btn_1",
            label = "1",
            text = "مرحباً!",
            repeatCount = 1,
            speedCps = 30,
            speedUnit = SpeedUnit.WORDS_PER_SEC,
            intervalDelayMs = 0L,
            separator = RepeatSeparator.SPACE,
            position = FloatingPosition(0.90f, 0.56f),
            colorHex = ButtonPalette.CYAN,
            enabled = true,
            appendMode = true,
            pressEnterAfter = false
        )

        fun suggestedPositionForIndex(index: Int): FloatingPosition {
            val ySlot = (0.28f + (index % 5) * 0.13f).coerceIn(0.14f, 0.84f)
            val xSlot = if ((index / 5) % 2 == 0) 0.90f else 0.10f
            return FloatingPosition(xSlot, ySlot).clamped()
        }
    }
}

data class WriterSettings(
    val buttons: List<FloatingButtonProfile> = listOf(FloatingButtonProfile.defaultProfile()),
    val selectedButtonId: String = "default_btn_1",
    val restoreOnBoot: Boolean = true,
    val darkMode: Boolean = true,
    val overlayServiceEnabled: Boolean = false,
    val overlayVisible: Boolean = true,
    val totalCharsWritten: Long = 0L,
    val totalSessions: Int = 0,
    val peakMeasuredCps: Double = 0.0
) {
    fun selectedButton(): FloatingButtonProfile =
        buttons.firstOrNull { it.id == selectedButtonId }
            ?: buttons.firstOrNull()
            ?: FloatingButtonProfile.defaultProfile()

    fun enabledButtonsCount(): Int = buttons.count { it.enabled }
}

data class AutoWriteSnapshot(
    val phase: AutoWritePhase = AutoWritePhase.IDLE,
    val outputText: String = "",
    val writtenChars: Int = 0,
    val totalTargetChars: Int = 0,
    val currentRepeat: Int = 0,
    val totalRepeats: Int = 1,
    val targetCps: Int = 30,
    val measuredCps: Double = 0.0,
    val peakCps: Double = 0.0,
    val elapsedMs: Long = 0L,
    val nextRepeatInMs: Long = 0L,
    val throttledToStableMax: Boolean = false
) {
    val progress: Float
        get() = if (totalTargetChars <= 0) 0f
        else (writtenChars.toFloat() / totalTargetChars.toFloat()).coerceIn(0f, 1f)

    val isActive: Boolean
        get() = phase == AutoWritePhase.RUNNING ||
            phase == AutoWritePhase.PAUSED ||
            phase == AutoWritePhase.INTERVAL_WAIT
}
