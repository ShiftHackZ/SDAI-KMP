package com.shifthackz.aisdv1.feature.iap

import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.IapTransaction
import com.shifthackz.aisdv1.domain.gateway.IapGateway
import kotlinx.coroutines.flow.emptyFlow

/**
 * Preserves the shared billing API for Android distributions without a store catalog.
 *
 * @author Dmitriy Moroz
 */
internal class NoOpIapGateway : IapGateway {

    override suspend fun loadProducts(productIds: List<String>): Result<List<IapProduct>> =
        Result.failure(UnsupportedOperationException("In-app purchases are unavailable"))

    override suspend fun purchase(productId: String) =
        Result.success(IapPurchaseResult(IapPurchaseStatus.UNSUPPORTED, productId))

    override fun observeTransactions() = emptyFlow<IapTransaction>()
}
