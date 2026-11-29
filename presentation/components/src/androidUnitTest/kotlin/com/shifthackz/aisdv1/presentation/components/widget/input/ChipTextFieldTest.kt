package com.shifthackz.aisdv1.presentation.components.widget.input

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.shifthackz.aisdv1.presentation.components.widget.input.chip.ChipTextField
import com.shifthackz.aisdv1.presentation.components.widget.input.chip.ChipTextFieldEvent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises draft editing and chip submission through the shared tagged prompt field.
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

    @Test
    fun `given a tagged prompt has a draft, a trailing separator is typed, expected trimmed chip submitted and draft reset`() {
        // Given
        val draft = mutableStateOf(TextFieldValue(" soft light"))
        val events = mutableListOf<ChipTextFieldEvent<String>>()
        compose.setContent {
            MaterialTheme {
                ChipTextField(
                    textFieldValueState = draft,
                    chipEventListener = { events.add(it) }) { _, item -> Text(item) }
            }
        }

        // When
        compose.onNode(hasSetTextAction()).performTextReplacement(" soft light,")

        // Then
        compose.runOnIdle {
            assertEquals(listOf(ChipTextFieldEvent.Add("soft light")), events)
            assertEquals(TextFieldValue(), draft.value)
        }
    }

    @Test
    fun `given typed text remains in the tagged prompt editor, additional delimited tags are pasted, expected only pasted tags emitted in order`() {
        // Given
        val draft = mutableStateOf(TextFieldValue("portrait"))
        val events = mutableListOf<ChipTextFieldEvent<String>>()
        compose.setContent {
            MaterialTheme {
                ChipTextField(
                    textFieldValueState = draft,
                    chipEventListener = { events.add(it) }) { _, item -> Text(item) }
            }
        }

        // When
        compose.onNode(hasSetTextAction()).performTextReplacement("portrait, sky, , warm light")

        // Then
        compose.runOnIdle {
            assertEquals(listOf(ChipTextFieldEvent.AddBatch(listOf("sky", "warm light"))), events)
            assertEquals("portrait", draft.value.text)
        }
    }

    @Test
    fun `given an empty tagged field, only delimiters and whitespace are pasted, expected no empty chip emitted`() {
        // Given
        val draft = mutableStateOf(TextFieldValue())
        val events = mutableListOf<ChipTextFieldEvent<String>>()
        compose.setContent {
            MaterialTheme {
                ChipTextField(
                    textFieldValueState = draft,
                    chipEventListener = { events.add(it) }) { _, item -> Text(item) }
            }
        }

        // When
        compose.onNode(hasSetTextAction()).performTextReplacement(", , , ")

        // Then
        compose.runOnIdle {
            assertEquals(emptyList<ChipTextFieldEvent<String>>(), events)
            assertEquals("", draft.value.text)
        }
    }

    @Test
    fun `given a tagged number field contains a draft, Done is pressed, expected parsed numeric chip and empty draft`() {
        // Given
        val draft = mutableStateOf(TextFieldValue(" 42 "))
        val events = mutableListOf<ChipTextFieldEvent<Int>>()
        compose.setContent {
            MaterialTheme {
                ChipTextField(
                    textFieldValueState = draft,
                    chipTextToItemMapper = String::toInt,
                    chipItemToTextMapper = Int::toString,
                    chipEventListener = { events.add(it) },
                    chipContent = { _, item -> Text(item.toString()) },
                )
            }
        }
        val input = compose.onNode(hasSetTextAction())
        input.performClick()

        // When
        input.performImeAction()

        // Then
        compose.runOnIdle {
            assertEquals(listOf(ChipTextFieldEvent.Add(42)), events)
            assertEquals("", draft.value.text)
        }
    }

    @Test
    fun `given a tagged field contains two chips and an empty draft, Backspace is pressed, expected last chip moved to the editor`() {
        // Given
        val draft = mutableStateOf(TextFieldValue())
        val events = mutableListOf<ChipTextFieldEvent<String>>()
        compose.setContent {
            MaterialTheme {
                ChipTextField(
                    textFieldValueState = draft,
                    chips = listOf("forest", "night sky"),
                    chipEventListener = { events.add(it) },
                    chipContent = { _, item -> Text(item) },
                )
            }
        }
        val input = compose.onNode(hasSetTextAction(), useUnmergedTree = true)
        input.performClick()
        input.assertIsFocused()

        // When
        input.performKeyInput { pressKey(Key.Backspace) }

        // Then
        compose.runOnIdle {
            assertEquals(listOf(ChipTextFieldEvent.Remove<String>(1)), events)
            assertEquals(TextFieldValue("night sky", TextRange(9)), draft.value)
        }
    }

    @Test
    fun `given a custom tag delimiter is configured, its separator is typed, expected configured delimiter commits instead of a comma`() {
        // Given
        val draft = mutableStateOf(TextFieldValue("green, blue"))
        val events = mutableListOf<ChipTextFieldEvent<String>>()
        compose.setContent {
            MaterialTheme {
                ChipTextField(
                    textFieldValueState = draft,
                    chipSeparatorChar = '|',
                    chipEventListener = { events.add(it) },
                    chipContent = { _, item -> Text(item) },
                )
            }
        }

        // When
        compose.onNode(hasSetTextAction()).performTextReplacement("green, blue|")

        // Then
        compose.runOnIdle { assertEquals(listOf(ChipTextFieldEvent.Add("green, blue")), events) }
    }
}
