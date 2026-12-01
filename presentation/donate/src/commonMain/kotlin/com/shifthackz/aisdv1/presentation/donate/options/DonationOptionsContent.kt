package com.shifthackz.aisdv1.presentation.donate.options

import com.shifthackz.aisdv1.presentation.donate.DonateLoading
import com.shifthackz.aisdv1.presentation.donate.DonatePage
import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.presentation.components.widget.surface.PlatformSurface

/**
 * Shows the current payment catalog with network instructions and independent retry feedback.
 *
 * @param state Loading and data snapshot owned by this tab.
 * @param strings Localized page headings and feedback.
 * @param listState Retained position of this tab.
 * @param canReportToolbarScroll Whether this tab drives toolbar appearance.
 * @param processIntent Requests payment selection or catalog retry.
 * @param modifier Bounds of this pager page.
 * @param brandIcon Platform illustration accompanying the introduction.
 * @author Dmitriy Moroz
 */
@Composable
internal fun DonationOptionsContent(
    state: DonationOptionsState,
    strings: DonationOptionsStrings,
    listState: LazyListState,
    canReportToolbarScroll: Boolean,
    processIntent: (DonationOptionsIntent) -> Unit,
    modifier: Modifier = Modifier,
    brandIcon: @Composable () -> Unit = {},
) {
    DonatePage(listState, canReportToolbarScroll, modifier) {
        item(key = "introduction") {
            PlatformSurface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        brandIcon()
                        Text(
                            strings.optionsTitle,
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    Text(strings.bottomEnding, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        item(key = "network-notice") {
            Text(
                strings.networkNotice,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val shouldShowStatus = state.hasOptionsError || state.isUsingCachedOptions
        if (shouldShowStatus) {
            item(key = "options-status") {
                DonationOptionsCatalogStatus(state, strings, processIntent)
            }
        }
        if (state.isLoadingOptions && !shouldShowStatus) {
            item(key = "options-loading") {
                DonateLoading(
                    tab = DonateScreenTab.DONATION_OPTIONS,
                    loadingDescription = strings.loading
                )
            }
        } else if (!state.isLoadingOptions && !state.hasOptionsError && state.donationGroups.isEmpty()) {
            item(key = "options-empty") { Text(strings.optionsEmpty) }
        }
        items(state.donationGroups, key = { "payment-" + it.id }) { group ->
            DonationGroupCard(group, strings, processIntent)
        }
    }
}
