package com.shifthackz.aisdv1.presentation.donate

import com.shifthackz.aisdv1.core.mvi.MviIntent

/**
 * Navigation and support-link requests from the donation screen.
 *
 * @author Dmitriy Moroz
 */
sealed interface DonateIntent : MviIntent {

    /**
     * Returns to the previous route.
     *
     * @author Dmitriy Moroz
     */
    data object NavigateBack : DonateIntent

    /**
     * Requests opening the configured external support page.
     *
     * @author Dmitriy Moroz
     */
    data object LaunchDonate : DonateIntent

    /**
     * Retries the payment catalog after a failed request without reloading supporter acknowledgements.
     *
     * @author Dmitriy Moroz
     */
    data object RetryOptions : DonateIntent

    /**
     * Selects one of the two peer pages without changing its retained scroll position.
     *
     * @param isSupporters Whether to select acknowledgements rather than payment choices.
     * @author Dmitriy Moroz
     */
    data class SelectTab(val isSupporters: Boolean) : DonateIntent

    /**
     * Requests one of the current catalog entries; caller-supplied destinations are never opened.
     *
     * @param id Stable payment choice identifier.
     * @author Dmitriy Moroz
     */
    data class SelectOption(val id: String) : DonateIntent
}
