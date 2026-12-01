package com.shifthackz.aisdv1.presentation.donate.supporters

import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.usecase.donate.FetchSupportersUseCase
import com.shifthackz.aisdv1.presentation.donate.mocks.mockSupporters
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SupportersViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val fetch = mockk<FetchSupportersUseCase>()

    @Test
    fun `given supporters tab, initial fetch succeeds, expected returned acknowledgements and loading complete`() =
        runTest(dispatcher) {
            // Given
            coEvery { fetch() } returns mockSupporters

            // When
            val model = model()
            advanceUntilIdle()

            // Then
            assertEquals(SupportersState(false, mockSupporters), model.state.value)
        }

    @Test
    fun `given supporters tab, initial fetch fails, expected existing empty acknowledgement state without affecting payments`() =
        runTest(dispatcher) {
            // Given
            coEvery { fetch() } throws IllegalStateException("Unavailable")

            // When
            val model = model()
            advanceUntilIdle()

            // Then
            assertEquals(SupportersState(isLoadingSupporters = false), model.state.value)
        }

    @Test
    fun `given supporters tab, fetch is cancelled, expected cancellation is not converted into a loaded empty result`() =
        runTest(dispatcher) {
            // Given
            coEvery { fetch() } throws CancellationException("Route closed")

            // When
            val model = model()
            advanceUntilIdle()

            // Then
            assertTrue(model.state.value.isLoadingSupporters)
            assertTrue(model.state.value.supporters.isEmpty())
        }

    private fun model() = SupportersViewModel(
        mockk(relaxed = true),
        object : DispatchersProvider {
            override val io = dispatcher
            override val ui = dispatcher
            override val immediate = dispatcher
        },
        fetch,
    )
}
