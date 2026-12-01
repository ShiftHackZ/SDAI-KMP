package com.shifthackz.aisdv1.presentation.donate.tipjar

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import com.shifthackz.aisdv1.core.mvi.MviComponent
import org.koin.mp.KoinPlatform.getKoin

/**
 * Retains tip UI state and its transaction subscription until the configured tab leaves the route.
 * Native store settlement remains application-owned after this screen is disposed.
 *
 * @param listState Scroll position retained by the container.
 * @param canReportToolbarScroll Whether this tab currently controls toolbar appearance.
 * @param modifier Bounds forwarded to the tip content.
 * @author Dmitriy Moroz
 */
@Composable
internal fun TipJarScreen(
    listState: LazyListState,
    canReportToolbarScroll: Boolean,
    modifier: Modifier = Modifier,
) {
    val viewModel = remember { getKoin().get<TipJarViewModel>() }
    DisposableEffect(viewModel) {
        val store = ViewModelStore()
        store.put("TipJar", viewModel)
        onDispose { store.clear() }
    }
    MviComponent(viewModel = viewModel) { state, processIntent ->
        TipJarContent(
            state = state,
            strings = tipJarStrings(),
            listState = listState,
            canReportToolbarScroll = canReportToolbarScroll,
            processIntent = processIntent,
            modifier = modifier
        )
    }
}
