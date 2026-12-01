package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.gateway.IapGateway
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Covers validation, cancellation and failure propagation through the donation domain boundary.
 *
 * @author Dmitriy Moroz
 */
class TipUseCaseBoundaryTest {
    private val gateway = mockk<IapGateway>()
    private val productId = TipProducts.ids.first()

    @Test
    fun `given tip discovery, duplicate and unrelated metadata arrives, expected first allowed metadata in configured order`() =
        runTest {
            // Given
            val products = TipProducts.ids.mapIndexed { index, id ->
                IapProduct(
                    id,
                    "Tip $index",
                    "Support",
                    "price $index"
                )
            }
            val duplicate = products.first().copy(title = "Duplicate")
            coEvery { gateway.loadProducts(TipProducts.ids) } returns Result.success(
                products.reversed() + duplicate + products.first().copy(productId = "foreign")
            )

            // When
            val actual = GetTipProductsUseCaseImpl(gateway)().getOrThrow()

            // Then
            assertEquals(products, actual)
            coVerify(exactly = 1) { gateway.loadProducts(TipProducts.ids) }
        }

    @Test
    fun `given tip discovery, Apple returns no allowed products, expected empty success without fallback prices`() =
        runTest {
            // Given
            coEvery { gateway.loadProducts(any()) } returns Result.success(
                listOf(
                    IapProduct(
                        "foreign",
                        "Other",
                        "Other",
                        "$1"
                    )
                )
            )

            // When
            val result = GetTipProductsUseCaseImpl(gateway)()

            // Then
            assertTrue(result.isSuccess)
            assertTrue(result.getOrThrow().isEmpty())
        }

    @Test
    fun `given tip purchase, gateway fails, expected original error identity and no retry`() =
        runTest {
            // Given
            val failure = IllegalStateException("Store unavailable")
            coEvery { gateway.purchase(productId) } returns Result.failure(failure)

            // When
            val result = PurchaseTipUseCaseImpl(gateway)(productId)

            // Then
            assertSame(failure, result.exceptionOrNull())
            coVerify(exactly = 1) { gateway.purchase(productId) }
        }

    @Test
    fun `given completed tip purchase, transaction identifier is whitespace, expected rejected completion`() =
        runTest {
            // Given
            coEvery { gateway.purchase(productId) } returns Result.success(
                IapPurchaseResult(IapPurchaseStatus.COMPLETED, productId, " \n\t")
            )

            // When
            val result = PurchaseTipUseCaseImpl(gateway)(productId)

            // Then
            assertTrue(result.exceptionOrNull() is IllegalStateException)
            assertEquals(
                "Completed purchase has no transaction identifier",
                result.exceptionOrNull()?.message
            )
        }

    @Test
    fun `given noncompleted tip purchase, transaction identifier is absent, expected status preserved without settlement`() =
        runTest {
            // Given
            val statuses = listOf(
                IapPurchaseStatus.PENDING,
                IapPurchaseStatus.CANCELLED,
                IapPurchaseStatus.UNSUPPORTED
            )

            // When
            val results = statuses.map { status ->
                val payment = IapPurchaseResult(status, productId)
                coEvery { gateway.purchase(productId) } returns Result.success(payment)
                PurchaseTipUseCaseImpl(gateway)(productId).getOrThrow()
            }

            // Then
            assertEquals(statuses, results.map { it.status })
            assertTrue(results.all { it.transactionId.isEmpty() })
        }

    @Test
    fun `given noncompleted tip purchase, gateway identifies another product, expected rejected mismatched result`() =
        runTest {
            // Given
            coEvery { gateway.purchase(productId) } returns Result.success(
                IapPurchaseResult(IapPurchaseStatus.PENDING, TipProducts.ids.last())
            )

            // When
            val result = PurchaseTipUseCaseImpl(gateway)(productId)

            // Then
            assertEquals("Unexpected purchase product", result.exceptionOrNull()?.message)
        }

    @Test
    fun `given tip operations, gateway throws cancellation, expected cancellation propagates unchanged`() =
        runTest {
            // Given
            val cancellation = CancellationException("Owner closed")
            coEvery { gateway.loadProducts(any()) } throws cancellation
            coEvery { gateway.purchase(any()) } throws cancellation

            // When
            val discovery = runCatching { GetTipProductsUseCaseImpl(gateway)() }.exceptionOrNull()
            val purchase =
                runCatching { PurchaseTipUseCaseImpl(gateway)(productId) }.exceptionOrNull()

            // Then
            assertSame(cancellation, discovery)
            assertSame(cancellation, purchase)
        }

    @Test
    fun `given tip observation, all configured products and malformed identifiers arrive, expected valid ordered events only`() =
        runTest {
            // Given
            val valid =
                TipProducts.ids.mapIndexed { index, id -> IapTransaction(id, "transaction-$index") }
            every { gateway.observeTransactions() } returns flowOf(
                IapTransaction("foreign", "other"),
                IapTransaction(productId, " \t\n"),
                *valid.toTypedArray()
            )

            // When
            val actual = ObserveTipTransactionsUseCaseImpl(gateway)().toList()

            // Then
            assertEquals(valid, actual)
        }

    @Test
    fun `given tip observation, native stream fails after a completion, expected completion then original failure`() =
        runTest {
            // Given
            val failure = IllegalStateException("Native stream failed")
            val transaction = IapTransaction(productId, "transaction")
            every { gateway.observeTransactions() } returns flow { emit(transaction); throw failure }
            val received = mutableListOf<IapTransaction>()

            // When
            val actual =
                runCatching { ObserveTipTransactionsUseCaseImpl(gateway)().collect { received += it } }.exceptionOrNull()

            // Then
            assertSame(failure, actual)
            assertEquals(listOf(transaction), received)
        }

    @Test
    fun `given tip observation, collector is cancelled, expected native upstream is cancelled`() =
        runTest {
            // Given
            var hasClosed = false
            every { gateway.observeTransactions() } returns flow {
                try {
                    emit(IapTransaction(productId, "transaction")); awaitCancellation()
                } finally {
                    hasClosed = true
                }
            }
            val received = mutableListOf<IapTransaction>()
            val collector =
                async { ObserveTipTransactionsUseCaseImpl(gateway)().collect { received += it } }
            testScheduler.runCurrent()

            // When
            collector.cancelAndJoin()

            // Then
            assertTrue(hasClosed)
            assertEquals(1, received.size)
            assertTrue(collector.isCancelled)
        }
}
