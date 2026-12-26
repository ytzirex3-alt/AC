package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.ButtonPalette
import com.example.data.FloatingButtonProfile
import com.example.data.FloatingPosition
import com.example.service.AutoWriterAccessibilityService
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
    fun manifestDeclaresOverlayAndAccessibilityService() {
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
    }

    @Test
    fun multipleButtonsAndPositionsPersistIndependently() = runBlocking {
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
        assertEquals(72, loadedA.sizeDp)
        assertEquals(0.85f, loadedB!!.position.xFraction, 0.001f)
        assertEquals(600, loadedB.speedCps)
        assertEquals(com.example.data.SpeedUnit.CHARS_PER_SEC, loadedB.speedUnit)
        assertEquals(FloatingButtonProfile.MAX_SIZE_DP, loadedB.sizeDp)

        repo.deleteButton("btn_alpha")
        assertTrue(repo.getSnapshot().buttons.none { it.id == "btn_alpha" })
    }

    @Test
    fun navigationTabsAndKeyMapperControlsRender() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("enable_floating_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("add_floating_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_lab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("start_writing_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_position").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("position_preview_canvas").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("grant_accessibility_button").performScrollTo().assertIsDisplayed()
    }
}
