package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.components.widget.engine.EngineSelectionContent
import com.shifthackz.aisdv1.presentation.components.widget.engine.EngineSelectionIntent
import com.shifthackz.aisdv1.presentation.components.widget.engine.EngineSelectionState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies that the rounded checkpoint menu delivers the selected model to the form owner.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w360dp-h640dp")
class GenerationModelDropdownTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `given SD model picker, another checkpoint is selected, expected its identifier is emitted and displayed`() {
        // Given
        val intents = mutableListOf<EngineSelectionIntent>()
        var state by mutableStateOf(
            EngineSelectionState(
                loading = false,
                mode = ServerSource.AUTOMATIC1111,
                sdModels = listOf("First checkpoint", "Second checkpoint"),
                selectedSdModel = "First checkpoint",
            ),
        )
        compose.setContent {
            MaterialTheme {
                EngineSelectionContent(
                    state = state,
                    processIntent = {
                        intents += it
                        state = state.copy(selectedSdModel = it.value)
                    },
                )
            }
        }

        // When
        compose.onNodeWithText("First checkpoint").performClick()
        compose.onNodeWithText("Second checkpoint").performClick()

        // Then
        compose.onNodeWithText("Second checkpoint").assertExists()
        compose.onNodeWithText("First checkpoint").assertDoesNotExist()
        assertEquals(listOf(EngineSelectionIntent("Second checkpoint")), intents)
    }
}
