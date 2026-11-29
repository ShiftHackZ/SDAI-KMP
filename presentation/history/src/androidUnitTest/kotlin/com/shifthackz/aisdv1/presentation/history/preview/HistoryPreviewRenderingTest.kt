package com.shifthackz.aisdv1.presentation.history.preview

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.shifthackz.aisdv1.core.localization.Localization
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the actual image-history screen for empty, failed and populated reads.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class HistoryPreviewRenderingTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given image history preview with no saved entries, history renders, expected empty state shown`() {
        // Given
        val scenario =
            HistoryPreviewParameterProvider().values.single { it.name == "Empty history" }

        // When
        compose.setContent { HistoryPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("gallery_empty_title")).assertIsDisplayed()
    }

    @Test
    fun `given image history preview with a failed read, history renders, expected failure message shown`() {
        // Given
        val scenario = HistoryPreviewParameterProvider().values.single { it.name == "Read failure" }

        // When
        compose.setContent { HistoryPreview(scenario) }

        // Then
        compose.onNodeWithText("Unable to load history").assertIsDisplayed()
    }

    @Test
    fun `given populated image history preview, landscape entry renders, expected its prompt and dimensions shown`() {
        // Given
        val scenario =
            HistoryPreviewParameterProvider().values.single { it.name == "Landscape thumbnail" }

        // When
        compose.setContent { HistoryPreview(scenario) }

        // Then
        compose.onNodeWithText("A wide coastal panorama at sunset", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("1024", substring = true).assertIsDisplayed()
    }
}
