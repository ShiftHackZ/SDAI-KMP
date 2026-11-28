package com.shifthackz.aisdv1.domain.entity

/**
 * Payment choices grouped by the network the sender must select.
 *
 * @param id Stable group identifier.
 * @param title Published group heading.
 * @param network Explicit receiving network; empty for non-crypto methods.
 * @param isEnabled Whether this group is currently available.
 * @param options Ordered choices within this group.
 * @author Dmitriy Moroz
 */
data class DonationGroup(
    val id: String,
    val title: String,
    val network: String,
    val isEnabled: Boolean,
    val options: List<DonationOption>,
)
