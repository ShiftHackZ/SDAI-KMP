package com.shifthackz.aisdv1.presentation.generation.img2img

import com.shifthackz.aisdv1.core.navigation.RootAppRouter
import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.domain.entity.FalAiAcceleration
import com.shifthackz.aisdv1.domain.entity.FalAiImageSize
import com.shifthackz.aisdv1.domain.entity.FalAiModel
import com.shifthackz.aisdv1.domain.entity.OpenAiModel
import com.shifthackz.aisdv1.domain.entity.OpenAiSize
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.ADetailerConfig
import com.shifthackz.aisdv1.domain.entity.OpenAiQuality
import com.shifthackz.aisdv1.domain.entity.Scheduler
import com.shifthackz.aisdv1.domain.entity.StabilityAiClipGuidance
import com.shifthackz.aisdv1.domain.entity.StabilityAiStylePreset
import com.shifthackz.aisdv1.domain.entity.UpscalerConfiguration
import com.shifthackz.aisdv1.presentation.generation.widget.input.GenerationAspectRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks image replacement, inpainting edits and generation limits in the image form reducer.
 *
 * @author Dmitriy Moroz
 */
class ImageToImageIntentProcessorTest {
    private var state = ImageToImageState()
    private val stroke = InPaintStroke(listOf(InPaintPoint(15f, 25f)), 16, 512, 512)
    private val processor = ImageToImageIntentProcessor(
        router = RootAppRouter(),
        updateState = { state = it(state) },
        pickImage = { unexpectedAction() },
        pickRandomImage = { unexpectedAction() },
        generate = { unexpectedAction() },
        cancelGeneration = { unexpectedAction() },
        saveImage = { unexpectedAction() },
        shareImage = { unexpectedAction() },
        saveGenerationResults = { unexpectedAction() },
        viewGenerationResult = { unexpectedAction() },
        reportGenerationResult = { unexpectedAction() },
        applyGenerationResult = { _, _ -> unexpectedAction() },
    )

    @Test
    fun `given an image and mask are selected, input is replaced and then cleared, expected stale mask and feedback removed`() {
        // Given
        state = ImageToImageState(
            imageBase64 = "b3JpZ2luYWw=",
            prompt = "Retain my prompt",
            inPaint = ImageInPaintState(strokes = listOf(stroke), brushSize = 40),
            error = "Previous error",
            message = "Previous message",
        )

        // When
        processor.process(ImageToImageIntent.ApplyImageInput("bmV3"))
        val replaced = state
        processor.process(ImageToImageIntent.ClearImageInput)

        // Then
        assertEquals("bmV3", replaced.imageBase64)
        assertEquals(ImageInPaintState(), replaced.inPaint)
        assertNull(replaced.error)
        assertNull(replaced.message)
        assertEquals("", state.imageBase64)
        assertEquals("Retain my prompt", state.prompt)
    }

    @Test
    fun `given image generation or native image picking is active, an input replacement arrives, expected current state retained`() {
        // Given
        val current = ImageToImageState(imageBase64 = "b3JpZ2luYWw=")
        val busyStates = listOf(current.copy(generating = true), current.copy(pickingImage = true))

        // When
        val results = busyStates.map {
            state = it
            processor.process(ImageToImageIntent.ApplyImageInput("bmV3"))
            state
        }

        // Then
        assertSame(busyStates[0], results[0])
        assertSame(busyStates[1], results[1])
    }

    @Test
    fun `given an inpaint mask, strokes are drawn undone and cleared, expected only mask strokes change`() {
        // Given
        val original = ImageInPaintState(
            brushSize = 27,
            maskContent = ImageInPaintState.MaskContent.LatentNoise
        )
        state = state.copy(inPaint = original)
        val second = stroke.copy(points = listOf(InPaintPoint(30f, 45f)))

        // When
        processor.process(ImageToImageIntent.DrawInPaintStroke(stroke))
        processor.process(ImageToImageIntent.DrawInPaintStroke(second))
        val drawn = state.inPaint
        processor.process(ImageToImageIntent.UndoInPaintStroke)
        val undone = state.inPaint
        processor.process(ImageToImageIntent.ClearInPaintMask)

        // Then
        assertEquals(original.copy(strokes = listOf(stroke, second)), drawn)
        assertEquals(original.copy(strokes = listOf(stroke)), undone)
        assertEquals(original, state.inPaint)
        assertFalse(state.inPaint.hasMask)
    }

