package com.shifthackz.aisdv1.presentation.donate

import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import org.koin.mp.KoinPlatform.getKoin
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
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

    @Test
    fun `given tip jar and supporters tabs, submitted notice survives tab switches, expected retained tip state and no external ViewModel resolution`() {
        // Given
        getKoin().loadModules(listOf(module {
            factory<DonationOptionsViewModel> { error("External options must not be resolved") }
        }))
        val iosTabs = setOf(DonateScreenTab.TIP_JAR, DonateScreenTab.SUPPORTERS)
        compose.setContent { MaterialTheme { DonateScreen(iosTabs, router) } }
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

}
