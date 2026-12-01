package com.shifthackz.aisdv1.presentation.donate.supporters

import com.shifthackz.aisdv1.core.mvi.MviState
import com.shifthackz.aisdv1.domain.entity.Supporter

/**
 * Acknowledgement data independent of payment discovery and purchase progress.
 *
 * @param isLoadingSupporters Whether supporter retrieval is in flight.
 * @param supporters Published acknowledgement records.
 * @author Dmitriy Moroz
 */
data class SupportersState(
    val isLoadingSupporters: Boolean = true,
    val supporters: List<Supporter> = emptyList(),
) : MviState
