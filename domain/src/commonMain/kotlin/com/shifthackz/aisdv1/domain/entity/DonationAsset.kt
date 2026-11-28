package com.shifthackz.aisdv1.domain.entity

/**
 * One accepted currency with an optional locally bundled vector icon.
 *
 * @param symbol Public asset ticker, displayed even when its icon is unknown to the client.
 * @param icon Stable lowercase icon identifier; unknown identifiers leave the ticker visible.
 * @author Dmitriy Moroz
 */
data class DonationAsset(val symbol: String, val icon: String)
