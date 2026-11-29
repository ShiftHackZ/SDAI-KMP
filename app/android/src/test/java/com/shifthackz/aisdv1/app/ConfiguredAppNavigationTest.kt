package com.shifthackz.aisdv1.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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
    fun `given configured installation with an empty gallery, gallery and settings tabs selected, expected correct destinations displayed`() {
        // Given
        launchFlowActivity().use {
            val gallery = bottomTab("home_tab_gallery")
            val settings = bottomTab("home_tab_settings")
            compose.waitUntilAtLeastOneExists(gallery, timeoutMillis = 5_000)

            // When
            compose.onNode(gallery).performClick()
            val emptyGallery = Localization.string("gallery_empty_title")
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
    fun `given configured installation in Settings, network usage opened and Back pressed, expected Settings restored`() {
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
            compose.onNodeWithText(resetStatistics).assertIsDisplayed()
            compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()

            // Then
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
