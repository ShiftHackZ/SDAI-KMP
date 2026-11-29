package com.shifthackz.aisdv1.presentation.generation.txt2img

import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.core.navigation.RootAppRouter
import com.shifthackz.aisdv1.domain.entity.FalAiAcceleration
import com.shifthackz.aisdv1.domain.entity.FalAiImageSize
import com.shifthackz.aisdv1.domain.entity.FalAiModel
import com.shifthackz.aisdv1.domain.entity.OpenAiModel
import com.shifthackz.aisdv1.domain.entity.OpenAiSize
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.generation.widget.input.GenerationAspectRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private fun unexpectedAction(): Nothing =
        error("Editing generation inputs must not start result actions")
}
