package com.shifthackz.aisdv1.presentation.history

import androidx.lifecycle.ViewModelStore
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.navigation.router.HistoryRouter
import com.shifthackz.aisdv1.domain.entity.GalleryItemMetadata
import com.shifthackz.aisdv1.domain.gateway.GalleryReadGateway
import com.shifthackz.aisdv1.presentation.history.preview.HistoryPreviewFixtures
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Drives generation-history loading, retry and navigation through the ViewModel's intents.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    private val reads = mockk<GalleryReadGateway>()
    private val router = mockk<HistoryRouter>(relaxUnitFun = true)
    private val errors = mutableListOf<Throwable>()
    private val viewModels = ViewModelStore()

    @After
    fun clearViewModel() {
        viewModels.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun `given generation history opens with a pending query, the read finishes, expected metadata in storage order and no image payload fetch`() =
        runTest {
            // Given
            val pending = CompletableDeferred<List<GalleryItemMetadata>>()
            coEvery { reads.history() } coAnswers { pending.await() }
            val records = HistoryPreviewFixtures.mixedItems.take(2).reversed()
            val model = createViewModel()
            runCurrent()
            val initial = model.state.value

            // When
            pending.complete(records)
            runCurrent()

            // Then
            assertEquals(HistoryState(), initial)
            assertEquals(HistoryState(loading = false, items = records), model.state.value)
            coVerify(exactly = 0) { reads.image(any(), any(), any(), any()) }
        }

    @Test
    fun `given history already shows metadata, a refresh fails, expected previous records retained with the read error`() =
        runTest {
            // Given
            val records = listOf(HistoryPreviewFixtures.square)
            coEvery { reads.history() } returns records
            val model = createViewModel()
            runCurrent()
            val failure = IOException("History storage is unavailable")
            coEvery { reads.history() } throws failure

            // When
            model.processIntent(HistoryIntent.Refresh)
            val loading = model.state.value
            runCurrent()

            // Then
            assertEquals(HistoryState(loading = true, items = records), loading)
            assertEquals(
                HistoryState(loading = false, items = records, error = failure.message),
                model.state.value,
            )
            assertEquals(listOf(failure), errors)
        }

    @Test
    fun `given the initial history read fails without a message, the user refreshes, expected fallback error clears and the new records appear`() =
        runTest {
            // Given
            coEvery { reads.history() } throws IOException()
            val model = createViewModel()
            runCurrent()
            val failed = model.state.value
            val records = HistoryPreviewFixtures.mixedItems.take(3)
            coEvery { reads.history() } returns records

            // When
            model.processIntent(HistoryIntent.Refresh)
            val refreshing = model.state.value
            runCurrent()

            // Then
            assertEquals("Unable to load history", failed.error)
            assertTrue(refreshing.loading)
            assertNull(refreshing.error)
            assertEquals(HistoryState(loading = false, items = records), model.state.value)
            coVerify(exactly = 2) { reads.history() }
        }

    @Test
    fun `given the history screen is open, the user navigates back, expected history route exits without another database read`() =
        runTest {
            // Given
            coEvery { reads.history() } returns emptyList()
            val model = createViewModel()
            runCurrent()

            // When
            model.processIntent(HistoryIntent.NavigateBack)
            runCurrent()

            // Then
            verify(exactly = 1) { router.navigateBack() }
            coVerify(exactly = 1) { reads.history() }
        }

    @Test
    fun `given history is awaiting storage, the route is disposed, expected the suspended read canceled without publishing a failure`() =
        runTest {
            // Given
            var wasCancelled = false
            coEvery { reads.history() } coAnswers {
                try {
                    awaitCancellation()
                } finally {
                    wasCancelled = true
                }
            }
            val model = createViewModel()
            runCurrent()

            // When
            viewModels.clear()
            runCurrent()

            // Then
            assertTrue(wasCancelled)
            assertEquals(HistoryState(), model.state.value)
            assertTrue(errors.isEmpty())
        }

    /**
     * Owns real ViewModel jobs in a lifecycle store and routes all dispatchers to the test scheduler.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.createViewModel(): HistoryViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val dispatchers = object : DispatchersProvider {
            override val io = dispatcher
            override val ui = dispatcher
            override val immediate = dispatcher
        }
        return HistoryViewModel(
            mockk(relaxed = true),
            dispatchers,
            reads,
            router,
            errors::add
        ).also {
            viewModels.put("history", it)
        }
    }
}
