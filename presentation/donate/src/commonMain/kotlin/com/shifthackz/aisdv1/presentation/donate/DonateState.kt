package com.shifthackz.aisdv1.presentation.donate

import androidx.compose.runtime.Immutable
import com.shifthackz.aisdv1.core.mvi.MviState
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.Supporter

/**
 * Supporter acknowledgements and loading status for the donation page.
 *
 * @param isSupportersTab Whether the acknowledgements tab is selected instead of payment choices.
 * @param isLoadingSupporters Whether the supporter list is being fetched.
 * @param isLoadingOptions Whether payment choices are being fetched.
 * @param hasOptionsError Whether catalog resolution failed without usable saved content.
 * @param isUsingCachedOptions Whether the displayed payment choices come from Room after a download failure.
 * @param donationGroups Available payment groups from the shared website catalog.
 * @param supporters Supporter records available for acknowledgement rendering.
 *
 * @author Dmitriy Moroz
 */
@Immutable
data class DonateState(
    val isSupportersTab: Boolean = false,
    val isLoadingSupporters: Boolean = true,
    val isLoadingOptions: Boolean = true,
    val hasOptionsError: Boolean = false,
    val isUsingCachedOptions: Boolean = false,
    val donationGroups: List<DonationGroup> = emptyList(),
    val supporters: List<Supporter> = emptyList(),
) : MviState
