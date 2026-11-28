package com.shifthackz.aisdv1.storage.db.persistent.entity

/**
 * Complete Room revision read or replaced within one database transaction.
 *
 * @param catalog Publication marker and format version.
 * @param groups Ordered group rows, including empty and disabled groups.
 * @param options Destination rows ordered within each group.
 * @param assets Currency rows ordered within each destination.
 * @author Dmitriy Moroz
 */
data class DonationCatalogSnapshot(
    val catalog: DonationCatalogEntity,
    val groups: List<DonationGroupEntity>,
    val options: List<DonationOptionEntity>,
    val assets: List<DonationAssetEntity>,
)
