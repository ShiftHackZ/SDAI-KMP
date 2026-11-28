package com.shifthackz.aisdv1.network.model

import kotlinx.serialization.Serializable

/**
 * Versioned payment catalog shared with the public website.
 *
 * @param schemaVersion Format metadata supplied by the publisher.
 * @param groups Payment groups in display order, including disabled entries.
 * @author Dmitriy Moroz
 */
@Serializable
data class DonationCatalogRaw(
    val schemaVersion: Int,
    val groups: List<DonationGroupRaw>,
)
