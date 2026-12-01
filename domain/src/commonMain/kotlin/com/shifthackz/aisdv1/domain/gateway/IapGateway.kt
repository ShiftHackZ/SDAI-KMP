package com.shifthackz.aisdv1.domain.gateway

import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import kotlinx.coroutines.flow.Flow

/**
 * Platform store access. Native transactions outlive screen subscriptions.
 *
 * @author Dmitriy Moroz
 */
interface IapGateway {
    /**
     * Fetches purchasable metadata, retaining store failures instead of returning a successful fallback.
     *
     * @param productIds Configured identifiers to query.
     * @return Store products or the original failure.
     * @author Dmitriy Moroz
     */
    suspend fun loadProducts(productIds: List<String>): Result<List<IapProduct>>

    /**
     * Starts a payment and settles verified completion before reporting success.
     * Cancelling the awaiting coroutine does not cancel an accepted store payment.
     *
     * @param productId Store item selected by the caller.
     * @return Completed, cancelled, pending or unsupported outcome, or a store failure.
     * @author Dmitriy Moroz
     */
    suspend fun purchase(productId: String): Result<IapPurchaseResult>

    /**
     * Observes finished payments without replaying old tips when a new screen subscribes.
     *
     * @return Events from the application-lifetime native transaction observer.
     * @author Dmitriy Moroz
     */
    fun observeTransactions(): Flow<IapTransaction>
}
