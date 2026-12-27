package com.example.service

import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent

/**
 * Pure helper for synthesizing genuine game-compatible [KeyEvent]s
 * (proper [InputDevice.SOURCE_KEYBOARD], Linux evdev scanCodes, and touch-safe flags)
 * so games like Minecraft Bedrock, Roblox, and SDL titles recognize key presses
 * reliably when an InputConnection is active.
 */
internal object GameKeyMapper {

    const val GAME_KEY_FLAGS: Int =
        KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE

    data class KeySpec(
        val keyCode: Int,
        val metaState: Int = 0
    )

    fun canEncodeAsKeyEvents(text: String): Boolean {
        if (text.isEmpty()) return false
        for (ch in text) {
            if (ch != '\n' && ch != '\t' && ch.code !in 0x20..0x7E) return false
        }
        return true
    }

    fun recommendedHoldMs(intervalMs: Long): Long =
        (intervalMs * 0.40).toLong().coerceIn(6L, 22L)

    fun buildKeyEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        keyCode: Int,
        metaState: Int = 0
    ): KeyEvent = KeyEvent(
        downTime,
        eventTime.coerceAtLeast(downTime),
        action,
        keyCode,
        0,
        metaState,
        KeyCharacterMap.VIRTUAL_KEYBOARD,
        scanCodeForKeyCode(keyCode),
        GAME_KEY_FLAGS,
        InputDevice.SOURCE_KEYBOARD
    )

    fun resolveKeySpec(ch: Char, keyCharMap: KeyCharacterMap): KeySpec? {
        directKeySpec(ch)?.let { return it }
        val events = runCatching { keyCharMap.getEvents(charArrayOf(ch)) }.getOrNull()
        val down = events?.firstOrNull { it.action == KeyEvent.ACTION_DOWN }
        return if (down != null && down.keyCode != KeyEvent.KEYCODE_UNKNOWN) {
            KeySpec(down.keyCode, down.metaState)
        } else {
            null
        }
    }

    private fun directKeySpec(ch: Char): KeySpec? = when (ch) {
        in '0'..'9' -> KeySpec(KeyEvent.KEYCODE_0 + (ch - '0'))
        in 'a'..'z' -> KeySpec(KeyEvent.KEYCODE_A + (ch - 'a'))
        in 'A'..'Z' -> KeySpec(KeyEvent.KEYCODE_A + (ch - 'A'), KeyEvent.META_SHIFT_ON)
        ' ' -> KeySpec(KeyEvent.KEYCODE_SPACE)
        '\n' -> KeySpec(KeyEvent.KEYCODE_ENTER)
        '\t' -> KeySpec(KeyEvent.KEYCODE_TAB)
        '-' -> KeySpec(KeyEvent.KEYCODE_MINUS)
        '=' -> KeySpec(KeyEvent.KEYCODE_EQUALS)
        '[' -> KeySpec(KeyEvent.KEYCODE_LEFT_BRACKET)
        ']' -> KeySpec(KeyEvent.KEYCODE_RIGHT_BRACKET)
        '\\' -> KeySpec(KeyEvent.KEYCODE_BACKSLASH)
        ';' -> KeySpec(KeyEvent.KEYCODE_SEMICOLON)
        '\'' -> KeySpec(KeyEvent.KEYCODE_APOSTROPHE)
        '`' -> KeySpec(KeyEvent.KEYCODE_GRAVE)
        ',' -> KeySpec(KeyEvent.KEYCODE_COMMA)
        '.' -> KeySpec(KeyEvent.KEYCODE_PERIOD)
        '/' -> KeySpec(KeyEvent.KEYCODE_SLASH)
        else -> null
    }

    fun scanCodeForKeyCode(keyCode: Int): Int = when (keyCode) {
        KeyEvent.KEYCODE_ESCAPE -> 1
        KeyEvent.KEYCODE_1 -> 2
        KeyEvent.KEYCODE_2 -> 3
        KeyEvent.KEYCODE_3 -> 4
        KeyEvent.KEYCODE_4 -> 5
        KeyEvent.KEYCODE_5 -> 6
        KeyEvent.KEYCODE_6 -> 7
        KeyEvent.KEYCODE_7 -> 8
        KeyEvent.KEYCODE_8 -> 9
        KeyEvent.KEYCODE_9 -> 10
        KeyEvent.KEYCODE_0 -> 11
        KeyEvent.KEYCODE_MINUS -> 12
        KeyEvent.KEYCODE_EQUALS -> 13
        KeyEvent.KEYCODE_DEL -> 14
        KeyEvent.KEYCODE_TAB -> 15
        KeyEvent.KEYCODE_Q -> 16
        KeyEvent.KEYCODE_W -> 17
        KeyEvent.KEYCODE_E -> 18
        KeyEvent.KEYCODE_R -> 19
        KeyEvent.KEYCODE_T -> 20
        KeyEvent.KEYCODE_Y -> 21
        KeyEvent.KEYCODE_U -> 22
        KeyEvent.KEYCODE_I -> 23
        KeyEvent.KEYCODE_O -> 24
        KeyEvent.KEYCODE_P -> 25
        KeyEvent.KEYCODE_LEFT_BRACKET -> 26
        KeyEvent.KEYCODE_RIGHT_BRACKET -> 27
        KeyEvent.KEYCODE_ENTER -> 28
        KeyEvent.KEYCODE_CTRL_LEFT -> 29
        KeyEvent.KEYCODE_A -> 30
        KeyEvent.KEYCODE_S -> 31
        KeyEvent.KEYCODE_D -> 32
        KeyEvent.KEYCODE_F -> 33
        KeyEvent.KEYCODE_G -> 34
        KeyEvent.KEYCODE_H -> 35
        KeyEvent.KEYCODE_J -> 36
        KeyEvent.KEYCODE_K -> 37
        KeyEvent.KEYCODE_L -> 38
        KeyEvent.KEYCODE_SEMICOLON -> 39
        KeyEvent.KEYCODE_APOSTROPHE -> 40
        KeyEvent.KEYCODE_GRAVE -> 41
        KeyEvent.KEYCODE_SHIFT_LEFT -> 42
        KeyEvent.KEYCODE_BACKSLASH -> 43
        KeyEvent.KEYCODE_Z -> 44
        KeyEvent.KEYCODE_X -> 45
        KeyEvent.KEYCODE_C -> 46
        KeyEvent.KEYCODE_V -> 47
        KeyEvent.KEYCODE_B -> 48
        KeyEvent.KEYCODE_N -> 49
        KeyEvent.KEYCODE_M -> 50
        KeyEvent.KEYCODE_COMMA -> 51
        KeyEvent.KEYCODE_PERIOD -> 52
        KeyEvent.KEYCODE_SLASH -> 53
        KeyEvent.KEYCODE_SPACE -> 57
        else -> 0
    }
}
