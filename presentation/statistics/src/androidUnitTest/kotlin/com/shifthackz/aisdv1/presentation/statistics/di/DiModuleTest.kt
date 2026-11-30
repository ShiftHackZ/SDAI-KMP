package com.shifthackz.aisdv1.presentation.statistics.di

import com.shifthackz.aisdv1.presentation.statistics.networkusage.NetworkUsageViewModel
import com.shifthackz.aisdv1.presentation.statistics.storageusage.StorageUsageViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given StatisticsViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = statisticsViewModelModule
        val expectedTypes = setOf(
            StorageUsageViewModel::class,
            NetworkUsageViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
