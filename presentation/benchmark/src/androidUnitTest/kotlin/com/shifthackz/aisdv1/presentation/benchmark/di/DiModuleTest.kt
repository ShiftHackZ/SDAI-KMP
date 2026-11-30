package com.shifthackz.aisdv1.presentation.benchmark.di

import com.shifthackz.aisdv1.presentation.benchmark.AndroidBenchmarkPlatformActions
import com.shifthackz.aisdv1.presentation.benchmark.BenchmarkPlatformActions
import com.shifthackz.aisdv1.presentation.benchmark.BenchmarkViewModel
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given BenchmarkUiUtilsModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = benchmarkUiUtilsModule
        val expectedTypes =
            setOf(BenchmarkPlatformActions::class, AndroidBenchmarkPlatformActions::class)

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(AndroidBenchmarkPlatformActions::class)

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given BenchmarkCoreModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = benchmarkCoreModule
        val expectedTypes = setOf(
            BenchmarkPlatformActions::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given BenchmarkViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = benchmarkViewModelModule
        val expectedTypes = setOf(
            BenchmarkViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
