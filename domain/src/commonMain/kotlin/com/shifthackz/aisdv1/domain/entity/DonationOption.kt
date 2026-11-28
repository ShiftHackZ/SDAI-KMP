package com.shifthackz.aisdv1.domain.entity

/**
 * One published crypto address or HTTPS payment destination.
 *
 * @param id Stable choice identifier.
 * @param kind Typed payment operation; unsupported kinds are hidden.
 * @param label Accepted assets or payment provider label.
 * @param address Receiving address for crypto; null for links.
 * @param assets Accepted currencies in display order; empty for provider links.
 * @param url HTTPS destination for links; null for crypto.
 * @author Dmitriy Moroz
 */
data class DonationOption(
    val id: String,
    val kind: DonationOptionKind,
    val label: String,
    val address: String? = null,
    val url: String? = null,
    val assets: List<DonationAsset> = emptyList(),
)
