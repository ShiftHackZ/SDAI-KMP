package com.shifthackz.aisdv1.presentation.generation.txt2img

import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.core.navigation.RootAppRouter
import com.shifthackz.aisdv1.domain.entity.FalAiAcceleration
import com.shifthackz.aisdv1.domain.entity.FalAiImageSize
import com.shifthackz.aisdv1.domain.entity.FalAiModel
import com.shifthackz.aisdv1.domain.entity.OpenAiModel
import com.shifthackz.aisdv1.domain.entity.OpenAiSize
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.ADetailerConfig
import com.shifthackz.aisdv1.domain.entity.BonsaiBackend
import com.shifthackz.aisdv1.domain.entity.ForgeModule
import com.shifthackz.aisdv1.domain.entity.HiresConfig
import com.shifthackz.aisdv1.domain.entity.MnnBackend
import com.shifthackz.aisdv1.domain.entity.OpenAiQuality
import com.shifthackz.aisdv1.domain.entity.Scheduler
import com.shifthackz.aisdv1.domain.entity.SdxlBackend
import com.shifthackz.aisdv1.domain.entity.StabilityAiClipGuidance
import com.shifthackz.aisdv1.domain.entity.StabilityAiStylePreset
import com.shifthackz.aisdv1.domain.entity.UpscalerConfiguration
import com.shifthackz.aisdv1.presentation.generation.widget.input.GenerationAspectRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks state edits from the text-generation form without submitting a generation request.
 *
 * @author Dmitriy Moroz
 */
class TextToImageIntentProcessorTest {
    private var state = TextToImageState()
    private val processor = TextToImageIntentProcessor(
        router = RootAppRouter(),
        updateState = { state = it(state) },
        generate = { unexpectedAction() },
        cancelGeneration = { unexpectedAction() },
        saveImage = { unexpectedAction() },
        shareImage = { unexpectedAction() },
        saveGenerationResults = { unexpectedAction() },
        viewGenerationResult = { unexpectedAction() },
        reportGenerationResult = { unexpectedAction() },
        applyGenerationResult = { unexpectedAction() },
    )

    @Test
    fun `given text generation dimensions, mixed input is edited and swapped, expected numeric values and cleared validation`() {
        // Given
        state = state.copy(
            widthValidationError = "Invalid width".asUiText(),
            heightValidationError = "Invalid height".asUiText(),
        )

        // When
        processor.process(TextToImageIntent.UpdateWidth("768 px"))
        processor.process(TextToImageIntent.UpdateHeight("5-1-2"))
        processor.process(TextToImageIntent.SwapDimensions)

        // Then
        assertEquals("512", state.width)
        assertEquals("768", state.height)
        assertNull(state.widthValidationError)
        assertNull(state.heightValidationError)
    }

    @Test
    fun `given text generation dimensions, an oversized input is resized to wide and portrait, expected capped and aligned sizes`() {
        // Given
        state = state.copy(width = "4096", height = "")

        // When
        processor.process(TextToImageIntent.ApplyAspectRatio(GenerationAspectRatio.WIDE))
        val wide = state
        processor.process(TextToImageIntent.ApplyAspectRatio(GenerationAspectRatio.PORTRAIT))

        // Then
        assertEquals("2048" to "1152", wide.width to wide.height)
        assertEquals("1344" to "2048", state.width to state.height)
    }

    @Test
    fun `given Fal AI text generation, a model with narrower limits is selected, expected valid guidance steps and acceleration`() {
        // Given
        state = state.copy(
            mode = ServerSource.FAL_AI,
            falAiModel = FalAiModel.FLUX_DEV,
            falAiAcceleration = FalAiAcceleration.HIGH,
            cfgScale = 40f,
            samplingSteps = 90,
        )

        // When
        processor.process(TextToImageIntent.UpdateFalAiModel(FalAiModel.FLUX_LORA))
        processor.process(TextToImageIntent.UpdateBatchCount(20))
        processor.process(TextToImageIntent.UpdateFalAiImageSize(FalAiImageSize.SQUARE_HD))

        // Then
        assertEquals(FalAiModel.FLUX_LORA, state.falAiModel)
        assertEquals(FalAiAcceleration.NONE, state.falAiAcceleration)
        assertEquals(50, state.samplingSteps)
        assertEquals(35f, state.cfgScale, 0f)
        assertEquals(4, state.batchCount)
        assertEquals("1024" to "1024", state.width to state.height)
    }

