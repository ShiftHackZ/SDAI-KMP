package com.shifthackz.aisdv1.domain.entity

/**
 * Payment choices resolved from the publisher or its last saved revision.
 *
 * @param catalog Catalog filtered to supported, enabled payment choices.
 * @param isCached Whether a failed download required the saved revision.
 * @author Dmitriy Moroz
 */
data class DonationContent(val catalog: DonationCatalog, val isCached: Boolean)
