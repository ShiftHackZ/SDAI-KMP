package com.shifthackz.aisdv1.presentation.settings.di

import com.shifthackz.aisdv1.presentation.settings.DebugMenuAccessor
import com.shifthackz.aisdv1.presentation.settings.SettingsViewModel
import com.shifthackz.aisdv1.presentation.settings.platform.SettingsPlatformActions
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given SettingsCoreModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = settingsCoreModule
        val expectedTypes = setOf(
            DebugMenuAccessor::class,
            SettingsPlatformActions::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given SettingsViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = settingsViewModelModule
        val expectedTypes = setOf(
            SettingsViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
