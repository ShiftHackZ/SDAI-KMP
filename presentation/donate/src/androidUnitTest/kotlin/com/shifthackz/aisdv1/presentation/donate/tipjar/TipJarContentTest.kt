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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.presentation.donate.ways.WaysToSupportContent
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

    @Test
    fun `given verified tip completion, thanks is composed, expected illustrated polite acknowledgement without purchase action`() {
        // Given
        render(TipJarState(products = listOf(product), isLoading = false, hasCompletedTip = true))

        // When
        compose.waitForIdle()

        // Then
        compose.onNodeWithText(Localization.string("donate_tip_thanks")).assertIsDisplayed()
            .assertHasNoClickAction()
        compose.onNode(
            SemanticsMatcher.expectValue(
                SemanticsProperties.LiveRegion,
                LiveRegionMode.Polite
            )
        ).assertIsDisplayed()
        compose.onNodeWithText(product.formattedPrice).assertIsEnabled()
        assertEquals(emptyList<TipJarIntent>(), intents)
    }

    @Test
    fun `given pending and completed tip, content renders both notices, expected independent thanks and dismiss action`() {
        // Given
        render(
            TipJarState(
                products = listOf(product),
                isLoading = false,
                hasPendingNotice = true,
                hasCompletedTip = true
            )
        )

        // When
        compose.onNodeWithText(Localization.string("action_close")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("donate_tip_thanks")).performScrollTo()
            .assertIsDisplayed()
        assertEquals(listOf(TipJarIntent.DismissNotice), intents)
    }

    @Test
    fun `given partial tip catalog, medium and large choices are selected, expected identity-specific purchase intents`() {
        // Given
        val medium = product.copy(
            productId = TipProducts.ids[1],
            title = "Medium tip",
            description = "",
            formattedPrice = "€4.99"
        )
        val large = product.copy(
            productId = TipProducts.ids[2],
            title = "Large tip",
            formattedPrice = "€9.99"
        )
        render(TipJarState(products = listOf(large, medium), isLoading = false))

        // When
        compose.onNodeWithText(large.formattedPrice).performScrollTo().performClick()
        compose.onNodeWithText(medium.formattedPrice).performScrollTo().performClick()

        // Then
        assertEquals(
            listOf(
                TipJarIntent.Purchase(large.productId),
                TipJarIntent.Purchase(medium.productId)
            ), intents
        )
        compose.onNodeWithText(medium.title).assertIsDisplayed()
    }

    @Test
    fun `given retained tip choices during refresh, content renders, expected disabled prices without initial shimmer`() {
        // Given
        render(TipJarState(products = listOf(product), isLoading = true))

        // When
        compose.onNodeWithText(product.formattedPrice).performClick()

        // Then
        compose.onNodeWithText(product.formattedPrice).assertIsNotEnabled()
        compose.onNodeWithContentDescription(Localization.string("loading")).assertDoesNotExist()
        assertEquals(emptyList<TipJarIntent>(), intents)
    }

    @Test
    fun `given unrecognized product illustration, card renders store metadata, expected usable action without an invented image`() {
        // Given
        val unknown = product.copy(productId = "unrecognized", description = " \t ")
        render(TipJarState(products = listOf(unknown), isLoading = false))

        // When
        compose.onNodeWithText(unknown.formattedPrice).performClick()

        // Then
        compose.onNodeWithText(unknown.title).assertIsDisplayed()
        compose.onNodeWithText(unknown.description).assertDoesNotExist()
        assertEquals(listOf(TipJarIntent.Purchase(unknown.productId)), intents)
    }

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
        compose.onNodeWithText(Localization.string("donate_support_explanation"))
            .assertIsDisplayed()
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
        compose.onNodeWithText(Localization.string("donate_support_explanation"))
            .assertIsDisplayed()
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
                WaysToSupportContent(
                    tips = state,
                    options = null,
                    listState = rememberLazyListState(),
                    canReportToolbarScroll = false,
                    onTipIntent = { intents += it },
                    onOptionsIntent = {},
                )
            }
        }
    }
}