    @Test
    fun `given text generation provider limits, an excessive step count is entered, expected provider specific maximum applied`() {
        // Given
        val limits = mapOf(
            ServerSource.ARLI_AI to 40,
            ServerSource.LOCAL_MNN to 50,
            ServerSource.LOCAL_APPLE_BONSAI to 50,
            ServerSource.FAL_AI to 12,
        )

        // When
        val actual = limits.keys.associateWith { source ->
            state = TextToImageState(mode = source, falAiModel = FalAiModel.FLUX_SCHNELL)
            processor.process(TextToImageIntent.UpdateSamplingSteps(200))
            state.samplingSteps
        }

        // Then
        assertEquals(limits, actual)
    }

    @Test
    fun `given OpenAI text generation, selected output size becomes incompatible after switching models, expected valid default size`() {
        // Given
        state = state.copy(
            mode = ServerSource.OPEN_AI,
            openAiModel = OpenAiModel.GPT_IMAGE_2,
            openAiSize = OpenAiSize.W3840_H2160,
        )

        // When
        processor.process(TextToImageIntent.UpdateOpenAiModel(OpenAiModel.GPT_IMAGE_1))
        val fallback = state.openAiSize
        processor.process(TextToImageIntent.UpdateOpenAiSize(OpenAiSize.W1536_H1024))
        processor.process(TextToImageIntent.UpdateOpenAiModel(OpenAiModel.GPT_IMAGE_1_MINI))

        // Then
        assertEquals(OpenAiSize.W1024_H1024, fallback)
        assertEquals(OpenAiSize.W1536_H1024, state.openAiSize)
        assertEquals(OpenAiModel.GPT_IMAGE_1_MINI, state.openAiModel)
    }

    @Test
    fun `given tagged text generation prompt, a tag edit is applied to both prompts, expected editor and old feedback cleared`() {
        // Given
        state = state.copy(prompt = "forest, oak", negativePrompt = "cloud")

        // When
        processor.process(TextToImageIntent.ShowEditTag("forest, oak", "cloud", "cloud", true))
        val edit = state.editTag
        processor.process(TextToImageIntent.ApplyPrompts("forest, oak", "fog"))

        // Then
        assertEquals("cloud", edit?.tag)
        assertEquals(true, edit?.isNegative)
        assertEquals("forest, oak", state.prompt)
        assertEquals("fog", state.negativePrompt)
        assertNull(state.editTag)
        assertNull(state.message)
    }

    @Test
    fun `given a requested batch above the provider limit, the batch size is edited then lowered below one, expected both ends clamped`() {
        // Given
        state = state.copy(batchCount = 3, message = "Previous result".asUiText())

        // When
        processor.process(TextToImageIntent.UpdateBatchCount(50))
        val upper = state.batchCount
        processor.process(TextToImageIntent.UpdateBatchCount(0))

        // Then
        assertEquals(20, upper)
        assertEquals(1, state.batchCount)
        assertNull(state.message)
    }

    @Test
    fun `given the advanced form has a previous success message, seed and variation controls are edited, expected seed strings and bounded variation retained`() {
        // Given
        state = state.copy(message = "Previous result".asUiText())

        // When
        processor.process(TextToImageIntent.UpdateSeed("4294967295"))
        processor.process(TextToImageIntent.UpdateSubSeed("17"))
        processor.process(TextToImageIntent.UpdateSubSeedStrength(1.5f))

        // Then
        assertEquals("4294967295", state.seed)
        assertEquals("17", state.subSeed)
        assertEquals(1f, state.subSeedStrength)
        assertNull(state.message)
    }

