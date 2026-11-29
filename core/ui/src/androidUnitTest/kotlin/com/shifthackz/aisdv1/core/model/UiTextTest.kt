package com.shifthackz.aisdv1.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
            android.R.string.ok.asUiText(),
            UiText.Concat("Image".asUiText(), 3, separator = " ")
        )

        // When
        val label = text.asString(application)

        // Then
        assertEquals("${application.getString(android.R.string.ok)}Image 3 ", label)
    }

    @Test
    fun `given an Android resource with a nested text argument, resource is resolved, expected framework formatting with the resolved argument`() {
        // Given
        val id = android.R.string.untitled
        val argument = android.R.string.cancel.asUiText()
        val text = UiText.Resource(id, argument)

        // When
        val label = text.asString(application.resources)

        // Then
        assertEquals(
            application.resources.getString(
                id,
                application.getString(android.R.string.cancel)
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
}
