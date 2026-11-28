package com.shifthackz.aisdv1.presentation.donate

import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.DonationAsset
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOption
import com.shifthackz.aisdv1.domain.entity.Supporter
import com.shifthackz.aisdv1.presentation.components.platform.date.formatLocalizedDate
import com.shifthackz.aisdv1.presentation.components.widget.item.SupporterItem
import org.junit.Assert.assertTrue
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
class DonateContentTest {
    @get:Rule
    val compose = createComposeRule()
    private lateinit var previousLanguage: String
    private val intents = mutableListOf<DonateIntent>()
    private val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
    private val option = DonationOption(
        "wallet",
        DonationOptionKind.CRYPTO,
        "BTC",
        "ExactAddress",
        assets = listOf(DonationAsset("BTC", "btc"))
    )
    private val group = DonationGroup("bitcoin", "Bitcoin", "Bitcoin network", true, listOf(option))
    private val ready = DonateState(
        isLoadingOptions = false,
        isLoadingSupporters = false,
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
        render(DonateState())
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
        assertEquals(listOf(DonateIntent.RetryOptions), intents)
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
        assertEquals(listOf(DonateIntent.RetryOptions), intents)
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
        assertEquals(listOf(DonateIntent.SelectOption("wallet")), intents)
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
                    ), donateScreenStrings(), { intents += it })
            }
        }
        // When
        compose.onNode(hasText("Open provider") and hasClickAction()).performClick()
        // Then
        assertEquals(listOf(DonateIntent.SelectOption("provider")), intents)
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
    fun `given donation supporters before loading finishes, page is composed, expected progress independent of payment failure`() {
        // Given
        render(
            ready.copy(
                isSupportersTab = true,
                isLoadingSupporters = true,
                hasOptionsError = true
            )
        )
        // When
        compose.waitForIdle()
        // Then
        compose.onAllNodes(progress).assertCountEquals(1)
        compose.onNodeWithText(Localization.string("donate_options_error")).assertDoesNotExist()
    }

    @Test
    fun `given donation supporters with no acknowledgements, page is composed, expected localized empty state`() {
        // Given
        render(ready.copy(isSupportersTab = true))
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText(Localization.string("donate_supporters_empty")).assertIsDisplayed()
    }

    @Test
    fun `given donation supporters with messages, page is composed, expected names and acknowledgements displayed`() {
        // Given
        render(
            ready.copy(
                isSupportersTab = true,
                supporters = listOf(Supporter(1, "Alex", "2026-11-01", "Thank you"))
            )
        )
        // When
        compose.waitForIdle()
        // Then
        compose.onNodeWithText("Alex").assertIsDisplayed()
        compose.onNodeWithText("Thank you").assertIsDisplayed()
    }

    @Test
    fun `given donation content with two top tabs, supporters then payments are selected, expected peer pages and selection intents`() {
        // Given
        var state by mutableStateOf(ready)
        compose.setContent {
            MaterialTheme {
                DonateScreenContent(state, donateScreenStrings(), { intent ->
                    intents += intent
                    if (intent is DonateIntent.SelectTab) state =
                        state.copy(isSupportersTab = intent.isSupporters)
                }, Modifier.fillMaxSize())
            }
        }
        // When
        compose.onNode(hasText(Localization.string("donate_supporters_tab")) and hasClickAction())
            .performClick()
        compose.waitForIdle()
        // Then
        compose.onNodeWithText(Localization.string("donate_supporters_empty")).assertIsDisplayed()
        assertEquals(DonateIntent.SelectTab(true), intents.first())
        // When
        compose.onNode(hasText(Localization.string("donate_options_title")) and hasClickAction())
            .performClick()
        compose.waitForIdle()
        // Then
        compose.onNodeWithText("ExactAddress").assertIsDisplayed()
        assertEquals(DonateIntent.SelectTab(false), intents.last())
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
    fun `given donation content with a visible destination, copy confirmation appears, expected card position and viewport unchanged`() {
        // Given
        lateinit var host: SnackbarHostState
        lateinit var scope: CoroutineScope
        compose.setContent {
            host = remember { SnackbarHostState() }
            scope = rememberCoroutineScope()
            MaterialTheme {
                DonateScreenContent(
                    ready,
                    donateScreenStrings(),
                    {},
                    Modifier.fillMaxSize(),
                    snackbarHostState = host
                )
            }
        }
        val before = compose.onNodeWithText("ExactAddress").fetchSemanticsNode().boundsInRoot
        // When
        compose.runOnIdle { scope.launch { host.showSnackbar("Address copied") } }
        compose.waitForIdle()
        // Then
        compose.onNodeWithText("Address copied").assertIsDisplayed()
        assertEquals(
            before,
            compose.onNodeWithText("ExactAddress").fetchSemanticsNode().boundsInRoot
        )
    }

    @Test
    fun `given donation content with a back action, Back is clicked, expected navigation intent`() {
        // Given
        compose.setContent {
            MaterialTheme {
                DonateScreenContent(
                    ready,
                    donateScreenStrings(),
                    { intents += it },
                    Modifier.fillMaxSize()
                )
            }
        }
        // When
        compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()
        // Then
        assertEquals(listOf(DonateIntent.NavigateBack), intents)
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
        assertEquals(listOf(DonateIntent.LaunchDonate), intents)
    }

    @Test
    fun `given donation content on the payment tab, pager is swiped, expected supporters selection event and page`() {
        // Given
        var state by mutableStateOf(ready)
        compose.setContent {
            MaterialTheme {
                DonateScreenContent(state, donateScreenStrings(), { intent ->
                    intents += intent
                    if (intent is DonateIntent.SelectTab) state =
                        state.copy(isSupportersTab = intent.isSupporters)
                }, Modifier.fillMaxSize())
            }
        }
        // When
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
            .performTouchInput { swipeLeft() }
        compose.waitForIdle()
        // Then
        assertEquals(DonateIntent.SelectTab(true), intents.last())
        compose.onNodeWithText(Localization.string("donate_supporters_empty")).assertIsDisplayed()
    }

    @Test
    fun `given supporter card with a long name, compact row is rendered, expected localized date stays on one line beside wrapping name`() {
        // Given
        val name = "A supporter with a long display name"
        val date = formatLocalizedDate("2026-11-01", "en")
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(320.dp)) {
                    SupporterItem(
                        supporter = Supporter(
                            1,
                            name,
                            "2026-11-01",
                            "Thank you"
                        )
                    )
                }
            }
        }
        // When
        compose.waitForIdle()
        // Then
        val dateBounds = compose.onNodeWithText(date).fetchSemanticsNode().boundsInRoot
        val nameBounds = compose.onNodeWithText(name).fetchSemanticsNode().boundsInRoot
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(date)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
        assertTrue(nameBounds.right <= dateBounds.left)
        compose.onNodeWithText("Thank you").assertIsDisplayed()
    }

    /**
     * Composes a selected production page without navigation or dependency-injection shortcuts.
     *
     * @param state Complete payment and acknowledgement snapshot for the scenario.
     * @author Dmitriy Moroz
     */
    private fun render(state: DonateState) {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    if (state.isSupportersTab) DonateSupportersPage(
                        state,
                        donateScreenStrings(),
                        rememberLazyListState(),
                        true
                    )
                    else DonatePaymentPage(
                        state,
                        donateScreenStrings(),
                        rememberLazyListState(),
                        true,
                        { intents += it })
                }
            }
        }
    }
}
