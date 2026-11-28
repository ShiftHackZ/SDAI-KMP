@file:OptIn(ExperimentalMaterial3Api::class)

package com.shifthackz.aisdv1.presentation.donate

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.presentation.components.theme.global.persistentBottomBarWindowInsets
import com.shifthackz.aisdv1.presentation.components.theme.global.persistentTopAppBarWindowInsets
import com.shifthackz.aisdv1.presentation.components.widget.navigation.PlatformTabBar
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.PlatformScaffold
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.PlatformTopAppBar
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.ToolbarBackButton
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.isPlatformToolbarNative
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.platformToolbarTitleStyle
import kotlinx.coroutines.flow.drop

/**
 * Presents network-specific payment choices and independently loaded supporter acknowledgements.
 *
 * @param state Current payment and supporter loading results.
 * @param strings Localized explanation and action labels.
 * @param processIntent Sends payment selection, retry and navigation requests to the state holder.
 * @param modifier Layout modifiers for the page scaffold.
 * @param listState Retained page scroll position.
 * @param snackbarHostState Clipboard confirmation messages owned by the screen host.
 * @param supportersListState Retained acknowledgement-list position independent of payment choices.
 * @param brandIcon Platform branding displayed beside the support introduction.
 * @author Dmitriy Moroz
 */
@Composable
fun DonateScreenContent(
    state: DonateState,
    strings: DonateScreenStrings,
    processIntent: (DonateIntent) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    supportersListState: LazyListState = rememberLazyListState(),
    brandIcon: @Composable () -> Unit = {},
) {
    val selectedPage = if (state.isSupportersTab) 1 else 0
    val pager = rememberPagerState(initialPage = selectedPage) { 2 }
    val isSupportersSelected by rememberUpdatedState(state.isSupportersTab)
    LaunchedEffect(selectedPage) { pager.animateScrollToPage(selectedPage) }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            if ((page == 1) != isSupportersSelected) processIntent(DonateIntent.SelectTab(page == 1))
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
                        onClick = { processIntent(DonateIntent.NavigateBack) },
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = strings.backContentDescription,
                    )
                },
                windowInsets = persistentTopAppBarWindowInsets(),
                bottomContentHeight = if (isPlatformToolbarNative) 56.dp else 48.dp,
                bottomContent = {
                    PlatformTabBar(
                        labels = listOf(strings.optionsTitle, strings.supportersTab),
                        selectedIndex = selectedPage,
                        onSelect = { processIntent(DonateIntent.SelectTab(it == 1)) },
                    )
                },
            )
        },
    ) { paddingValues ->
        Box(Modifier.padding(paddingValues).fillMaxSize()) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                key = { it },
            ) { pageIndex ->
                if (pageIndex == 0) {
                    DonatePaymentPage(
                        state = state, strings = strings, listState = listState,
                        canReportToolbarScroll = !state.isSupportersTab,
                        processIntent = processIntent, brandIcon = brandIcon,
                    )
                } else {
                    DonateSupportersPage(
                        state = state, strings = strings, listState = supportersListState,
                        canReportToolbarScroll = state.isSupportersTab,
                    )
                }
            }
            SnackbarHost(
                snackbarHostState,
                Modifier.align(Alignment.BottomCenter)
                    .windowInsetsPadding(persistentBottomBarWindowInsets()),
            )
        }
    }
}
