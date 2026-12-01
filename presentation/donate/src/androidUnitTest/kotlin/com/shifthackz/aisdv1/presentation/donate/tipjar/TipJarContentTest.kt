package com.shifthackz.aisdv1.presentation.donate.tipjar

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.TipProducts
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises tip loading and recovery through the production content and shared platform controls.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w756dp-h1024dp")
class TipJarContentTest {
    @get:Rule
    val compose = createComposeRule()
    private lateinit var previousLanguage: String
    private val intents = mutableListOf<TipJarIntent>()
    private val product =
        IapProduct(TipProducts.ids.first(), "Small tip", "Optional support", "€0.99")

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
    fun `given tip jar submitted support request, Close is clicked, expected shared card action sizing and dismiss intent`() {
        // Given
        render(TipJarState(products = listOf(product), isLoading = false, hasPendingNotice = true))
        // When
        compose.onNodeWithText(Localization.string("action_close")).performClick()
        // Then
        assertEquals(listOf(TipJarIntent.DismissNotice), intents)
        compose.onNodeWithText(Localization.string("action_close")).assertWidthIsAtLeast(144.dp)
        compose.onNodeWithText(Localization.string("donate_options_title")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("donate_tip_pending")).assertIsDisplayed()
        compose.onNodeWithText(product.formattedPrice).assertIsDisplayed()
    }

    @Test
    fun `given tip jar initial load, content is composed, expected accessible shimmer without error or retry`() {
        // Given
        render(TipJarState())
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithContentDescription(Localization.string("loading")).assertIsDisplayed()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertCountEquals(1)
        compose.onNodeWithText(Localization.string("retry")).assertDoesNotExist()
        compose.onNodeWithText(Localization.string("donate_tip_error")).assertDoesNotExist()
        compose.onNodeWithText(Localization.string("donate_tip_unavailable")).assertDoesNotExist()
    }

    @Test
    fun `given tip jar store failure, shared retry is clicked, expected retry intent and catalog action sizing`() {
        // Given
        render(TipJarState(isLoading = false, hasError = true))
        // When
        compose.onNodeWithText(Localization.string("retry")).performClick()
        // Then
        assertEquals(listOf(TipJarIntent.Retry), intents)
        compose.onNodeWithText(Localization.string("retry")).assertWidthIsAtLeast(144.dp)
        compose.onNodeWithText(Localization.string("donate_options_title")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("donate_tip_error")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("donate_tip_unavailable")).assertDoesNotExist()
    }

    @Test
    fun `given tip jar unavailable products, shared retry is clicked, expected retry without purchase choices`() {
        // Given
        render(TipJarState(isLoading = false))
        // When
        compose.onNodeWithText(Localization.string("retry")).performClick()
        // Then
        assertEquals(listOf(TipJarIntent.Retry), intents)
        compose.onNodeWithText(Localization.string("donate_tip_unavailable")).assertIsDisplayed()
        compose.onNodeWithText(product.formattedPrice).assertDoesNotExist()
    }

    @Test
    fun `given tip jar failed catalog retry, content is composed, expected retained error and disabled loading action`() {
        // Given
        render(TipJarState(hasError = true))
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText(Localization.string("loading")).assertIsNotEnabled()
        compose.onNodeWithText(Localization.string("donate_tip_error")).assertIsDisplayed()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertCountEquals(0)
    }

    @Test
    fun `given tip jar purchase failure with products, price is clicked, expected retained choices and purchase intent`() {
        // Given
        render(TipJarState(products = listOf(product), isLoading = false, hasError = true))
        // When
        compose.onNodeWithText(product.formattedPrice).performClick()
        // Then
        assertEquals(listOf(TipJarIntent.Purchase(product.productId)), intents)
        compose.onNodeWithText(Localization.string("donate_tip_error")).assertIsDisplayed()
        compose.onNodeWithText(product.formattedPrice).assertWidthIsAtLeast(680.dp)
    }

    @Test
    fun `given tip jar purchase in flight, content is composed, expected disabled platform purchase action`() {
        // Given
        render(TipJarState(products = listOf(product), isLoading = false, isPurchasing = true))
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText(product.formattedPrice).assertIsNotEnabled()
    }

    private fun render(state: TipJarState) {
        compose.setContent {
            MaterialTheme {
                TipJarContent(
                    state,
                    tipJarStrings(),
                    rememberLazyListState(),
                    false,
                    { intents += it })
            }
        }
    }
}
