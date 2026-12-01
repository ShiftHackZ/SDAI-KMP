package com.shifthackz.aisdv1.presentation.donate.di

import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("INVALID_CHARACTERS_NATIVE_ERROR")
class IosDiModuleTest {
    @Test
    fun `given iOS donation distribution, tab declarations are read, expected only native tips and supporters`() {
        // Given
        val expected = setOf(DonateScreenTab.TIP_JAR, DonateScreenTab.SUPPORTERS)
        val application = koinApplication { modules(donateViewModelModule) }

        // When
        val tabs = application.koin.get<Set<DonateScreenTab>>(donateTabsQualifier)

        // Then
        assertEquals(expected, tabs)
        application.close()
    }
}