    @Test
    fun `given inpainting controls, numeric edits exceed mask bounds, expected safe values and selected mask settings`() {
        // Given
        val stateBefore = state

        // When
        processor.process(ImageToImageIntent.UpdateInPaintBrushSize(100))
        processor.process(ImageToImageIntent.UpdateInPaintMaskBlur(-10))
        processor.process(ImageToImageIntent.UpdateInPaintOnlyMaskedPadding(500))
        processor.process(ImageToImageIntent.UpdateInPaintMaskMode(ImageInPaintState.MaskMode.InPaintNotMasked))
        processor.process(ImageToImageIntent.UpdateInPaintMaskContent(ImageInPaintState.MaskContent.Fill))
        processor.process(ImageToImageIntent.UpdateInPaintArea(ImageInPaintState.Area.OnlyMasked))

        // Then
        assertEquals(
            stateBefore.copy(
                inPaint = ImageInPaintState(
                    brushSize = 60,
                    maskBlur = 1,
                    onlyMaskedPaddingPx = 256,
                    maskMode = ImageInPaintState.MaskMode.InPaintNotMasked,
                    maskContent = ImageInPaintState.MaskContent.Fill,
                    area = ImageInPaintState.Area.OnlyMasked,
                ),
            ),
            state,
        )
    }

    @Test
    fun `given Fal AI image generation, request values fall below allowed limits, expected minimum settings and aligned dimensions`() {
        // Given
        state = state.copy(
            mode = ServerSource.FAL_AI,
            falAiModel = FalAiModel.FLUX_DEV_IMAGE_TO_IMAGE,
            width = "768",
            height = "512",
        )

        // When
        processor.process(ImageToImageIntent.UpdateSamplingSteps(1))
        processor.process(ImageToImageIntent.UpdateCfgScale(0f))
        processor.process(ImageToImageIntent.UpdateDenoisingStrength(1.5f))
        processor.process(ImageToImageIntent.ApplyAspectRatio(GenerationAspectRatio.PHOTO_PORTRAIT))

        // Then
        assertEquals(10, state.samplingSteps)
        assertEquals(1f, state.cfgScale, 0f)
        assertEquals(1f, state.denoisingStrength, 0f)
        assertEquals("576" to "768", state.width to state.height)
    }

    @Test
    fun `given invalid dimensions and previous feedback, fields are edited and swapped, expected numeric dimensions with stale feedback cleared`() {
        // Given
        state = state.copy(
            widthValidationError = "Width required".asUiText(),
            heightValidationError = "Height required".asUiText(),
            error = "Invalid size",
            message = "Previous result",
        )

        // When
        processor.process(ImageToImageIntent.UpdateWidth("768 px"))
        processor.process(ImageToImageIntent.UpdateHeight("512 px"))
        processor.process(ImageToImageIntent.SwapDimensions)

        // Then
        assertEquals("512", state.width)
        assertEquals("768", state.height)
        assertNull(state.widthValidationError)
        assertNull(state.heightValidationError)
        assertNull(state.error)
        assertNull(state.message)
    }

    @Test
    fun `given prompt validation feedback with a negative tag selected, prompts are edited, expected corrected text and closed editor`() {
        // Given
        state = state.copy(
            promptValidationError = "Prompt required",
            error = "Previous error",
            message = "Previous result",
        )

        // When
        processor.process(ImageToImageIntent.UpdatePrompt("a mountain"))
        processor.process(ImageToImageIntent.UpdateNegativePrompt("glare, noise"))
        processor.process(
            ImageToImageIntent.ShowEditTag(
                "a mountain",
                "glare, noise",
                "glare",
                true
            )
        )
        val editRequest = requireNotNull(state.editTag)
        processor.process(
            ImageToImageIntent.ApplyPrompts(
                "a snowy mountain",
                "overexposure, noise"
            )
        )

        // Then
        assertEquals("glare", editRequest.tag)
        assertTrue(editRequest.isNegative)
        assertEquals("a snowy mountain", state.prompt)
        assertEquals("overexposure, noise", state.negativePrompt)
        assertNull(state.editTag)
        assertNull(state.promptValidationError)
        assertNull(state.error)
        assertNull(state.message)
    }

