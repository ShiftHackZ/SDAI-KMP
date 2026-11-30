package com.shifthackz.aisdv1.network.di

import com.shifthackz.aisdv1.network.api.civitai.CivitaiApi
import com.shifthackz.aisdv1.network.api.easydiffusion.EasyDiffusionApi
import com.shifthackz.aisdv1.network.api.sdai.SdaiAppApi
import com.shifthackz.aisdv1.network.connectivity.ConnectivityMonitor
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given CivitaiNetworkModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = civitaiNetworkModule("", "cc.moroz.sdai://oauth/civitai")
        val expectedTypes = setOf(
            CivitaiApi::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given NetworkCoreModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = coreNetworkModule
        val expectedTypes = setOf(
            EasyDiffusionApi::class,
            SdaiAppApi::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given NetworkModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = networkModule
        val expectedTypes = setOf(
            ConnectivityMonitor::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
