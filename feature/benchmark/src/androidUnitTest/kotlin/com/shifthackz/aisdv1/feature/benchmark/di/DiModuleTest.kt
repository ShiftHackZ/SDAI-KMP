package com.shifthackz.aisdv1.feature.benchmark.di

import com.shifthackz.aisdv1.domain.gateway.BenchmarkDeviceProbe
import com.shifthackz.aisdv1.domain.gateway.BenchmarkRepository
import com.shifthackz.aisdv1.domain.gateway.BenchmarkRunner
import com.shifthackz.aisdv1.feature.benchmark.BenchmarkScoreEngine
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given BenchmarkModule android, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = platformBenchmarkModule()
        val expectedTypes = setOf(
            BenchmarkDeviceProbe::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given BenchmarkModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = benchmarkModule
        val expectedTypes = setOf(
            BenchmarkRepository::class,
            BenchmarkRunner::class,
            BenchmarkScoreEngine::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
