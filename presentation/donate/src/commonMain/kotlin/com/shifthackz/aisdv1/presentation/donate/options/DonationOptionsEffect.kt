package com.shifthackz.aisdv1.presentation.donate.options

import com.shifthackz.aisdv1.core.mvi.MviEffect

/**
 * Platform actions consumed only by the external options screen.
 *
 * @author Dmitriy Moroz
 */
sealed interface DonationOptionsEffect : MviEffect {
    /**
     * Opens a catalog or configured support destination.
     *
     * @param url Absolute URL resolved from application-owned data.
     * @author Dmitriy Moroz
     */
    data class OpenUrl(val url: String) : DonationOptionsEffect

    /**
     * Copies a currently published receiving address.
     *
     * @param address Exact, case-sensitive catalog address.
     * @author Dmitriy Moroz
     */
    data class CopyAddress(val address: String) : DonationOptionsEffect
}
