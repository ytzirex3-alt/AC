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

enum class ButtonWriteMode {
    SINGLE,
    SERIES
}

enum class ButtonIcon(val id: String) {
    SWORD("sword"),
    PLUS("plus"),
    BOLT("bolt"),
    SHIELD("shield"),
    PICKAXE("pickaxe"),
    TARGET("target"),
    STAR("star"),
    HEART("heart"),
    FLAME("flame"),
    CROWN("crown"),
    DIAMOND("diamond"),
    SKULL("skull"),
    NONE("none");

    companion object {
        val primaryChoices: List<ButtonIcon> = listOf(SWORD, PLUS, BOLT, SHIELD, PICKAXE, TARGET, STAR, HEART, FLAME, CROWN, DIAMOND, SKULL)

        val allChoices: List<ButtonIcon> = primaryChoices + NONE

        fun forIndex(index: Int): ButtonIcon = primaryChoices[index % primaryChoices.size]
    }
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
    const val GRASS: Long = 0xFF52A535
    const val DIAMOND: Long = 0xFF32C5E9
    const val GOLD: Long = 0xFFE6A71B
    const val AMETHYST: Long = 0xFFA76CF5
    const val REDSTONE: Long = 0xFFD63939
    const val IRON: Long = 0xFFD0CEC6

    val all: List<Long> = listOf(GRASS, DIAMOND, GOLD, AMETHYST, REDSTONE, IRON)

    // Backward-compatible aliases
    const val CYAN: Long = DIAMOND
    const val EMERALD: Long = GRASS
    const val AMBER: Long = GOLD
    const val VIOLET: Long = AMETHYST
    const val CORAL: Long = REDSTONE
    const val SKY: Long = DIAMOND
}

