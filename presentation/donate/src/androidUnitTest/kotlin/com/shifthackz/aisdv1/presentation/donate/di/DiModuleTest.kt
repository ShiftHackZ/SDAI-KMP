package com.shifthackz.aisdv1.presentation.donate.di

import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsViewModel
import com.shifthackz.aisdv1.presentation.donate.supporters.SupportersViewModel
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarViewModel
import com.shifthackz.aisdv1.presentation.donate.ways.WaysToSupportSection
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.dsl.koinApplication
import org.koin.dsl.module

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
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given Android donation graph without tab collaborators, configured tabs are resolved, expected Ways to support and supporters without creating ViewModels`() {
        // Given
        val application = koinApplication { modules(donateViewModelModule) }

        // When
        val tabs = application.koin.get<Set<DonateScreenTab>>(donateTabsQualifier)

        // Then
        assertEquals(setOf(DonateScreenTab.DONATION_OPTIONS, DonateScreenTab.SUPPORTERS), tabs)
        application.close()
    }

    @Test
    fun `given Android support sections, each build flavor is resolved, expected native tips only for Play and backend options for all`() {
        // Given
        val expected = mapOf(
            BuildType.PLAY to setOf(
                WaysToSupportSection.TIP_JAR,
                WaysToSupportSection.BACKEND_OPTIONS
            ),
            BuildType.FULL to setOf(WaysToSupportSection.BACKEND_OPTIONS),
            BuildType.FOSS to setOf(WaysToSupportSection.BACKEND_OPTIONS),
        )

        for ((buildType, sections) in expected) {
            val application = koinApplication {
                modules(donateViewModelModule, module {
                    single<BuildInfoProvider> {
                        object : BuildInfoProvider by BuildInfoProvider.stub {
                            override val type = buildType
                        }
                    }
                })
            }

            // When
            val actual =
                application.koin.get<Set<WaysToSupportSection>>(waysToSupportSectionsQualifier)

            // Then
            assertEquals(buildType.name, sections, actual)
            application.close()
        }
    }
}
