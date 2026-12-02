package com.shifthackz.aisdv1.feature.iap

import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.gateway.IapGateway
import com.shifthackz.aisdv1.feature.iap.di.iapModule
import io.mockk.every
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks Play product selection, retry and SDK initialization through the production gateway.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class PlayIapCatalogTest {
    @After
    fun unmockBillingFactory() = unmockkStatic(BillingClient::class)

    @Test
    fun `given Play tip discovery, compatible and foreign offers arrive, expected only requested buy offers with store prices`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val rental =
                store.offer("rental").put("rentalDetails", JSONObject().put("rentalPeriod", "P1D"))
            val preorder = store.offer("preorder").put(
                "preorderDetails",
                JSONObject()
                    .put("preorderReleaseTimeMillis", 1_800_000_000_000L)
                    .put("preorderPresaleEndTimeMillis", 1_799_900_000_000L),
            )
            store.products = listOf(
                store.product(
                    store.small,
                    listOf(rental, store.offer(price = "54,99 UAH"), preorder)
                ),
                store.product(
                    store.medium,
                    listOf(store.offer(price = "269,99 UAH")),
                    isLegacy = true
                ),
                store.product(store.large, listOf(store.offer(), store.offer("second-buy"))),
                store.product("unrelated"),
            )
            val gateway = PlayIapGateway(store.application, store.dispatchers)

            // When
            val products =
                gateway.loadProducts(listOf(store.large, store.small, store.medium, store.small))
                    .getOrThrow()

            // Then
            assertEquals(
                listOf(
                    IapProduct(store.small, "Tip ${store.small}", "Optional support", "54,99 UAH"),
                    IapProduct(
                        store.medium,
                        "Tip ${store.medium}",
                        "Optional support",
                        "269,99 UAH"
                    ),
                ),
                products,
            )
            verify(exactly = 1) { store.client.queryProductDetailsAsync(any(), any()) }
        }

    @Test
    fun `given Play tip discovery with an empty selection, products are requested, expected no SDK connection or query`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)

            // When
            val products = gateway.loadProducts(emptyList()).getOrThrow()

            // Then
            assertTrue(products.isEmpty())
            verify(exactly = 0) { store.client.startConnection(any()) }
            verify(exactly = 0) { store.client.queryProductDetailsAsync(any(), any()) }
        }

    @Test
    fun `given Play tip discovery after connection and query failures, a later query succeeds, expected retry without a redundant setup`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)
            val ids = listOf(store.small)
            store.setupCode = BillingResponseCode.BILLING_UNAVAILABLE
            val connection = gateway.loadProducts(ids)

            // When
            store.setupCode = BillingResponseCode.OK
            store.productCode = BillingResponseCode.NETWORK_ERROR
            val query = gateway.loadProducts(ids)
            store.productCode = BillingResponseCode.OK
            val recovered = gateway.loadProducts(ids).getOrThrow()

            // Then
            assertEquals(
                "Play Billing could not connect (3)",
                connection.exceptionOrNull()?.message
            )
            assertEquals(
                "Play Billing could not load products (12)",
                query.exceptionOrNull()?.message
            )
            assertEquals(store.small, recovered.single().productId)
            verify(exactly = 2) { store.client.startConnection(any()) }
            verify(exactly = 2) { store.client.queryProductDetailsAsync(any(), any()) }
        }

    @Test
    fun `given cancelled Play discovery, the SDK replies late, expected a new request can connect and load`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val listener = slot<BillingClientStateListener>()
            every { store.client.startConnection(capture(listener)) } returns Unit
            val gateway = PlayIapGateway(store.application, store.dispatchers)
            val first = async { gateway.loadProducts(listOf(store.small)) }
            runCurrent()
            val cancelledListener = listener.captured
            cancelledListener.onBillingServiceDisconnected()
            assertFalse(first.isCompleted)

            // When
            first.cancelAndJoin()
            cancelledListener.onBillingSetupFinished(store.result(BillingResponseCode.OK))
            val next = async { gateway.loadProducts(listOf(store.small)) }
            runCurrent()
            listener.captured.onBillingSetupFinished(store.result(BillingResponseCode.OK))

            // Then
            assertTrue(first.isCancelled)
            assertEquals(store.small, next.await().getOrThrow().single().productId)
            verify(exactly = 2) { store.client.startConnection(any()) }
            verify(exactly = 1) { store.client.queryProductDetailsAsync(any(), any()) }
        }

    @Test
    fun `given the Play IAP graph, Koin starts, expected a single gateway begins observing activities before Donate is opened`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))

            // When
            val graph = koinApplication {
                androidContext(store.application)
                modules(iapModule, module { single<DispatchersProvider> { store.dispatchers } })
            }

            // Then
            try {
                verify(exactly = 1) { store.application.registerActivityLifecycleCallbacks(any()) }
                val gateway = graph.koin.get<IapGateway>()
                assertTrue(gateway is PlayIapGateway)
                assertSame(gateway, graph.koin.get<IapGateway>())
            } finally {
                graph.close()
            }
        }
}
