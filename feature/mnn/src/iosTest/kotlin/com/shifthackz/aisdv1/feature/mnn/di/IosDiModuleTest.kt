package com.shifthackz.aisdv1.feature.mnn.di

import com.shifthackz.aisdv1.domain.gateway.UpscalerGateway
import com.shifthackz.aisdv1.feature.mnn.MnnAppleBridge
import com.shifthackz.aisdv1.feature.mnn.MnnRuntime
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given MnnModule ios in the runtime graph Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = mnnModule
        val expectedTypes = setOf(
            MnnAppleBridge::class,
            MnnRuntime::class,
            UpscalerGateway::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }

    @Test
    fun `given MnnModule ios in the host graph Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = mnnHostRuntimeModule
        val expectedTypes = setOf(
            MnnAppleBridge::class,
            MnnRuntime::class,
            UpscalerGateway::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
