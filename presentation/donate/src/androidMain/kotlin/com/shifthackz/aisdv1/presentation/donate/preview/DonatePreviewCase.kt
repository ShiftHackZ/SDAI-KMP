package com.shifthackz.aisdv1.presentation.donate.preview

import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsState
import com.shifthackz.aisdv1.presentation.donate.supporters.SupportersState
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarState
import com.shifthackz.aisdv1.presentation.donate.ways.WaysToSupportSection

/**
 * Preview-only independent tab snapshots and container selection, without application state ownership.
 *
 * @param name Named picker scenario.
 * @param tab Initially selected page.
 * @param options External catalog snapshot supplied only to its content.
 * @param supporters Acknowledgement snapshot supplied only to its content.
 * @param firstVisibleItem Initial selected-page lazy-list position.
 * @param sections Support mechanisms rendered in the first page.
 * @param tips Store snapshot supplied only to the tip content.
 * @author Dmitriy Moroz
 */
internal data class DonatePreviewCase(
    val name: String,
    val tab: DonateScreenTab = DonateScreenTab.DONATION_OPTIONS,
    val options: DonationOptionsState = DonationOptionsState(isLoadingOptions = false),
    val supporters: SupportersState = SupportersState(isLoadingSupporters = false),
    val firstVisibleItem: Int = 0,
    val sections: Set<WaysToSupportSection> = setOf(WaysToSupportSection.BACKEND_OPTIONS),
    val tips: TipJarState = TipJarState(),
)
