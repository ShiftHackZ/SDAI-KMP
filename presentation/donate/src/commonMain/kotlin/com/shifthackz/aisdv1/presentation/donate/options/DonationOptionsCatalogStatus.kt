package com.shifthackz.aisdv1.presentation.donate.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.presentation.components.widget.catalog.CatalogStatusCard
import com.shifthackz.aisdv1.presentation.components.widget.action.PrimaryButton

/**
 * Keeps catalog feedback visible during retry using the model-download screen's outlined action and sizing.
 *
 * @param state Catalog resolution state, including a retry that retains saved destinations.
 * @param strings Localized feedback and action labels.
 * @param processIntent Requests catalog retry or opens the website after an uncached failure.
 * @param modifier Bounds of the feedback row.
 * @author Dmitriy Moroz
 */
@Composable
internal fun DonationOptionsCatalogStatus(
    state: DonationOptionsState,
    strings: DonationOptionsStrings,
    processIntent: (DonationOptionsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CatalogStatusCard(
            title = strings.optionsTitle,
            message = if (state.hasOptionsError) strings.optionsError else strings.cachedNotice,
            hasFailed = true,
            isRefreshing = state.isLoadingOptions,
            onRetry = { processIntent(DonationOptionsIntent.RetryOptions) },
        )
        if (state.hasOptionsError) {
            PrimaryButton(
                onClick = { processIntent(DonationOptionsIntent.LaunchDonate) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(strings.title) }
        }
    }
}
