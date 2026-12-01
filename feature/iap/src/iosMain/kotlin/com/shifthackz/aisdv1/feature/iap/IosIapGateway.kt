package com.shifthackz.aisdv1.feature.iap

import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.gateway.IapGateway
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Adapts native callbacks without tying payment settlement to an awaiting coroutine.
 *
 * @param runtime Application-owned Swift store adapter.
 * @param dispatchersProvider Supplies the immediate UI dispatcher for native MainActor calls.
 * @author Dmitriy Moroz
 */
internal class IosIapGateway(
    private val runtime: IosIapRuntime,
    private val dispatchersProvider: DispatchersProvider,
) : IapGateway {
    private val transactions = MutableSharedFlow<IapTransaction>(extraBufferCapacity = 64)

    init {
        val events = transactions
        runtime.start(TipProducts.ids) { events.tryEmit(it) }
    }

    override suspend fun loadProducts(productIds: List<String>): Result<List<IapProduct>> =
        withContext(dispatchersProvider.immediate) {
            suspendCancellableCoroutine { continuation ->
                runtime.loadProducts(productIds) { products, error ->
                    if (continuation.isActive) continuation.resume(
                        if (products != null && error == null) Result.success(products)
                        else Result.failure(
                            IllegalStateException(
                                error ?: "Missing store response"
                            )
                        )
                    )
                }
            }
        }

    override suspend fun purchase(productId: String): Result<IapPurchaseResult> =
        withContext(dispatchersProvider.immediate) {
            suspendCancellableCoroutine { continuation ->
                runtime.purchase(productId) { result, error ->
                    if (continuation.isActive) continuation.resume(
                        if (result != null && error == null) Result.success(result)
                        else Result.failure(
                            IllegalStateException(
                                error ?: "Missing purchase response"
                            )
                        )
                    )
                }
            }
        }

    override fun observeTransactions() = transactions.asSharedFlow()
}
