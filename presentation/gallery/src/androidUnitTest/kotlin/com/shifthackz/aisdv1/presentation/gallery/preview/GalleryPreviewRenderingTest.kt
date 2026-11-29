package com.shifthackz.aisdv1.presentation.gallery.preview

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.shifthackz.aisdv1.core.localization.Localization
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies gallery metadata, group actions and confirmation renders with the IDE's existing fixtures.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class GalleryPreviewRenderingTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given gallery metadata preview with local generation information, details render, expected provider model and acceleration shown`() {
        // Given
        val scenario = GalleryDetailPreviewParameterProvider().values.single {
            it.name == "Generation metadata"
        }

        // When
        compose.setContent { GalleryDetailPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("gallery_info_field_provider"))
            .assertIsDisplayed()
        compose.onNodeWithText("MNN").assertIsDisplayed()
        compose.onNodeWithText("Sample diffusion model").assertIsDisplayed()
        compose.onNodeWithText("CPU").assertIsDisplayed()
    }

    @Test
    fun `given legacy gallery metadata preview without generation provenance, details render, expected provider label retained with missing value markers`() {
        // Given
        val scenario = GalleryDetailPreviewParameterProvider().values.single {
            it.name == "Legacy metadata"
        }

        // When
        compose.setContent { GalleryDetailPreview(scenario) }

        // Then
        val providerLabel = Localization.string("gallery_info_field_provider")
        compose.onNodeWithText(providerLabel).assertIsDisplayed()
        compose.onNode(hasText("-") and hasAnySibling(hasText(providerLabel))).assertIsDisplayed()
        compose.onNodeWithText("Sample diffusion model").assertDoesNotExist()
    }

    @Test
    fun `given gallery preview with items selected outside the loaded metadata window, grid renders, expected selection count and actions retained`() {
        // Given
        val scenario = GalleryPreviewParameterProvider().values.single {
            it.name == "Selection outside metadata window"
        }

        // When
        compose.setContent { GalleryPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("gallery_menu_selected", "1"))
            .assertIsDisplayed()
        compose.onNodeWithContentDescription(Localization.string("gallery_action_delete"))
            .assertIsDisplayed()
    }

    @Test
    fun `given gallery preview with only liked images selected, selection bar renders, expected Unlike offered`() {
        // Given
        val scenario = GalleryPreviewParameterProvider().values.single {
            it.name == "Selection · All liked"
        }

        // When
        compose.setContent { GalleryPreview(scenario) }

        // Then
        compose.onNodeWithContentDescription(Localization.string("gallery_action_unlike"))
            .assertIsDisplayed()
        compose.onNodeWithContentDescription(Localization.string("gallery_action_like"))
            .assertDoesNotExist()
    }

    @Test
    fun `given gallery export error preview, modal renders, expected failure details shown`() {
        // Given
        val scenario = GalleryModalPreviewParameterProvider().values.single {
            it.name == "Operation error"
        }

        // When
        compose.setContent { GalleryPreview(scenario) }

        // Then
        compose.onNodeWithText("The image archive could not be created.").assertIsDisplayed()
    }

    @Test
    fun `given gallery detail action error preview, dialog renders, expected error stays visible over the image`() {
        // Given
        val scenario = GalleryDetailModalPreviewParameterProvider().values.single {
            it.name == "Operation error"
        }

        // When
        compose.setContent { GalleryDetailPreview(scenario) }

        // Then
        compose.onNodeWithText("The image could not be saved.").assertIsDisplayed()
    }
}
