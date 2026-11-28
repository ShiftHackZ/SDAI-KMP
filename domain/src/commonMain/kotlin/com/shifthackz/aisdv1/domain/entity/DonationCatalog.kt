package com.shifthackz.aisdv1.domain.entity

/**
 * Versioned payment catalog shared with the public website.
 *
 * @param schemaVersion Format metadata supplied by the publisher.
 * @param groups Payment groups in display order, including disabled entries.
 * @author Dmitriy Moroz
 */
data class DonationCatalog(
    val schemaVersion: Int,
    val groups: List<DonationGroup>,
)
