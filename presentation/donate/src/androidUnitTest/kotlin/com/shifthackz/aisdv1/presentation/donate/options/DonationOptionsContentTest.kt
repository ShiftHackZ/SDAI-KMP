package com.shifthackz.aisdv1.presentation.donate.options

import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.DonationAsset
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOption
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises the production donation renderer and platform actions through real Compose semantics.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w756dp-h1024dp")
class DonationOptionsContentTest {
    @get:Rule
    val compose = createComposeRule()
    private lateinit var previousLanguage: String
    private val intents = mutableListOf<DonationOptionsIntent>()
    private val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
    private val option = DonationOption(
        "wallet",
        DonationOptionKind.CRYPTO,
        "BTC",
        "ExactAddress",
        assets = listOf(DonationAsset("BTC", "btc"))
    )
    private val group = DonationGroup("bitcoin", "Bitcoin", "Bitcoin network", true, listOf(option))
    private val ready = DonationOptionsState(
        isLoadingOptions = false,
        donationGroups = listOf(group)
    )

    @Before
    fun useEnglish() {
        previousLanguage = Localization.currentLanguageCode(); Localization.setLanguageCode("en")
    }

    @After
    fun restoreLanguage() {
        Localization.setLanguageCode(previousLanguage)
    }

    @Test
    fun `given donation payment page during first load, page is composed, expected progress without retry or empty message`() {
        // Given
        render(DonationOptionsState())
        // When
        compose.waitForIdle()
        // Then
        compose.onAllNodes(progress).assertCountEquals(1)
        compose.onNodeWithText(Localization.string("retry")).assertDoesNotExist()
        compose.onNodeWithText(Localization.string("donate_options_empty")).assertDoesNotExist()
    }

    @Test
    fun `given donation payment page after uncached failure, Retry is clicked, expected retry intent and model-download button width`() {
        // Given
        render(ready.copy(hasOptionsError = true, donationGroups = emptyList()))
        // When
        compose.onNodeWithText(Localization.string("retry")).performClick()
        // Then
        assertEquals(listOf(DonationOptionsIntent.RetryOptions), intents)
        compose.onNodeWithText(Localization.string("retry")).assertWidthIsAtLeast(144.dp)
        compose.onNodeWithText(Localization.string("donate_options_error")).assertIsDisplayed()
    }

    @Test
    fun `given donation payment page during failed retry, status is composed, expected disabled loading action and retained error`() {
        // Given
        render(
            ready.copy(
                hasOptionsError = true,
                isLoadingOptions = true,
                donationGroups = emptyList()
            )
        )
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText(Localization.string("loading")).assertIsNotEnabled()
        compose.onNodeWithText(Localization.string("donate_options_error")).assertIsDisplayed()
    }

    @Test
    fun `given donation payment page with saved choices, Retry is clicked, expected cache notice and retry without hiding choices`() {
        // Given
        render(ready.copy(isUsingCachedOptions = true))
        // When
        compose.onNodeWithText(Localization.string("retry")).performClick()
        // Then
        assertEquals(listOf(DonationOptionsIntent.RetryOptions), intents)
        compose.onNodeWithText(Localization.string("donate_cached")).assertIsDisplayed()
        compose.onNodeWithText("ExactAddress").assertIsDisplayed()
    }

    @Test
    fun `given donation payment page refreshing saved content, page is composed, expected disabled loading action and retained address`() {
        // Given
        render(ready.copy(isUsingCachedOptions = true, isLoadingOptions = true))
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText(Localization.string("loading")).assertIsNotEnabled()
        compose.onNodeWithText("ExactAddress").assertIsDisplayed()
    }

    @Test
    fun `given donation payment page with an empty successful catalog, page is composed, expected empty message without retry`() {
        // Given
        render(ready.copy(donationGroups = emptyList()))
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText(Localization.string("donate_options_empty")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("retry")).assertDoesNotExist()
    }

    @Test
    fun `given donation payment page with a crypto choice, Copy address is clicked, expected identifier-based selection intent`() {
        // Given
        render(ready)
        // When
        compose.onNodeWithText(Localization.string("donate_copy_address")).performClick()
        // Then
        assertEquals(listOf(DonationOptionsIntent.SelectOption("wallet")), intents)
        compose.onNodeWithText("BTC").assertIsDisplayed()
        compose.onNodeWithText("Bitcoin network").assertIsDisplayed()
    }

    @Test
    fun `given donation group with an external provider, provider action is clicked, expected link selection and label without address`() {
        // Given
        val link = DonationOption(
            "provider",
            DonationOptionKind.LINK,
            "Open provider",
            url = "https://example.com"
        )
        compose.setContent {
            MaterialTheme {
                DonationGroupCard(
                    group.copy(
                        network = "",
                        options = listOf(link)
                    ), donationOptionsStrings(), { intents += it })
            }
        }
        // When
        compose.onNode(hasText("Open provider") and hasClickAction()).performClick()
        // Then
        assertEquals(listOf(DonationOptionsIntent.SelectOption("provider")), intents)
        compose.onNodeWithText("ExactAddress").assertDoesNotExist()
    }

    @Test
    fun `given donation assets with bundled and unknown icons, row is composed, expected every ticker retained`() {
        // Given
        val assets = listOf(
            DonationAsset("BTC", "btc"),
            DonationAsset("ETH", "eth"),
            DonationAsset("USDT", "usdt"),
            DonationAsset("USDC", "usdc"),
            DonationAsset("BNB", "bnb"),
            DonationAsset("NEW", "future")
        )
        compose.setContent { MaterialTheme { DonationAssets(assets) } }
        // When
        compose.waitForIdle()
        // Then
        assets.forEach { compose.onNodeWithText(it.symbol).assertIsDisplayed() }
    }

    @Test
    fun `given donation content on a tablet, page is composed, expected destination action uses available width`() {
        // Given
        render(ready)
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText(Localization.string("donate_copy_address"))
            .assertWidthIsAtLeast(680.dp)
    }

    @Test
    fun `given donation payment failure, Donate is clicked, expected full-width primary action and website intent`() {
        // Given
        render(ready.copy(hasOptionsError = true, donationGroups = emptyList()))
        // When
        val action =
            compose.onNode(hasText(Localization.string("settings_item_donate")) and hasClickAction())
        action.performClick()
        // Then
        action.assertWidthIsAtLeast(680.dp)
        assertEquals(listOf(DonationOptionsIntent.LaunchDonate), intents)
    }

    private fun render(state: DonationOptionsState) {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    DonationOptionsContent(
                        state,
                        donationOptionsStrings(),
                        rememberLazyListState(),
                        true,
                        { intents += it })
                }
            }
        }
    }
}
