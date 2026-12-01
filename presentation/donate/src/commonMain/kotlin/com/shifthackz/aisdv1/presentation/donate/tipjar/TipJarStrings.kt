package com.shifthackz.aisdv1.presentation.donate.tipjar

import androidx.compose.runtime.Composable
import com.shifthackz.aisdv1.core.localization.Localization

/**
 * Localized payment feedback, separate from store-localized product metadata.
 *
 * @param title Shared support heading for error and empty-state cards.
 * @param explanation Explains optional support without feature unlocks.
 * @param unavailable Empty-catalog explanation.
 * @param error Discovery or purchase failure explanation.
 * @param pending One-time request-submission feedback.
 * @param dismiss Closes the submitted-request notice.
 * @param thanks Verified completion acknowledgement.
 * @param loading Accessible product-loading description.
 * @author Dmitriy Moroz
 */
internal data class TipJarStrings(
    val title: String,
    val explanation: String,
    val unavailable: String,
    val error: String,
    val pending: String,
    val dismiss: String,
    val thanks: String,
    val loading: String,
)

/**
 * Reads payment feedback from the active generated localization catalog.
 *
 * @author Dmitriy Moroz
 */
@Composable
internal fun tipJarStrings() = TipJarStrings(
    title = Localization.string("donate_options_title"),
    explanation = Localization.string("donate_tip_explanation"),
    unavailable = Localization.string("donate_tip_unavailable"),
    error = Localization.string("donate_tip_error"),
    pending = Localization.string("donate_tip_pending"),
    dismiss = Localization.string("action_close"),
    thanks = Localization.string("donate_tip_thanks"),
    loading = Localization.string("loading"),
)
