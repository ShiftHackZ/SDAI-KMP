package com.shifthackz.aisdv1.presentation.donate

import androidx.compose.runtime.Composable
import com.shifthackz.aisdv1.core.localization.Localization

/**
 * Navigation labels owned by the tab container, independent of tab business content.
 *
 * @param title Toolbar heading.
 * @param optionsTitle Shared label for the configured support mechanism.
 * @param supportersTab Acknowledgements tab label.
 * @param backContentDescription Accessible back-navigation label.
 * @author Dmitriy Moroz
 */
data class DonateScreenStrings(
    val title: String,
    val optionsTitle: String,
    val supportersTab: String,
    val backContentDescription: String,
)

/**
 * Reads only navigation labels for the active application locale.
 *
 * @author Dmitriy Moroz
 */
@Composable
internal fun donateScreenStrings() = DonateScreenStrings(
    title = Localization.string("settings_item_donate"),
    optionsTitle = Localization.string("donate_options_title"),
    supportersTab = Localization.string("donate_supporters_tab"),
    backContentDescription = Localization.string("action_back"),
)
