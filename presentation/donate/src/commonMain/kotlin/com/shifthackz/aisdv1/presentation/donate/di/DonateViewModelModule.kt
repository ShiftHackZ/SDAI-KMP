package com.shifthackz.aisdv1.presentation.donate.di

import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsViewModel
import com.shifthackz.aisdv1.presentation.donate.supporters.SupportersViewModel
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarViewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

/**
 * Identifies the distribution-declared tab set independently of any other set binding.
 *
 * @author Dmitriy Moroz
 */
val donateTabsQualifier = named("DonateScreenTabs")

/**
 * Declares independent tab factories and the distribution-selected tabs.
 *
 * @author Dmitriy Moroz
 */
val donateViewModelModule = module {
    single<Set<DonateScreenTab>>(donateTabsQualifier) { platformDonateScreenTabs }
    factory { DonationOptionsViewModel(get(), get(), get(), get()) }
    factory { SupportersViewModel(get(), get(), get()) }
    factory { TipJarViewModel(get(), get(), get(), get(), get()) }
}

/**
 * Supplies fixed platform tab declarations without a payment-mode flag.
 *
 * @author Dmitriy Moroz
 */
internal expect val platformDonateScreenTabs: Set<DonateScreenTab>
