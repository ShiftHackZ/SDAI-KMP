package com.shifthackz.aisdv1.presentation.donate.di

import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsViewModel
import com.shifthackz.aisdv1.presentation.donate.supporters.SupportersViewModel
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarViewModel
import com.shifthackz.aisdv1.presentation.donate.ways.WaysToSupportSection
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.module

/**
 * Identifies the distribution-declared tab set independently of any other set binding.
 *
 * @author Dmitriy Moroz
 */
val donateTabsQualifier = named("DonateScreenTabs")

/**
 * Identifies the support mechanisms shown together in the Ways to support tab.
 *
 * @author Dmitriy Moroz
 */
internal val waysToSupportSectionsQualifier = named("WaysToSupportSections")

/**
 * Keeps pager navigation and independently loaded support sections separately configurable.
 *
 * @author Dmitriy Moroz
 */
val donateViewModelModule = module {
    single<Set<DonateScreenTab>>(donateTabsQualifier) { DonateScreenTab.entries.toSet() }
    single<Set<WaysToSupportSection>>(waysToSupportSectionsQualifier) { platformWaysToSupportSections() }
    factory { DonationOptionsViewModel(get(), get(), get(), get()) }
    factory { SupportersViewModel(get(), get(), get()) }
    factory { TipJarViewModel(get(), get(), get(), get(), get()) }
}

/**
 * Selects the sections supported by the current platform and distribution.
 *
 * @author Dmitriy Moroz
 */
internal expect fun Scope.platformWaysToSupportSections(): Set<WaysToSupportSection>
