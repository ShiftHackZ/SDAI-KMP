package com.shifthackz.aisdv1.presentation.debug.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.debug.DebugMenuIntent
import com.shifthackz.aisdv1.presentation.debug.DebugMenuScreenContent
import com.shifthackz.aisdv1.presentation.debug.debugMenuScreenStrings
import com.shifthackz.aisdv1.presentation.debug.toContentState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks that device capabilities control the developer menu and capture toggle requests.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class DebugMenuContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given a logs only developer menu, the screen opens, expected unsupported work capture and scheduler controls hidden`() {
        // Given
        val scenario = DebugMenuPreviewParameterProvider().values.single { it.name == "Logs only" }

        // When
        compose.setContent { DebugMenuPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("debug_action_logger")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("ui_diagnostics_capture")).assertDoesNotExist()
        compose.onNodeWithText(Localization.string("debug_action_work_cancel_all"))
            .assertDoesNotExist()
        compose.onNodeWithText(Localization.string("debug_action_ld_scheduler"))
            .assertDoesNotExist()
    }

    @Test
    fun `given diagnostic capture controls, the toggle is used before and during capture, expected start then stop requests`() {
        // Given
        val cases = DebugMenuPreviewParameterProvider().values.associateBy { it.name }
        var state by mutableStateOf(cases.getValue("Android · Capture off").state)
        val intents = mutableListOf<DebugMenuIntent>()
        compose.setContent {
            DebugMenuPreviewTheme {
                DebugMenuScreenContent(
                    strings = debugMenuScreenStrings(),
                    state = state.toContentState(),
                    processIntent = intents::add,
                )
            }
        }

        // When
        val capture = compose.onNodeWithText(Localization.string("ui_diagnostics_capture"))
        capture.performClick()
        compose.runOnUiThread { state = cases.getValue("Android · Capturing").state }
        capture.performClick()

        // Then
        assertEquals(listOf(DebugMenuIntent.StartUiCapture, DebugMenuIntent.StopUiCapture), intents)
    }
}
