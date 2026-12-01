package com.shifthackz.aisdv1.presentation.donate.options

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.ViewModelStore
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.mvi.MviComponent
import com.shifthackz.aisdv1.presentation.components.platform.rememberExternalUrlLauncher
import com.shifthackz.aisdv1.presentation.components.theme.global.persistentBottomBarWindowInsets
import com.shifthackz.aisdv1.presentation.donate.DonateBrandIcon
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform.getKoin

/**
 * Owns external catalog state, clipboard/URL effects and subscription cleanup for this tab.
 *
 * @param listState Scroll position retained by the container.
 * @param canReportToolbarScroll Whether this tab currently controls toolbar appearance.
 * @param modifier Bounds applied to this tab and its feedback overlay.
 * @author Dmitriy Moroz
 */
@Composable
internal fun DonationOptionsScreen(
    listState: LazyListState,
    canReportToolbarScroll: Boolean,
    modifier: Modifier = Modifier,
) {
    val viewModel = remember { getKoin().get<DonationOptionsViewModel>() }
    DisposableEffect(viewModel) {
        val store = ViewModelStore()
        store.put("DonationOptions", viewModel)
        onDispose { store.clear() }
    }
    val clipboard = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val launcher = rememberExternalUrlLauncher()
    val copied = Localization.string("donate_address_copied")
    Box(modifier.fillMaxSize()) {
        MviComponent(viewModel = viewModel, processEffect = { effect ->
            when (effect) {
                is DonationOptionsEffect.CopyAddress -> {
                    clipboard.setText(AnnotatedString(effect.address))
                    scope.launch { snackbar.showSnackbar(copied) }
                }

                is DonationOptionsEffect.OpenUrl -> launcher.openUrl(effect.url)
            }
        }) { state, processIntent ->
            DonationOptionsContent(
                state, donationOptionsStrings(),
                listState = listState,
                canReportToolbarScroll = canReportToolbarScroll,
                processIntent = processIntent,
                brandIcon = { DonateBrandIcon() },
            )
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(persistentBottomBarWindowInsets())
        )
    }
}
