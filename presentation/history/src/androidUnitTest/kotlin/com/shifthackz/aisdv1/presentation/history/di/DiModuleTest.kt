package com.shifthackz.aisdv1.presentation.history.di

import com.shifthackz.aisdv1.presentation.history.HistoryViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given HistoryViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = historyViewModelModule
        val expectedTypes = setOf(
            HistoryViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
