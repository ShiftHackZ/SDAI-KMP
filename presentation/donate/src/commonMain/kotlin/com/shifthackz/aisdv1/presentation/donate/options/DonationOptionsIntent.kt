package com.shifthackz.aisdv1.presentation.donate.options

import com.shifthackz.aisdv1.core.mvi.MviIntent

/**
 * External catalog actions whose destinations are always resolved from trusted application data.
 *
 * @author Dmitriy Moroz
 */
sealed interface DonationOptionsIntent : MviIntent {
    /**
     * Opens the configured project support site.
     *
     * @author Dmitriy Moroz
     */
    data object LaunchDonate : DonationOptionsIntent

    /**
     * Retries catalog resolution without affecting other tabs.
     *
     * @author Dmitriy Moroz
     */
    data object RetryOptions : DonationOptionsIntent

    /**
     * Selects a currently loaded destination.
     *
     * @param id Catalog identifier, never a caller-supplied address or URL.
     * @author Dmitriy Moroz
     */
    data class SelectOption(val id: String) : DonationOptionsIntent
}
