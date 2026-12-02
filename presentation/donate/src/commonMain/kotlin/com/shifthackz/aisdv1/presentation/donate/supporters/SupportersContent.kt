package com.shifthackz.aisdv1.presentation.donate.supporters

import com.shifthackz.aisdv1.presentation.donate.DonateLoading
import com.shifthackz.aisdv1.presentation.donate.DonatePage
import com.shifthackz.aisdv1.presentation.donate.DonateLoadingStyle
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.presentation.components.widget.surface.PlatformSurface
import com.shifthackz.aisdv1.presentation.components.widget.item.SupporterItem

/**
 * Shows supporter acknowledgements independently from payment catalog availability.
 *
 * @param state Loading and data snapshot owned by this tab.
 * @param strings Localized page headings and feedback.
 * @param listState Retained position of this tab.
 * @param canReportToolbarScroll Whether this tab drives toolbar appearance.
 * @param modifier Bounds of this pager page.
 * @author Dmitriy Moroz
 */
@Composable
internal fun SupportersContent(
    state: SupportersState,
    strings: SupportersStrings,
    listState: LazyListState,
    canReportToolbarScroll: Boolean,
    modifier: Modifier = Modifier,
) {
    DonatePage(listState, canReportToolbarScroll, modifier) {
        if (state.isLoadingSupporters) {
            item(key = "supporters-loading") {
                DonateLoading(
                    style = DonateLoadingStyle.SUPPORTERS,
                    loadingDescription = strings.loading
                )
            }
        } else if (state.supporters.isEmpty()) {
            item { Text(strings.supportersEmpty) }
        } else {
            item(key = "supporters-title") {
                Text(
                    strings.thanksTitle,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(state.supporters, key = { "supporter-" + it.id }) { supporter ->
                PlatformSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) { SupporterItem(supporter = supporter) }
            }
        }
    }
}
