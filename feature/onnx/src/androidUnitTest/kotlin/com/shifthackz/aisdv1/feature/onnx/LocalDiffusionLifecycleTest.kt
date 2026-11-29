package com.shifthackz.aisdv1.feature.onnx

import com.shifthackz.aisdv1.domain.entity.NativeGenerationEngine
import com.shifthackz.aisdv1.domain.entity.NativeGenerationRequest
import com.shifthackz.aisdv1.domain.entity.NativeGenerationStage
import com.shifthackz.aisdv1.domain.entity.TextToImagePayload
import com.shifthackz.aisdv1.feature.onnx.ai.tokenizer.LocalDiffusionTextTokenizer
import com.shifthackz.aisdv1.feature.onnx.ai.unet.UNet
import com.shifthackz.aisdv1.feature.onnx.environment.OnnxRunController
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Verifies the ONNX generation owner's admission and cleanup before native tensor execution.
 *
 * @author Dmitriy Moroz
 */
class LocalDiffusionLifecycleTest {
    private val tokenizer = mockk<LocalDiffusionTextTokenizer>(relaxUnitFun = true)
    private val denoiser = mockk<UNet>(relaxUnitFun = true)
    private val controller = mockk<OnnxRunController>(relaxUnitFun = true)
    private val engine = LocalDiffusionImpl(
        uNet = denoiser,
        tokenizer = tokenizer,
        environment = { error("This operation should finish before native initialization.") },
        controller = controller,
    )
    private val request = NativeGenerationRequest(
        engine = NativeGenerationEngine.ONNX,
        modelPath = "/models/onnx",
        payload = TextToImagePayload(
            prompt = "Mountain lake",
            negativePrompt = "blurry",
            samplingSteps = 4,
            cfgScale = 7f,
            width = 512,
            height = 384,
            restoreFaces = false,
            seed = "42",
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

    @Test
    fun `given ONNX requires dimensions divisible by eight, an unaligned width or height is submitted, expected rejection before model initialization`() =
        runTest {
            // Given
            val invalid =
                listOf(request.payload.copy(width = 513), request.payload.copy(height = 385))

            // When
            val failures = invalid.map {
                runCatching {
                    engine.generate(
                        request.copy(payload = it),
                        {},
                        {})
                }.exceptionOrNull()
            }

            // Then
            assertTrue(failures.all { it is IllegalArgumentException })
            verify(exactly = 0) { tokenizer.initialize() }
            verify(exactly = 0) { controller.checkActive() }
        }

    @Test
    fun `given the ONNX text encoder could not be opened, generation reaches preparation, expected original failure and all owned resources released`() =
        runTest {
            // Given
            val failure = IOException("Text encoder could not be opened")
            val stages = mutableListOf<NativeGenerationStage>()
            every { tokenizer.initialize() } throws failure

            // When
            val error = runCatching { engine.generate(request, {}, stages::add) }.exceptionOrNull()

            // Then
            assertSame(failure, error)
            assertEquals(listOf(NativeGenerationStage.PREPARING), stages)
            verifyOrder {
                tokenizer.initialize()
                tokenizer.close()
                denoiser.close()
                controller.close()
            }
            verify(exactly = 0) { denoiser.initialize() }
        }

    @Test
    fun `given ONNX model preparation completed, the user cancels before encoding prompts, expected cancellation and owner cleanup without inference`() =
        runTest {
            // Given
            val cancellation = CancellationException("Local generation cancelled")
            val stages = mutableListOf<NativeGenerationStage>()
            every { controller.checkActive() } answers { Unit } andThenThrows cancellation

            // When
            val error = runCatching { engine.generate(request, {}, stages::add) }.exceptionOrNull()

            // Then
            assertSame(cancellation, error)
            assertEquals(
                listOf(NativeGenerationStage.PREPARING, NativeGenerationStage.TOKENIZING),
                stages
            )
            verify(exactly = 0) { tokenizer.encode(any()) }
            verifyOrder {
                tokenizer.close()
                denoiser.close()
                controller.close()
            }
        }

    @Test
    fun `given the caller owns an ONNX generation engine, interrupt is requested, expected cooperative cancellation without closing native resources`() {
        // Given
        val subject = engine

        // When
        subject.interrupt()

        // Then
        verify(exactly = 1) { controller.cancel() }
        verify(exactly = 0) { tokenizer.close() }
        verify(exactly = 0) { denoiser.close() }
        verify(exactly = 0) { controller.close() }
    }

    @Test
    fun `given an ONNX text session throws during closure, the engine owner closes all resources, expected denoiser and controller are still released`() {
        // Given
        val failure = IOException("Text session could not close")
        every { tokenizer.close() } throws failure

        // When
        val error = runCatching { engine.close() }.exceptionOrNull()

        // Then
        assertSame(failure, error)
        verifyOrder {
            tokenizer.close()
            denoiser.close()
            controller.close()
        }
    }
}
