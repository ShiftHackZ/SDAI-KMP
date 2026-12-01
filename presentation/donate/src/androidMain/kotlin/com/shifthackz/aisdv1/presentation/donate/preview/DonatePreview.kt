package com.shifthackz.aisdv1.presentation.donate.preview

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.shifthackz.aisdv1.presentation.components.theme.global.AiSdAppTheme
import com.shifthackz.aisdv1.presentation.components.theme.global.AiSdAppThemeState
import com.shifthackz.aisdv1.presentation.donate.DonateBrandIcon
import com.shifthackz.aisdv1.presentation.donate.DonateScreenContent
import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import com.shifthackz.aisdv1.presentation.donate.donateScreenStrings
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsContent
import com.shifthackz.aisdv1.presentation.donate.options.donationOptionsStrings
import com.shifthackz.aisdv1.presentation.donate.supporters.SupportersContent
import com.shifthackz.aisdv1.presentation.donate.supporters.supportersStrings
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarContent
import com.shifthackz.aisdv1.presentation.donate.tipjar.tipJarStrings

/**
 * Renders independent tab snapshots without constructing any ViewModel or graph.
 *
 * @param scenario Initial tab, owned snapshots and scroll position.
 * @author Dmitriy Moroz
 */
@Composable
internal fun DonatePreview(scenario: DonatePreviewCase) {
    AiSdAppTheme(
        state = AiSdAppThemeState(
            shouldUseSystemDarkTheme = false,
            isDarkTheme = isSystemInDarkTheme(),
            shouldUseSystemColorPalette = false
        ),
        applySystemBars = false,
    ) {
        DonateScreenContent(
            tabs = scenario.tabs,
            selectedTab = scenario.tab,
            strings = donateScreenStrings(),
            onSelectTab = {},
            onNavigateBack = {},
            modifier = Modifier.fillMaxSize(),
        ) { tab, listState, canReportScroll ->
            LaunchedEffect(scenario, tab) {
                if (tab == scenario.tab && scenario.firstVisibleItem > 0) listState.scrollToItem(
                    scenario.firstVisibleItem
                )
            }
            when (tab) {
                DonateScreenTab.DONATION_OPTIONS -> DonationOptionsContent(
                    scenario.options,
                    donationOptionsStrings(),
                    listState,
                    canReportScroll,
                    {},
                    brandIcon = { DonateBrandIcon() })

                DonateScreenTab.SUPPORTERS -> SupportersContent(
                    scenario.supporters,
                    supportersStrings(),
                    listState,
                    canReportScroll
                )

                DonateScreenTab.TIP_JAR -> TipJarContent(
                    scenario.tips,
                    tipJarStrings(),
                    listState,
                    canReportScroll,
                    {},
                )
            }
        }
    }
}
