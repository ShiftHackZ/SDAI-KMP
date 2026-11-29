package com.shifthackz.aisdv1.presentation.generation.img2img

import com.shifthackz.aisdv1.core.navigation.RootAppRouter
import com.shifthackz.aisdv1.domain.entity.FalAiModel
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.generation.widget.input.GenerationAspectRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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

    private fun unexpectedAction(): Nothing =
        error("Editing an image form must not launch generation or pickers")
}
