package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NaaKiranaDatabase
import com.example.di.AppContainer
import com.example.ui.NaaKiranaApp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaKiranaUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<NaaKiranaApplication>()
        NaaKiranaDatabase.resetInstanceForTest()
        context.deleteDatabase(NaaKiranaDatabase.DATABASE_NAME)
        runBlocking {
            AppContainer(context).settingsPreferences.clearAll()
        }
    }

    @After
    fun teardown() {
        val context = ApplicationProvider.getApplicationContext<NaaKiranaApplication>()
        runBlocking {
            AppContainer(context).settingsPreferences.clearAll()
        }
        NaaKiranaDatabase.resetInstanceForTest()
        context.deleteDatabase(NaaKiranaDatabase.DATABASE_NAME)
    }

    @Test
    fun `onboarding_language_switch_and_dashboard_navigation`() {
        val context = ApplicationProvider.getApplicationContext<NaaKiranaApplication>()
        val container = AppContainer(context)

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("నా దుకాణ్").fetchSemanticsNodes().isNotEmpty()
        }

        // Step 1: Telugu default welcome screen
        composeRule.onNodeWithText("నా దుకాణ్").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("select_language_english").fetchSemanticsNodes().isNotEmpty()
        }

        // Step 2: Switch to English and verify immediate UI update
        composeRule.onNodeWithTag("select_language_english").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Choose Your Language").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Choose Your Language").assertIsDisplayed()

        // Switch back to Telugu and verify immediate Telugu rendering
        composeRule.onNodeWithTag("select_language_telugu").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("మీ భాషను ఎంచుకోండి").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("మీ భాషను ఎంచుకోండి").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_language_next").performClick()
        composeRule.waitForIdle()

        // Step 3: Enter Shop Details in Telugu
        composeRule.onNodeWithTag("onboarding_shop_name_input").performTextInput("శ్రీ లక్ష్మి కిరాణా")
        composeRule.onNodeWithTag("onboarding_owner_name_input").performTextInput("శ్రీనివాస్")
        composeRule.onNodeWithTag("onboarding_shop_next").performClick()
        composeRule.waitForIdle()

        // Step 4: Complete setup and enter dashboard
        composeRule.onNodeWithTag("onboarding_enter_dashboard").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("language_toggle_pill").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify Dashboard renders shop name and language toggle works live
        composeRule.onNodeWithText("శ్రీ లక్ష్మి కిరాణా").assertIsDisplayed()
        composeRule.onNodeWithTag("language_toggle_pill").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Today's Sales").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Today's Sales").assertIsDisplayed()
        // Telugu shop name remains preserved even when UI switches to English
        composeRule.onNodeWithText("శ్రీ లక్ష్మి కిరాణా").assertIsDisplayed()

        // Reset back to Telugu
        composeRule.onNodeWithTag("language_toggle_pill").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("నేటి అమ్మకాలు").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("నేటి అమ్మకాలు").assertIsDisplayed()
    }
}
