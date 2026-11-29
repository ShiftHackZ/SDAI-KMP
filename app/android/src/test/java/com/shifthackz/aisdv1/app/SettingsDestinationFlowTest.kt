package com.shifthackz.aisdv1.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Opens Settings destinations through the production activity, navigation graph and persisted preferences.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalTestApi::class)
@Config(
    application = AiStableDiffusionClientApp::class,
    qualifiers = "en-w480dp-h900dp",
)
class SettingsDestinationFlowTest {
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
    @Config(sdk = [31])
    fun `given configured installation without benchmark results or a backup, Benchmark and Restore opened, expected empty score and file selection`() {
        // Given
        launchFlowActivity().use {
            openSettings()

            // When
            openSettingsItem("settings_item_benchmark")
            waitForLabel("benchmark_no_results").assertIsDisplayed()
            waitForLabel("benchmark_hardware").assertIsDisplayed()
            navigateBack()
            openSettingsItem("backup_title")
            waitForLabel("backup_create").assertIsDisplayed()
            waitForLabel("backup_restore_tab").performClick()

            // Then
            waitForLabel("backup_choose_file").assertIsDisplayed()
            waitForLabel("backup_restore").assertIsNotEnabled()
        }
    }

    @Test
    @Config(sdk = [33])
    fun `given a configured developer installation, Settings destinations are visited in sequence, expected parent menus and provider selection retained`() {
        // Given
        val application = RuntimeEnvironment.getApplication() as AiStableDiffusionClientApp
        application.appServices.preferenceManager.developerMode = true
        launchFlowActivity().use {
            openSettings()
            openSettingsItem("title_debug_menu")

            // When
            waitForLabel("debug_action_logger").performClick()
            waitForLabel("title_debug_logger").assertIsDisplayed()
            navigateBack()
            waitForLabel("debug_action_logger").assertIsDisplayed()
            navigateBack()
            openSettingsItem("settings_item_storage_usage")
            waitForLabel("settings_usage_total").assertIsDisplayed()
            navigateBack()
            awaitSettings()
            openSettingsItem("settings_item_config")
            waitForLabel("title_server_setup").assertIsDisplayed()
            navigateBack()
            awaitSettings()
            openSettingsItem("upscaler_configuration")
            waitForLabel("upscaler_configuration").assertIsDisplayed()
            navigateBack()
            awaitSettings()
            openSettingsItem("settings_item_donate")
            selectDonateSupporters()
            navigateBack()

            // Then
            awaitSettings()
            assertEquals(
                ServerSource.LOCAL_MICROSOFT_ONNX,
                application.appServices.preferenceManager.source,
            )
        }
    }

    private val settingsTab: SemanticsMatcher
        get() = hasText(Localization.string("home_tab_settings")) and hasClickAction() and
                SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick)

    /**
     * Opens the Settings tab from the configured app's home navigation.
     *
     * @author Dmitriy Moroz
     */
    private fun openSettings() {
        compose.waitUntilAtLeastOneExists(settingsTab, timeoutMillis = 5_000)
        compose.onNode(settingsTab).performClick()
    }

    /**
     * Verifies the retained Settings tab becomes visible after returning from a standalone route.
     *
     * @author Dmitriy Moroz
     */
    private fun awaitSettings() {
        val selected = settingsTab and isSelected()
        compose.waitUntilAtLeastOneExists(selected, timeoutMillis = 5_000)
        compose.onNode(selected).assertIsDisplayed()
    }

    /**
     * Selects the supporters tab independently of whether the remote list has loaded.
     *
     * @author Dmitriy Moroz
     */
    private fun selectDonateSupporters() {
        val options = hasText(Localization.string("donate_options_title")) and isSelected()
        val supporters = hasText(Localization.string("donate_supporters_tab")) and hasClickAction()
        compose.waitUntilAtLeastOneExists(options, timeoutMillis = 5_000)
        compose.onNode(options).assertIsDisplayed()
        compose.onNode(supporters).performClick()
        val selected = supporters and isSelected()
        compose.waitUntilAtLeastOneExists(selected, timeoutMillis = 5_000)
        compose.onNode(selected).assertIsDisplayed()
    }

    /**
     * Finds a Settings item in the lazy list and activates its navigation action.
     *
     * @param key Localization key for the Settings row label.
     * @author Dmitriy Moroz
     */
    private fun openSettingsItem(key: String) {
        val list = SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
        val text = Localization.string(key)
        compose.waitUntilAtLeastOneExists(list, timeoutMillis = 5_000)
        compose.onNode(list).performScrollToNode(hasText(text))
        compose.onNode(hasText(text) and hasAnyAncestor(list)).performClick()
    }

    /**
     * Returns to the previous in-app destination using the visible toolbar action.
     *
     * @author Dmitriy Moroz
     */
    private fun navigateBack() {
        compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()
    }

    /**
     * Waits for a destination to compose the supplied label after asynchronous navigation.
     *
     * @param key Localization key for the destination label.
     * @author Dmitriy Moroz
     */
    private fun waitForLabel(key: String): SemanticsNodeInteraction {
        val text = Localization.string(key)
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)
        return compose.onNodeWithText(text)
    }
}
