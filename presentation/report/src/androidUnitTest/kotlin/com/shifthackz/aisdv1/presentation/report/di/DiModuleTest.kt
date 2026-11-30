package com.shifthackz.aisdv1.presentation.report.di

import com.shifthackz.aisdv1.presentation.report.ReportViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given ReportViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = reportViewModelModule
        val expectedTypes = setOf(
            ReportViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
