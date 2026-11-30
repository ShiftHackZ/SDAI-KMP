package com.shifthackz.aisdv1.feature.onnx.di

import com.shifthackz.aisdv1.domain.entity.NativeGenerationEngine
import com.shifthackz.aisdv1.domain.entity.NativeGenerationRequest
import com.shifthackz.aisdv1.domain.entity.TextToImagePayload
import com.shifthackz.aisdv1.domain.feature.diffusion.NativeInferenceEngine
import com.shifthackz.aisdv1.feature.onnx.LocalDiffusionImpl
import com.shifthackz.aisdv1.feature.onnx.ai.scheduler.LocalDiffusionScheduler
import com.shifthackz.aisdv1.feature.onnx.ai.tokenizer.EnglishTextTokenizer
import com.shifthackz.aisdv1.feature.onnx.ai.tokenizer.LocalDiffusionTextTokenizer
import com.shifthackz.aisdv1.feature.onnx.ai.unet.UNet
import com.shifthackz.aisdv1.feature.onnx.ai.unet.UNetImpl
import com.shifthackz.aisdv1.feature.onnx.ai.vae.VaeDecoder
import com.shifthackz.aisdv1.feature.onnx.ai.vae.VaeDecoderImpl
import com.shifthackz.aisdv1.feature.onnx.environment.OnnxRunController
import com.shifthackz.aisdv1.feature.onnx.environment.OnnxRunControllerImpl
import com.shifthackz.aisdv1.feature.onnx.environment.OnnxRuntimeConfiguration
import com.shifthackz.aisdv1.feature.onnx.environment.OnnxSessionFactory
import com.shifthackz.aisdv1.feature.onnx.environment.OnnxSessionFactoryImpl
import com.shifthackz.aisdv1.feature.onnx.environment.OrtEnvironmentProvider
import com.shifthackz.aisdv1.feature.onnx.environment.OrtEnvironmentProviderImpl
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given OnnxModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val request = NativeGenerationRequest(
            engine = NativeGenerationEngine.ONNX,
            modelPath = "/models/onnx",
            payload = TextToImagePayload(
                prompt = "A tree",
                negativePrompt = "",
                samplingSteps = 20,
                cfgScale = 7.5f,
                width = 512,
                height = 512,
                restoreFaces = false,
                seed = "1",
                subSeed = "",
                subSeedStrength = 0f,
                sampler = "Euler",
                nsfw = false,
                batchCount = 1,
                style = null,
                quality = null,
                openAiModel = null,
                stabilityAiClipGuidance = null,
                stabilityAiStylePreset = null,
            ),
        )
        val module = onnxInferenceModule(request, isDiagnosticsEnabled = false)
        val expectedTypes = setOf(
            NativeInferenceEngine::class,
            OnnxRuntimeConfiguration::class,
            OrtEnvironmentProvider::class,
            OnnxRunController::class,
            OnnxSessionFactory::class,
            LocalDiffusionTextTokenizer::class,
            VaeDecoder::class,
            LocalDiffusionScheduler::class,
            UNet::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            OrtEnvironmentProviderImpl::class,
            OnnxRunControllerImpl::class,
            OnnxSessionFactoryImpl::class,
            EnglishTextTokenizer::class,
            VaeDecoderImpl::class,
            UNetImpl::class,
            LocalDiffusionImpl::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
