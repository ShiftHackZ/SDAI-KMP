package com.shifthackz.aisdv1.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.ServerSource
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Exercises route changes from an existing Android installation with its local provider selected.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalTestApi::class)
@Config(
    application = AiStableDiffusionClientApp::class,
    qualifiers = "en-w480dp-h900dp",
)
class ConfiguredAppNavigationTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Before
    fun prepareConfiguredInstallation() {
        val application = RuntimeEnvironment.getApplication() as AiStableDiffusionClientApp
        val preferences = application.appServices.preferenceManager
        preferences.onBoardingComplete = true
        preferences.forceSetupAfterUpdate = false
        preferences.source = ServerSource.LOCAL_MICROSOFT_ONNX
    }

    @Test
    @Config(sdk = [34])
    fun `given a configured installation without images, history and gallery opened before Settings, expected empty states and correct navigation`() {
        // Given
        launchFlowActivity().use {
            val gallery = bottomTab("home_tab_gallery")
            val settings = bottomTab("home_tab_settings")
            val history = hasContentDescription(Localization.string("title_generation_history"))
            compose.waitUntilAtLeastOneExists(history, timeoutMillis = 5_000)

            // When
            compose.onNode(history).performClick()
            val emptyGallery = Localization.string("gallery_empty_title")
            compose.waitUntilAtLeastOneExists(hasText(emptyGallery), timeoutMillis = 5_000)
            compose.onNodeWithText(emptyGallery).assertIsDisplayed()
            compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
                .performSemanticsAction(SemanticsActions.Dismiss)
            compose.onNodeWithText(emptyGallery).assertDoesNotExist()
            compose.onNode(gallery).performClick()
            compose.waitUntilAtLeastOneExists(hasText(emptyGallery), timeoutMillis = 5_000)
            compose.onNodeWithText(emptyGallery).assertIsDisplayed()
            compose.onNode(settings).performClick()

            // Then
            val settingsHeader = Localization.string("settings_header_server")
            compose.waitUntilAtLeastOneExists(hasText(settingsHeader), timeoutMillis = 5_000)
            compose.onNodeWithText(settingsHeader).assertIsDisplayed()
        }
    }

    @Test
    @Config(sdk = [35])
    fun `given configured installation in Settings, network usage reset and Civitai history opened, expected both routes return to Settings`() {
        // Given
        launchFlowActivity().use {
            val settings = bottomTab("home_tab_settings")
            compose.waitUntilAtLeastOneExists(settings, timeoutMillis = 5_000)
            compose.onNode(settings).performClick()
            val usage = Localization.string("settings_item_network_usage")
            val list = SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
            compose.waitUntilAtLeastOneExists(list, timeoutMillis = 5_000)
            compose.onNode(list).performScrollToNode(hasText(usage))

            // When
            compose.onNodeWithText(usage).performClick()
            val resetStatistics = Localization.string("settings_usage_reset_network")
            compose.waitUntilAtLeastOneExists(hasText(resetStatistics), timeoutMillis = 5_000)
            compose.onNodeWithText(resetStatistics).assertIsDisplayed().performClick()
            compose.onNodeWithText(Localization.string("settings_usage_total")).assertIsDisplayed()
            compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()
            compose.onNode(settings and isSelected()).assertIsDisplayed()
            val civitai = Localization.string("civitai_title")
            compose.onNode(list).performScrollToNode(hasText(civitai))
            compose.onNodeWithText(civitai).performClick()
            val history = Localization.string("civitai_history")
            compose.waitUntilAtLeastOneExists(hasText(history), timeoutMillis = 5_000)
            compose.onNodeWithText(history).performClick()

            // Then
            val emptyHistory = Localization.string("civitai_history_empty")
            compose.waitUntilAtLeastOneExists(hasText(emptyHistory), timeoutMillis = 5_000)
            compose.onNodeWithText(emptyHistory).assertIsDisplayed()
            compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()
            compose.onNodeWithText(Localization.string("civitai_sign_in")).assertIsDisplayed()
            compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()
            compose.onNode(settings and isSelected()).assertIsDisplayed()
        }
    }

    /**
     * Identifies the bottom bar tab while the unopened drawer retains its own destination node.
     *
     * @param label Localization key used by the bottom bar.
     * @author Dmitriy Moroz
     */
    private fun bottomTab(label: String) =
        hasText(Localization.string(label)) and hasClickAction() and
                SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick)
}