    @Test
    fun `given OpenAI output size selected, model changes, expected fallback only when the size is unsupported`() {
        // Given
        state =
            state.copy(openAiModel = OpenAiModel.GPT_IMAGE_2, openAiSize = OpenAiSize.W3840_H2160)

        // When
        processor.process(ImageToImageIntent.UpdateOpenAiModel(OpenAiModel.GPT_IMAGE_1))
        val fallback = state.openAiSize
        processor.process(ImageToImageIntent.UpdateOpenAiSize(OpenAiSize.W1024_H1536))
        processor.process(ImageToImageIntent.UpdateOpenAiModel(OpenAiModel.GPT_IMAGE_1_MINI))

        // Then
        assertEquals(OpenAiSize.W1024_H1024, fallback)
        assertEquals(OpenAiModel.GPT_IMAGE_1_MINI, state.openAiModel)
        assertEquals(OpenAiSize.W1024_H1536, state.openAiSize)
    }

    @Test
    fun `given Fal AI request uses high acceleration, endpoint and output preset change, expected supported acceleration limits and dimensions`() {
        // Given
        state = state.copy(
            mode = ServerSource.FAL_AI,
            falAiModel = FalAiModel.FLUX_DEV_IMAGE_TO_IMAGE,
            falAiAcceleration = FalAiAcceleration.HIGH,
            samplingSteps = 80,
            cfgScale = 40f,
        )

        // When
        processor.process(ImageToImageIntent.UpdateFalAiModel(FalAiModel.FLUX_LORA_IMAGE_TO_IMAGE))
        val fallback = state.falAiAcceleration
        processor.process(ImageToImageIntent.UpdateFalAiImageSize(FalAiImageSize.PORTRAIT_4_3))
        processor.process(ImageToImageIntent.UpdateFalAiAcceleration(FalAiAcceleration.REGULAR))
        processor.process(ImageToImageIntent.UpdateFalAiSyncMode(true))

        // Then
        assertEquals(FalAiAcceleration.NONE, fallback)
        assertEquals(FalAiAcceleration.REGULAR, state.falAiAcceleration)
        assertEquals(FalAiModel.FLUX_LORA_IMAGE_TO_IMAGE, state.falAiModel)
        assertEquals("768" to "1024", state.width to state.height)
        assertEquals(50, state.samplingSteps)
        assertEquals(35f, state.cfgScale, 0f)
        assertTrue(state.falAiSyncMode)
    }

    @Test
    fun `given a requested batch above the provider limit, the batch size is edited then lowered below one, expected both ends clamped`() {
        // Given
        state = state.copy(batchCount = 3, message = "Previous result")

        // When
        processor.process(ImageToImageIntent.UpdateBatchCount(50))
        val upper = state.batchCount
        processor.process(ImageToImageIntent.UpdateBatchCount(0))

        // Then
        assertEquals(20, upper)
        assertEquals(1, state.batchCount)
        assertNull(state.message)
    }

    @Test
    fun `given the advanced form has a previous success message, seed and variation controls are edited, expected seed strings and bounded variation retained`() {
        // Given
        state = state.copy(message = "Previous result")

        // When
        processor.process(ImageToImageIntent.UpdateSeed("4294967295"))
        processor.process(ImageToImageIntent.UpdateSubSeed("17"))
        processor.process(ImageToImageIntent.UpdateSubSeedStrength(1.5f))

        // Then
        assertEquals("4294967295", state.seed)
        assertEquals("17", state.subSeed)
        assertEquals(1f, state.subSeedStrength)
        assertNull(state.message)
    }

    @Test
    fun `given a Stable Diffusion form is open, sampling controls and Restore Faces are changed, expected updated settings stored in the draft`() {
        // Given
        state = state.copy(mode = ServerSource.AUTOMATIC1111, message = "Previous result")

        // When
        processor.process(ImageToImageIntent.UpdateCfgScale(50f))
        processor.process(ImageToImageIntent.UpdateSampler("Euler a"))
        processor.process(ImageToImageIntent.UpdateScheduler(Scheduler.KARRAS))
        processor.process(ImageToImageIntent.UpdateRestoreFaces(true))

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
        state =
            state.copy(prompt = "lake", advancedOptionsVisible = false, message = "Previous result")

        // When
        processor.process(ImageToImageIntent.UpdateAdvancedOptionsVisibility(true))
        processor.process(ImageToImageIntent.UpdateNegativePrompt("grain"))

        // Then
        assertTrue(state.advancedOptionsVisible)
        assertEquals("lake", state.prompt)
        assertEquals("grain", state.negativePrompt)
        assertNull(state.message)
    }

