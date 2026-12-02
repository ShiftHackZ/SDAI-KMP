package com.shifthackz.aisdv1.presentation.donate.tipjar

import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.usecase.donate.GetTipProductsUseCase
import com.shifthackz.aisdv1.domain.usecase.donate.ObserveTipTransactionsUseCase
import com.shifthackz.aisdv1.domain.usecase.donate.PurchaseTipUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.lifecycle.ViewModelStore

/**
 * Checks catalog and purchase state transitions using the shared donation contracts.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TipJarViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val products = mockk<GetTipProductsUseCase>()
    private val purchase = mockk<PurchaseTipUseCase>()
    private val observe = mockk<ObserveTipTransactionsUseCase>()
    private val events = MutableSharedFlow<IapTransaction>()
    private val product = IapProduct(TipProducts.ids.first(), "Small tip", "Support", "€1.19")

    init {
        coEvery { products() } returns Result.success(listOf(product))
        every { observe() } returns events
    }

    @Test
    fun `given tip screen removed during purchase, owner is cleared, expected waiter and transaction subscription released`() =
        runTest(dispatcher) {
            // Given
            val pending = CompletableDeferred<Result<IapPurchaseResult>>()
            var hasCancelled = false
            coEvery { purchase(product.productId) } coAnswers {
                try {
                    pending.await()
                } finally {
                    hasCancelled = true
                }
            }
            val model = model()
            val owner = ViewModelStore().apply { put("tip", model) }
            advanceUntilIdle()
            model.processIntent(TipJarIntent.Purchase(product.productId))
            runCurrent()
            assertEquals(1, events.subscriptionCount.value)

            // When
            owner.clear()
            runCurrent()

            // Then
            assertTrue(hasCancelled)
            assertEquals(0, events.subscriptionCount.value)
            assertFalse(model.state.value.hasCompletedTip)
        }

    @Test
    fun `given tip catalog still loading, purchase and repeated retry arrive, expected no payment and one discovery`() =
        runTest(dispatcher) {
            // Given
            val pending = CompletableDeferred<Result<List<IapProduct>>>()
            coEvery { products() } coAnswers { pending.await() }
            val model = model()
            runCurrent()

            // When
            model.processIntent(TipJarIntent.Purchase(product.productId))
            repeat(3) { model.processIntent(TipJarIntent.Retry) }
            runCurrent()

            // Then
            coVerify(exactly = 0) { purchase(any()) }
            coVerify(exactly = 1) { products() }
            assertTrue(model.state.value.isLoading)
            assertFalse(model.state.value.isPurchasing)
            pending.complete(Result.success(emptyList()))
            advanceUntilIdle()
            assertFalse(model.state.value.isLoading)
            assertFalse(model.state.value.hasError)
        }

    @Test
    fun `given loaded tip catalog, store returns unsupported purchase, expected recoverable error without acknowledgement`() =
        runTest(dispatcher) {
            // Given
            coEvery { purchase(product.productId) } returns Result.success(
                IapPurchaseResult(
                    IapPurchaseStatus.UNSUPPORTED,
                    product.productId
                )
            )
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(TipJarIntent.Purchase(product.productId))
            advanceUntilIdle()

            // Then
            assertTrue(model.state.value.hasError)
            assertFalse(model.state.value.hasCompletedTip)
            assertFalse(model.state.value.hasPendingNotice)
            assertFalse(model.state.value.isPurchasing)
            assertEquals(listOf(product), model.state.value.products)
        }

    @Test
    fun `given failed payment, verified later transaction arrives, expected error cleared and thanks displayed`() =
        runTest(dispatcher) {
            // Given
            coEvery { purchase(product.productId) } returns Result.failure(IllegalStateException("Connection lost"))
            val model = model()
            advanceUntilIdle()
            model.processIntent(TipJarIntent.Purchase(product.productId))
            advanceUntilIdle()
            assertTrue(model.state.value.hasError)

            // When
            events.emit(IapTransaction(product.productId, "settled-later"))
            runCurrent()

            // Then
            assertFalse(model.state.value.hasError)
            assertTrue(model.state.value.hasCompletedTip)
            assertFalse(model.state.value.isPurchasing)
        }

    @Test
    fun `given successive tips, each direct result has a unique transaction, expected thanks for both repeat purchases`() =
        runTest(dispatcher) {
            // Given
            coEvery { purchase(product.productId) } returnsMany listOf(
                Result.success(
                    IapPurchaseResult(
                        IapPurchaseStatus.COMPLETED,
                        product.productId,
                        "first"
                    )
                ),
                Result.success(
                    IapPurchaseResult(
                        IapPurchaseStatus.COMPLETED,
                        product.productId,
                        "second"
                    )
                ),
            )
            val model = model()
            advanceUntilIdle()

            // When
            repeat(2) {
                model.processIntent(TipJarIntent.Purchase(product.productId))
                advanceUntilIdle()
                // Then
                assertTrue(model.state.value.hasCompletedTip)
                assertFalse(model.state.value.isPurchasing)
            }
            coVerify(exactly = 2) { purchase(product.productId) }
        }

    @Test
    fun `given tip jar, products load, expected store metadata and loading completed`() =
        runTest(dispatcher) {
            // Given
            val model = model()

            // When
            advanceUntilIdle()

            // Then
            assertEquals(listOf(product), model.state.value.products)
            assertFalse(model.state.value.isLoading)
        }

    @Test
    fun `given tip jar store failure, retry succeeds, expected error retained during loading then cleared with products`() =
        runTest(dispatcher) {
            // Given
            coEvery { products() } returns Result.failure(IllegalStateException("Offline"))
            val model = model()
            advanceUntilIdle()
            assertTrue(model.state.value.hasError)
            val retry = CompletableDeferred<Result<List<IapProduct>>>()
            coEvery { products() } coAnswers { retry.await() }

            // When
            model.processIntent(TipJarIntent.Retry)
            runCurrent()

            // Then
            assertTrue(model.state.value.hasError)
            assertTrue(model.state.value.isLoading)
            retry.complete(Result.success(listOf(product)))
            advanceUntilIdle()
            assertFalse(model.state.value.hasError)
            assertFalse(model.state.value.isLoading)
            assertEquals(listOf(product), model.state.value.products)
        }

    @Test
    fun `given tip jar purchase in flight, repeated taps arrive, expected one store request`() =
        runTest(dispatcher) {
            // Given
            val deferred = CompletableDeferred<Result<IapPurchaseResult>>()
            coEvery { purchase(product.productId) } coAnswers { deferred.await() }
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(TipJarIntent.Purchase(product.productId))
            model.processIntent(TipJarIntent.Purchase(product.productId))
            runCurrent()

            // Then
            coVerify(exactly = 1) { purchase(product.productId) }
            assertTrue(model.state.value.isPurchasing)
            deferred.complete(
                Result.success(
                    IapPurchaseResult(
                        IapPurchaseStatus.CANCELLED,
                        product.productId
                    )
                )
            )
            advanceUntilIdle()
            assertFalse(model.state.value.isPurchasing)
            assertFalse(model.state.value.hasCompletedTip)
        }

    @Test
    fun `given submitted tip request, observer completes payment, expected notice remains dismissible and thanks appears`() =
        runTest(dispatcher) {
            // Given
            coEvery { purchase(product.productId) } returns Result.success(
                IapPurchaseResult(
                    IapPurchaseStatus.PENDING,
                    product.productId
                )
            )
            val model = model()
            advanceUntilIdle()
            model.processIntent(TipJarIntent.Purchase(product.productId))
            advanceUntilIdle()
            assertTrue(model.state.value.hasPendingNotice)

            // When
            events.emit(IapTransaction(product.productId, "tx"))
            runCurrent()

            // Then
            assertTrue(model.state.value.hasPendingNotice)
            assertTrue(model.state.value.hasCompletedTip)
        }

    @Test
    fun `given pending tip approved immediately, completion event precedes pending result, expected submitted notice and verified thanks preserved`() =
        runTest(dispatcher) {
            // Given
            coEvery { purchase(product.productId) } coAnswers {
                events.emit(IapTransaction(product.productId, "approved"))
                Result.success(IapPurchaseResult(IapPurchaseStatus.PENDING, product.productId))
            }
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(TipJarIntent.Purchase(product.productId))
            advanceUntilIdle()

            // Then
            assertTrue(model.state.value.hasCompletedTip)
            assertTrue(model.state.value.hasPendingNotice)
        }

    @Test
    fun `given another tip request, older tip completes before pending result, expected new submission notice preserved`() =
        runTest(dispatcher) {
            // Given
            val otherProduct = IapProduct(TipProducts.ids[1], "Medium tip", "Support", "€2.39")
            coEvery { products() } returns Result.success(listOf(product, otherProduct))
            coEvery { purchase(otherProduct.productId) } coAnswers {
                events.emit(IapTransaction(product.productId, "earlier-tip"))
                Result.success(IapPurchaseResult(IapPurchaseStatus.PENDING, otherProduct.productId))
            }
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(TipJarIntent.Purchase(otherProduct.productId))
            advanceUntilIdle()

            // Then
            assertTrue(model.state.value.hasPendingNotice)
            assertTrue(model.state.value.hasCompletedTip)
            assertFalse(model.state.value.isPurchasing)
        }

    @Test
    fun `given another submitted tip request, older tip completes after pending result, expected new submission notice preserved`() =
        runTest(dispatcher) {
            // Given
            val otherProduct = IapProduct(TipProducts.ids[1], "Medium tip", "Support", "€2.39")
            coEvery { products() } returns Result.success(listOf(product, otherProduct))
            coEvery { purchase(otherProduct.productId) } returns Result.success(
                IapPurchaseResult(IapPurchaseStatus.PENDING, otherProduct.productId)
            )
            val model = model()
            advanceUntilIdle()
            model.processIntent(TipJarIntent.Purchase(otherProduct.productId))
            advanceUntilIdle()

            // When
            events.emit(IapTransaction(product.productId, "earlier-tip"))
            runCurrent()

            // Then
            assertTrue(model.state.value.hasPendingNotice)
            assertTrue(model.state.value.hasCompletedTip)
            assertFalse(model.state.value.isPurchasing)
        }

    @Test
    fun `given submitted tip request without store updates, notice is dismissed and purchase retried, expected retry remains available and cancellation stays quiet`() =
        runTest(dispatcher) {
            // Given
            coEvery { purchase(product.productId) } returns Result.success(
                IapPurchaseResult(
                    IapPurchaseStatus.PENDING,
                    product.productId
                )
            )
            val model = model()
            advanceUntilIdle()
            model.processIntent(TipJarIntent.Purchase(product.productId))
            advanceUntilIdle()
            assertTrue(model.state.value.hasPendingNotice)

            // When
            model.processIntent(TipJarIntent.DismissNotice)
            assertFalse(model.state.value.hasPendingNotice)
            model.processIntent(TipJarIntent.Purchase(product.productId))
            advanceUntilIdle()
            assertTrue(model.state.value.hasPendingNotice)
            coEvery { purchase(product.productId) } returns Result.success(
                IapPurchaseResult(
                    IapPurchaseStatus.CANCELLED,
                    product.productId
                )
            )
            model.processIntent(TipJarIntent.Purchase(product.productId))
            advanceUntilIdle()

            // Then
            coVerify(exactly = 3) { purchase(product.productId) }
            assertFalse(model.state.value.hasPendingNotice)
            assertFalse(model.state.value.hasCompletedTip)
            assertFalse(model.state.value.isPurchasing)
            assertFalse(model.state.value.hasError)
        }

    @Test
    fun `given completed tip delivered through result and observer, old event repeats during next tip, expected no false acknowledgement`() =
        runTest(dispatcher) {
            // Given
            val transaction = IapTransaction(product.productId, "tx")
            coEvery { purchase(product.productId) } coAnswers {
                events.emit(transaction)
                Result.success(
                    IapPurchaseResult(
                        IapPurchaseStatus.COMPLETED,
                        product.productId,
                        "tx"
                    )
                )
            }
            val model = model()
            advanceUntilIdle()
            model.processIntent(TipJarIntent.Purchase(product.productId))
            advanceUntilIdle()
            assertTrue(model.state.value.hasCompletedTip)
            coEvery { purchase(product.productId) } returns Result.success(
                IapPurchaseResult(
                    IapPurchaseStatus.CANCELLED,
                    product.productId
                )
            )

            // When
            model.processIntent(TipJarIntent.Purchase(product.productId))
            advanceUntilIdle()
            events.emit(transaction)
            runCurrent()

            // Then
            assertFalse(model.state.value.hasCompletedTip)
            coVerify(exactly = 2) { purchase(product.productId) }
        }

    @Test
    fun `given tip jar, invalid selection or failed payment occurs, expected no false success`() =
        runTest(dispatcher) {
            // Given
            coEvery { purchase(product.productId) } returns Result.failure(IllegalStateException("Store failed"))
            val model = model()
            advanceUntilIdle()

            // When
            model.processIntent(TipJarIntent.Purchase("foreign"))
            model.processIntent(TipJarIntent.Purchase(product.productId))
            advanceUntilIdle()

            // Then
            coVerify(exactly = 0) { purchase("foreign") }
            assertTrue(model.state.value.hasError)
            assertFalse(model.state.value.hasCompletedTip)
            assertFalse(model.state.value.isPurchasing)
        }

    @Test
    fun `given a loaded tip catalog, a retry fails and the next refresh returns partial prices, expected old choices retained only until successful refresh`() =
        runTest(dispatcher) {
            // Given
            val model = model()
            advanceUntilIdle()
            val failure = CompletableDeferred<Result<List<IapProduct>>>()
            coEvery { products() } coAnswers { failure.await() }
            model.processIntent(TipJarIntent.Retry)
            runCurrent()
            assertTrue(model.state.value.isLoading)
            assertEquals(listOf(product), model.state.value.products)

            // When
            failure.complete(Result.failure(IllegalStateException("Offline")))
            advanceUntilIdle()
            assertTrue(model.state.value.hasError)
            assertEquals(listOf(product), model.state.value.products)
            val medium = product.copy(productId = TipProducts.ids[1], formattedPrice = "269,99 UAH")
            coEvery { products() } returns Result.success(listOf(medium))
            model.processIntent(TipJarIntent.Retry)
            advanceUntilIdle()
            model.processIntent(TipJarIntent.Purchase(product.productId))

            // Then
            assertEquals(listOf(medium), model.state.value.products)
            assertFalse(model.state.value.isLoading)
            assertFalse(model.state.value.hasError)
            coVerify(exactly = 0) { purchase(any()) }
        }

    private fun model() = TipJarViewModel(
        diagnostics = mockk(relaxed = true),
        dispatchers = object : DispatchersProvider {
            override val io = dispatcher
            override val ui = dispatcher
            override val immediate = dispatcher
        },
        getProducts = products,
        purchaseTip = purchase,
        observeTransactions = observe,
    )
}
