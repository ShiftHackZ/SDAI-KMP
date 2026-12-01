package com.shifthackz.aisdv1.presentation.donate.supporters

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import com.shifthackz.aisdv1.core.mvi.MviComponent
import org.koin.mp.KoinPlatform.getKoin

/**
 * Owns acknowledgement loading without resolving payment collaborators.
 *
 * @param listState Scroll position retained by the container.
 * @param canReportToolbarScroll Whether this tab currently controls toolbar appearance.
 * @param modifier Bounds forwarded to the acknowledgement content.
 * @author Dmitriy Moroz
 */
@Composable
internal fun SupportersScreen(
    listState: LazyListState,
    canReportToolbarScroll: Boolean,
    modifier: Modifier = Modifier,
) {
    val viewModel = remember { getKoin().get<SupportersViewModel>() }
    DisposableEffect(viewModel) {
        val store = ViewModelStore()
        store.put("Supporters", viewModel)
        onDispose { store.clear() }
    }
    MviComponent(viewModel = viewModel) { state, _ ->
        SupportersContent(
            state = state,
            strings = supportersStrings(),
            listState = listState,
            canReportToolbarScroll = canReportToolbarScroll,
            modifier = modifier
        )
    }
}
