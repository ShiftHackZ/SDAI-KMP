package com.shifthackz.aisdv1.presentation.debug.di

import com.shifthackz.aisdv1.presentation.debug.AndroidDebugMenuPlatformActions
import com.shifthackz.aisdv1.presentation.debug.DebugMenuPlatformActions
import com.shifthackz.aisdv1.presentation.debug.DebugMenuViewModel
import com.shifthackz.aisdv1.presentation.debug.UiDiagnosticReportActions
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given DebugUiUtilsModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = debugUiUtilsModule
        val expectedTypes = setOf(
            UiDiagnosticReportActions::class,
            DebugMenuPlatformActions::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            AndroidDebugMenuPlatformActions::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given DebugCoreModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = debugCoreModule
        val expectedTypes = setOf(
            UiDiagnosticReportActions::class,
            DebugMenuPlatformActions::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given DebugViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = debugViewModelModule
        val expectedTypes = setOf(
            DebugMenuViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
