package com.shifthackz.aisdv1.feature.mnn.di

import com.shifthackz.aisdv1.domain.feature.diffusion.NativeInferenceEngine
import com.shifthackz.aisdv1.domain.gateway.MnnArchiveExtractor
import com.shifthackz.aisdv1.domain.gateway.MnnBundleFileSystem
import com.shifthackz.aisdv1.feature.mnn.MnnAppleBridge
import com.shifthackz.aisdv1.feature.mnn.MnnCacheCleaner
import com.shifthackz.aisdv1.feature.mnn.MnnCacheOwner
import com.shifthackz.aisdv1.feature.mnn.MnnModelLeaseOwner
import com.shifthackz.aisdv1.feature.mnn.MnnRuntime
import com.shifthackz.aisdv1.feature.mnn.MnnUpscalerNativeBridge
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.dsl.koinApplication

class DiModuleTest {
    @Test
    fun `given MnnModule android in the inference graph, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = mnnModule
        val expectedTypes = setOf(
            MnnCacheCleaner::class,
            MnnCacheOwner::class,
            MnnModelLeaseOwner::class,
            MnnRuntime::class,
            MnnUpscalerNativeBridge::class,
            NativeInferenceEngine::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given MnnModule android in the host graph, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = mnnHostRuntimeModule

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue(types.isEmpty())
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given explicit MNN host collaborators, Koin installs the host bindings, expected instances resolve through their interfaces`() {
        // Given
        val graph = koinApplication()
        val runtime = mockk<MnnAppleBridge>()
        val fileSystem = mockk<MnnBundleFileSystem>()
        val extractor = mockk<MnnArchiveExtractor>()

        try {
            // When
            installMnnHost(graph.koin, runtime, fileSystem, extractor)

            // Then
            assertSame(runtime, graph.koin.get<MnnAppleBridge>())
            assertSame(fileSystem, graph.koin.get<MnnBundleFileSystem>())
            assertSame(extractor, graph.koin.get<MnnArchiveExtractor>())
            assertNull(graph.koin.getOrNull(runtime::class))
            assertNull(graph.koin.getOrNull(fileSystem::class))
            assertNull(graph.koin.getOrNull(extractor::class))
        } finally {
            graph.close()
        }
    }
}
