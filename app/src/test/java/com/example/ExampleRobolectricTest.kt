package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun readStringFromContext_returnsSlideCast() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("SlideCast", appName)
    }

    @Test
    fun remoteConsole_displaysPrimaryControlsAndOpensConnections() {
        composeTestRule.onNodeWithText("SlideCast").assertIsDisplayed()
        composeTestRule.onNodeWithTag("next_slide_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prev_slide_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pocket_mode_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_play_pause_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_status_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_status_badge").assertIsDisplayed()

        composeTestRule.onNodeWithTag("connection_status_pill").performClick()
        composeTestRule.onNodeWithText("Windows Connection").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_connections_button").performClick()

        composeTestRule.onNodeWithTag("settings_button").performClick()
        composeTestRule.onNodeWithText("Remote Preferences").assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_lockscreen_switch").assertIsDisplayed()
    }

    @Test
    fun laserPointerMode_displaysPadColorSwatchesAndSizeSlider() {
        composeTestRule.onNodeWithTag("deck_mode_LASER").performClick()
        composeTestRule.onNodeWithTag("laser_pointer_pad").assertIsDisplayed()
        composeTestRule.onNodeWithTag("laser_color_RED").assertIsDisplayed()
        composeTestRule.onNodeWithTag("laser_color_GREEN").performClick()
        composeTestRule.onNodeWithTag("laser_color_CYAN").assertIsDisplayed()
        composeTestRule.onNodeWithTag("laser_size_slider").assertIsDisplayed()
    }

    @Test
    fun slideGestures_swipeLeftAndRightShowVisualFeedback() {
        composeTestRule.onNodeWithTag("slide_swipe_gesture_area").performTouchInput {
            swipeLeft()
        }
        composeTestRule.onNodeWithTag("swipe_visual_feedback").assertIsDisplayed()

        composeTestRule.onNodeWithTag("slide_swipe_gesture_area").performTouchInput {
            swipeRight()
        }
        composeTestRule.onNodeWithTag("swipe_visual_feedback").assertIsDisplayed()
    }

    @Test
    fun powershellScript_hasValidHereStringTerminatorsAndNoHtml() {
        val script = com.example.transport.WindowsReceiverScript.powershellScript
        val lines = script.lines()
        org.junit.Assert.assertTrue(lines.first().startsWith("# SlideCast"))
        org.junit.Assert.assertFalse(script.contains("&nbsp;"))
        org.junit.Assert.assertFalse(script.contains("<html", ignoreCase = true))
        org.junit.Assert.assertFalse(script.contains("\$st:"))
        org.junit.Assert.assertFalse(script.contains("\$volLevel:"))
        org.junit.Assert.assertFalse(script.contains("\$env:COMPUTERNAME:"))
        org.junit.Assert.assertTrue(script.contains("NotifyIcon"))
        org.junit.Assert.assertTrue(script.contains("-BackgroundWorker"))
        org.junit.Assert.assertTrue(lines.any { it == "'@" })
        org.junit.Assert.assertTrue(lines.any { it == "'@ -ReferencedAssemblies System.Windows.Forms" })
    }
}
