package com.shifthackz.aisdv1.presentation.donate.options

import com.shifthackz.aisdv1.core.mvi.MviState
import com.shifthackz.aisdv1.domain.entity.DonationGroup

/**
 * External support catalog and its independent retry feedback.
 *
 * @param isLoadingOptions Whether catalog resolution is in flight.
 * @param hasOptionsError Whether resolution failed without saved destinations.
 * @param isUsingCachedOptions Whether saved destinations are displayed after a download failure.
 * @param donationGroups Current network/provider groups.
 * @author Dmitriy Moroz
 */
data class DonationOptionsState(
    val isLoadingOptions: Boolean = true,
    val hasOptionsError: Boolean = false,
    val isUsingCachedOptions: Boolean = false,
    val donationGroups: List<DonationGroup> = emptyList(),
) : MviState
