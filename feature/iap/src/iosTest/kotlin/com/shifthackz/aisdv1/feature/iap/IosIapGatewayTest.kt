package com.shifthackz.aisdv1.feature.iap

import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.gateway.IapGateway
import com.shifthackz.aisdv1.feature.iap.di.iapModule
import com.shifthackz.aisdv1.feature.iap.di.installIosIapRuntime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("INVALID_CHARACTERS_NATIVE_ERROR")
@OptIn(ExperimentalCoroutinesApi::class)
class IosIapGatewayTest {
    @Test
    fun `given iOS IAP graph, native runtime is installed, expected observer starts once with allowed tips`() =
        runTest {
            // Given
            val provider = dispatchers(StandardTestDispatcher(testScheduler))
            val application = koinApplication {
                modules(iapModule, module { single<DispatchersProvider> { provider } })
            }
            val runtime = TestRuntime()

            // When
            installIosIapRuntime(application.koin, runtime)
            application.koin.get<IapGateway>()

            // Then
            assertEquals(1, runtime.startCount)
            assertEquals(TipProducts.ids, runtime.allowedIds)
            application.close()
        }

    @Test
    fun `given iOS product discovery, store fails or returns no products, expected failure stays distinct from empty success`() =
        runTest {
            // Given
            val runtime = TestRuntime()
            val gateway = IosIapGateway(runtime, dispatchers(StandardTestDispatcher(testScheduler)))
            runtime.productError = "Store offline"

            // When
            val failed = gateway.loadProducts(TipProducts.ids)
            runtime.productError = null
            val empty = gateway.loadProducts(TipProducts.ids)

            // Then
            assertTrue(failed.isFailure)
            assertEquals("Store offline", failed.exceptionOrNull()?.message)
            assertTrue(empty.isSuccess)
            assertTrue(empty.getOrThrow().isEmpty())
        }

    @Test
    fun `given iOS pending purchase, native completion arrives, expected pending is not converted to failure`() =
        runTest {
            // Given
            val runtime = TestRuntime()
            val gateway = IosIapGateway(runtime, dispatchers(StandardTestDispatcher(testScheduler)))

            // When
            val request = async { gateway.purchase(TipProducts.ids.first()) }
            runCurrent()
            runtime.purchaseCallback?.invoke(
                IapPurchaseResult(
                    IapPurchaseStatus.PENDING,
                    TipProducts.ids.first()
                ), null
            )
            runCurrent()

            // Then
            assertEquals(IapPurchaseStatus.PENDING, request.await().getOrThrow().status)
        }

    @Test
    fun `given cancelled iOS purchase waiter, native payment later settles, expected observer still receives completion`() =
        runTest {
            // Given
            val runtime = TestRuntime()
            val gateway = IosIapGateway(runtime, dispatchers(StandardTestDispatcher(testScheduler)))
            val received = mutableListOf<IapTransaction>()
            backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                gateway.observeTransactions().collect { received += it }
            }
            val request = async { gateway.purchase(TipProducts.ids.first()) }
            runCurrent()

            // When
            request.cancelAndJoin()
            val transaction = IapTransaction(TipProducts.ids.first(), "tx")
            runtime.purchaseCallback?.invoke(
                IapPurchaseResult(
                    IapPurchaseStatus.COMPLETED,
                    transaction.productId,
                    transaction.transactionId
                ), null
            )
            runtime.transactionCallback?.invoke(transaction)
            runCurrent()

            // Then
            assertTrue(request.isCancelled)
            assertEquals(listOf(transaction), received)
        }

    @Test
    fun `given completed transaction before subscription, another screen subscribes, expected old tips are not replayed`() =
        runTest {
            // Given
            val runtime = TestRuntime()
            val gateway = IosIapGateway(runtime, dispatchers(StandardTestDispatcher(testScheduler)))
            runtime.transactionCallback?.invoke(IapTransaction(TipProducts.ids.first(), "old"))
            val received = mutableListOf<IapTransaction>()

            // When
            backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                gateway.observeTransactions().collect { received += it }
            }
            runCurrent()

            // Then
            assertTrue(received.isEmpty())
        }

    /**
     * Drives every scheduling context with the native test's controlled scheduler.
     *
     * @param dispatcher Dispatcher advanced by the test coroutine scheduler.
     * @author Dmitriy Moroz
     */
    private fun dispatchers(dispatcher: CoroutineDispatcher) = object : DispatchersProvider {
        override val io = dispatcher
        override val ui = dispatcher
        override val immediate = dispatcher
    }

    private class TestRuntime : IosIapRuntime {
        var startCount = 0
        var allowedIds = emptyList<String>()
        var productError: String? = null
        var purchaseCallback: ((IapPurchaseResult?, String?) -> Unit)? = null
        var transactionCallback: ((IapTransaction) -> Unit)? = null
        override fun start(productIds: List<String>, onTransaction: (IapTransaction) -> Unit) {
            startCount++
            allowedIds = productIds
            transactionCallback = onTransaction
        }

        override fun loadProducts(
            productIds: List<String>,
            completion: (List<IapProduct>?, String?) -> Unit
        ) {
            completion(if (productError == null) emptyList() else null, productError)
        }

        override fun purchase(
            productId: String,
            completion: (IapPurchaseResult?, String?) -> Unit
        ) {
            purchaseCallback = completion
        }
    }
}
