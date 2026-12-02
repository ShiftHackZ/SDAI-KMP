package com.shifthackz.aisdv1.presentation.donate.preview

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shifthackz.aisdv1.core.localization.Localization
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the preview renderer uses the same support list and tab content as the route.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w756dp-h1024dp")
class DonatePreviewRenderingTest {
    @get:Rule
    val compose = createComposeRule()
    private lateinit var previousLanguage: String

    @Before
    fun useEnglish() {
        previousLanguage = Localization.currentLanguageCode()
        Localization.setLanguageCode("en")
    }

    @After
    fun restoreLanguage() {
        Localization.setLanguageCode(previousLanguage)
    }

    @Test
    fun `given store preview, catalog is rendered, expected Apple metadata and inert payment action`() {
        // Given
        val scenario =
            DonatePreviewParameterProvider().values.single { it.name == "iOS · Tips available" }
        val product = scenario.tips.products.first()

        // When
        compose.setContent { DonatePreview(scenario) }
        compose.onNodeWithText(product.formattedPrice).performClick()

        // Then
        compose.onNodeWithText(Localization.string("donate_support_explanation"))
            .assertIsDisplayed()
        compose.onNodeWithText(product.title).assertIsDisplayed()
        compose.onNodeWithText(product.formattedPrice).assertIsDisplayed()
    }

    @Test
    fun `given external preview, empty options render, expected support invitation without application graph`() {
        // Given
        val scenario =
            DonatePreviewParameterProvider().values.single { it.name == "Full / FOSS · Payment empty" }

        // When
        compose.setContent { DonatePreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("donate_support_explanation"))
            .assertIsDisplayed()
        compose.onNodeWithText(Localization.string("donate_options_empty")).assertIsDisplayed()
    }

    @Test
    fun `given scrolled supporter preview, renderer selects initial row, expected requested supporter remains visible`() {
        // Given
        val scenario =
            DonatePreviewParameterProvider().values.first { it.firstVisibleItem > 0 && it.supporters.supporters.isNotEmpty() }

        // When
        compose.setContent { DonatePreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("donate_supporters_tab")).assertIsDisplayed()
        compose.onNodeWithText(scenario.supporters.supporters[scenario.firstVisibleItem - 1].name)
            .assertExists()
    }
}
