package com.example.service

import com.example.data.FloatingButtonProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Unified Key Mapper-style text-injection dispatcher.
 *
 * Priority order:
 * 1. Companion [AutoWriterInputMethodService] (direct InputConnection.commitText + KeyEvent fallback)
 *    — fastest, zero clipboard pollution, works inside games, WebViews, terminals, and custom inputs.
 * 2. [AutoWriterAccessibilityService] (ACTION_SET_TEXT + ACTION_PASTE fallback)
 *    — works seamlessly even when the user keeps Gboard/Samsung Keyboard selected.
 */
object AutoWriterDispatcher {

    val activeButtonId: Flow<String?> = combine(
        AutoWriterInputMethodService.activeButtonId,
        AutoWriterAccessibilityService.activeButtonId
    ) { imeId, a11yId ->
        imeId ?: a11yId
    }

    val isHoldMode: Flow<Boolean> = combine(
        AutoWriterInputMethodService.isHoldMode,
        AutoWriterAccessibilityService.isHoldMode
    ) { imeHold, a11yHold ->
        imeHold || a11yHold
    }

    enum class DispatchResult {
        STARTED_IME,
        STARTED_ACCESSIBILITY,
        NO_ENGINE_AVAILABLE
    }

    fun startContinuousHold(profile: FloatingButtonProfile): DispatchResult {
        // 1. Key Mapper-style background keyboard (preferred whenever attached)
        if (AutoWriterInputMethodService.hasLiveInputConnection()) {
            val imeStarted = AutoWriterInputMethodService.triggerContinuousHold(profile)
            if (imeStarted) return DispatchResult.STARTED_IME
        }

        // 2. AccessibilityService direct injection (works with any keyboard)
        if (AutoWriterAccessibilityService.isConnected.value) {
            val a11yStarted = AutoWriterAccessibilityService.triggerContinuousHold(profile)
            if (a11yStarted) return DispatchResult.STARTED_ACCESSIBILITY
        }

        // 3. Companion IME selected but waiting for an input channel to open while finger is held
        if (AutoWriterInputMethodService.isConnected.value) {
            val imeStarted = AutoWriterInputMethodService.triggerContinuousHold(profile)
            if (imeStarted) return DispatchResult.STARTED_IME
        }

        return DispatchResult.NO_ENGINE_AVAILABLE
    }

    fun stopForButton(buttonId: String) {
        AutoWriterInputMethodService.stopAll(onlyButtonId = buttonId)
        AutoWriterAccessibilityService.stopAll(onlyButtonId = buttonId)
    }

    fun stopAll() {
        AutoWriterInputMethodService.stopAll()
        AutoWriterAccessibilityService.stopAll()
    }
}
