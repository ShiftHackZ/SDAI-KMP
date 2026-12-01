package com.shifthackz.aisdv1.presentation.donate.options

import androidx.compose.runtime.Composable
import com.shifthackz.aisdv1.core.localization.Localization

/**
 * External support catalog text, independent of purchase and acknowledgement state.
 *
 * @param title Website action label.
 * @param bottomEnding Optional support explanation.
 * @param optionsTitle Support catalog heading.
 * @param networkNotice Receiving-network instruction.
 * @param copyAddress Clipboard action label.
 * @param optionsError Fetch failure message.
 * @param optionsEmpty Empty catalog message.
 * @param cachedNotice Saved-catalog explanation.
 * @param loading Accessible loading announcement.
 * @author Dmitriy Moroz
 */
data class DonationOptionsStrings(
    val title: String, val bottomEnding: String, val optionsTitle: String,
    val networkNotice: String, val copyAddress: String, val optionsError: String,
    val optionsEmpty: String, val cachedNotice: String, val loading: String,
)

/**
 * Reads catalog strings from the active shared localization catalog.
 *
 * @author Dmitriy Moroz
 */
@Composable
internal fun donationOptionsStrings() = DonationOptionsStrings(
    title = Localization.string("settings_item_donate"),
    bottomEnding = Localization.string("donate_bs_ending"),
    optionsTitle = Localization.string("donate_options_title"),
    networkNotice = Localization.string("donate_network_notice"),
    copyAddress = Localization.string("donate_copy_address"),
    optionsError = Localization.string("donate_options_error"),
    optionsEmpty = Localization.string("donate_options_empty"),
    cachedNotice = Localization.string("donate_cached"),
    loading = Localization.string("loading"),
)
