package com.example.service

import com.example.data.FloatingButtonProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Unified Key Mapper-style text-injection dispatcher.
 *
 * Priority order:
 * 1. Companion [AutoWriterInputMethodService] when it has a genuinely active input session.
 *    If its connection turns out to be stale (e.g., user dismissed a text field via Back),
 *    automatically falls back to [AutoWriterAccessibilityService].
 * 2. [AutoWriterAccessibilityService] (ACTION_SET_TEXT + incremental ACTION_PASTE fallback).
 * 3. Armed companion IME watcher if selected and waiting for an input channel.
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
        // Cancel any stale job on either engine before dispatching the new press.
        stopAll()

        // 1. Key Mapper-style background keyboard (preferred whenever it has a connection,
        //    INCLUDING TYPE_NULL games/apps/background screens without a classic text field).
        if (AutoWriterInputMethodService.hasLiveInputConnection()) {
            val imeStarted = AutoWriterInputMethodService.triggerContinuousHold(profile)
            if (imeStarted) return DispatchResult.STARTED_IME
        }

        // 2. AccessibilityService direct injection when a visible editable field is active.
        if (AutoWriterAccessibilityService.isConnected.value && AutoWriterAccessibilityService.hasEditableTarget()) {
            val a11yStarted = AutoWriterAccessibilityService.triggerContinuousHold(profile)
            if (a11yStarted) return DispatchResult.STARTED_ACCESSIBILITY
        }

        // 3. Companion IME selected and waiting for an input channel (works in background after Back).
        if (AutoWriterInputMethodService.isConnected.value) {
            val imeStarted = AutoWriterInputMethodService.triggerContinuousHold(profile, allowWaiting = true)
            if (imeStarted) return DispatchResult.STARTED_IME
        }

        // 4. AccessibilityService fallback (watches for a field & copies payload silently).
        if (AutoWriterAccessibilityService.isConnected.value) {
            val a11yStarted = AutoWriterAccessibilityService.triggerContinuousHold(profile)
            if (a11yStarted) return DispatchResult.STARTED_ACCESSIBILITY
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
