package com.shifthackz.aisdv1.core.model

import android.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Verifies text values used by dialogs and Android notification bridges.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class UiTextTest {
    private val application = RuntimeEnvironment.getApplication()

    @Test
    fun `given nested UI text with a resource and a count, Android resolves the label, expected translated resource and count`() {
        // Given
        val text = UiText.Concat(
            R.string.ok.asUiText(),
            UiText.Concat("Image".asUiText(), 3, separator = " ")
        )

        // When
        val label = text.asString(application)

        // Then
        assertEquals("${application.getString(R.string.ok)}Image 3 ", label)
    }

    @Test
    fun `given an Android resource with a nested text argument, resource is resolved, expected framework formatting with the resolved argument`() {
        // Given
        val id = R.string.untitled
        val argument = R.string.cancel.asUiText()
        val text = UiText.Resource(id, argument)

        // When
        val label = text.asString(application.resources)

        // Then
        assertEquals(
            application.resources.getString(
                id,
                application.getString(R.string.cancel)
            ), label
        )
    }

    @Test
    fun `given two UI text concatenations with matching parts, deduplication is applied, expected one equivalent value retained`() {
        // Given
        val first: UiText = UiText.Concat("Steps".asUiText(), 20)
        val second: UiText = UiText.Concat("Steps".asUiText(), 20)
        val changed: UiText = UiText.Concat("Steps".asUiText(), 28)

        // When
        val labels = setOf(first, second, changed)

        // Then
        assertEquals(2, labels.size)
        assertEquals(first.hashCode(), second.hashCode())
        assertFalse(first.equals("Steps20"))
        assertFalse(first.equals(UiText.empty))
    }

    @Test
    fun `given notification text wraps Android resources, equivalent and distinct resource IDs are compared, expected identity based on the resource`() {
        // Given
        val first: UiText = UiText.Resource(R.string.ok)
        val equivalent: UiText = UiText.Resource(R.string.ok)
        val different: UiText = UiText.Resource(R.string.cancel)

        // When
        val retained = setOf(first, equivalent, different)

        // Then
        assertEquals(2, retained.size)
        assertTrue(first.equals(equivalent))
        assertFalse(first.equals(different))
        assertEquals(first.hashCode(), equivalent.hashCode())
    }

    @Test
    fun `given an inline notification label is plain text, it is resolved through Android resources, expected the exact static label`() {
        // Given
        val label = "Image saved".asUiText()

        // When
        val result = label.asString(application)

        // Then
        assertEquals("Image saved", result)
        assertEquals(label, "Image saved".asUiText())
        assertFalse(label.equals("Different title".asUiText()))
    }

    @Test
    fun `given notification labels have different text shapes, they are compared, expected static resource and concatenated values remain distinct`() {
        // Given
        val static: UiText = "OK".asUiText()
        val resource: UiText = R.string.ok.asUiText()
        val concatenated: UiText = UiText.Concat(static)

        // When
        val labels = listOf(static, resource, concatenated).distinct()

        // Then
        assertEquals(listOf(static, resource, concatenated), labels)
        assertFalse(resource.equals(static))
        assertFalse(resource.equals(concatenated))
        assertFalse(concatenated.equals(resource))
    }
}
