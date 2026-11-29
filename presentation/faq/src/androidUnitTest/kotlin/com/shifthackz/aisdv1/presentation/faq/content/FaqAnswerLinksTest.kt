package com.shifthackz.aisdv1.presentation.faq.content

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Verifies that FAQ links cover the URL characters and leave surrounding prose intact.
 *
 * @author Dmitriy Moroz
 */
class FaqAnswerLinksTest {
    @Test
    fun `given FAQ answer links, URLs appear at paragraph start and inside parentheses, expected URL-only annotations`() {
        // Given
        val first = "https://example.org/start"
        val second = "https://example.org/folder_(part)"
        val paragraph = "$first, or ($second)."

        // When
        val annotated = paragraph.withFaqLinks(TextLinkStyles())
        val links = annotated.getLinkAnnotations(0, annotated.length)

        // Then
        assertEquals(paragraph, annotated.text)
        assertEquals(listOf(0, paragraph.indexOf(second)), links.map { it.start })
        assertEquals(
            listOf(first, second),
            links.map { annotated.text.substring(it.start, it.end) })
        assertEquals(listOf(first, second), links.map { (it.item as LinkAnnotation.Url).url })
    }
}
