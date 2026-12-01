package com.shifthackz.aisdv1.presentation.donate.tipjar

import com.shifthackz.aisdv1.core.mvi.MviState
import com.shifthackz.aisdv1.domain.entity.IapProduct

/**
 * Renderable support products and payment feedback, without native store objects.
 *
 * @param products Store-localized support choices.
 * @param isLoading Whether product discovery is in flight.
 * @param isPurchasing Whether a payment sheet/result is in flight.
 * @param hasError Whether discovery or purchase failed.
 * @param hasPendingNotice Whether the last submitted request notice remains undismissed.
 * @param hasCompletedTip Whether a completed transaction can be acknowledged.
 * @author Dmitriy Moroz
 */
data class TipJarState(
    val products: List<IapProduct> = emptyList(),
    val isLoading: Boolean = true,
    val isPurchasing: Boolean = false,
    val hasError: Boolean = false,
    val hasPendingNotice: Boolean = false,
    val hasCompletedTip: Boolean = false,
) : MviState
