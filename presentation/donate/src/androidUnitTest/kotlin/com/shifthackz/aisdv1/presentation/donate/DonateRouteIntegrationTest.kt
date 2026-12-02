package com.shifthackz.aisdv1.presentation.donate

import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.core.common.links.LinksProvider
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.mvi.diagnostics.UiDiagnostics
import com.shifthackz.aisdv1.core.navigation.router.DonateRouter
import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.domain.entity.DonationContent
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOption
import com.shifthackz.aisdv1.domain.usecase.donate.FetchOrGetDonationOptionsUseCase
import com.shifthackz.aisdv1.domain.usecase.donate.FetchSupportersUseCase
import com.shifthackz.aisdv1.presentation.donate.di.donateViewModelModule
import com.shifthackz.aisdv1.presentation.donate.di.waysToSupportSectionsQualifier
import io.mockk.coVerify
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.usecase.donate.GetTipProductsUseCase
import com.shifthackz.aisdv1.domain.usecase.donate.PurchaseTipUseCase
import com.shifthackz.aisdv1.domain.usecase.donate.ObserveTipTransactionsUseCase
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsViewModel
import com.shifthackz.aisdv1.presentation.donate.ways.WaysToSupportSection
import org.koin.mp.KoinPlatform.getKoin
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Exercises the production route, dependency module, clipboard and external-URL effect bindings.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w756dp-h1024dp")
class DonateRouteIntegrationTest {
    @get:Rule
    val compose = createComposeRule()
    private val androidTabs = setOf(DonateScreenTab.DONATION_OPTIONS, DonateScreenTab.SUPPORTERS)
    private val options = mockk<FetchOrGetDonationOptionsUseCase>()
    private val getProducts = mockk<GetTipProductsUseCase>()
    private val purchaseTip = mockk<PurchaseTipUseCase>()
    private val observeTips = mockk<ObserveTipTransactionsUseCase>()
    private val supporters = mockk<FetchSupportersUseCase>()
    private val router = mockk<DonateRouter>(relaxed = true)
    private var buildType = BuildType.FULL
    private lateinit var previousLanguage: String
    private val group = DonationGroup(
        "network", "Bitcoin", "Bitcoin network", true, listOf(
            DonationOption(
                "wallet",
                DonationOptionKind.CRYPTO,
                "BTC",
                address = "ExactCaseAddress"
            ),
            DonationOption(
                "link",
                DonationOptionKind.LINK,
                "Provider",
                url = "https://example.com/support"
            ),
        )
    )

    @Before
    fun startDonationGraph() {
        previousLanguage = Localization.currentLanguageCode()
        Localization.setLanguageCode("en")
        coEvery { options() } returns Result.success(
            DonationContent(
                DonationCatalog(
                    1,
                    listOf(group)
                ), false
            )
        )
        coEvery { supporters() } returns emptyList()
        coEvery { getProducts() } returns Result.success(
            listOf(
                IapProduct(
                    TipProducts.ids.first(),
                    "Small tip",
                    "Support development",
                    "€1.19"
                )
            )
        )
        coEvery { purchaseTip(any()) } answers {
            Result.success(
                IapPurchaseResult(
                    IapPurchaseStatus.PENDING,
                    firstArg()
                )
            )
        }
        every { observeTips() } returns emptyFlow()
        startKoin {
            modules(donateViewModelModule, module {
                single<BuildInfoProvider> {
                    object : BuildInfoProvider by BuildInfoProvider.stub {
                        override val type = buildType
                    }
                }
                single<UiDiagnostics> { mockk(relaxed = true) }
                single<DispatchersProvider> {
                    object : DispatchersProvider {
                        override val io = Dispatchers.Main.immediate
                        override val ui = Dispatchers.Main.immediate
                        override val immediate = Dispatchers.Main.immediate
                    }
                }
                single<FetchOrGetDonationOptionsUseCase> { options }
                single<FetchSupportersUseCase> { supporters }
                single<GetTipProductsUseCase> { getProducts }
                single<PurchaseTipUseCase> { purchaseTip }
                single<ObserveTipTransactionsUseCase> { observeTips }
                single<LinksProvider> { mockk { every { donateUrl } returns "https://example.com/donate" } }
                single<DonateRouter> { router }
            })
        }
    }

    @After
    fun stopDonationGraph() {
        stopKoin()
        Localization.setLanguageCode(previousLanguage)
    }

