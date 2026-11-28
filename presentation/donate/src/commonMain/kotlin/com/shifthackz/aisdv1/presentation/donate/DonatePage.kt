package com.shifthackz.aisdv1.presentation.donate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.presentation.components.theme.global.persistentBottomBarWindowInsets
import com.shifthackz.aisdv1.presentation.components.widget.scrollbar.verticalScrollbar
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.LocalToolbarContentInset
import com.shifthackz.aisdv1.presentation.components.widget.toolbar.ToolbarScrollObserver

/**
 * Gives each donation tab full-width scrolling with shared page gutters and safe content insets.
 *
 * @param listState Scroll position retained by the owning tab.
 * @param canReportToolbarScroll Whether this is the selected page driving native toolbar appearance.
 * @param modifier Bounds of this pager page.
 * @param content Lazy rows for this page.
 * @author Dmitriy Moroz
 */
@Composable
internal fun DonatePage(
    listState: LazyListState,
    canReportToolbarScroll: Boolean,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val bottomInset = persistentBottomBarWindowInsets().asPaddingValues().calculateBottomPadding()
    if (canReportToolbarScroll) ToolbarScrollObserver(listState.canScrollBackward)
    LazyColumn(
        modifier = modifier.fillMaxSize()
            .verticalScrollbar(listState, topInset = LocalToolbarContentInset.current),
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = LocalToolbarContentInset.current + 16.dp, bottom = bottomInset + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}
