package com.shifthackz.aisdv1.presentation.donate.ways

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.donate.DonateLoading
import com.shifthackz.aisdv1.presentation.donate.DonateLoadingStyle
import com.shifthackz.aisdv1.presentation.donate.DonatePage
import com.shifthackz.aisdv1.presentation.donate.options.DonationGroupCard
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsIntent
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsState
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarIntent
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarProductCard
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarState

/**
 * Renders a single list with the introduction, shared feedback, store tips, then external options.
 * The loading placeholder is replaced when all applicable sources finish their initial request.
 *
 * @param tips Store catalog and payment state, or null when store tips are unsupported.
 * @param options External catalog state, or null when external options are unsupported.
 * @param listState Scroll position retained by the donation pager.
 * @param canReportToolbarScroll Whether this page drives the toolbar appearance.
 * @param onTipIntent Dispatches purchases, store retries and pending-notice dismissal.
 * @param onOptionsIntent Dispatches external choices, catalog retries and the website fallback.
 * @param modifier Bounds of the shared scrollable page.
 * @author Dmitriy Moroz
 */
@Composable
internal fun WaysToSupportContent(
    tips: TipJarState?,
    options: DonationOptionsState?,
    listState: LazyListState,
    canReportToolbarScroll: Boolean,
    onTipIntent: (TipJarIntent) -> Unit,
    onOptionsIntent: (DonationOptionsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isWaitingForTips =
        tips != null && tips.isLoading && !tips.hasError && tips.products.isEmpty()
    val isWaitingForOptions = options != null && options.isLoadingOptions &&
            !options.hasOptionsError && !options.isUsingCachedOptions && options.donationGroups.isEmpty()
    DonatePage(listState, canReportToolbarScroll, modifier) {
        item("support-introduction") { WaysToSupportIntroduction() }
        if (isWaitingForTips || isWaitingForOptions) {
            item("support-loading") {
                DonateLoading(
                    style = if (tips != null) DonateLoadingStyle.TIP_JAR else DonateLoadingStyle.DONATION_OPTIONS,
                    loadingDescription = Localization.string("loading"),
                )
            }
        } else {
            waysToSupportFeedback(tips, options, onTipIntent, onOptionsIntent)
            if (tips != null) {
                items(tips.products, key = { "tip-${it.productId}" }) { product ->
                    TipJarProductCard(
                        product = product,
                        isEnabled = !tips.isPurchasing && !tips.isLoading,
                        onPurchase = { onTipIntent(TipJarIntent.Purchase(product.productId)) },
                    )
                }
            }
            if (options != null) {
                items(options.donationGroups, key = { "payment-${it.id}" }) { group ->
                    DonationGroupCard(group, onOptionsIntent)
                }
            }
        }
    }
}
