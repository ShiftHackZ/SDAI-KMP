package com.shifthackz.aisdv1.presentation.donate.ways

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.widget.action.PrimaryButton
import com.shifthackz.aisdv1.presentation.components.widget.catalog.CatalogStatusCard
import com.shifthackz.aisdv1.presentation.components.widget.feedback.FeedbackCard
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsIntent
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsState
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarIntent
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarState
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarThanksCard

/**
 * Combines catalog and payment problems into one retry row ahead of the available choices.
 *
 * @param tips Store snapshot when the distribution offers tips.
 * @param options Backend snapshot when the distribution offers external options.
 * @param onTipIntent Retries an unavailable store catalog or dismisses a pending payment notice.
 * @param onOptionsIntent Refreshes external choices or opens the fallback donation website.
 * @author Dmitriy Moroz
 */
internal fun LazyListScope.waysToSupportFeedback(
    tips: TipJarState?,
    options: DonationOptionsState?,
    onTipIntent: (TipJarIntent) -> Unit,
    onOptionsIntent: (DonationOptionsIntent) -> Unit,
) {
    val hasTipError = tips?.hasError == true
    val hasNoTips = tips != null && !tips.isLoading && tips.products.isEmpty()
    val shouldRetryTips = hasTipError || hasNoTips
    val hasOptionsError = options?.hasOptionsError == true
    val isUsingCachedOptions = options?.isUsingCachedOptions == true
    val shouldRetryOptions = hasOptionsError || isUsingCachedOptions

    if (shouldRetryTips || shouldRetryOptions) {
        item("support-status") {
            val message = listOfNotNull(
                when {
                    hasOptionsError -> Localization.string("donate_options_error")
                    hasTipError -> Localization.string("donate_tip_error")
                    hasNoTips -> Localization.string("donate_tip_unavailable")
                    else -> null
                },
                Localization.string("donate_cached").takeIf { isUsingCachedOptions },
                Localization.string("donate_tip_thanks").takeIf { tips?.hasCompletedTip == true },
            ).joinToString("\n")
            Column(
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CatalogStatusCard(
                    title = Localization.string("donate_options_title"),
                    message = message,
                    hasFailed = hasTipError || shouldRetryOptions,
                    isRefreshing = tips?.isLoading == true || options?.isLoadingOptions == true,
                    onRetry = {
                        if (shouldRetryTips) onTipIntent(TipJarIntent.Retry)
                        if (shouldRetryOptions) onOptionsIntent(DonationOptionsIntent.RetryOptions)
                    },
                )
                if (hasOptionsError) {
                    PrimaryButton(
                        onClick = { onOptionsIntent(DonationOptionsIntent.LaunchDonate) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(Localization.string("settings_item_donate")) }
                }
            }
        }
    } else if (tips?.hasCompletedTip == true) {
        item("support-thanks") { TipJarThanksCard(Localization.string("donate_tip_thanks")) }
    }
    if (tips?.hasPendingNotice == true) {
        item("support-pending") {
            FeedbackCard(
                title = Localization.string("donate_options_title"),
                message = Localization.string("donate_tip_pending"),
                icon = Icons.Outlined.Schedule,
                actionLabel = Localization.string("action_close"),
                onAction = { onTipIntent(TipJarIntent.DismissNotice) },
            )
        }
    }
    if (!shouldRetryTips && !shouldRetryOptions && tips?.products.isNullOrEmpty() && options?.donationGroups.isNullOrEmpty()) {
        item("support-empty") { Text(Localization.string("donate_options_empty")) }
    }
}
