package com.shifthackz.aisdv1.presentation.donate

import androidx.compose.ui.Modifier

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.launch
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.mvi.MviComponent
import org.koin.mp.KoinPlatform.getKoin
import com.shifthackz.aisdv1.core.navigation.router.DonateRouter
import com.shifthackz.aisdv1.presentation.components.platform.rememberExternalUrlLauncher
import org.koin.core.parameter.parametersOf

/**
 * Binds donation content to its remembered ViewModel and opens support links through the platform handler.
 *
 * @param modifier Layout modifiers for the donation screen.
 * @param router Optional back-navigation owner; defaults to the application graph binding.
 *
 * @author Dmitriy Moroz
 */
@Composable
fun DonateScreen(
    modifier: Modifier = Modifier,
    router: DonateRouter? = null,
) {
    val koin = remember { getKoin() }
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMessage = Localization.string("donate_address_copied")
    val urlLauncher = rememberExternalUrlLauncher()
    val donateRouter = remember(koin, router) {
        router ?: koin.get<DonateRouter>()
    }
    val viewModel = remember(koin, donateRouter) {
        koin.get<DonateViewModel> {
            parametersOf(donateRouter)
        }
    }
    MviComponent(
        viewModel = viewModel,
        processEffect = { effect ->
            when (effect) {
                is DonateEffect.CopyAddress -> {
                    clipboard.setText(AnnotatedString(effect.address))
                    scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                }

                is DonateEffect.OpenUrl -> urlLauncher.openUrl(effect.url)
            }
        },
    ) { state, processIntent ->
        val strings = donateScreenStrings()
        DonateScreenContent(
            state = state,
            snackbarHostState = snackbarHostState,
            strings = strings,
            processIntent = processIntent,
            brandIcon = { DonateBrandIcon() },
            modifier = modifier,
        )
    }
}


/**
 * Reads the donation page's headings and support explanation from the active locale.
 *
 * @author Dmitriy Moroz
 */
@Composable
internal fun donateScreenStrings() = DonateScreenStrings(
    title = Localization.string("settings_item_donate"),
    thanksTitle = Localization.string("donate_title_thanks"),
    bottomEnding = Localization.string("donate_bs_ending"),
    supportersTab = Localization.string("donate_supporters_tab"),
    supportersEmpty = Localization.string("donate_supporters_empty"),
    optionsTitle = Localization.string("donate_options_title"),
    networkNotice = Localization.string("donate_network_notice"),
    copyAddress = Localization.string("donate_copy_address"),
    optionsError = Localization.string("donate_options_error"),
    optionsEmpty = Localization.string("donate_options_empty"),
    cachedNotice = Localization.string("donate_cached"),
    loading = Localization.string("loading"),
    backContentDescription = Localization.string("action_back"),
)
