package com.shifthackz.aisdv1.presentation.donate.ways

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.shifthackz.aisdv1.presentation.donate.di.waysToSupportSectionsQualifier
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsIntent
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsSection
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsState
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarIntent
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarSection
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarState
import org.koin.compose.koinInject

/**
 * Resolves only the supported catalogs and supplies their snapshots to the shared scrollable page.
 *
 * @param listState Scroll position retained by the donation pager.
 * @param canReportToolbarScroll Whether this page drives the toolbar appearance.
 * @param modifier Layout applied to this page, including its feedback overlay when present.
 * @author Dmitriy Moroz
 */
@Composable
internal fun WaysToSupportScreen(
    listState: LazyListState,
    canReportToolbarScroll: Boolean,
    modifier: Modifier = Modifier,
) {
    val sections = koinInject<Set<WaysToSupportSection>>(waysToSupportSectionsQualifier)
    val page: @Composable (TipJarState?, (TipJarIntent) -> Unit, DonationOptionsState?, (DonationOptionsIntent) -> Unit) -> Unit =
        { tips, onTipIntent, options, onOptionsIntent ->
            WaysToSupportContent(
                tips = tips,
                options = options,
                listState = listState,
                canReportToolbarScroll = canReportToolbarScroll,
                onTipIntent = onTipIntent,
                onOptionsIntent = onOptionsIntent,
                modifier = if (options == null) modifier else Modifier,
            )
        }
    val withTips: @Composable (DonationOptionsState?, (DonationOptionsIntent) -> Unit) -> Unit =
        { options, onOptionsIntent ->
            if (WaysToSupportSection.TIP_JAR in sections) {
                TipJarSection { tips, onTipIntent ->
                    page(
                        tips,
                        onTipIntent,
                        options,
                        onOptionsIntent
                    )
                }
            } else {
                page(null, {}, options, onOptionsIntent)
            }
        }
    if (WaysToSupportSection.BACKEND_OPTIONS in sections) {
        DonationOptionsSection(modifier, content = withTips)
    } else {
        withTips(null, {})
    }
}
