package com.shifthackz.aisdv1.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.shifthackz.aisdv1.core.localization.Localization
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Starts the real Android host with fresh app storage and verifies the first-launch setup flow.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalTestApi::class)
@Config(
    application = AiStableDiffusionClientApp::class,
    sdk = [28],
    qualifiers = "en-w480dp-h900dp",
)
class FirstLaunchFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun `given a fresh install, onboarding completes and Easy Diffusion is submitted empty, expected address validation prevents connection`() {
        // Given
        launchFlowActivity().use {
            val next = Localization.string("next")
            compose.waitUntilAtLeastOneExists(hasContentDescription(next), timeoutMillis = 5_000)

            // When
            repeat(5) {
                compose.onNodeWithContentDescription(next).assertIsDisplayed().performClick()
            }
            val welcomeTitle = Localization.string("backup_welcome_title")
            compose.waitUntilAtLeastOneExists(hasText(welcomeTitle), timeoutMillis = 5_000)
            compose.onNodeWithText(welcomeTitle).assertIsDisplayed()
            compose.onNodeWithText(Localization.string("backup_continue")).performClick()
            compose.waitUntilAtLeastOneExists(
                hasText(Localization.string("srv_step_1")),
                timeoutMillis = 5_000
            )
            compose.onNodeWithText(Localization.string("provider_search_hint"))
                .performTextInput("Easy Diffusion")
            compose.onNode(hasText(Localization.string("srv_type_easy_diffusion")) and isSelected())
                .assertIsDisplayed()
            compose.onNodeWithText(next).performClick()
            val connect = Localization.string("action_connect")
            compose.waitUntilAtLeastOneExists(hasText(connect), timeoutMillis = 5_000)
            compose.onNodeWithText(connect).performClick()

            // Then
            compose.onNodeWithText(Localization.string("error_invalid_url")).assertIsDisplayed()
            compose.onNodeWithText(connect).assertIsDisplayed()
        }
    }
}
