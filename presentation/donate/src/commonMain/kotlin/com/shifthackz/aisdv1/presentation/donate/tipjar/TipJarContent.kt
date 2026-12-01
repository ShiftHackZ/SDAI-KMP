package com.shifthackz.aisdv1.presentation.donate.tipjar

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.shifthackz.aisdv1.presentation.components.widget.catalog.CatalogStatusCard
import com.shifthackz.aisdv1.presentation.components.widget.feedback.FeedbackCard
import com.shifthackz.aisdv1.presentation.donate.DonateLoading
import com.shifthackz.aisdv1.presentation.donate.DonatePage
import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab

/**
 * Displays voluntary store support choices with no external payment fallback.
 *
 * @param state Loaded products and payment feedback.
 * @param strings Localized support explanation and actions.
 * @param listState First-tab scroll position owned by the donation pager.
 * @param canReportToolbarScroll Whether this page controls the toolbar scroll appearance.
 * @param processIntent Receives explicit product selections and retry requests.
 * @param modifier Layout applied to the full scrolling page.
 * @author Dmitriy Moroz
 */
@Composable
internal fun TipJarContent(
    state: TipJarState,
    strings: TipJarStrings,
    listState: LazyListState,
    canReportToolbarScroll: Boolean,
    processIntent: (TipJarIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    DonatePage(listState, canReportToolbarScroll, modifier) {
        item("explanation") { Text(strings.explanation) }
        val shouldShowStatus = state.hasError || (!state.isLoading && state.products.isEmpty())
        if (shouldShowStatus) {
            item("status") {
                CatalogStatusCard(
                    title = strings.title,
                    message = if (state.hasError) strings.error else strings.unavailable,
                    hasFailed = state.hasError,
                    isRefreshing = state.isLoading,
                    onRetry = { processIntent(TipJarIntent.Retry) },
                )
            }
        }
        if (state.isLoading && state.products.isEmpty() && !state.hasError) {
            item("loading") {
                DonateLoading(
                    tab = DonateScreenTab.TIP_JAR,
                    loadingDescription = strings.loading,
                )
            }
        }
        if (state.hasPendingNotice) item("pending") {
            FeedbackCard(
                title = strings.title,
                message = strings.pending,
                icon = Icons.Outlined.Schedule,
                actionLabel = strings.dismiss,
                onAction = { processIntent(TipJarIntent.DismissNotice) },
            )
        }
        if (state.hasCompletedTip) item("thanks") { TipJarThanksCard(strings.thanks) }
        items(state.products, key = { it.productId }) { product ->
            TipJarProductCard(
                product = product,
                isEnabled = !state.isPurchasing && !state.isLoading,
                onPurchase = { processIntent(TipJarIntent.Purchase(product.productId)) },
            )
        }
    }
}
