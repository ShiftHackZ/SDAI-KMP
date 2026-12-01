package com.shifthackz.aisdv1.domain.entity

/**
 * A verified, completed payment delivered by the application-owned store observer.
 *
 * @param productId Purchased store item.
 * @param transactionId Store identifier used to deduplicate delivery.
 * @author Dmitriy Moroz
 */
data class IapTransaction(val productId: String, val transactionId: String)
