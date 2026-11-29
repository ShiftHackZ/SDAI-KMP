package com.shifthackz.aisdv1.presentation.components.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.preview.dialog.DialogPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.history.HistoryPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.input.InputPreviewProvider
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks validation, history and inference progress in the actual shared component preview renders.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w400dp-h700dp")
class ComponentPreviewRenderingTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given preview of a rejected server address, editor renders, expected value and validation message both shown`() {
        // Given
        val scenario =
            InputPreviewProvider().values.single { it.name == "PlatformTextField · Error" }

        // When
        showPreview(scenario)

        // Then
        compose.onNodeWithText("bad endpoint").assertIsDisplayed()
        compose.onNodeWithText("Enter a valid address").assertIsDisplayed()
    }

    @Test
    fun `given preview of a disabled field, editor renders, expected disabled semantics`() {
        // Given
        val scenario =
            InputPreviewProvider().values.single { it.name == "PlatformTextField · Disabled" }

        // When
        showPreview(scenario)

        // Then
        compose.onNodeWithContentDescription("Value").assertIsNotEnabled()
    }

    @Test
    fun `given preview of a queued generation, progress renders, expected queue position and estimated wait shown`() {
        // Given
        val scenario =
            DialogPreviewProvider().values.single { it.name == "ProgressDialogContent · Queued" }

        // When
        showPreview(scenario)

        // Then
        compose.onNodeWithText("Generation queued").assertIsDisplayed()
        compose.onNodeWithText("About 30 seconds").assertIsDisplayed()
        compose.onNodeWithText("Position 2").assertIsDisplayed()
    }

    @Test
    fun `given preview of measured generation, progress renders, expected sampling counter and elapsed time shown`() {
        // Given
        val scenario =
            DialogPreviewProvider().values.single { it.name == "ProgressDialogContent · Measured" }

        // When
        showPreview(scenario)

        // Then
        compose.onNodeWithText("Step 12 / 30").assertIsDisplayed()
        compose.onNodeWithText("00:42").assertIsDisplayed()
    }

    @Test
    fun `given preview of a generation history entry, history renders, expected prompt shown`() {
        // Given
        val scenario =
            HistoryPreviewProvider().values.single { it.name == "InputHistory · Image-to-image" }

        // When
        showPreview(scenario)

        // Then
        compose.onNodeWithText("A quiet mountain lake", substring = true, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `given preview of a history loading failure, history renders, expected recovery message shown`() {
        // Given
        val scenario = HistoryPreviewProvider().values.single { it.name == "InputHistory · Error" }

        // When
        showPreview(scenario)

        // Then
        compose.onNodeWithText("Unable to load history. Try again.").assertIsDisplayed()
    }

    /**
     * Mounts the selected preview with the palette and padding used in the IDE.
     *
     * @param scenario Preview case with its production component and captured state.
     * @author Dmitriy Moroz
     */
    private fun showPreview(scenario: ComponentPreviewCase) {
        compose.setContent {
            ComponentPreviewTheme {
                Box(Modifier.fillMaxSize().padding(16.dp)) {
                    scenario.content()
                }
            }
        }
    }
}
