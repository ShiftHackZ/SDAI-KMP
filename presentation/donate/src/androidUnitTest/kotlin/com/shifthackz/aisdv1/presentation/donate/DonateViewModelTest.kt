package com.shifthackz.aisdv1.presentation.donate

import com.shifthackz.aisdv1.core.common.links.LinksProvider
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.usecase.donate.FetchOrGetDonationOptionsUseCase
import com.shifthackz.aisdv1.domain.entity.DonationCatalog
import com.shifthackz.aisdv1.domain.entity.DonationContent
import com.shifthackz.aisdv1.domain.usecase.donate.FetchSupportersUseCase
import com.shifthackz.aisdv1.presentation.donate.mocks.mockSupporters
import com.shifthackz.aisdv1.core.navigation.router.DonateRouter
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert
import org.junit.Test


@OptIn(ExperimentalCoroutinesApi::class)
class DonateViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchersProvider = object : DispatchersProvider {
        override val io: CoroutineDispatcher = testDispatcher
        override val ui: CoroutineDispatcher = testDispatcher
        override val immediate: CoroutineDispatcher = testDispatcher
    }
    private val stubException = Exception("Something went wrong.")
    private val stubFetchSupportersUseCase = mockk<FetchSupportersUseCase>()
    private val stubFetchOrGetDonationOptionsUseCase = mockk<FetchOrGetDonationOptionsUseCase> {
        coEvery { this@mockk.invoke() } returns Result.success(
            DonationContent(
                DonationCatalog(
                    1,
                    emptyList()
                ), isCached = false
            )
        )
    }
    private val stubLinksProvider = mockk<LinksProvider>()
    private val stubDonateRouter = mockk<DonateRouter>()

    @Test
    fun `given donate, initial supporters fetch succeeds, expected loading ends with the returned supporters`() =
        runTest(testDispatcher) {
            // Given

            coEvery {
                stubFetchSupportersUseCase()
            } returns mockSupporters

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val expected = DonateState(
                isLoadingSupporters = false,
                isLoadingOptions = false,
                supporters = mockSupporters,
            )
            val actual = viewModel.state.value
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given donate, initial supporters fetch fails, expected loading ends with no supporters`() =
        runTest(testDispatcher) {
            // Given

            coEvery {
                stubFetchSupportersUseCase()
            } throws stubException

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val expected = DonateState(
                isLoadingSupporters = false,
                isLoadingOptions = false,
                supporters = emptyList(),
            )
            val actual = viewModel.state.value
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given donate, received NavigateBack intent, expected router navigateBack called`() =
        runTest(testDispatcher) {
            // Given

            coEvery {
                stubFetchSupportersUseCase()
            } returns mockSupporters
            every {
                stubDonateRouter.navigateBack()
            } returns Unit

            // When
            val viewModel = createViewModel()
            viewModel.processIntent(DonateIntent.NavigateBack)

            // Then
            verify {
                stubDonateRouter.navigateBack()
            }

        }

    private fun createViewModel() = DonateViewModel(
        diagnostics = mockk(relaxed = true),
        dispatchersProvider = dispatchersProvider,
        fetchSupportersUseCase = stubFetchSupportersUseCase,
        fetchOrGetDonationOptionsUseCase = stubFetchOrGetDonationOptionsUseCase,
        linksProvider = stubLinksProvider,
        router = stubDonateRouter,
    )
}
