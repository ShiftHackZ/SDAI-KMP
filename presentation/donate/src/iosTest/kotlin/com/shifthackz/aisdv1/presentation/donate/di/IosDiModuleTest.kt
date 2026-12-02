package com.shifthackz.aisdv1.presentation.donate.di

import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import com.shifthackz.aisdv1.presentation.donate.ways.WaysToSupportSection
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("INVALID_CHARACTERS_NATIVE_ERROR")
class IosDiModuleTest {
    @Test
    fun `given iOS donation distribution, tabs and sections are resolved, expected native tips only in Ways to support`() {
        // Given
        val application = koinApplication { modules(donateViewModelModule) }

        // When
        val tabs = application.koin.get<Set<DonateScreenTab>>(donateTabsQualifier)
        val sections =
            application.koin.get<Set<WaysToSupportSection>>(waysToSupportSectionsQualifier)

        // Then
        assertEquals(setOf(DonateScreenTab.DONATION_OPTIONS, DonateScreenTab.SUPPORTERS), tabs)
        assertEquals(setOf(WaysToSupportSection.TIP_JAR), sections)
        application.close()
    }
}
