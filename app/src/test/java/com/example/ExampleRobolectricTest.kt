package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ui.PulseDashboardScreen
import com.example.ui.theme.PulseBellTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PulseBell", appName)
    }

    @Test
    fun `dashboard renders hero controls and cards`() {
        composeTestRule.setContent {
            PulseBellTheme {
                PulseDashboardScreen()
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hero_status_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_schedule_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_sound_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("frequency_card"))
        composeTestRule.onNodeWithTag("frequency_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("active_window_card"))
        composeTestRule.onNodeWithTag("active_window_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("audio_source_card"))
        composeTestRule.onNodeWithTag("audio_source_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("volume_envelope_card"))
        composeTestRule.onNodeWithTag("volume_envelope_card").assertIsDisplayed()
    }

    @Test
    fun `playing notification configures deleteIntent to stop sound on dismiss`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notification = com.example.audio.NotificationPlaybackService.buildPlayingNotification(
            context = context,
            isTest = false,
            rampSeconds = 10,
            maxVolumePercent = 80,
            playDurationSeconds = 20
        )
        org.junit.Assert.assertNotNull(notification.deleteIntent)
        org.junit.Assert.assertEquals(
            0,
            notification.flags and android.app.Notification.FLAG_ONGOING_EVENT
        )
    }
}
