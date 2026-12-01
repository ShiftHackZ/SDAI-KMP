package com.shifthackz.aisdv1.presentation.donate.di

import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab

/**
 * Tabs available in this distribution, without resolving unconfigured tab factories.
 *
 * @author Dmitriy Moroz
 */
internal actual val platformDonateScreenTabs: Set<DonateScreenTab> = setOf(
    DonateScreenTab.DONATION_OPTIONS, DonateScreenTab.SUPPORTERS,
)
