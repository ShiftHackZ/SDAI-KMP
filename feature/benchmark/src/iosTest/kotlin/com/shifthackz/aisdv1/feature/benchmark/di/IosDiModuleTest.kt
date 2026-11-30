package com.shifthackz.aisdv1.feature.benchmark.di

import com.shifthackz.aisdv1.domain.gateway.BenchmarkDeviceProbe
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given BenchmarkModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = platformBenchmarkModule()
        val expectedTypes = setOf(
            BenchmarkDeviceProbe::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