data class FloatingButtonProfile(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "1",
    val text: String = "",
    val writeMode: ButtonWriteMode = ButtonWriteMode.SINGLE,
    val seriesItems: List<String> = emptyList(),
    val repeatCount: Int = 1,
    val speedCps: Int = 30,
    val speedUnit: SpeedUnit = SpeedUnit.WORDS_PER_SEC,
    val intervalDelayMs: Long = 0L,
    val separator: RepeatSeparator = RepeatSeparator.SPACE,
    val position: FloatingPosition = FloatingPosition(),
    val sizeDp: Int = DEFAULT_SIZE_DP,
    val colorHex: Long = ButtonPalette.GRASS,
    val icon: ButtonIcon = ButtonIcon.NONE,
    val enabled: Boolean = true,
    val appendMode: Boolean = true,
    val pressEnterAfter: Boolean = false
) {
    fun effectiveSequence(): List<String> {
        if (writeMode == ButtonWriteMode.SERIES) {
            val cleaned = seriesItems.filter { it.isNotEmpty() }
            if (cleaned.isNotEmpty()) return cleaned
        }
        return if (text.isNotEmpty()) listOf(text) else emptyList()
    }

    fun hasWritableContent(): Boolean = effectiveSequence().isNotEmpty()

    fun summaryPreview(): String {
        val seq = effectiveSequence()
        return if (writeMode == ButtonWriteMode.SERIES && seq.isNotEmpty()) {
            seq.joinToString(" → ").replace("\n", " ↵ ")
        } else {
            text.replace("\n", " ↵ ")
        }
    }

    fun buildRepeatedPayload(): String {
        val seq = effectiveSequence()
        if (seq.isEmpty() || repeatCount <= 0) return ""
        val unitText = seq.joinToString(separator.token)
        return buildString {
            repeat(repeatCount) { index ->
                if (index > 0 && separator.token.isNotEmpty()) {
                    append(separator.token)
                }
                append(unitText)
            }
        }
    }

    fun estimatedTotalChars(): Int {
        val seq = effectiveSequence()
        if (seq.isEmpty() || repeatCount <= 0) return 0
        val cycleLen = seq.sumOf { it.length } + separator.token.length * (seq.size - 1)
        val sepLen = if (repeatCount > 1) separator.token.length * (repeatCount - 1) else 0
        return (cycleLen.toLong() * repeatCount + sepLen)
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun effectiveCharsPerSecond(): Int {
        val safeSpeed = speedCps.coerceIn(1, MAX_SPEED_VALUE)
        return when (speedUnit) {
            SpeedUnit.CHARS_PER_SEC -> safeSpeed
            SpeedUnit.WORDS_PER_SEC -> {
                val seq = effectiveSequence()
                val avgLen = if (seq.isNotEmpty()) {
                    (seq.sumOf { it.length }.toFloat() / seq.size).coerceAtLeast(1f)
                } else {
                    1f
                }
                val unitLen = (avgLen + separator.token.length).coerceAtLeast(1f)
                (safeSpeed * unitLen).toLong().coerceAtMost(200_000L).toInt()
            }
        }
    }

    fun speedBadge(): String {
        val unit = if (writeMode == ButtonWriteMode.SERIES && speedUnit == SpeedUnit.WORDS_PER_SEC) {
            "step/s"
        } else {
            speedUnit.shortTag
        }
        return "$speedCps $unit"
    }

    fun displayBadge(): String = label.trim().take(3).ifEmpty { "A" }

    companion object {
        const val MAX_SPEED_VALUE = 2000
        const val MIN_SIZE_DP = 32
        const val MAX_SIZE_DP = 96
        const val DEFAULT_SIZE_DP = 52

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
            sizeDp = DEFAULT_SIZE_DP,
            colorHex = ButtonPalette.GRASS,
            icon = ButtonIcon.SWORD,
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

enum class ActionTriggerType {
    SINGLE_TAP,
    HOLD_REPEAT,
    DOUBLE_TAP,
    LONG_PRESS
}

data class ActionTriggerRule(
    val id: String = UUID.randomUUID().toString(),
    val keyCode: Int,
    val keyDisplayName: String,
    val label: String = "",
    val text: String = "",
    val writeMode: ButtonWriteMode = ButtonWriteMode.SINGLE,
    val seriesItems: List<String> = emptyList(),
    val triggerType: ActionTriggerType = ActionTriggerType.HOLD_REPEAT,
    val speedCps: Int = 30,
    val speedUnit: SpeedUnit = SpeedUnit.WORDS_PER_SEC,
    val separator: RepeatSeparator = RepeatSeparator.NONE,
    val blockOriginalKey: Boolean = true,
    val pressEnterAfter: Boolean = false,
    val enabled: Boolean = true
) {
    fun effectiveSequence(): List<String> {
        if (writeMode == ButtonWriteMode.SERIES) {
            val cleaned = seriesItems.filter { it.isNotEmpty() }
            if (cleaned.isNotEmpty()) return cleaned
        }
        return if (text.isNotEmpty()) listOf(text) else emptyList()
    }

    fun hasWritableContent(): Boolean = effectiveSequence().isNotEmpty()

    fun summaryPreview(): String {
        val seq = effectiveSequence()
        return if (writeMode == ButtonWriteMode.SERIES && seq.isNotEmpty()) {
            seq.joinToString(" → ").replace("\n", " ↵ ")
        } else {
            text.replace("\n", " ↵ ")
        }
    }

    fun displayTitle(): String = label.trim().ifEmpty { keyDisplayName }

    fun dispatchedButtonId(): String = "action_$id"

    /**
     * Converts this hardware-key rule into a temporary [FloatingButtonProfile] so it reuses
     * [com.example.service.AutoWriterDispatcher], game-grade KeyEvent injection, Series cursor,
     * and Accessibility fallback with zero duplicated engine code.
     */
    fun toButtonProfile(forceSingleShot: Boolean = triggerType != ActionTriggerType.HOLD_REPEAT): FloatingButtonProfile {
        val seq = effectiveSequence()
        val effectiveMode = if (forceSingleShot || writeMode == ButtonWriteMode.SERIES) {
            ButtonWriteMode.SERIES
        } else {
            ButtonWriteMode.SINGLE
        }
        return FloatingButtonProfile(
            id = dispatchedButtonId(),
            label = displayTitle().take(3).ifEmpty { "A" },
            text = text,
            writeMode = effectiveMode,
            seriesItems = if (effectiveMode == ButtonWriteMode.SERIES) seq else seriesItems,
            repeatCount = 1,
            speedCps = speedCps.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE),
            speedUnit = speedUnit,
            intervalDelayMs = 0L,
            separator = separator,
            enabled = enabled,
            appendMode = true,
            pressEnterAfter = pressEnterAfter
        )
    }

    companion object {
        fun presetVolumeUp(): ActionTriggerRule = ActionTriggerRule(
            id = "preset_vol_up",
            keyCode = 24, // KeyEvent.KEYCODE_VOLUME_UP
            keyDisplayName = "رفع الصوت (Volume Up)",
            label = "رفع الصوت",
            text = "1",
            triggerType = ActionTriggerType.HOLD_REPEAT,
            speedCps = 25,
            speedUnit = SpeedUnit.WORDS_PER_SEC,
            separator = RepeatSeparator.NONE,
            blockOriginalKey = true
        )

        fun presetVolumeDown(): ActionTriggerRule = ActionTriggerRule(
            id = "preset_vol_down",
            keyCode = 25, // KeyEvent.KEYCODE_VOLUME_DOWN
            keyDisplayName = "خفض الصوت (Volume Down)",
            label = "خفض الصوت",
            text = "2",
            triggerType = ActionTriggerType.HOLD_REPEAT,
            speedCps = 25,
            speedUnit = SpeedUnit.WORDS_PER_SEC,
            separator = RepeatSeparator.NONE,
            blockOriginalKey = true
        )

        fun presetMediaPlayPause(): ActionTriggerRule = ActionTriggerRule(
            id = "preset_media_pp",
            keyCode = 85, // KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            keyDisplayName = "تشغيل/إيقاف (Play/Pause)",
            label = "تشغيل/إيقاف",
            text = "e",
            triggerType = ActionTriggerType.SINGLE_TAP,
            speedCps = 20,
            speedUnit = SpeedUnit.WORDS_PER_SEC,
            separator = RepeatSeparator.NONE,
            blockOriginalKey = true
        )

        fun presetMediaNext(): ActionTriggerRule = ActionTriggerRule(
            id = "preset_media_next",
            keyCode = 87, // KeyEvent.KEYCODE_MEDIA_NEXT
            keyDisplayName = "التالي (Media Next)",
            label = "التالي",
            text = "r",
            triggerType = ActionTriggerType.SINGLE_TAP,
            speedCps = 20,
            speedUnit = SpeedUnit.WORDS_PER_SEC,
            separator = RepeatSeparator.NONE,
            blockOriginalKey = true
        )
    }
}

data class WriterSettings(
    val buttons: List<FloatingButtonProfile> = listOf(FloatingButtonProfile.defaultProfile()),
    val selectedButtonId: String = "default_btn_1",
    val actionRules: List<ActionTriggerRule> = emptyList(),
    val actionsEnabled: Boolean = true,
    val restoreOnBoot: Boolean = true,
    val darkMode: Boolean = false,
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

    fun enabledActionsCount(): Int = actionRules.count { it.enabled }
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
