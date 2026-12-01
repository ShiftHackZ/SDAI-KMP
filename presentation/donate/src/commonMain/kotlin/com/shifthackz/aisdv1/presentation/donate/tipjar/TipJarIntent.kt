package com.shifthackz.aisdv1.presentation.donate.tipjar

import com.shifthackz.aisdv1.core.mvi.MviIntent

/**
 * Requests product retry or an explicit voluntary payment.
 *
 * @author Dmitriy Moroz
 */
sealed interface TipJarIntent : MviIntent {
    /**
     * Reloads available store products.
     *
     * @author Dmitriy Moroz
     */
    data object Retry : TipJarIntent

    /**
     * Dismisses request-submission feedback without changing any store transaction.
     *
     * @author Dmitriy Moroz
     */
    data object DismissNotice : TipJarIntent

    /**
     * Purchases an available product.
     *
     * @param productId Identifier from the displayed store metadata.
     * @author Dmitriy Moroz
     */
    data class Purchase(val productId: String) : TipJarIntent
}