    @Test
    fun `given Stability AI form settings, style and CLIP guidance are edited, expected preset keys retained`() {
        // Given
        state = state.copy(mode = ServerSource.STABILITY_AI, message = "Previous result")

        // When
        processor.process(ImageToImageIntent.UpdateStabilityAiStyle(StabilityAiStylePreset.CINEMATIC))
        processor.process(ImageToImageIntent.UpdateStabilityAiClipGuidance(StabilityAiClipGuidance.FAST_BLUE))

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
            error = "Old provider error",
            message = "Previous result"
        )

        // When
        processor.process(ImageToImageIntent.UpdateArliAiModel("checkpoint-v2"))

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
        processor.process(ImageToImageIntent.UpdateUpscaler(null))
        processor.process(ImageToImageIntent.UpdateADetailerConfig(ADetailerConfig.DISABLED))

        // Then
        assertNull(state.upscaler)
        assertEquals(ADetailerConfig.DISABLED, state.aDetailer)
        assertEquals("lake", state.prompt)
    }

    @Test
    fun `given an OpenAI output draft, quality and supported size are selected, expected both values retained`() {
        // Given
        state = state.copy(mode = ServerSource.OPEN_AI, message = "Previous result")

        // When
        processor.process(ImageToImageIntent.UpdateOpenAiSize(OpenAiSize.W1024_H1536))
        processor.process(ImageToImageIntent.UpdateOpenAiQuality(OpenAiQuality.HIGH))

        // Then
        assertEquals(OpenAiSize.W1024_H1536, state.openAiSize)
        assertEquals(OpenAiQuality.HIGH, state.openAiQuality)
        assertNull(state.message)
    }

    @Test
    fun `given the source photo is already selected, denoising is adjusted beyond the range and then below zero, expected strength bounded with the input preserved`() {
        // Given
        state = state.copy(imageBase64 = "c291cmNl", message = "Previous result")

        // When
        processor.process(ImageToImageIntent.UpdateDenoisingStrength(2f))
        val upper = state.denoisingStrength
        processor.process(ImageToImageIntent.UpdateDenoisingStrength(-1f))

        // Then
        assertEquals(1f, upper)
        assertEquals(0f, state.denoisingStrength)
        assertEquals("c291cmNl", state.imageBase64)
        assertNull(state.message)
    }

    @Test
    fun `given the image draft has a prompt validation error, positive prompt is replaced and the safety option changed, expected prompt error cleared and safety option retained`() {
        // Given
        state = state.copy(error = "Old provider error", promptValidationError = "bad prompt")

        // When
        processor.process(ImageToImageIntent.UpdatePrompt("change the sky"))
        processor.process(ImageToImageIntent.UpdateNsfw(true))

        // Then
        assertEquals("change the sky", state.prompt)
        assertTrue(state.nsfw)
        assertNull(state.error)
        assertNull(state.promptValidationError)
    }

    @Test
    fun `given Fal AI supports both acceleration and synchronous output, both options are chosen, expected requested options retained`() {
        // Given
        state = state.copy(
            mode = ServerSource.FAL_AI,
            falAiModel = FalAiModel.FLUX_DEV_IMAGE_TO_IMAGE,
            message = "Previous result"
        )

        // When
        processor.process(ImageToImageIntent.UpdateFalAiAcceleration(FalAiAcceleration.HIGH))
        processor.process(ImageToImageIntent.UpdateFalAiSyncMode(true))

        // Then
        assertEquals(FalAiAcceleration.HIGH, state.falAiAcceleration)
        assertTrue(state.falAiSyncMode)
        assertNull(state.message)
    }

    private fun unexpectedAction(): Nothing =
        error("Editing an image form must not launch generation or pickers")
}
