package com.shifthackz.aisdv1.domain.entity

/**
 * Store purchase outcome. Completion means the verified transaction has been finished.
 *
 * @param status Payment outcome, without conflating deferred approval with failure.
 * @param productId Requested store item.
 * @param transactionId Unique transaction identifier, populated only for completed payments.
 * @author Dmitriy Moroz
 */
data class IapPurchaseResult(
    val status: IapPurchaseStatus,
    val productId: String,
    val transactionId: String = "",
)
