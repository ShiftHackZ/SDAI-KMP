package com.shifthackz.aisdv1.feature.iap

import android.app.Activity
import android.os.Bundle
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.Purchase
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import io.mockk.mockk
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Verifies how the Play gateway starts a tip and translates SDK updates into payment outcomes.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class PlayIapPurchaseTest {
    @After
    fun unmockBillingFactory() = unmockkStatic(BillingClient::class)

    @Test
    fun `given Play tip purchase, invalid selections and missing offers are requested, expected no native checkout`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)

            // When
            val unknown = gateway.purchase("unrelated")
            val unavailable = gateway.purchase(store.medium)
            store.products = listOf(store.product(store.small, offers = emptyList()))
            val noOffer = gateway.purchase(store.small)

            // Then
            assertEquals("Unknown tip product", unknown.exceptionOrNull()?.message)
            assertEquals("Tip product is unavailable", unavailable.exceptionOrNull()?.message)
            assertEquals("Tip purchase option is unavailable", noOffer.exceptionOrNull()?.message)
            verify(exactly = 0) { store.client.launchBillingFlow(any(), any()) }
        }

    @Test
    fun `given overlapping Android activity transitions, the previous host pauses, expected checkout uses only the current resumed activity`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)
            val nextHost = mockk<Activity>()
            store.resume()
            store.resume(nextHost)
            store.pause()
            runCurrent()

            // When
            val purchase = async { gateway.purchase(store.small) }
            runCurrent()
            store.update(BillingResponseCode.USER_CANCELED)
            assertEquals(IapPurchaseStatus.CANCELLED, purchase.await().getOrThrow().status)
            store.pause(nextHost)
            val afterPause = gateway.purchase(store.small)

            // Then
            assertEquals(
                "No foreground activity for billing",
                afterPause.exceptionOrNull()?.message
            )
            verify(exactly = 1) { store.client.launchBillingFlow(nextHost, any()) }
            verify(exactly = 0) { store.client.launchBillingFlow(store.activity, any()) }
            verify(exactly = 1) { store.client.queryPurchasesAsync(any(), any()) }
        }

    @Test
    fun `given Play checkout launch failure, user retries and cancels, expected request released without consuming anything`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)
            store.resume()
            store.launchCode = BillingResponseCode.DEVELOPER_ERROR
            val failure = gateway.purchase(store.small)

            // When
            store.launchCode = BillingResponseCode.OK
            val request = async { gateway.purchase(store.small) }
            runCurrent()
            val overlapping = gateway.purchase(store.small)
            store.update(BillingResponseCode.USER_CANCELED)

            // Then
            assertEquals("Play Billing could not launch (5)", failure.exceptionOrNull()?.message)
            assertEquals("Another tip is in progress", overlapping.exceptionOrNull()?.message)
            assertEquals(
                IapPurchaseResult(IapPurchaseStatus.CANCELLED, store.small),
                request.await().getOrThrow()
            )
            verify(exactly = 2) { store.client.launchBillingFlow(store.activity, any()) }
            verify(exactly = 0) { store.client.consumeAsync(any(), any()) }
        }

    @Test
    fun `given launched Play checkout, null and empty updates and store errors arrive, expected each request finishes as a failure`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)
            store.resume()

            // When
            val outcomes = listOf<List<Purchase>?>(null, emptyList()).map { updates ->
                val request = async { gateway.purchase(store.small) }
                runCurrent()
                store.update(purchases = updates)
                request.await().exceptionOrNull()?.message
            }
            val request = async { gateway.purchase(store.small) }
            runCurrent()
            store.update(BillingResponseCode.NETWORK_ERROR)
            val failure = request.await().exceptionOrNull()
            store.update()
            store.update(BillingResponseCode.USER_CANCELED)
            store.update(BillingResponseCode.NETWORK_ERROR)
            runCurrent()

            // Then
            assertEquals(List(2) { "Missing Play purchase response" }, outcomes)
            assertEquals(
                "Play Billing could not purchase (12)",
                failure?.message
            )
            verify(exactly = 0) { store.client.consumeAsync(any(), any()) }
        }

    @Test
    fun `given Play checkout with unrelated or invalid purchase updates, matching pending purchase arrives, expected pending result without consumption`() =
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

            // When
            store.update(
                purchases = listOf(
                    store.purchase("foreign-app", buyerPackage = "other.app"),
                    store.purchase(" "),
                    store.purchase("foreign-product", listOf("unrelated")),
                    store.purchase("multiple-products", listOf(store.small, store.medium)),
                    store.purchase("other-pending", listOf(store.medium), isPending = true),
                )
            )
            runCurrent()
            assertFalse(request.isCompleted)
            store.update(purchases = listOf(store.purchase("pending", isPending = true)))

            // Then
            assertEquals(
                IapPurchaseResult(IapPurchaseStatus.PENDING, store.small),
                request.await().getOrThrow()
            )
            assertTrue(events.isEmpty())
            verify(exactly = 0) { store.client.consumeAsync(any(), any()) }
        }

    @Test
    fun `given Play tips use repeatable purchases, the same tier completes twice, expected consumption before each distinct acknowledgement`() =
        runTest {
            // Given
            val store = PlayIapFixture(StandardTestDispatcher(testScheduler))
            val gateway = PlayIapGateway(store.application, store.dispatchers)
            val events = mutableListOf<IapTransaction>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                gateway.observeTransactions().collect(events::add)
            }
            store.resume()
            val tokens = listOf("first-tip", "second-tip")

            // When
            val confirmations = tokens.mapIndexed { index, token ->
                if (index == 1) {
                    val legacyBuy = store.offer().apply { remove("offerIdToken") }
                    store.products =
                        listOf(store.product(store.small, listOf(legacyBuy), isLegacy = true))
                }
                val request = async { gateway.purchase(store.small) }
                runCurrent()
                store.update(purchases = listOf(store.purchase(token)))
                request.await().getOrThrow()
            }

            // Then
            assertEquals(List(2) { IapPurchaseStatus.COMPLETED }, confirmations.map { it.status })
            assertEquals(
                confirmations.map { IapTransaction(it.productId, it.transactionId) },
                events
            )
            assertNotEquals(events[0].transactionId, events[1].transactionId)
            assertTrue(events.all { it.transactionId.matches(Regex("[0-9a-f]{64}")) })
            tokens.forEach { token ->
                verify(exactly = 1) {
                    store.client.consumeAsync(
                        match { it.purchaseToken == token },
                        any()
                    )
                }
            }
        }

    @Test
    fun `given an Android activity lifecycle, host is created resumed paused and destroyed, expected only resume starts reconciliation and pause clears checkout host`() {
        // Given
        val app = RuntimeEnvironment.getApplication()
        var resumes = 0
        val callbacks = PlayIapActivityCallbacks { resumes++ }
        app.registerActivityLifecycleCallbacks(callbacks)
        try {
            val controller = Robolectric.buildActivity(Activity::class.java).create().start()
            assertEquals(0, resumes)
            assertNull(callbacks.activity)

            // When
            controller.resume()
            assertSame(controller.get(), callbacks.activity)
            controller.pause().saveInstanceState(Bundle()).stop().destroy()

            // Then
            assertEquals(1, resumes)
            assertNull(callbacks.activity)
        } finally {
            app.unregisterActivityLifecycleCallbacks(callbacks)
        }
    }
}
