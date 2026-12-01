package com.shifthackz.aisdv1.feature.iap

import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.IapPurchaseResult
import com.shifthackz.aisdv1.domain.entity.IapTransaction

/**
 * Swift StoreKit boundary installed by the iOS composition root before resolving store access.
 *
 * @author Dmitriy Moroz
 */
interface IosIapRuntime {
    /**
     * Starts one application-lifetime observer and recovers unfinished accepted products.
     *
     * @param productIds Products this adapter may settle.
     * @param onTransaction Receives verified transactions after native completion.
     * @author Dmitriy Moroz
     */
    fun start(productIds: List<String>, onTransaction: (IapTransaction) -> Unit)

    /**
     * Fetches localized store metadata.
     *
     * @param productIds Requested product identifiers.
     * @param completion Returns products or an error message, never a successful fallback on failure.
     * @author Dmitriy Moroz
     */
    fun loadProducts(productIds: List<String>, completion: (List<IapProduct>?, String?) -> Unit)

    /**
     * Starts a payment that remains owned by the runtime after the caller leaves its screen.
     *
     * @param productId Requested store product.
     * @param completion Returns the store outcome or an error message.
     * @author Dmitriy Moroz
     */
    fun purchase(productId: String, completion: (IapPurchaseResult?, String?) -> Unit)
}
