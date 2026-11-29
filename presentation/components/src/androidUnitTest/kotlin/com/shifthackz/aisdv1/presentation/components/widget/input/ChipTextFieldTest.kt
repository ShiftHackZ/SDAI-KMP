package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import com.shifthackz.aisdv1.presentation.components.widget.input.chip.ChipTextField
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises the empty hint and draft in the tagged prompt editor.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ChipTextFieldTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `given an empty tagged prompt, text is entered and cleared, expected the hint reflects the draft`() {
        // Given
        val hint = "Type your prompt"
        compose.setContent {
            MaterialTheme {
                ChipTextField(
                    label = "Prompt",
                    placeholder = hint,
                    chipEventListener = {},
                    chipContent = { _, _ -> },
                )
            }
        }
        val editor = compose.onNode(hasSetTextAction())
        compose.onNodeWithText(hint).assertExists()

        // When
        editor.performTextReplacement("A moonlit forest")

        // Then
        editor.assertTextContains("A moonlit forest")
        compose.onNodeWithText(hint).assertDoesNotExist()

        // When
        editor.performTextReplacement("")

        // Then
        compose.onNodeWithText(hint).assertExists()
    }
}