    @Test
    fun `given a Stable Diffusion form is open, sampling controls and Restore Faces are changed, expected updated settings stored in the draft`() {
        // Given
        state =
            state.copy(mode = ServerSource.AUTOMATIC1111, message = "Previous result".asUiText())

        // When
        processor.process(TextToImageIntent.UpdateCfgScale(50f))
        processor.process(TextToImageIntent.UpdateSampler("Euler a"))
        processor.process(TextToImageIntent.UpdateScheduler(Scheduler.KARRAS))
        processor.process(TextToImageIntent.UpdateRestoreFaces(true))

        // Then
        assertEquals(35f, state.cfgScale)
        assertEquals("Euler a", state.selectedSampler)
        assertEquals(Scheduler.KARRAS, state.selectedScheduler)
        assertTrue(state.restoreFaces)
        assertNull(state.message)
    }

    @Test
    fun `given an advanced form was previously collapsed, advanced options are expanded and the negative prompt edited, expected draft retained without stale output feedback`() {
        // Given
        state = state.copy(
            prompt = "lake",
            advancedOptionsVisible = false,
            message = "Previous result".asUiText()
        )

        // When
        processor.process(TextToImageIntent.UpdateAdvancedOptionsVisibility(true))
        processor.process(TextToImageIntent.UpdateNegativePrompt("grain"))

        // Then
        assertTrue(state.advancedOptionsVisible)
        assertEquals("lake", state.prompt)
        assertEquals("grain", state.negativePrompt)
        assertNull(state.message)
    }

    @Test
    fun `given Stability AI form settings, style and CLIP guidance are edited, expected preset keys retained`() {
        // Given
        state = state.copy(mode = ServerSource.STABILITY_AI, message = "Previous result".asUiText())

        // When
        processor.process(TextToImageIntent.UpdateStabilityAiStyle(StabilityAiStylePreset.CINEMATIC))
        processor.process(TextToImageIntent.UpdateStabilityAiClipGuidance(StabilityAiClipGuidance.FAST_BLUE))

        // Then
        assertEquals(StabilityAiStylePreset.CINEMATIC, state.selectedStylePreset)
        assertEquals(StabilityAiClipGuidance.FAST_BLUE, state.selectedClipGuidancePreset)
        assertNull(state.message)
    }

    @Test
    fun `given an ArliAI draft shows a stale model error, another model is selected, expected error cleared and new checkpoint retained`() {
        // Given
        state = state.copy(
            mode = ServerSource.ARLI_AI,
            error = "Old provider error".asUiText(),
            message = "Previous result".asUiText()
        )

        // When
        processor.process(TextToImageIntent.UpdateArliAiModel("checkpoint-v2"))

        // Then
        assertEquals("checkpoint-v2", state.arliAiModel)
        assertNull(state.error)
        assertNull(state.message)
    }

    @Test
    fun `given an existing upscaler and ADetailer are selected, the user disables both, expected draft cleared without changing prompts`() {
        // Given
        state = state.copy(
            prompt = "lake",
            upscaler = UpscalerConfiguration("upscaler_mnn_anime_6b"),
            aDetailer = ADetailerConfig(enabled = true)
        )

        // When
        processor.process(TextToImageIntent.UpdateUpscaler(null))
        processor.process(TextToImageIntent.UpdateADetailerConfig(ADetailerConfig.DISABLED))

        // Then
        assertNull(state.upscaler)
        assertEquals(ADetailerConfig.DISABLED, state.aDetailer)
        assertEquals("lake", state.prompt)
    }

