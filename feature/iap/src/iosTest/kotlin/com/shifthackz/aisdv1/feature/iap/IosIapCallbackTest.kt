package com.shifthackz.aisdv1.feature.iap

import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import com.shifthackz.aisdv1.domain.entity.TipProducts
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Verifies callback ownership, response validation and cancellation at the native boundary.
 *
 * @author Dmitriy Moroz
 */
@Suppress("INVALID_CHARACTERS_NATIVE_ERROR")
@OptIn(ExperimentalCoroutinesApi::class)
class IosIapCallbackTest {
    private val product = IapProduct(TipProducts.ids.first(), "Small tip", "Support", "$0.99")

    @Test
    fun `given product discovery, native metadata arrives twice, expected first response and exact requested identifiers`() =
        runTest {
            // Given
            val runtime = CallbackRuntime()
            val gateway = gateway(runtime)
            val requested = listOf(product.productId)
            val response = listOf(product)
            val request = async { gateway.loadProducts(requested) }
            runCurrent()

            // When
            runtime.productsCallback!!(response, null)
            runtime.productsCallback!!(null, "late error")
            runCurrent()

            // Then
            assertEquals(requested, runtime.requestedIds)
            assertSame(response, request.await().getOrThrow())
        }

    @Test
    fun `given product discovery, native response is absent or contradictory, expected descriptive failure`() =
        runTest {
            // Given
            val runtime = CallbackRuntime()
            val gateway = gateway(runtime)
            val replies = listOf<Pair<List<IapProduct>?, String?>>(
                null to null, null to "offline", listOf(product) to "invalid response",
            )

            // When
            val failures = replies.map { (products, error) ->
                val request = async { gateway.loadProducts(TipProducts.ids) }
                runCurrent()
                runtime.productsCallback!!(products, error)
                request.await().exceptionOrNull()
            }

            // Then
            assertTrue(failures.all { it is IllegalStateException })
            assertEquals(
                listOf("Missing store response", "offline", "invalid response"),
                failures.map { it?.message })
        }

    @Test
    fun `given cancelled product discovery, native reply arrives later, expected cancellation and independent next load`() =
        runTest {
            // Given
            val runtime = CallbackRuntime()
            val gateway = gateway(runtime)
            val cancelled = async { gateway.loadProducts(TipProducts.ids) }
            runCurrent()
            val oldCallback = runtime.productsCallback!!

            // When
            cancelled.cancelAndJoin()
            val next = async { gateway.loadProducts(TipProducts.ids) }
            runCurrent()
            oldCallback(listOf(product), null)
            runCurrent()

            // Then
            assertTrue(cancelled.isCancelled)
            assertFalse(next.isCompleted)
            runtime.productsCallback!!(emptyList(), null)
            assertEquals(emptyList(), next.await().getOrThrow())
        }

    @Test
    fun `given native purchase outcomes, completion returns each status, expected exact result and selected identifier`() =
        runTest {
            // Given
            val runtime = CallbackRuntime()
            val gateway = gateway(runtime)

            // When
            val responses = IapPurchaseStatus.entries.map { status ->
                val response = IapPurchaseResult(status, product.productId, "transaction")
                val request = async { gateway.purchase(product.productId) }
                runCurrent()
                runtime.purchaseCallback!!(response, null)
                assertSame(response, request.await().getOrThrow())
                request.await().getOrThrow().status
            }

            // Then
            assertEquals(IapPurchaseStatus.entries, responses)
            assertEquals(product.productId, runtime.purchasedId)
        }

    @Test
    fun `given native purchase failure, response is absent or contradictory, expected failure without invented completion`() =
        runTest {
            // Given
            val runtime = CallbackRuntime()
            val gateway = gateway(runtime)
            val payment =
                IapPurchaseResult(IapPurchaseStatus.COMPLETED, product.productId, "transaction")
            val replies = listOf<Pair<IapPurchaseResult?, String?>>(
                null to null, null to "declined", payment to "unverified",
            )

            // When
            val failures = replies.map { (result, error) ->
                val request = async { gateway.purchase(product.productId) }
                runCurrent()
                runtime.purchaseCallback!!(result, error)
                request.await().exceptionOrNull()
            }

            // Then
            assertTrue(failures.all { it is IllegalStateException })
            assertEquals(
                listOf("Missing purchase response", "declined", "unverified"),
                failures.map { it?.message })
        }

    @Test
    fun `given completed purchase callback, native response repeats, expected first completion is retained`() =
        runTest {
            // Given
            val runtime = CallbackRuntime()
            val gateway = gateway(runtime)
            val result =
                IapPurchaseResult(IapPurchaseStatus.COMPLETED, product.productId, "transaction")
            val request = async { gateway.purchase(product.productId) }
            runCurrent()

            // When
            runtime.purchaseCallback!!(result, null)
            runtime.purchaseCallback!!(null, "late error")
            runCurrent()

            // Then
            assertSame(result, request.await().getOrThrow())
        }

    @Test
    fun `given active transaction collectors, native updates arrive, expected all collectors receive ordered identical events`() =
        runTest {
            // Given
            val runtime = CallbackRuntime()
            val gateway = gateway(runtime)
            val first = mutableListOf<IapTransaction>()
            val second = mutableListOf<IapTransaction>()
            backgroundScope.launch { gateway.observeTransactions().collect { first += it } }
            backgroundScope.launch { gateway.observeTransactions().collect { second += it } }
            runCurrent()
            val events = listOf(
                IapTransaction(product.productId, "one"),
                IapTransaction(product.productId, "two")
            )

            // When
            events.forEach { runtime.transactionCallback!!(it) }
            runCurrent()

            // Then
            assertEquals(events, first)
            assertEquals(events, second)
        }

    /**
     * Uses the controlled immediate dispatcher for the real callback adapter.
     *
     * @param runtime Native callback source controlled by each scenario.
     * @author Dmitriy Moroz
     */
    private fun TestScope.gateway(runtime: IosIapRuntime): IosIapGateway {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return IosIapGateway(runtime, object : DispatchersProvider {
            override val io = dispatcher
            override val ui = dispatcher
            override val immediate = dispatcher
        })
    }

    private class CallbackRuntime : IosIapRuntime {
        var requestedIds = emptyList<String>()
        var purchasedId = ""
        var productsCallback: ((List<IapProduct>?, String?) -> Unit)? = null
        var purchaseCallback: ((IapPurchaseResult?, String?) -> Unit)? = null
        var transactionCallback: ((IapTransaction) -> Unit)? = null

        override fun start(productIds: List<String>, onTransaction: (IapTransaction) -> Unit) {
            transactionCallback = onTransaction
        }

        override fun loadProducts(
            productIds: List<String>,
            completion: (List<IapProduct>?, String?) -> Unit
        ) {
            requestedIds = productIds
            productsCallback = completion
        }

        override fun purchase(
            productId: String,
            completion: (IapPurchaseResult?, String?) -> Unit
        ) {
            purchasedId = productId
            purchaseCallback = completion
        }
    }
}
