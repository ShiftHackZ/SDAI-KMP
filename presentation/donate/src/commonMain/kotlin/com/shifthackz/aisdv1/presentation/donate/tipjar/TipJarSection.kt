package com.shifthackz.aisdv1.presentation.donate.tipjar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.ViewModelStore
import com.shifthackz.aisdv1.core.mvi.MviComponent
import org.koin.compose.koinInject

/**
 * Retains tip UI state and its transaction subscription until the containing page leaves the route.
 * Native store settlement remains application-owned after this screen is disposed.
 *
 * @param content Receives the current store snapshot and dispatcher for purchase actions.
 * @author Dmitriy Moroz
 */
@Composable
internal fun TipJarSection(
    content: @Composable (TipJarState, (TipJarIntent) -> Unit) -> Unit,
) {
    val viewModel = koinInject<TipJarViewModel>()
    DisposableEffect(viewModel) {
        val store = ViewModelStore()
        store.put("TipJar", viewModel)
        onDispose { store.clear() }
    }
    MviComponent(viewModel = viewModel, content = content)
}
