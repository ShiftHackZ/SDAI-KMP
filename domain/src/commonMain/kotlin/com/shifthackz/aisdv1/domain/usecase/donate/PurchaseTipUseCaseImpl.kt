package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapPurchaseStatus
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.domain.gateway.IapGateway

/**
 * Validates support selection and successful store results without creating app entitlements.
 *
 * @param gateway Native payment execution and verification.
 * @author Dmitriy Moroz
 */
internal class PurchaseTipUseCaseImpl(private val gateway: IapGateway) : PurchaseTipUseCase {
    override suspend fun invoke(productId: String): Result<IapPurchaseResult> {
        if (productId !in TipProducts.ids) return Result.failure(IllegalArgumentException("Unknown tip product"))
        return gateway.purchase(productId).mapCatching { result ->
            check(result.productId == productId) { "Unexpected purchase product" }
            check(result.status != IapPurchaseStatus.COMPLETED || result.transactionId.isNotBlank()) {
                "Completed purchase has no transaction identifier"
            }
            result
        }
    }
}
