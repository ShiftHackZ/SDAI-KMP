package com.shifthackz.aisdv1.presentation.donate.supporters

import androidx.compose.runtime.Composable
import com.shifthackz.aisdv1.core.localization.Localization

/**
 * Acknowledgement text independent of any support payment mechanism.
 *
 * @param thanksTitle Heading above acknowledgement cards.
 * @param supportersEmpty Message for a successfully loaded empty list.
 * @param loading Accessible loading announcement.
 * @author Dmitriy Moroz
 */
data class SupportersStrings(
    val thanksTitle: String, val supportersEmpty: String, val loading: String,
)

/**
 * Reads acknowledgement text for the active locale.
 *
 * @author Dmitriy Moroz
 */
@Composable
internal fun supportersStrings() = SupportersStrings(
    thanksTitle = Localization.string("donate_title_thanks"),
    supportersEmpty = Localization.string("donate_supporters_empty"),
    loading = Localization.string("loading"),
)
