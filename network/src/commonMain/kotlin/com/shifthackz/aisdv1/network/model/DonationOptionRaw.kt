package com.shifthackz.aisdv1.network.model

import kotlinx.serialization.Serializable

/**
 * One published crypto address or HTTPS payment destination.
 *
 * @param id Stable choice identifier.
 * @param kind Payment discriminator: crypto or link; unknown kinds are hidden.
 * @param label Accepted assets or payment provider label.
 * @param address Receiving address for crypto; null for links.
 * @param assets Accepted currencies in display order; empty for provider links.
 * @param url HTTPS destination for links; null for crypto.
 * @author Dmitriy Moroz
 */
@Serializable
data class DonationOptionRaw(
    val id: String,
    val kind: String,
    val label: String,
    val address: String? = null,
    val url: String? = null,
    val assets: List<DonationAssetRaw> = emptyList(),
)
