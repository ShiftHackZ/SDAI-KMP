package com.shifthackz.aisdv1.core.mvi.diagnostics

import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given UiDiagnosticsModule with default configuration, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = uiDiagnosticsModule(false)
        val expectedTypes = setOf(
            UiDiagnostics::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given UiDiagnosticsModule with enabled configuration, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = uiDiagnosticsModule(true)
        val expectedTypes = setOf(
            UiDiagnostics::class,
            UiDiagnosticTrace::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
