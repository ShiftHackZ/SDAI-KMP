package com.shifthackz.aisdv1.domain.di

import com.shifthackz.aisdv1.domain.gateway.LocalGenerationBenchmarkGate
import com.shifthackz.aisdv1.domain.interactor.settings.SetupConnectionInterActor
import com.shifthackz.aisdv1.domain.interactor.settings.SetupConnectionInterActorImpl
import com.shifthackz.aisdv1.domain.usecase.benchmark.EvaluateGenerationBenchmarkUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.InspectBenchmarkDeviceUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.ObserveLatestBenchmarkUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.RecordBenchmarkPromptAnswerUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.RunBenchmarkUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.SuppressBenchmarkWarningsUseCase
import com.shifthackz.aisdv1.domain.usecase.caching.AndroidAppCacheCleaner
import com.shifthackz.aisdv1.domain.usecase.caching.AppCacheCleaner
import com.shifthackz.aisdv1.domain.usecase.generation.GetUpscalerOutputSizeUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ImageToImageUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.TextToImageUseCase
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.dsl.koinApplication

class DiModuleTest {
    @Test
    fun `given DomainModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = domainModule.single()
        val expectedTypes = setOf(
            AppCacheCleaner::class,
            SetupConnectionInterActor::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            AndroidAppCacheCleaner::class,
            SetupConnectionInterActorImpl::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given BenchmarkUseCaseModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = benchmarkUseCaseModule
        val expectedTypes = setOf(
            LocalGenerationBenchmarkGate::class,
            ObserveLatestBenchmarkUseCase::class,
            InspectBenchmarkDeviceUseCase::class,
            RunBenchmarkUseCase::class,
            EvaluateGenerationBenchmarkUseCase::class,
            RecordBenchmarkPromptAnswerUseCase::class,
            SuppressBenchmarkWarningsUseCase::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given DomainCoreModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = coreDomainModule
        val expectedTypes = setOf(
            TextToImageUseCase::class,
            ImageToImageUseCase::class,
            GetUpscalerOutputSizeUseCase::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given upscaler use case binding, Koin resolves the use case, expected only the interface lookup`() {
        // Given
        val application = koinApplication { modules(coreDomainModule) }
        try {
            // When
            val useCase = application.koin.get<GetUpscalerOutputSizeUseCase>()

            // Then
            assertNull(application.koin.getOrNull(useCase::class))
        } finally {
            application.close()
        }
    }
}
