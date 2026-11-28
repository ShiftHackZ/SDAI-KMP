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
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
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
    private val options = mockk<FetchOrGetDonationOptionsUseCase>()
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
        compose.setContent { MaterialTheme { DonateScreen(Modifier.fillMaxSize()) } }
        // When
        compose.onNodeWithText(Localization.string("donate_copy_address")).performScrollTo()
            .performClick()
        // Then
        val clipboard =
            RuntimeEnvironment.getApplication().getSystemService(ClipboardManager::class.java)
        assertEquals("ExactCaseAddress", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        compose.onNodeWithText(Localization.string("donate_address_copied")).assertIsDisplayed()
    }

    @Test
    fun `given donation route with a provider link, provider is selected, expected native URL intent`() {
        // Given
        compose.setContent { MaterialTheme { DonateScreen(Modifier.fillMaxSize(), router) } }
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
        compose.setContent { MaterialTheme { DonateScreen(Modifier.fillMaxSize(), router) } }
        // When
        compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()
        // Then
        verify(exactly = 1) { router.navigateBack() }
    }
}
