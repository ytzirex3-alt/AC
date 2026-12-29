package com.example

import android.content.Context
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.ButtonIcon
import com.example.data.ButtonPalette
import com.example.data.ButtonWriteMode
import com.example.data.FloatingButtonProfile
import com.example.data.FloatingPosition
import com.example.data.RepeatSeparator
import com.example.service.AutoWriterAccessibilityService
import com.example.service.AutoWriterInputMethodService
import com.example.service.FloatingOverlayService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FloatingAutoWriterRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun manifestDeclaresOverlayAccessibilityAndImeServices() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Floating Auto Writer", context.getString(R.string.app_name))

        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES
        )
        val permissions = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(permissions.contains("android.permission.SYSTEM_ALERT_WINDOW"))
        assertTrue(permissions.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE"))
        assertTrue(permissions.contains("android.permission.POST_NOTIFICATIONS"))
        assertTrue(permissions.contains("android.permission.RECEIVE_BOOT_COMPLETED"))

        val a11yService = pkgInfo.services?.firstOrNull {
            it.name == AutoWriterAccessibilityService::class.java.name
        }
        assertNotNull("AutoWriterAccessibilityService must be registered", a11yService)
        assertEquals(
            "android.permission.BIND_ACCESSIBILITY_SERVICE",
            a11yService?.permission
        )

        val imeService = pkgInfo.services?.firstOrNull {
            it.name == AutoWriterInputMethodService::class.java.name
        }
        assertNotNull("AutoWriterInputMethodService must be registered", imeService)
        assertEquals(
            "android.permission.BIND_INPUT_METHOD",
            imeService?.permission
        )

        // Verify simultaneous multi-touch window flags
        val flags = FloatingOverlayService.OVERLAY_WINDOW_FLAGS
        assertTrue((flags and WindowManager.LayoutParams.FLAG_SPLIT_TOUCH) != 0)
        assertTrue((flags and WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL) != 0)
        assertTrue((flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0)
    }

    @Test
    fun multipleButtonsIconsAndPositionsPersistIndependently() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<FloatingAutoWriterApp>()
        val repo = app.container.settingsRepository

        val btnA = FloatingButtonProfile(
            id = "btn_alpha",
            label = "A",
            text = "Hello fast",
            repeatCount = 2,
            speedCps = 500,
            speedUnit = com.example.data.SpeedUnit.WORDS_PER_SEC,
            position = FloatingPosition(0.15f, 0.25f),
            colorHex = ButtonPalette.EMERALD,
            icon = ButtonIcon.SWORD,
            sizeDp = 72
        )
        val btnB = FloatingButtonProfile(
            id = "btn_beta",
            label = "B",
            text = "Second macro",
            repeatCount = 5,
            speedCps = 600,
            speedUnit = com.example.data.SpeedUnit.CHARS_PER_SEC,
            position = FloatingPosition(0.85f, 0.72f),
            colorHex = ButtonPalette.CORAL,
            icon = ButtonIcon.PLUS,
            sizeDp = 150
        )

        repo.upsertButton(btnA)
        repo.upsertButton(btnB)
        repo.updateButtonPosition("btn_alpha", FloatingPosition(0.22f, 0.44f))

        val loaded = repo.getSnapshot().buttons
        val loadedA = loaded.firstOrNull { it.id == "btn_alpha" }
        val loadedB = loaded.firstOrNull { it.id == "btn_beta" }

        assertNotNull(loadedA)
        assertNotNull(loadedB)
        assertEquals(0.22f, loadedA!!.position.xFraction, 0.001f)
        assertEquals(0.44f, loadedA.position.yFraction, 0.001f)
        assertEquals(500, loadedA.speedCps)
        assertEquals(com.example.data.SpeedUnit.WORDS_PER_SEC, loadedA.speedUnit)
        assertEquals(ButtonIcon.SWORD, loadedA.icon)
        assertEquals(72, loadedA.sizeDp)
        assertEquals(0.85f, loadedB!!.position.xFraction, 0.001f)
        assertEquals(600, loadedB.speedCps)
        assertEquals(com.example.data.SpeedUnit.CHARS_PER_SEC, loadedB.speedUnit)
        assertEquals(ButtonIcon.PLUS, loadedB.icon)
        assertEquals(FloatingButtonProfile.MAX_SIZE_DP, loadedB.sizeDp)

        assertEquals(ButtonIcon.SWORD, ButtonIcon.forIndex(0))
        assertEquals(ButtonIcon.PLUS, ButtonIcon.forIndex(1))
        assertEquals(ButtonIcon.BOLT, ButtonIcon.forIndex(2))

        repo.deleteButton("btn_alpha")
        assertTrue(repo.getSnapshot().buttons.none { it.id == "btn_alpha" })
    }

    @Test
    fun navigationTabsImeAndKeyMapperControlsRender() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ime_status_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("enable_floating_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("add_floating_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_actions").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("detect_action_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_lab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("start_writing_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_position").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("position_preview_canvas").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("enable_ime_settings_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("select_ime_picker_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("grant_accessibility_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun rapidTripleTapUnlocksOnlyOnThreeFastShortTaps() {
        val taps = ArrayDeque<Long>()

        // 3 rapid quick taps within 520ms -> unlocks Move Mode
        assertEquals(false, FloatingOverlayService.registerTapAndCheckTripleTap(taps, nowMs = 1000L, pressDurationMs = 60L))
        assertEquals(false, FloatingOverlayService.registerTapAndCheckTripleTap(taps, nowMs = 1150L, pressDurationMs = 55L))
        assertEquals(true, FloatingOverlayService.registerTapAndCheckTripleTap(taps, nowMs = 1320L, pressDurationMs = 70L))
        assertTrue(taps.isEmpty())

        // 3 slow taps spanning > 520ms -> stays locked
        assertEquals(false, FloatingOverlayService.registerTapAndCheckTripleTap(taps, nowMs = 2000L, pressDurationMs = 60L))
        assertEquals(false, FloatingOverlayService.registerTapAndCheckTripleTap(taps, nowMs = 2350L, pressDurationMs = 60L))
        assertEquals(false, FloatingOverlayService.registerTapAndCheckTripleTap(taps, nowMs = 2650L, pressDurationMs = 60L))

        // Long hold interrupts tap sequence -> stays locked
        taps.clear()
        assertEquals(false, FloatingOverlayService.registerTapAndCheckTripleTap(taps, nowMs = 3000L, pressDurationMs = 50L))
        assertEquals(false, FloatingOverlayService.registerTapAndCheckTripleTap(taps, nowMs = 3120L, pressDurationMs = 50L))
        assertEquals(false, FloatingOverlayService.registerTapAndCheckTripleTap(taps, nowMs = 3280L, pressDurationMs = 300L))
        assertTrue(taps.isEmpty())
    }

    @Test
    fun seriesModePersistsAndBuildsRotationSequence() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<FloatingAutoWriterApp>()
        val repo = app.container.settingsRepository

        val seriesBtn = FloatingButtonProfile(
            id = "btn_series_123",
            label = "S1",
            text = "",
            writeMode = ButtonWriteMode.SERIES,
            seriesItems = listOf("1", "2", "3"),
            repeatCount = 2,
            speedCps = 25,
            speedUnit = com.example.data.SpeedUnit.WORDS_PER_SEC,
            separator = RepeatSeparator.SPACE,
            icon = ButtonIcon.BOLT
        )

        repo.upsertButton(seriesBtn)
        val loaded = repo.getSnapshot().buttons.firstOrNull { it.id == "btn_series_123" }

        assertNotNull(loaded)
        assertEquals(ButtonWriteMode.SERIES, loaded!!.writeMode)
        assertEquals(listOf("1", "2", "3"), loaded.effectiveSequence())
        assertEquals("1 → 2 → 3", loaded.summaryPreview())
        assertEquals("25 step/s", loaded.speedBadge())
        assertEquals("1 2 3 1 2 3", loaded.buildRepeatedPayload())

        repo.deleteButton("btn_series_123")
    }

    @Test
    fun sequenceCursorNeverDropsLastStepOnTransientFailure() {
        val cursor = com.example.service.SequenceCursor(
            sequence = listOf("1", "2", "3"),
            separatorToken = " ",
            speedUnit = com.example.data.SpeedUnit.WORDS_PER_SEC,
            runOnce = true
        )

        val first = cursor.peekNext(1)!!
        assertEquals("1", first.text)
        cursor.commit(first)

        val second = cursor.peekNext(1)!!
        assertEquals(" 2", second.text)
        cursor.commit(second)

        // Simulate a transient write failure on the LAST step — do NOT commit!
        val lastAttempt1 = cursor.peekNext(1)!!
        assertEquals(" 3", lastAttempt1.text)
        assertEquals(false, cursor.isFinished())

        // Retry MUST return the exact same final step " 3" instead of finishing/dropping it!
        val lastAttempt2 = cursor.peekNext(1)!!
        assertEquals(" 3", lastAttempt2.text)
        cursor.commit(lastAttempt2)
        assertEquals(true, cursor.isFinished())
        assertEquals(null, cursor.peekNext(1))
    }

    @Test
    fun rollingTailCapsOutputToPreventHeavyWriteLag() {
        val builder = StringBuilder()
        val hugeChunk = "A".repeat(com.example.engine.AutoWriterEngine.MAX_DISPLAY_CHARS + 500) + "END"
        com.example.engine.AutoWriterEngine.appendRollingTail(builder, hugeChunk)
        assertEquals(com.example.engine.AutoWriterEngine.MAX_DISPLAY_CHARS, builder.length)
        assertTrue(builder.endsWith("END"))

        com.example.engine.AutoWriterEngine.appendRollingTail(builder, "123")
        assertEquals(com.example.engine.AutoWriterEngine.MAX_DISPLAY_CHARS, builder.length)
        assertTrue(builder.endsWith("END123"))
    }

    @Test
    fun gameKeyMapperProducesGameCompatibleKeyEvents() {
        val kcm = android.view.KeyCharacterMap.load(android.view.KeyCharacterMap.VIRTUAL_KEYBOARD)
        val oneSpec = com.example.service.GameKeyMapper.resolveKeySpec('1', kcm)!!
        assertEquals(android.view.KeyEvent.KEYCODE_1, oneSpec.keyCode)

        val down = com.example.service.GameKeyMapper.buildKeyEvent(
            downTime = 1000L,
            eventTime = 1000L,
            action = android.view.KeyEvent.ACTION_DOWN,
            keyCode = oneSpec.keyCode,
            metaState = oneSpec.metaState
        )
        assertEquals(android.view.InputDevice.SOURCE_KEYBOARD, down.source)
        assertEquals(2, down.scanCode)
        assertTrue((down.flags and android.view.KeyEvent.FLAG_KEEP_TOUCH_MODE) != 0)
        assertEquals(android.view.KeyEvent.ACTION_DOWN, down.action)

        assertEquals(30, com.example.service.GameKeyMapper.scanCodeForKeyCode(android.view.KeyEvent.KEYCODE_A))
        assertEquals(57, com.example.service.GameKeyMapper.scanCodeForKeyCode(android.view.KeyEvent.KEYCODE_SPACE))
        assertEquals(true, com.example.service.GameKeyMapper.canEncodeAsKeyEvents("1"))
        assertEquals(true, com.example.service.GameKeyMapper.canEncodeAsKeyEvents("a\nb"))
        assertEquals(false, com.example.service.GameKeyMapper.canEncodeAsKeyEvents("مرحبا"))
        assertTrue(com.example.service.GameKeyMapper.recommendedHoldMs(100L) in 6L..22L)
        assertTrue(com.example.service.GameKeyMapper.recommendedHoldMs(10L) in 6L..22L)
    }

    @Test
    fun actionKeyManagerSafetyFilterDetectAndTriggersWork() {
        val manager = com.example.service.ActionKeyManager
        manager.resetForTest()

        // Safety guard: never capture or block system keys.
        assertEquals(false, manager.isCapturableKeyCode(android.view.KeyEvent.KEYCODE_POWER))
        assertEquals(false, manager.isCapturableKeyCode(android.view.KeyEvent.KEYCODE_HOME))
        assertEquals(false, manager.isCapturableKeyCode(android.view.KeyEvent.KEYCODE_MENU))
        assertEquals(false, manager.isCapturableKeyCode(android.view.KeyEvent.KEYCODE_UNKNOWN))
        assertEquals(true, manager.isCapturableKeyCode(android.view.KeyEvent.KEYCODE_VOLUME_UP))
        assertEquals(true, manager.isCapturableKeyCode(android.view.KeyEvent.KEYCODE_VOLUME_DOWN))

        assertTrue(manager.formatKeyDisplayName(android.view.KeyEvent.KEYCODE_VOLUME_UP).contains("Volume Up"))

        // Detect Action captures Volume Up and swallows matching ACTION_UP.
        manager.startDetecting()
        assertEquals(true, manager.isDetecting.value)
        assertEquals(
            false,
            manager.handleKeyAction(
                keyCode = android.view.KeyEvent.KEYCODE_POWER,
                action = android.view.KeyEvent.ACTION_DOWN,
                repeatCount = 0,
                eventTimeMs = 100L
            )
        )
        assertEquals(
            true,
            manager.handleKeyAction(
                keyCode = android.view.KeyEvent.KEYCODE_VOLUME_UP,
                action = android.view.KeyEvent.ACTION_DOWN,
                repeatCount = 0,
                eventTimeMs = 200L
            )
        )
        assertEquals(false, manager.isDetecting.value)
        assertEquals(android.view.KeyEvent.KEYCODE_VOLUME_UP, manager.detectedKey.value?.keyCode)
        assertEquals(
            true,
            manager.handleKeyAction(
                keyCode = android.view.KeyEvent.KEYCODE_VOLUME_UP,
                action = android.view.KeyEvent.ACTION_UP,
                repeatCount = 0,
                eventTimeMs = 250L
            )
        )

        // Rule matching: HOLD_REPEAT starts on down, stops on up, blocks original key.
        val started = mutableListOf<Pair<String, Boolean>>()
        val stopped = mutableListOf<String>()
        manager.onStartDispatch = { rule, singleShot -> started.add(rule.id to singleShot) }
        manager.onStopDispatch = { id -> stopped.add(id) }

        val holdRule = com.example.data.ActionTriggerRule(
            id = "rule_hold",
            keyCode = android.view.KeyEvent.KEYCODE_VOLUME_UP,
            keyDisplayName = "رفع الصوت (Volume Up)",
            text = "1",
            triggerType = com.example.data.ActionTriggerType.HOLD_REPEAT,
            blockOriginalKey = true
        )
        val doubleTapRule = com.example.data.ActionTriggerRule(
            id = "rule_double",
            keyCode = android.view.KeyEvent.KEYCODE_VOLUME_DOWN,
            keyDisplayName = "خفض الصوت (Volume Down)",
            text = "e",
            triggerType = com.example.data.ActionTriggerType.DOUBLE_TAP,
            blockOriginalKey = true
        )
        manager.updateRules(enabled = true, rules = listOf(holdRule, doubleTapRule))

        assertEquals(
            true,
            manager.handleKeyAction(android.view.KeyEvent.KEYCODE_VOLUME_UP, android.view.KeyEvent.ACTION_DOWN, 0, 1000L)
        )
        assertEquals(listOf("rule_hold" to false), started)
        assertEquals(
            true,
            manager.handleKeyAction(android.view.KeyEvent.KEYCODE_VOLUME_UP, android.view.KeyEvent.ACTION_UP, 0, 1200L)
        )
        assertEquals(listOf("action_rule_hold"), stopped)

        // Double tap: first tap passes through, second tap within 320ms fires single-shot!
        assertEquals(
            false,
            manager.handleKeyAction(android.view.KeyEvent.KEYCODE_VOLUME_DOWN, android.view.KeyEvent.ACTION_DOWN, 0, 2000L)
        )
        assertEquals(
            false,
            manager.handleKeyAction(android.view.KeyEvent.KEYCODE_VOLUME_DOWN, android.view.KeyEvent.ACTION_UP, 0, 2050L)
        )
        assertEquals(
            true,
            manager.handleKeyAction(android.view.KeyEvent.KEYCODE_VOLUME_DOWN, android.view.KeyEvent.ACTION_DOWN, 0, 2200L)
        )
        assertEquals(listOf("rule_hold" to false, "rule_double" to true), started)

        manager.resetForTest()
    }

    @Test
    fun actionRulesPersistRoundTrip() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<FloatingAutoWriterApp>()
        val repo = app.container.settingsRepository

        val rule = com.example.data.ActionTriggerRule(
            id = "action_test_vol_up",
            keyCode = android.view.KeyEvent.KEYCODE_VOLUME_UP,
            keyDisplayName = "رفع الصوت (Volume Up)",
            label = "ضرب سريع",
            text = "",
            writeMode = ButtonWriteMode.SERIES,
            seriesItems = listOf("1", "2", "3"),
            triggerType = com.example.data.ActionTriggerType.SINGLE_TAP,
            speedCps = 40,
            blockOriginalKey = true
        )

        repo.upsertActionRule(rule)
        repo.toggleActionsEnabled(true)
        val loaded = repo.getSnapshot().actionRules.firstOrNull { it.id == "action_test_vol_up" }

        assertNotNull(loaded)
        assertEquals(android.view.KeyEvent.KEYCODE_VOLUME_UP, loaded!!.keyCode)
        assertEquals("ضرب سريع", loaded.label)
        assertEquals(ButtonWriteMode.SERIES, loaded.writeMode)
        assertEquals(listOf("1", "2", "3"), loaded.seriesItems)
        assertEquals(com.example.data.ActionTriggerType.SINGLE_TAP, loaded.triggerType)
        assertEquals(true, loaded.blockOriginalKey)

        repo.toggleActionRuleEnabled("action_test_vol_up", false)
        assertEquals(false, repo.getSnapshot().actionRules.first { it.id == "action_test_vol_up" }.enabled)

        repo.deleteActionRule("action_test_vol_up")
        assertTrue(repo.getSnapshot().actionRules.none { it.id == "action_test_vol_up" })
    }

    @Test
    fun allButtonIconsHaveUniqueDrawablesAndLabels() {
        val primaries = ButtonIcon.primaryChoices
        assertEquals(12, primaries.size)
        assertEquals(13, ButtonIcon.allChoices.size)

        val drawables = primaries.map { icon ->
            val res = com.example.ui.components.buttonIconDrawableRes(icon)
            assertNotNull("Drawable missing for $icon", res)
            res!!
        }
        assertEquals(primaries.size, drawables.toSet().size)

        val labels = ButtonIcon.allChoices.map { com.example.ui.components.buttonIconLabelRes(it) }
        assertEquals(ButtonIcon.allChoices.size, labels.toSet().size)
    }
}

