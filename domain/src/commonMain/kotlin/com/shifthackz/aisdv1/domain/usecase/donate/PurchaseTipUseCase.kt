package com.shifthackz.aisdv1.domain.usecase.donate

import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult

/**
 * Purchases one configured support product without granting an entitlement.
 *
 * @author Dmitriy Moroz
 */
interface PurchaseTipUseCase {
    /**
     * Purchases one configured support product without granting an entitlement.
     *
     * @param productId Identifier from the current support product list.
     * @return Store outcome with failures preserved.
     * @author Dmitriy Moroz
     */
    suspend operator fun invoke(productId: String): Result<IapPurchaseResult>
}
