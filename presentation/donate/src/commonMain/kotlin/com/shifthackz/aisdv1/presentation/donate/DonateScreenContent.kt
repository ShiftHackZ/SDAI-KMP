package com.shifthackz.aisdv1.presentation.donate

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.presentation.components.theme.global.persistentTopAppBarWindowInsets
import com.shifthackz.aisdv1.presentation.components.widget.navigation.PlatformTabBar
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.PlatformScaffold
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.PlatformTopAppBar
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.ToolbarBackButton
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.isPlatformToolbarNative
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.platformToolbarTitleStyle
import kotlinx.coroutines.flow.drop

/**
 * Hosts navigation chrome and retained page compositions without observing tab business data.
 *
 * @param tabs Configured pages, displayed in enum declaration order.
 * @param selectedTab Current navigation selection.
 * @param strings Localized toolbar, tab and accessibility labels.
 * @param onSelectTab Receives tab taps and completed pager swipes.
 * @param onNavigateBack Returns to the parent route.
 * @param modifier Layout applied to the scaffold.
 * @param tabContent Independent tab screens using their retained scroll position and active-page flag.
 * @author Dmitriy Moroz
 */
@Composable
fun DonateScreenContent(
    tabs: Set<DonateScreenTab>,
    selectedTab: DonateScreenTab,
    strings: DonateScreenStrings,
    onSelectTab: (DonateScreenTab) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    tabContent: @Composable (DonateScreenTab, LazyListState, Boolean) -> Unit,
) {
    require(tabs.isNotEmpty()) { "Donation tabs must not be empty" }
    val orderedTabs = remember(tabs) { DonateScreenTab.entries.filter { it in tabs } }
    val selectedPage = orderedTabs.indexOf(selectedTab).coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = selectedPage) { orderedTabs.size }
    val currentTab by rememberUpdatedState(selectedTab)
    val selectTab by rememberUpdatedState(onSelectTab)
    LaunchedEffect(selectedPage) { pager.animateScrollToPage(selectedPage) }
    LaunchedEffect(pager, orderedTabs) {
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            orderedTabs.getOrNull(page)?.let { tab -> if (tab != currentTab) selectTab(tab) }
        }
    }
    PlatformScaffold(
        canUnderlapToolbar = true,
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PlatformTopAppBar(
                title = {
                    Text(
                        strings.title,
                        style = platformToolbarTitleStyle(MaterialTheme.typography.headlineMedium)
                    )
                },
                navigationIcon = {
                    ToolbarBackButton(
                        onClick = onNavigateBack, icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = strings.backContentDescription
                    )
                },
                windowInsets = persistentTopAppBarWindowInsets(),
                bottomContentHeight = if (isPlatformToolbarNative) 56.dp else 48.dp,
                bottomContent = {
                    PlatformTabBar(
                        labels = orderedTabs.map {
                            if (it == DonateScreenTab.SUPPORTERS) {
                                strings.supportersTab
                            } else {
                                strings.optionsTitle
                            }
                        },
                        selectedIndex = selectedPage,
                        onSelect = { onSelectTab(orderedTabs[it]) },
                    )
                },
            )
        },
    ) { paddingValues ->
        HorizontalPager(
            state = pager,
            modifier = Modifier.padding(paddingValues).fillMaxSize(),
            key = { orderedTabs[it] },
            beyondViewportPageCount = orderedTabs.size - 1,
        ) { pageIndex ->
            val tab = orderedTabs[pageIndex]
            val listState = rememberLazyListState()
            tabContent(tab, listState, tab == selectedTab)
        }
    }
}
