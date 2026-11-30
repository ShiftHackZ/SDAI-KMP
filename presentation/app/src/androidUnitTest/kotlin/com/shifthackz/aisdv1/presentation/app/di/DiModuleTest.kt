package com.shifthackz.aisdv1.presentation.app.di

import android.content.Context
import com.shifthackz.aisdv1.core.common.appbuild.ActivityIntentProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.file.FileProviderDescriptor
import com.shifthackz.aisdv1.core.common.links.LinksProvider
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.common.time.TimeProvider
import com.shifthackz.aisdv1.domain.entity.NativeGenerationEngine
import com.shifthackz.aisdv1.domain.entity.NativeGenerationRequest
import com.shifthackz.aisdv1.domain.feature.diffusion.NativeInferenceEngine
import com.shifthackz.aisdv1.domain.feature.sdxl.StableDiffusionCpp
import com.shifthackz.aisdv1.domain.gateway.NativeGenerationGateway
import com.shifthackz.aisdv1.domain.gateway.ProcessExitDiagnosticsGateway
import com.shifthackz.aisdv1.domain.gateway.UpscalerGateway
import com.shifthackz.aisdv1.presentation.app.AiSdAppViewModel
import com.shifthackz.aisdv1.presentation.app.bootstrap.AndroidHostBindings
import com.shifthackz.aisdv1.presentation.app.bootstrap.NativeInferenceEngineFactoryImpl
import com.shifthackz.aisdv1.presentation.app.bootstrap.androidHostBindingsModule
import com.shifthackz.aisdv1.presentation.benchmark.di.benchmarkUiUtilsModule
import com.shifthackz.aisdv1.presentation.components.di.componentsUiUtilsModule
import com.shifthackz.aisdv1.presentation.debug.di.debugUiUtilsModule
import com.shifthackz.aisdv1.presentation.gallery.di.galleryUiUtilsModule
import com.shifthackz.aisdv1.presentation.logger.di.loggerUiUtilsModule
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.children
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given PlatformPresentationModule android, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = platformPresentationModule

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue(types.isEmpty())
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given AppCoreModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = appCoreModule
        val expectedTypes = setOf(
            LinksProvider::class,
            BuildInfoProvider::class,
            DispatchersProvider::class,
            TimeProvider::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given AppViewModelModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = appViewModelModule
        val expectedTypes = setOf(
            AiSdAppViewModel::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given PresentationCoreModule, Koin declares its bindings, expected included contract types`() {
        // Given
        val module = corePresentationModule
        val expectedTypes = setOf(
            AiSdAppViewModel::class,
            LinksProvider::class,
        )

        // When
        val types = module.children().flatMap { it.bindingTypes() }.toSet()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given Android host bindings, Koin declares platform services, expected all nine interface keys`() {
        // Given
        val module = androidHostBindingsModule(mockk<AndroidHostBindings>())

        // When
        val keys = module.bindingTypes()

        // Then
        assertEquals(
            setOf(
                ActivityIntentProvider::class,
                BuildInfoProvider::class,
                DispatchersProvider::class,
                FileProviderDescriptor::class,
                NativeGenerationGateway::class,
                ProcessExitDiagnosticsGateway::class,
                StableDiffusionCpp::class,
                TimeProvider::class,
                UpscalerGateway::class,
            ), keys
        )
    }

    @Test
    fun `given child inference bootstrap, each engine selects its own module, expected context and native engine keys`() {
        // Given
        val factory =
            NativeInferenceEngineFactoryImpl(mockk<Context>(), isDiagnosticsEnabled = false)
        val scenarios = NativeGenerationEngine.entries.map { it to "/models/model" } +
                (NativeGenerationEngine.UPSCALER to "/models/model.mnn")

        // When
        val modules = scenarios.associateWith { (engine, path) ->
            val request = mockk<NativeGenerationRequest> {
                every { this@mockk.engine } returns engine
                every { modelPath } returns path
            }
            factory.modulesFor(request)
        }

        // Then
        modules.forEach { (scenario, modulesForRequest) ->
            val (contextModule, runtimeModule) = modulesForRequest
            assertEquals("Modules for $scenario", 2, modulesForRequest.size)
            assertEquals(setOf(Context::class), contextModule.bindingTypes())
            assertTrue(
                "Native engine missing for $scenario",
                NativeInferenceEngine::class in runtimeModule.bindingTypes()
            )
        }
    }

    @Test
    fun `given Android presentation aggregation, the shell selects platform overrides, expected each owner module included`() {
        // Given
        val expectedModules = listOf(
            benchmarkUiUtilsModule,
            loggerUiUtilsModule,
            galleryUiUtilsModule,
            componentsUiUtilsModule,
            debugUiUtilsModule,
        )

        // When
        val modules = presentationModule.toList()

        // Then
        assertEquals(expectedModules, modules)
    }

    @Test
    fun `given shared Koin bootstrap, the shell loads its application modules, expected presentation wiring included`() {
        // Given
        val presentation = corePresentationModule

        // When
        val modules = commonApplicationModules

        // Then
        assertTrue(presentation in modules)
        assertEquals(modules.size, modules.toSet().size)
    }
}
