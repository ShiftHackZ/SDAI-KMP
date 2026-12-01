package com.shifthackz.aisdv1.presentation.donate.di

import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsViewModel
import com.shifthackz.aisdv1.presentation.donate.supporters.SupportersViewModel
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.dsl.koinApplication

class DiModuleTest {
    @Test
    fun `given donation tab module, Koin declares bindings, expected independent tab owners and a configured set`() {
        // Given
        val module = donateViewModelModule
        val expectedTypes = setOf(
            Set::class,
            DonationOptionsViewModel::class,
            SupportersViewModel::class,
            TipJarViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertEquals(
            setOf(DonateScreenTab.DONATION_OPTIONS, DonateScreenTab.SUPPORTERS),
            platformDonateScreenTabs
        )
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given Android donation graph without tab collaborators, configured tabs are resolved, expected external options and supporters without creating ViewModels`() {
        // Given
        val application = koinApplication { modules(donateViewModelModule) }

        // When
        val tabs = application.koin.get<Set<DonateScreenTab>>(donateTabsQualifier)

        // Then
        assertEquals(setOf(DonateScreenTab.DONATION_OPTIONS, DonateScreenTab.SUPPORTERS), tabs)
        application.close()
    }

}
