package com.shifthackz.aisdv1.feature.iap

import android.app.Application
import android.util.LruCache
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.shifthackz.aisdv1.core.common.log.errorLog
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.gateway.IapGateway
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Settles voluntary one-time tips through Play for the lifetime of the application process.
 * Only completed purchases for the app's tip products are consumed. The app grants no
 * entitlement, and reports completion only after Play accepts consumption.
 *
 * @param application Owns the BillingClient and foreground activity callbacks.
 * @param dispatchers Supplies the main dispatcher for billing and purchase state.
 * @author Dmitriy Moroz
 */
internal class PlayIapGateway(
    application: Application,
    private val dispatchers: DispatchersProvider,
) : IapGateway {
    private class PurchaseRequest(val productId: String) {
        val result = CompletableDeferred<Result<IapPurchaseResult>>()
    }

    private val packageName = application.packageName
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.immediate)
    private val connection = Mutex()
    private val purchaseLaunch = Mutex()
    private val settlement = Mutex()
    private val consumedTransactions = LruCache<String, Unit>(64)
    private val transactions = MutableSharedFlow<IapTransaction>(extraBufferCapacity = 16)
    private val activities = PlayIapActivityCallbacks(::reconcileOnResume)
    private var hasConnected = false
    private var activePurchase: PurchaseRequest? = null
    private var reconciliation: Job? = null
    private val client = BillingClient.newBuilder(application)
        .setListener(::onPurchasesUpdated)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    init {
        application.registerActivityLifecycleCallbacks(activities)
    }

    override suspend fun loadProducts(productIds: List<String>): Result<List<IapProduct>> =
        withContext(dispatchers.immediate) {
            billingResult {
                queryProducts(productIds).mapNotNull { product ->
                    product.tipOffer()?.let { offer ->
                        IapProduct(
                            product.productId,
                            product.title,
                            product.description,
                            offer.formattedPrice
                        )
                    }
                }
            }
        }

    override suspend fun purchase(productId: String): Result<IapPurchaseResult> =
        withContext(dispatchers.immediate) {
            billingResult {
                require(productId in TipProducts.ids) { "Unknown tip product" }
                val request = purchaseLaunch.withLock {
                    check(activePurchase == null) { "Another tip is in progress" }
                    launchPurchase(productId)
                }
                // The purchase belongs to Play once launched, even if the screen stops waiting.
                request.result.await().getOrThrow()
            }
        }

    override fun observeTransactions() = transactions.asSharedFlow()

    private suspend fun launchPurchase(productId: String): PurchaseRequest {
        val product = checkNotNull(queryProducts(listOf(productId)).firstOrNull()) {
            "Tip product is unavailable"
        }
        val offer = checkNotNull(product.tipOffer()) { "Tip purchase option is unavailable" }
        val activity = checkNotNull(activities.activity) { "No foreground activity for billing" }
        val params = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(product)
            .apply { offer.offerToken?.let(::setOfferToken) }
            .build()
        val request = PurchaseRequest(productId)
        activePurchase = request
        try {
            client.launchBillingFlow(
                activity,
                BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params)).build(),
            ).requireOk("launch")
        } catch (error: Exception) {
            if (activePurchase === request) activePurchase = null
            throw error
        }
        return request
    }

    private suspend fun queryProducts(productIds: List<String>): List<ProductDetails> {
        if (productIds.isEmpty()) return emptyList()
        connect()
        val products = productIds.distinct().map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(ProductType.INAPP)
                .build()
        }
        val result = client.queryProductDetails(
            QueryProductDetailsParams.newBuilder().setProductList(products).build(),
        )
        result.billingResult.requireOk("load products")
        return result.productDetailsList.orEmpty().filter { it.productId in productIds }
    }

    private fun ProductDetails.tipOffer(): ProductDetails.OneTimePurchaseOfferDetails? {
        val offers = oneTimePurchaseOfferDetailsList ?: listOfNotNull(oneTimePurchaseOfferDetails)
        return offers.singleOrNull { it.rentalDetails == null && it.preorderDetails == null }
    }

    private suspend fun connect() = connection.withLock {
        if (hasConnected) return@withLock
        // After the first successful setup, the SDK reconnects automatically for subsequent calls.
        val result = suspendCancellableCoroutine { continuation ->
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (continuation.isActive) continuation.resume(result)
                }

                override fun onBillingServiceDisconnected() = Unit
            })
        }
        result.requireOk("connect")
        hasConnected = true
    }

    private fun reconcileOnResume() {
        if (reconciliation?.isActive == true) return
        reconciliation = scope.launch {
            val request = activePurchase
            billingResult {
                connect()
                val result = client.queryPurchasesAsync(
                    QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build(),
                )
                result.billingResult.requireOk("recover purchases")
                processPurchases(result.purchasesList, request)
            }.onFailure { errorLog(message = "Could not recover Play tip purchases") }
        }
    }

    private fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        scope.launch {
            val request = activePurchase
            when (result.responseCode) {
                BillingResponseCode.OK ->
                    if (purchases.isNullOrEmpty()) {
                        request?.finish(Result.failure(IllegalStateException("Missing Play purchase response")))
                    } else {
                        processPurchases(purchases, request)
                    }

                BillingResponseCode.USER_CANCELED ->
                    request?.finish(
                        Result.success(
                            IapPurchaseResult(
                                IapPurchaseStatus.CANCELLED,
                                request.productId
                            )
                        )
                    )

                else -> request?.finish(Result.failure(result.failure("purchase")))
            }
        }
    }

    private suspend fun processPurchases(purchases: List<Purchase>, request: PurchaseRequest?) {
        for (purchase in purchases) {
            val productId =
                purchase.products.singleOrNull()?.takeIf { it in TipProducts.ids } ?: continue
            if (purchase.packageName != packageName || purchase.purchaseToken.isBlank()) continue
            val matchingRequest = request?.takeIf { it.productId == productId }
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PENDING ->
                    matchingRequest?.finish(
                        Result.success(
                            IapPurchaseResult(
                                IapPurchaseStatus.PENDING,
                                productId
                            )
                        )
                    )

                Purchase.PurchaseState.PURCHASED -> {
                    val result = billingResult { settle(purchase, productId) }
                    result.onSuccess { transaction ->
                        if (transaction != null) {
                            matchingRequest?.finish(
                                Result.success(
                                    IapPurchaseResult(
                                        IapPurchaseStatus.COMPLETED,
                                        productId,
                                        transaction.transactionId
                                    )
                                )
                            )
                        }
                    }.onFailure { error ->
                        if (matchingRequest == null) errorLog(message = "Could not settle a Play tip purchase")
                        else matchingRequest.finish(Result.failure(error))
                    }
                }
            }
        }
    }

    private suspend fun settle(purchase: Purchase, productId: String): IapTransaction? =
        settlement.withLock {
            val digest =
                MessageDigest.getInstance("SHA-256").digest(purchase.purchaseToken.toByteArray())
            val transactionId = digest.toHexString()
            // Play's update and resume query can both surface the same purchase.
            if (consumedTransactions.get(transactionId) != null) return@withLock null

            val params = ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
            client.consumePurchase(params).billingResult.requireOk("consume tip")
            val transaction = IapTransaction(productId, transactionId)
            consumedTransactions.put(transactionId, Unit)
            transactions.emit(transaction)
            transaction
        }

    private fun PurchaseRequest.finish(outcome: Result<IapPurchaseResult>) {
        if (activePurchase === this) {
            activePurchase = null
            result.complete(outcome)
        }
    }

    private fun BillingResult.requireOk(operation: String) {
        if (responseCode != BillingResponseCode.OK) throw failure(operation)
    }

    private fun BillingResult.failure(operation: String) =
        IllegalStateException("Play Billing could not $operation ($responseCode)")

    private inline fun <T> billingResult(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }
}
