package com.shifthackz.aisdv1.presentation.generation.widget.input

import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.StableDiffusionSampler
import com.shifthackz.aisdv1.domain.usecase.sdsampler.GetStableDiffusionSamplersUseCase
import com.shifthackz.aisdv1.presentation.components.core.GenerationFormUpdateEvent
import com.shifthackz.aisdv1.presentation.generation.img2img.ImageToImageState
import com.shifthackz.aisdv1.presentation.generation.preview.GenerationPreviewFixtures
import com.shifthackz.aisdv1.presentation.generation.samplers.SamplerRecoveryViewModelFixture
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Exercises gallery metadata restoration through both production generation forms.
 *
 * @param type Target form subscribed to its own history transfer channel.
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(Parameterized::class)
class GenerationFormRestorationTest(private val type: AiGenerationResult.Type) {
    private val dispatcher = StandardTestDispatcher()
    private val formUpdates = GenerationFormUpdateEvent()
    private lateinit var fixture: SamplerRecoveryViewModelFixture
    private val savedResult = GenerationPreviewFixtures.result.copy(
        type = type,
        width = 768,
        height = 640,
        samplingSteps = 28,
        cfgScale = 5.5f,
        restoreFaces = true,
        subSeed = "4412",
        subSeedStrength = 0.25f,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        if (::fixture.isInitialized) fixture.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `given a queued gallery result, generation form is created, expected metadata restored and pending transfer consumed`() =
        runTest(dispatcher) {
            // Given
            formUpdates.update(savedResult, type, inputImage = true)

            // When
            startForm()
            advanceUntilIdle()

            // Then
            val form = fixture.state
            assertEquals(savedResult.prompt, form.prompt)
            assertEquals(savedResult.negativePrompt, form.negativePrompt)
            assertEquals("768", form.width)
            assertEquals("640", form.height)
            assertEquals(savedResult.seed, form.seed)
            assertTrue(form.advancedOptionsVisible)
            assertNull(formUpdates.consumeTxt2ImgForm())
            assertNull(formUpdates.consumeImg2ImgForm())
            if (form is ImageToImageState) {
                assertEquals(savedResult.image, form.imageBase64)
                assertEquals(savedResult.denoisingStrength, form.denoisingStrength)
            }
        }

    @Test
    fun `given an open generation form, gallery sends a diffusion result, expected sampler and saved controls match the result`() =
        runTest(dispatcher) {
            // Given
            startForm()
            advanceUntilIdle()
            val saved = savedResult.copy(sampler = "DPM++ 2M")

            // When
            formUpdates.update(saved, type, inputImage = false)
            advanceUntilIdle()

            // Then
            assertEquals(saved.sampler, fixture.state.selectedSampler)
            assertEquals(saved.samplingSteps, fixture.state.samplingSteps)
            assertEquals(saved.cfgScale, fixture.state.cfgScale)
            assertEquals(saved.subSeed, fixture.state.subSeed)
            assertEquals(saved.subSeedStrength, fixture.state.subSeedStrength)
            assertTrue(fixture.state.restoreFaces)
            verify(exactly = 1) {
                if (type == AiGenerationResult.Type.TEXT_TO_IMAGE) {
                    fixture.preferences.textToImageSamplingSteps = saved.samplingSteps
                    fixture.preferences.textToImageCfgScale = saved.cfgScale
                } else {
                    fixture.preferences.imageToImageSamplingSteps = saved.samplingSteps
                    fixture.preferences.imageToImageCfgScale = saved.cfgScale
                }
            }
        }

    @Test
    fun `given a provider result without diffusion metadata, its prompt and size are restored, expected existing diffusion controls retained`() =
        runTest(dispatcher) {
            // Given
            startForm()
            advanceUntilIdle()
            fixture.process(GenerationInputFormEvent.UpdateSeed("513"))
            fixture.process(GenerationInputFormEvent.UpdateNegativePrompt("noise"))
            val previous = fixture.state
            val result = savedResult.copy(samplingSteps = 0, cfgScale = 0f, sampler = "Unknown")

            // When
            formUpdates.update(result, type, inputImage = false)
            advanceUntilIdle()

            // Then
            val restored = fixture.state
            assertEquals(result.prompt, restored.prompt)
            assertEquals(result.width.toString(), restored.width)
            assertEquals(previous.samplingSteps, restored.samplingSteps)
            assertEquals(previous.cfgScale, restored.cfgScale)
            assertEquals(previous.selectedSampler, restored.selectedSampler)
            assertEquals("513", restored.seed)
            assertEquals("noise", restored.negativePrompt)
        }

    @Test
    fun `given a retained generation form with a draft, history sends metadata to the other form, expected draft unchanged`() =
        runTest(dispatcher) {
            // Given
            startForm()
            advanceUntilIdle()
            fixture.process(GenerationInputFormEvent.UpdatePrompt("Current draft"))
            val other = if (type == AiGenerationResult.Type.TEXT_TO_IMAGE) {
                AiGenerationResult.Type.IMAGE_TO_IMAGE
            } else {
                AiGenerationResult.Type.TEXT_TO_IMAGE
            }

            // When
            formUpdates.update(savedResult, other, inputImage = false)
            advanceUntilIdle()

            // Then
            assertEquals("Current draft", fixture.state.prompt)
            assertEquals(20, fixture.state.samplingSteps)
            assertTrue(fixture.errors.isEmpty())
        }

    /**
     * Starts the real form ViewModel with an available sampler catalog and the shared transfer channel.
     *
     * @author Dmitriy Moroz
     */
    private fun startForm() {
        val samplers = mockk<GetStableDiffusionSamplersUseCase> {
            coEvery { this@mockk.invoke() } returns listOf("Euler", "DPM++ 2M").map { name ->
                StableDiffusionSampler(name = name, aliases = emptyList(), options = emptyMap())
            }
        }
        fixture =
            SamplerRecoveryViewModelFixture(type, dispatcher, samplers, formUpdates = formUpdates)
    }

    companion object {
        /**
         * Covers the two independent destinations used by gallery and history actions.
         *
         * @author Dmitriy Moroz
         */
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun types() =
            listOf(AiGenerationResult.Type.TEXT_TO_IMAGE, AiGenerationResult.Type.IMAGE_TO_IMAGE)
    }
}
