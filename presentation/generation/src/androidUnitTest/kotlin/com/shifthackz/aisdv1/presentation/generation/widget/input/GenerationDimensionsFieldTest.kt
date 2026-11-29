package com.shifthackz.aisdv1.presentation.generation.widget.input

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.generation.txt2img.TextToImageState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises the editable and preset dimension controls through the production generation form UI.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w400dp-h640dp")
class GenerationDimensionsFieldTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `given editable dimensions, invalid width and normalized height are pasted, expected only the valid height edit`() {
        // Given
        var state by mutableStateOf(
            TextToImageState(
                mode = ServerSource.AUTOMATIC1111,
                width = "512",
                height = "768"
            )
        )
        val events = mutableListOf<GenerationInputFormEvent>()
        compose.setContent {
            MaterialTheme {
                GenerationBaseDimensions(
                    state = state,
                    isImg2Img = false,
                    onEvent = {
                        events += it
                        if (it is GenerationInputFormEvent.UpdateHeight) state =
                            state.copy(height = it.value)
                    },
                )
            }
        }
        val width =
            compose.onNode(hasSetTextAction() and hasContentDescription(Localization.string("width")))
        val height =
            compose.onNode(hasSetTextAction() and hasContentDescription(Localization.string("height")))

        // When
        width.performTextReplacement("12345")
        height.performTextReplacement("64x0")

        // Then
        width.assertTextContains("512")
        height.assertTextContains("640")
        assertEquals(listOf(GenerationInputFormEvent.UpdateHeight("640")), events)
    }

    @Test
    fun `given preset dimensions, a new width is selected, expected only the width event`() {
        // Given
        val state = TextToImageState(
            mode = ServerSource.LOCAL_MICROSOFT_ONNX,
            width = "512",
            height = "448"
        )
        val events = mutableListOf<GenerationInputFormEvent>()
        compose.setContent {
            MaterialTheme {
                GenerationBaseDimensions(
                    state = state,
                    isImg2Img = false,
                    onEvent = { events += it },
                )
            }
        }

        // When
        compose.onNodeWithText("512").performClick()
        compose.onNodeWithText("384").performClick()

        // Then
        assertEquals(listOf(GenerationInputFormEvent.UpdateWidth("384")), events)
    }
}
