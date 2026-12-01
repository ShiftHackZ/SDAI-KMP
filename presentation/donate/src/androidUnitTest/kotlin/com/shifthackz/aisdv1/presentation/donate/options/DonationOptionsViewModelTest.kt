package com.shifthackz.aisdv1.presentation.donate.options

import com.shifthackz.aisdv1.domain.entity.DonationOptionKind

import com.shifthackz.aisdv1.core.common.links.LinksProvider
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.domain.entity.DonationContent
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOption
import com.shifthackz.aisdv1.domain.usecase.donate.FetchOrGetDonationOptionsUseCase
import io.mockk.every
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Checks independent loading, retry coalescing, cache status and destination effects through production MVI.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DonationOptionsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val options = mockk<FetchOrGetDonationOptionsUseCase>()
    private val failure = IllegalStateException("Offline")
    private val errors = mutableListOf<Throwable>()
    private val catalog = DonationCatalog(
        1, listOf(
            DonationGroup(
                "network", "Network", "Bitcoin", true, listOf(
                    DonationOption(
                        "wallet",
                        DonationOptionKind.CRYPTO,
                        "BTC",
                        "ExactCaseSensitiveAddress"
                    ),
                    DonationOption(
                        "link",
                        DonationOptionKind.LINK,
                        "Support",
                        url = "https://example.com/pay"
                    ),
                )
            )
        )
    )

    @Test
    fun `given donation ViewModel with cached choices, initial load completes, expected marked content and independent supporters`() =
        runTest(dispatcher) {
            // Given
            coEvery { options() } returns Result.success(DonationContent(catalog, true))
            val model = model()

            // When
            advanceUntilIdle()

            // Then
            assertEquals(catalog.groups, model.state.value.donationGroups)
            assertTrue(model.state.value.isUsingCachedOptions)
            assertFalse(model.state.value.isLoadingOptions)
        }

    @Test
    fun `given donation ViewModel without a usable catalog, resolution fails, expected visible error and original failure callback`() =
        runTest(dispatcher) {
            // Given
            coEvery { options() } returns Result.failure(failure)
            val model = model()

            // When
            advanceUntilIdle()

            // Then
            assertTrue(model.state.value.hasOptionsError)
            assertFalse(model.state.value.isLoadingOptions)
            assertEquals(listOf(failure), errors)
        }

    @Test
    fun `given donation ViewModel after failure, retry is pending, expected error retained and duplicate requests coalesced`() =
        runTest(dispatcher) {
            // Given
            val pending = CompletableDeferred<Result<DonationContent>>()
            coEvery { options() } returns Result.failure(failure)
            val model = model()
            advanceUntilIdle()
            coEvery { options() } coAnswers { pending.await() }

            // When
            model.processIntent(DonationOptionsIntent.RetryOptions)
            runCurrent()
            model.processIntent(DonationOptionsIntent.RetryOptions)

            // Then
            assertTrue(model.state.value.isLoadingOptions)
            assertTrue(model.state.value.hasOptionsError)
            coVerify(exactly = 2) { options() }
            pending.complete(Result.success(DonationContent(catalog, false)))
            advanceUntilIdle()
            assertFalse(model.state.value.hasOptionsError)
        }

    @Test
    fun `given donation ViewModel with an active initial request, repeated Retry is sent, expected one request`() =
        runTest(dispatcher) {
            // Given
            val pending = CompletableDeferred<Result<DonationContent>>()
            coEvery { options() } coAnswers { pending.await() }
            val model = model()
            runCurrent()

            // When
            repeat(3) { model.processIntent(DonationOptionsIntent.RetryOptions) }
            runCurrent()

            // Then
            coVerify(exactly = 1) { options() }
            pending.complete(Result.success(DonationContent(catalog, false)))
            advanceUntilIdle()
        }

    @Test
    fun `given donation ViewModel showing cached choices, retry succeeds online, expected cached notice cleared without supporter reload`() =
        runTest(dispatcher) {
            // Given
            coEvery { options() } returnsMany listOf(
                Result.success(DonationContent(catalog, true)),
                Result.success(DonationContent(catalog, false))
            )
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(DonationOptionsIntent.RetryOptions)
            advanceUntilIdle()

            // Then
            assertFalse(model.state.value.isUsingCachedOptions)
            assertEquals(catalog.groups, model.state.value.donationGroups)
        }

    @Test
    fun `given donation ViewModel with saved choices, retry fails without readable cache, expected stale choices cleared and failure exposed`() =
        runTest(dispatcher) {
            // Given
            coEvery { options() } returnsMany listOf(
                Result.success(DonationContent(catalog, true)),
                Result.failure(failure)
            )
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(DonationOptionsIntent.RetryOptions)
            advanceUntilIdle()

            // Then
            assertTrue(model.state.value.hasOptionsError)
            assertFalse(model.state.value.isUsingCachedOptions)
            assertTrue(model.state.value.donationGroups.isEmpty())
        }

    @Test
    fun `given donation ViewModel with a crypto destination, option is selected, expected exact clipboard effect`() =
        runTest(dispatcher) {
            // Given
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(DonationOptionsIntent.SelectOption("wallet"))
            advanceUntilIdle()

            // Then
            assertEquals(
                DonationOptionsEffect.CopyAddress("ExactCaseSensitiveAddress"),
                model.effect.first()
            )
        }

    @Test
    fun `given donation ViewModel with a link destination, option is selected, expected published URL effect`() =
        runTest(dispatcher) {
            // Given
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(DonationOptionsIntent.SelectOption("link"))
            advanceUntilIdle()

            // Then
            assertEquals(
                DonationOptionsEffect.OpenUrl("https://example.com/pay"),
                model.effect.first()
            )
        }

    @Test
    fun `given donation ViewModel with a missing option identifier, selection is sent, expected no effect`() =
        runTest(dispatcher) {
            // Given
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(DonationOptionsIntent.SelectOption("removed"))
            advanceUntilIdle()

            // Then
            assertNull(withTimeoutOrNull(1) { model.effect.first() })
        }

    @Test
    fun `given donation ViewModel with unsupported or incomplete destinations, options are selected, expected no external effects`() =
        runTest(dispatcher) {
            // Given
            val invalidOptions = listOf(
                DonationOption("unknown", DonationOptionKind.UNKNOWN, "Future"),
                DonationOption("crypto", DonationOptionKind.CRYPTO, "Missing address"),
                DonationOption("link", DonationOptionKind.LINK, "Missing URL"),
            )
            coEvery { options() } returns Result.success(
                DonationContent(
                    catalog.copy(
                        groups = listOf(catalog.groups.single().copy(options = invalidOptions)),
                    ), false
                )
            )
            val model = model()
            advanceUntilIdle()
            // When
            invalidOptions.forEach { model.processIntent(DonationOptionsIntent.SelectOption(it.id)) }
            advanceUntilIdle()
            // Then
            assertNull(withTimeoutOrNull(1) { model.effect.first() })
        }

    @Test
    fun `given donation ViewModel with the configured website, Donate is selected, expected configured URL effect`() =
        runTest(dispatcher) {
            // Given
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(DonationOptionsIntent.LaunchDonate)
            advanceUntilIdle()

            // Then
            assertEquals(
                DonationOptionsEffect.OpenUrl("https://example.com/donate"),
                model.effect.first()
            )
        }

    init {
        coEvery { options() } returns Result.success(DonationContent(catalog, false))
    }

    /**
     * Constructs a state holder while preserving scenario-specific source stubs.
     *
     * @author Dmitriy Moroz
     */
    private fun model(): DonationOptionsViewModel = createModel()

    /**
     * Wires the state holder without changing scenario-specific source stubs.
     *
     *
     * @author Dmitriy Moroz
     */
    private fun createModel() = DonationOptionsViewModel(
        diagnostics = mockk(relaxed = true),
        dispatchersProvider = object : DispatchersProvider {
            override val io = dispatcher
            override val ui = dispatcher
            override val immediate = dispatcher
        },
        fetchOrGetDonationOptionsUseCase = options,
        linksProvider = mockk<LinksProvider> { every { donateUrl } returns "https://example.com/donate" },
        onError = { errors += it },
    )
}
