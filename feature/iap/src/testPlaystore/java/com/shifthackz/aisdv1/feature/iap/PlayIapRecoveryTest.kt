package com.shifthackz.aisdv1.feature.iap

import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.ConsumeResponseListener
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import io.mockk.every
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies settlement and idempotency when Play reports the same purchase through different callbacks.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class PlayIapRecoveryTest {
    @After
    fun unmockBillingFactory() = unmockkStatic(BillingClient::class)

    @Test
    fun `given old Play settlement is still running after checkout closes, a new checkout starts, expected the old completion leaves the new request active`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)
            val events = mutableListOf<IapTransaction>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                gateway.observeTransactions().collect(events::add)
            }
            val response = slot<ConsumeResponseListener>()
            every { store.client.consumeAsync(any(), capture(response)) } returns Unit
            store.resume()
            val first = async { gateway.purchase(store.small) }
            runCurrent()
            val purchase = store.purchase("late-settlement")
            store.update(purchases = listOf(purchase))
            runCurrent()
            store.update(BillingResponseCode.USER_CANCELED)
            assertEquals(IapPurchaseStatus.CANCELLED, first.await().getOrThrow().status)

            // When
            val next = async { gateway.purchase(store.small) }
            runCurrent()
            response.captured.onConsumeResponse(
                store.result(BillingResponseCode.OK),
                purchase.purchaseToken
            )
            runCurrent()
            assertFalse(next.isCompleted)
            store.update(purchases = listOf(store.purchase("next-pending", isPending = true)))

            // Then
            assertEquals(IapPurchaseStatus.PENDING, next.await().getOrThrow().status)
            assertEquals(store.small, events.single().productId)
        }

    @Test
    fun `given a Play purchase update with consumption still pending, a resume query reports the same token, expected one consume and one completion`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)
            val events = mutableListOf<IapTransaction>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                gateway.observeTransactions().collect(events::add)
            }
            val response = slot<ConsumeResponseListener>()
            every { store.client.consumeAsync(any(), capture(response)) } returns Unit
            store.resume()
            val request = async { gateway.purchase(store.small) }
            runCurrent()
            val purchase = store.purchase("matching-tip")

            // When
            store.update(purchases = listOf(purchase))
            store.recoverablePurchases = listOf(purchase)
            store.resume()
            runCurrent()
            assertFalse(request.isCompleted)
            assertTrue(events.isEmpty())
            response.captured.onConsumeResponse(
                store.result(BillingResponseCode.OK),
                purchase.purchaseToken
            )

            // Then
            val completed = request.await().getOrThrow()
            assertEquals(IapPurchaseStatus.COMPLETED, completed.status)
            assertEquals(listOf(IapTransaction(store.small, completed.transactionId)), events)
            verify(exactly = 1) { store.client.consumeAsync(any(), any()) }
            verify(exactly = 2) { store.client.queryPurchasesAsync(any(), any()) }
        }

    @Test
    fun `given failed Play consumption, the app resumes with a recoverable tip, expected no premature acknowledgement and one eventual completion`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)
            val events = mutableListOf<IapTransaction>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                gateway.observeTransactions().collect(events::add)
            }
            store.resume()
            val request = async { gateway.purchase(store.small) }
            runCurrent()
            val purchase = store.purchase("unconsumed-tip")
            store.consumeCode = BillingResponseCode.NETWORK_ERROR
            store.update(purchases = listOf(purchase))
            val failure = request.await().exceptionOrNull()
            assertTrue(events.isEmpty())

            // When
            store.recoverablePurchases = listOf(purchase)
            store.recoveryCode = BillingResponseCode.SERVICE_UNAVAILABLE
            store.resume()
            runCurrent()
            assertTrue(events.isEmpty())
            store.recoveryCode = BillingResponseCode.OK
            store.resume()
            runCurrent()
            assertTrue(events.isEmpty())
            store.consumeCode = BillingResponseCode.OK
            store.resume()
            runCurrent()

            // Then
            assertEquals("Play Billing could not consume tip (12)", failure?.message)
            assertEquals(store.small, events.single().productId)
            verify(exactly = 3) {
                store.client.consumeAsync(
                    match { it.purchaseToken == purchase.purchaseToken },
                    any()
                )
            }
        }

    @Test
    fun `given Play checkout outlives its caller, a different tip settles and the original tip is recovered, expected both events and no blocked next checkout`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)
            val events = mutableListOf<IapTransaction>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                gateway.observeTransactions().collect(events::add)
            }
            store.resume()
            val waiter = async { gateway.purchase(store.small) }
            runCurrent()

            // When
            waiter.cancelAndJoin()
            store.update(purchases = listOf(store.purchase("older-medium", listOf(store.medium))))
            runCurrent()
            val blocked = gateway.purchase(store.small)
            store.recoverablePurchases = listOf(store.purchase("cancelled-waiter"))
            store.resume()
            runCurrent()
            val next = async { gateway.purchase(store.small) }
            runCurrent()
            store.update(purchases = store.recoverablePurchases)
            runCurrent()
            assertFalse(next.isCompleted)
            store.update(BillingResponseCode.USER_CANCELED)

            // Then
            assertEquals("Another tip is in progress", blocked.exceptionOrNull()?.message)
            assertEquals(listOf(store.medium, store.small), events.map { it.productId })
            assertEquals(IapPurchaseStatus.CANCELLED, next.await().getOrThrow().status)
            verify(exactly = 2) { store.client.consumeAsync(any(), any()) }
        }
}
