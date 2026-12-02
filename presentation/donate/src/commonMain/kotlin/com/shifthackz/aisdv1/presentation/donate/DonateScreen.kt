package com.shifthackz.aisdv1.presentation.donate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.shifthackz.aisdv1.core.navigation.router.DonateRouter
import com.shifthackz.aisdv1.presentation.donate.supporters.SupportersScreen
import com.shifthackz.aisdv1.presentation.donate.ways.WaysToSupportScreen

/**
 * Contains only route navigation and the configured independent support tabs.
 *
 * @param tabs Pages declared by the caller. The support page selects its own sections.
 * @param router Caller-owned back navigation.
 * @param modifier Bounds applied to the donation container.
 * @author Dmitriy Moroz
 */
@Composable
fun DonateScreen(
    tabs: Set<DonateScreenTab>,
    router: DonateRouter,
    modifier: Modifier = Modifier,
) {
    require(tabs.isNotEmpty()) { "Donation tabs must not be empty" }
    var selectedName by rememberSaveable(tabs) { mutableStateOf(DonateScreenTab.entries.first { it in tabs }.name) }
    val selectedTab = DonateScreenTab.entries.firstOrNull { it.name == selectedName && it in tabs }
        ?: DonateScreenTab.entries.first { it in tabs }
    DonateScreenContent(
        tabs = tabs,
        selectedTab = selectedTab,
        strings = donateScreenStrings(),
        onSelectTab = { selectedName = it.name },
        onNavigateBack = router::navigateBack,
        modifier = modifier,
    ) { tab, listState, canReportScroll ->
        when (tab) {
            DonateScreenTab.DONATION_OPTIONS -> WaysToSupportScreen(listState, canReportScroll)
            DonateScreenTab.SUPPORTERS -> SupportersScreen(listState, canReportScroll)
        }
    }
}