    @Test
    fun `given an OpenAI output draft, quality and supported size are selected, expected both values retained`() {
        // Given
        state = state.copy(mode = ServerSource.OPEN_AI, message = "Previous result".asUiText())

        // When
        processor.process(TextToImageIntent.UpdateOpenAiSize(OpenAiSize.W1024_H1536))
        processor.process(TextToImageIntent.UpdateOpenAiQuality(OpenAiQuality.HIGH))

        // Then
        assertEquals(OpenAiSize.W1024_H1536, state.openAiSize)
        assertEquals(OpenAiQuality.HIGH, state.openAiQuality)
        assertNull(state.message)
    }

    @Test
    fun `given a text draft with stale provider feedback, positive prompt and compatible model are corrected, expected new text and model clear their errors`() {
        // Given
        state = state.copy(
            mode = ServerSource.OPEN_AI_COMPATIBLE,
            error = "Old provider error".asUiText(),
            promptValidationError = "Old prompt error".asUiText()
        )

        // When
        processor.process(TextToImageIntent.UpdatePrompt("corrected prompt"))
        processor.process(TextToImageIntent.UpdateOpenAiCompatibleModel("new-image-model"))

        // Then
        assertEquals("corrected prompt", state.prompt)
        assertEquals("new-image-model", state.openAiCompatibleModel)
        assertNull(state.promptValidationError)
        assertNull(state.error)
    }

    @Test
    fun `given a Forge provider exposes a module and high resolution pass, both controls are edited, expected payload preserves selected module and second pass`() {
        // Given
        val module = ForgeModule("Encoder", "/models/encoder")
        val hires = HiresConfig(enabled = true, upscaler = "Latent")
        state =
            state.copy(mode = ServerSource.AUTOMATIC1111, availableForgeModules = listOf(module))

        // When
        processor.process(TextToImageIntent.UpdateForgeModules(listOf(module)))
        processor.process(TextToImageIntent.UpdateHiresConfig(hires))
        val payload = state.mapToPayload()

        // Then
        assertEquals(listOf(module), payload.forgeModules)
        assertEquals(hires, payload.hires)
    }

    @Test
    fun `given local backends have separate settings, SDXL MNN and Bonsai choices are edited, expected each engine keeps its selected backend`() {
        // Given
        state = state.copy(
            mode = ServerSource.LOCAL_STABLE_DIFFUSION_CPP,
            message = "Previous result".asUiText()
        )

        // When
        processor.process(TextToImageIntent.UpdateSdxlBackend(SdxlBackend.OPEN_CL))
        processor.process(TextToImageIntent.UpdateMnnBackend(MnnBackend.OPENCL))
        processor.process(TextToImageIntent.UpdateBonsaiBackend(BonsaiBackend.VULKAN))

        // Then
        assertEquals(SdxlBackend.OPEN_CL, state.sdxlBackend)
        assertEquals(MnnBackend.OPENCL, state.mnnBackend)
        assertEquals(BonsaiBackend.VULKAN, state.bonsaiBackend)
        assertNull(state.message)
    }

    @Test
    fun `given Fal AI text output dimensions have old errors, a size preset and synchronous output are chosen, expected dimensions and output mode updated`() {
        // Given
        state = state.copy(
            mode = ServerSource.FAL_AI,
            widthValidationError = "Old width".asUiText(),
            heightValidationError = "Old height".asUiText()
        )

        // When
        processor.process(TextToImageIntent.UpdateFalAiImageSize(FalAiImageSize.SQUARE_HD))
        processor.process(TextToImageIntent.UpdateFalAiSyncMode(true))

        // Then
        assertEquals(FalAiImageSize.SQUARE_HD.width.toString(), state.width)
        assertEquals(FalAiImageSize.SQUARE_HD.height.toString(), state.height)
        assertTrue(state.falAiSyncMode)
        assertNull(state.widthValidationError)
        assertNull(state.heightValidationError)
    }

    private fun unexpectedAction(): Nothing =
        error("Editing generation inputs must not start result actions")
}
