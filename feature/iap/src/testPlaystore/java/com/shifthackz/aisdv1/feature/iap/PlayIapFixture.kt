package com.shifthackz.aisdv1.feature.iap

import android.app.Activity
import android.app.Application
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.ConsumeResponseListener
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.ProductDetailsResponseListener
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesResponseListener
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsResult
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.TipProducts
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import kotlinx.coroutines.CoroutineDispatcher
import org.json.JSONArray
import org.json.JSONObject

/**
 * Drives the gateway at the SDK callback boundary with real Play models and request builders.
 *
 * @param dispatcher Runs the gateway and its callbacks on the test scheduler.
 * @author Dmitriy Moroz
 */
internal class PlayIapFixture(dispatcher: CoroutineDispatcher) {
    private val packageName = "com.shifthackz.aisdv1.app"
    val small = TipProducts.ids[0]
    val medium = TipProducts.ids[1]
    val large = TipProducts.ids[2]
    val client = mockk<BillingClient>()
    val application = mockk<Application>()
    val activity = mockk<Activity>()
    val dispatchers = object : DispatchersProvider {
        override val io = dispatcher
        override val ui = dispatcher
        override val immediate = dispatcher
    }

    var setupCode = BillingResponseCode.OK
    var productCode = BillingResponseCode.OK
    var launchCode = BillingResponseCode.OK
    var recoveryCode = BillingResponseCode.OK
    var consumeCode = BillingResponseCode.OK
    var products = listOf(product(small))
    var recoverablePurchases = emptyList<Purchase>()
    private val updates = slot<PurchasesUpdatedListener>()
    private val lifecycle = slot<Application.ActivityLifecycleCallbacks>()

    init {
        mockkStatic(BillingClient::class)
        val builder = mockk<BillingClient.Builder>()
        every { application.packageName } returns packageName
        every { application.registerActivityLifecycleCallbacks(capture(lifecycle)) } returns Unit
        every { BillingClient.newBuilder(application) } returns builder
        every { builder.setListener(capture(updates)) } returns builder
        every { builder.enablePendingPurchases(any()) } returns builder
        every { builder.enableAutoServiceReconnection() } returns builder
        every { builder.build() } returns client
        every { client.startConnection(any()) } answers {
            firstArg<BillingClientStateListener>().onBillingSetupFinished(result(setupCode))
        }
        every { client.queryProductDetailsAsync(any(), any()) } answers {
            secondArg<ProductDetailsResponseListener>().onProductDetailsResponse(
                result(productCode), QueryProductDetailsResult.create(products, emptyList()),
            )
        }
        every { client.launchBillingFlow(any(), any()) } answers { result(launchCode) }
        every { client.queryPurchasesAsync(any(), any()) } answers {
            secondArg<PurchasesResponseListener>().onQueryPurchasesResponse(
                result(recoveryCode),
                recoverablePurchases
            )
        }
        every { client.consumeAsync(any(), any()) } answers {
            secondArg<ConsumeResponseListener>().onConsumeResponse(
                result(consumeCode),
                firstArg<ConsumeParams>().purchaseToken
            )
        }
    }

    fun resume(host: Activity = activity) = lifecycle.captured.onActivityResumed(host)

    fun pause(host: Activity = activity) = lifecycle.captured.onActivityPaused(host)

    fun update(code: Int = BillingResponseCode.OK, purchases: List<Purchase>? = null) {
        updates.captured.onPurchasesUpdated(result(code), purchases)
    }

    fun result(code: Int): BillingResult = BillingResult.newBuilder().setResponseCode(code).build()

    fun purchase(
        token: String,
        productIds: List<String> = listOf(small),
        buyerPackage: String = packageName,
        isPending: Boolean = false,
    ): Purchase = Purchase(
        JSONObject()
            .put("productIds", JSONArray(productIds))
            .put("packageName", buyerPackage)
            .put("purchaseToken", token)
            .put("purchaseState", if (isPending) 4 else 0)
            .toString(),
        "unused-test-signature",
    )

    fun product(
        id: String,
        offers: List<JSONObject> = listOf(offer()),
        isLegacy: Boolean = false
    ): ProductDetails {
        val json = JSONObject()
            .put("productId", id)
            .put("type", BillingClient.ProductType.INAPP)
            .put("title", "Tip $id")
            .put("description", "Optional support")
        if (isLegacy) json.put("oneTimePurchaseOfferDetails", offers.single())
        else if (offers.isNotEmpty()) json.put("oneTimePurchaseOfferDetailsList", JSONArray(offers))
        // BillingClient normally constructs this SDK model when it decodes a Play response.
        return ProductDetails::class.java.getDeclaredConstructor(String::class.java)
            .apply { isAccessible = true }
            .newInstance(json.toString())
    }

    fun offer(option: String = "buy", price: String = "€0.99"): JSONObject = JSONObject()
        .put("purchaseOptionId", option)
        .put("offerIdToken", "$option-token")
        .put("formattedPrice", price)
        .put("priceAmountMicros", 990_000)
        .put("priceCurrencyCode", "EUR")
}
