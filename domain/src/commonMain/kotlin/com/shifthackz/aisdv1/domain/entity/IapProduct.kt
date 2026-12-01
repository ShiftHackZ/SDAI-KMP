package com.shifthackz.aisdv1.domain.entity

/**
 * A purchasable store item with metadata and a price already formatted by the store.
 *
 * @param productId Store identifier used to initiate a purchase.
 * @param title Localized store display name.
 * @param description Localized explanation supplied by the store.
 * @param formattedPrice Store-localized amount including currency.
 * @author Dmitriy Moroz
 */
data class IapProduct(
    val productId: String,
    val title: String,
    val description: String,
    val formattedPrice: String,
)