    @Test
    fun `given donation route with a receiving address, Copy address is clicked, expected system clipboard and localized confirmation`() {
        // Given
        compose.setContent {
            MaterialTheme {
                DonateScreen(
                    tabs = androidTabs,
                    router = router,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        val action =
            compose.onNodeWithText(Localization.string("donate_copy_address")).performScrollTo()
        val before = compose.onNodeWithText("ExactCaseAddress").fetchSemanticsNode().boundsInRoot
        // When
        action.performClick()
        // Then
        val clipboard =
            RuntimeEnvironment.getApplication().getSystemService(ClipboardManager::class.java)
        assertEquals("ExactCaseAddress", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        assertEquals(
            before,
            compose.onNodeWithText("ExactCaseAddress").fetchSemanticsNode().boundsInRoot
        )
        compose.onNodeWithText(Localization.string("donate_address_copied")).assertIsDisplayed()
    }

    @Test
    fun `given donation route with a provider link, provider is selected, expected native URL intent`() {
        // Given
        compose.setContent {
            MaterialTheme {
                DonateScreen(
                    tabs = androidTabs,
                    router = router,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        // When
        compose.onNode(hasText("Provider") and hasClickAction()).performScrollTo().performClick()
        // Then
        val intent = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://example.com/support", intent.dataString)
    }

    @Test
    fun `given donation route with an explicit router, Back is clicked, expected caller-owned back navigation`() {
        // Given
        compose.setContent {
            MaterialTheme {
                DonateScreen(
                    tabs = androidTabs,
                    router = router,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        // When
        compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()
        // Then
        verify(exactly = 1) { router.navigateBack() }
    }

    @Test
    fun `given external support tabs, user switches between them repeatedly, expected each tab fetches once and catalog is retained`() {
        // Given
        compose.setContent { MaterialTheme { DonateScreen(androidTabs, router) } }
        compose.onNodeWithText("ExactCaseAddress").assertIsDisplayed()

        // When
        repeat(2) {
            compose.onNode(hasText(Localization.string("donate_supporters_tab")) and hasClickAction())
                .performClick()
            compose.waitForIdle()
            compose.onNode(hasText(Localization.string("donate_options_title")) and hasClickAction())
                .performClick()
            compose.waitForIdle()
        }

        // Then
        compose.onNodeWithText("ExactCaseAddress").assertIsDisplayed()
        coVerify(exactly = 1) { options() }
        coVerify(exactly = 1) { supporters() }
        coVerify(exactly = 0) { getProducts() }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `given a saved donation tab no longer available, the route restores, expected the first supported tab opens`() {
        // Given
        var configuredTabs = androidTabs
        val restoration = StateRestorationTester(compose)
        restoration.setContent { MaterialTheme { DonateScreen(configuredTabs, router) } }
        compose.onNode(hasText(Localization.string("donate_supporters_tab")) and hasClickAction())
            .performClick()
        compose.waitForIdle()

        // When
        configuredTabs = setOf(DonateScreenTab.DONATION_OPTIONS)
        restoration.emulateSavedInstanceStateRestore()

        // Then
        compose.onNodeWithText(Localization.string("donate_supporters_tab")).assertDoesNotExist()
        compose.onNodeWithText(Localization.string("donate_support_explanation"))
            .assertIsDisplayed()
    }

    @Test
    fun `given tips only in Ways to support, a pending payment is followed by tab switches, expected retained tip state without loading backend options`() {
        // Given
        getKoin().loadModules(listOf(module {
            single<Set<WaysToSupportSection>>(waysToSupportSectionsQualifier) {
                setOf(WaysToSupportSection.TIP_JAR)
            }
            factory<DonationOptionsViewModel> { error("External options must not be resolved") }
        }))
        compose.setContent { MaterialTheme { DonateScreen(androidTabs, router) } }
        compose.onNodeWithText("€1.19").performScrollTo().performClick()
        compose.onNodeWithText(Localization.string("donate_tip_pending")).assertIsDisplayed()

        // When
        compose.onNode(hasText(Localization.string("donate_supporters_tab")) and hasClickAction())
            .performClick()
        compose.waitForIdle()
        compose.onNode(hasText(Localization.string("donate_options_title")) and hasClickAction())
            .performClick()
        compose.waitForIdle()

        // Then
        compose.onNodeWithText(Localization.string("donate_tip_pending")).assertIsDisplayed()
        coVerify(exactly = 1) { getProducts() }
        coVerify(exactly = 1) { purchaseTip(TipProducts.ids.first()) }
        coVerify(exactly = 1) { supporters() }
        coVerify(exactly = 0) { options() }
    }

    @Test
    fun `given Play Ways to support, user scrolls from native tips to the backend catalog, expected both options in the same tab`() {
        // Given
        buildType = BuildType.PLAY
        compose.setContent { MaterialTheme { DonateScreen(androidTabs, router) } }
        compose.onNodeWithText("€1.19").assertIsDisplayed()

        // When
        val supportList =
            SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
                    hasAnyDescendant(hasText("€1.19"))
        compose.onNode(supportList).performScrollToNode(hasText("ExactCaseAddress"))

        // Then
        compose.onNodeWithText("ExactCaseAddress").assertIsDisplayed()
        coVerify(exactly = 1) { getProducts() }
        coVerify(exactly = 1) { options() }
    }

    @Test
    fun `given Play Ways to support with tips loaded first, backend catalog resolves, expected one shimmer replaced by both catalogs`() {
        // Given
        buildType = BuildType.PLAY
        val backend = CompletableDeferred<Result<DonationContent>>()
        coEvery { options() } coAnswers { backend.await() }
        compose.setContent { MaterialTheme { DonateScreen(androidTabs, router) } }
        val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        compose.onAllNodes(progress).assertCountEquals(1)
        compose.onNodeWithText(Localization.string("donate_support_explanation"))
            .assertIsDisplayed()
        compose.onNodeWithText("€1.19").assertDoesNotExist()

        // When
        backend.complete(Result.success(DonationContent(DonationCatalog(1, listOf(group)), false)))
        compose.waitForIdle()

        // Then
        compose.onAllNodes(progress).assertCountEquals(0)
        val tipBounds = compose.onNodeWithText("€1.19").fetchSemanticsNode().boundsInRoot
        val networkBounds =
            compose.onNodeWithText(Localization.string("donate_network_label", group.network))
                .fetchSemanticsNode().boundsInRoot
        assertTrue(tipBounds.bottom < networkBounds.top)
    }

    @Test
    fun `given Play Ways to support with both catalogs failed, Retry is clicked, expected one banner retries both sources`() {
        // Given
        buildType = BuildType.PLAY
        coEvery { getProducts() } returns Result.failure(IllegalStateException("Store unavailable"))
        coEvery { options() } returns Result.failure(IllegalStateException("Backend unavailable"))
        compose.setContent { MaterialTheme { DonateScreen(androidTabs, router) } }

        // When
        val retry = hasText(Localization.string("retry")) and hasClickAction()
        compose.onAllNodes(retry).assertCountEquals(1)
        compose.onNode(retry).performClick()

        // Then
        compose.onNodeWithText(Localization.string("donate_options_error")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("donate_tip_error")).assertDoesNotExist()
        coVerify(exactly = 2) { getProducts() }
        coVerify(exactly = 2) { options() }
    }

    @Test
    fun `given Play Ways to support with backend loaded first, store discovery fails, expected shimmer stops and retry targets only the store`() {
        // Given
        buildType = BuildType.PLAY
        val store = CompletableDeferred<Result<List<IapProduct>>>()
        coEvery { getProducts() } coAnswers { store.await() }
        compose.setContent { MaterialTheme { DonateScreen(androidTabs, router) } }
        val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        compose.onAllNodes(progress).assertCountEquals(1)
        compose.onNodeWithText("ExactCaseAddress").assertDoesNotExist()

        // When
        store.complete(Result.failure(IllegalStateException("Store unavailable")))
        compose.onNodeWithText(Localization.string("retry")).performClick()

        // Then
        compose.onAllNodes(progress).assertCountEquals(0)
        compose.onNodeWithText(Localization.string("donate_tip_error")).assertIsDisplayed()
        compose.onNodeWithText("ExactCaseAddress").performScrollTo().assertIsDisplayed()
        coVerify(exactly = 2) { getProducts() }
        coVerify(exactly = 1) { options() }
    }

    @Test
    fun `given Play Ways to support with a backend failure, a store tip completes, expected acknowledgement and only the backend retries`() {
        // Given
        buildType = BuildType.PLAY
        val tipId = TipProducts.ids.first()
        coEvery { purchaseTip(tipId) } returns Result.success(
            IapPurchaseResult(
                IapPurchaseStatus.COMPLETED,
                tipId,
                "settled"
            )
        )
        coEvery { options() } returns Result.failure(IllegalStateException("Backend unavailable"))
        compose.setContent { MaterialTheme { DonateScreen(androidTabs, router) } }
        compose.onNodeWithText("€1.19").performScrollTo().performClick()
        compose.onNodeWithText(Localization.string("donate_tip_thanks"), substring = true)
            .assertIsDisplayed()

        // When
        coEvery { options() } returns Result.success(
            DonationContent(
                DonationCatalog(
                    1,
                    listOf(group)
                ), false
            )
        )
        compose.onNodeWithText(Localization.string("retry")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("donate_options_error"), substring = true)
            .assertDoesNotExist()
        compose.onNodeWithText(Localization.string("donate_tip_thanks")).assertIsDisplayed()
        val list = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
                hasAnyDescendant(hasText(Localization.string("donate_support_explanation")))
        compose.onNode(list).performScrollToNode(hasText("ExactCaseAddress"))
        compose.onNodeWithText("ExactCaseAddress").assertIsDisplayed()
        coVerify(exactly = 2) { options() }
        coVerify(exactly = 1) { getProducts() }
        coVerify(exactly = 1) { purchaseTip(tipId) }
    }
}
