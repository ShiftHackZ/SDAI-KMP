package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises hints and opt-in focus through the Android implementation of the shared text field.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PlatformTextFieldTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `given a rounded prompt editor, text is entered and cleared, expected the empty hint tracks the value`() {
        // Given
        var prompt by mutableStateOf("")
        compose.setContent {
            MaterialTheme {
                PlatformTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = "Prompt",
                    placeholder = "Type your prompt",
                )
            }
        }
        val editor = compose.onNode(hasSetTextAction())
        compose.onNodeWithText("Type your prompt", useUnmergedTree = true).assertExists()

        // When
        editor.performTextReplacement("A hill in the mist")

        // Then
        editor.assertTextContains("A hill in the mist")
        compose.onNodeWithText("Type your prompt", useUnmergedTree = true).assertDoesNotExist()

        // When
        editor.performTextReplacement("")

        // Then
        compose.onNodeWithText("Type your prompt", useUnmergedTree = true).assertExists()
        compose.runOnIdle { assertEquals("", prompt) }
    }

    @Test
    fun `given a rounded server URL editor, focus is requested at entry, expected the enabled field is ready to type`() {
        // Given
        val label = "Server URL"

        // When
        compose.setContent {
            MaterialTheme {
                PlatformTextField(
                    value = "",
                    onValueChange = {},
                    label = label,
                    shouldRequestFocus = true
                )
            }
        }

        // Then
        compose.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun `given a disabled rounded server URL editor, focus is requested, expected the field stays disabled and unfocused`() {
        // Given
        val label = "Server URL"
        val focusChanges = mutableListOf<Boolean>()

        // When
        compose.setContent {
            MaterialTheme {
                PlatformTextField(
                    value = "",
                    onValueChange = {},
                    label = label,
                    enabled = false,
                    shouldRequestFocus = true,
                    onFocusChange = { focusChanges += it },
                )
            }
        }

        // Then
        compose.onNodeWithContentDescription(label).assertIsNotEnabled()
        compose.runOnIdle { assertFalse(true in focusChanges) }
    }
}
