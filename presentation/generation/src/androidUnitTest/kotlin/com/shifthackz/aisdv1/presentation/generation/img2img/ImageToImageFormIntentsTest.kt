package com.shifthackz.aisdv1.presentation.generation.img2img

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.input.TextFieldValue
import com.shifthackz.aisdv1.domain.entity.ADetailerConfig
import com.shifthackz.aisdv1.domain.entity.BonsaiBackend
import com.shifthackz.aisdv1.domain.entity.FalAiAcceleration
import com.shifthackz.aisdv1.domain.entity.FalAiImageSize
import com.shifthackz.aisdv1.domain.entity.FalAiModel
import com.shifthackz.aisdv1.domain.entity.HiresConfig
import com.shifthackz.aisdv1.domain.entity.MnnBackend
import com.shifthackz.aisdv1.domain.entity.OpenAiModel
import com.shifthackz.aisdv1.domain.entity.OpenAiQuality
import com.shifthackz.aisdv1.domain.entity.OpenAiSize
import com.shifthackz.aisdv1.domain.entity.Scheduler
import com.shifthackz.aisdv1.domain.entity.SdxlBackend
import com.shifthackz.aisdv1.domain.entity.StabilityAiClipGuidance
import com.shifthackz.aisdv1.domain.entity.StabilityAiStylePreset
import com.shifthackz.aisdv1.presentation.generation.widget.input.GenerationAspectRatio
import com.shifthackz.aisdv1.presentation.generation.widget.input.GenerationInputFormEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies how the shared form forwards image-editing choices and commits pending prompt tags.
 *
 * @author Dmitriy Moroz
 */
class ImageToImageFormIntentsTest {
    @Test
    fun `given the image editing prompt form, tags and text are edited, expected prompt-specific intents preserving both fields`() {
        // Given
        val events = listOf(
            GenerationInputFormEvent.UpdatePrompt("mountain"),
            GenerationInputFormEvent.UpdateNegativePrompt("blurry"),
            GenerationInputFormEvent.EditTag("mountain", "blurry", "blurry", isNegative = true),
            GenerationInputFormEvent.UpdateAdvancedOptionsVisibility(true),
        )

        // When
        val intents = events.map { it.toImageToImageIntent() }

        // Then
        assertEquals(
            listOf(
                ImageToImageIntent.UpdatePrompt("mountain"),
                ImageToImageIntent.UpdateNegativePrompt("blurry"),
                ImageToImageIntent.ShowEditTag("mountain", "blurry", "blurry", isNegative = true),
                ImageToImageIntent.UpdateAdvancedOptionsVisibility(true),
            ),
            intents,
        )
    }

    @Test
    fun `given the image editing dimensions form, width height and ratio controls change, expected independent dimension intents`() {
        // Given
        val events = listOf(
            GenerationInputFormEvent.UpdateWidth("896"),
            GenerationInputFormEvent.UpdateHeight("512"),
            GenerationInputFormEvent.SwapDimensions,
            GenerationInputFormEvent.ApplyAspectRatio(GenerationAspectRatio.WIDE),
        )

        // When
        val intents = events.map { it.toImageToImageIntent() }

        // Then
        assertEquals(
            listOf(
                ImageToImageIntent.UpdateWidth("896"),
                ImageToImageIntent.UpdateHeight("512"),
                ImageToImageIntent.SwapDimensions,
                ImageToImageIntent.ApplyAspectRatio(GenerationAspectRatio.WIDE),
            ),
            intents,
        )
    }

    @Test
    fun `given image editing sampler controls, a retry and parameter edits are made, expected matching sampler and generation values`() {
        // Given
        val events = listOf(
            GenerationInputFormEvent.RetrySamplers,
            GenerationInputFormEvent.UpdateSampler("Euler a"),
            GenerationInputFormEvent.UpdateScheduler(Scheduler.UNIFORM),
            GenerationInputFormEvent.UpdateSamplingSteps(20),
            GenerationInputFormEvent.UpdateCfgScale(6.25f),
            GenerationInputFormEvent.UpdateRestoreFaces(true),
            GenerationInputFormEvent.UpdateSeed("71"),
            GenerationInputFormEvent.UpdateSubSeed("72"),
            GenerationInputFormEvent.UpdateSubSeedStrength(0.25f),
        )

        // When
        val intents = events.map { it.toImageToImageIntent() }

        // Then
        assertEquals(
            listOf(
                ImageToImageIntent.RetrySamplers,
                ImageToImageIntent.UpdateSampler("Euler a"),
                ImageToImageIntent.UpdateScheduler(Scheduler.UNIFORM),
                ImageToImageIntent.UpdateSamplingSteps(20),
                ImageToImageIntent.UpdateCfgScale(6.25f),
                ImageToImageIntent.UpdateRestoreFaces(true),
                ImageToImageIntent.UpdateSeed("71"),
                ImageToImageIntent.UpdateSubSeed("72"),
                ImageToImageIntent.UpdateSubSeedStrength(0.25f),
            ),
            intents,
        )
    }

    @Test
    fun `given image editing cloud provider fields, choices change, expected model size quality and style values retained`() {
        // Given
        val size = FalAiImageSize.entries.first { it.width != it.height }
        val events = listOf(
            GenerationInputFormEvent.UpdateNsfw(true),
            GenerationInputFormEvent.UpdateBatch(3),
            GenerationInputFormEvent.UpdateOpenAiModel(OpenAiModel.GPT_IMAGE_2),
            GenerationInputFormEvent.UpdateOpenAiSize(OpenAiSize.W1536_H1024),
            GenerationInputFormEvent.UpdateOpenAiQuality(OpenAiQuality.LOW),
            GenerationInputFormEvent.UpdateFalAiModel(FalAiModel.FLUX_DEV),
            GenerationInputFormEvent.UpdateFalAiImageSize(size),
            GenerationInputFormEvent.UpdateFalAiAcceleration(FalAiAcceleration.HIGH),
            GenerationInputFormEvent.UpdateFalAiSyncMode(true),
            GenerationInputFormEvent.UpdateArliAiModel("checkpoint"),
            GenerationInputFormEvent.UpdateStabilityAiStyle(StabilityAiStylePreset.MODEL_3D),
            GenerationInputFormEvent.UpdateStabilityAiClipGuidance(StabilityAiClipGuidance.FAST_BLUE),
        )

        // When
        val intents = events.map { it.toImageToImageIntent() }

        // Then
        assertEquals(
            listOf(
                ImageToImageIntent.UpdateNsfw(true),
                ImageToImageIntent.UpdateBatchCount(3),
                ImageToImageIntent.UpdateOpenAiModel(OpenAiModel.GPT_IMAGE_2),
                ImageToImageIntent.UpdateOpenAiSize(OpenAiSize.W1536_H1024),
                ImageToImageIntent.UpdateOpenAiQuality(OpenAiQuality.LOW),
                ImageToImageIntent.UpdateFalAiModel(FalAiModel.FLUX_DEV),
                ImageToImageIntent.UpdateFalAiImageSize(size),
                ImageToImageIntent.UpdateFalAiAcceleration(FalAiAcceleration.HIGH),
                ImageToImageIntent.UpdateFalAiSyncMode(true),
                ImageToImageIntent.UpdateArliAiModel("checkpoint"),
                ImageToImageIntent.UpdateStabilityAiStyle(StabilityAiStylePreset.MODEL_3D),
                ImageToImageIntent.UpdateStabilityAiClipGuidance(StabilityAiClipGuidance.FAST_BLUE),
            ),
            intents,
        )
    }

    @Test
    fun `given the shared form on image editing, text-only generation options are supplied, expected no image editing action`() {
        // Given
        val events = listOf(
            GenerationInputFormEvent.UpdateForgeModules(emptyList()),
            GenerationInputFormEvent.UpdateSdxlBackend(SdxlBackend.CPU),
            GenerationInputFormEvent.UpdateMnnBackend(MnnBackend.OPENCL),
            GenerationInputFormEvent.UpdateBonsaiBackend(BonsaiBackend.CPU),
            GenerationInputFormEvent.UpdateOpenAiCompatibleModel("checkpoint"),
            GenerationInputFormEvent.UpdateHiresConfig(HiresConfig(enabled = true)),
        )

        // When
        val intents = events.mapNotNull { it.toImageToImageIntent() }

        // Then
        assertTrue(intents.isEmpty())
    }

    @Test
    fun `given ADetailer controls during image editing, the extension is configured and refreshed, expected separate setup and help intents`() {
        // Given
        val config = ADetailerConfig(enabled = true, prompt = "eyes")
        val events = listOf(
            GenerationInputFormEvent.UpdateADetailerConfig(config),
            GenerationInputFormEvent.RefreshADetailerAvailability,
            GenerationInputFormEvent.OpenADetailerInstallInstructions,
        )

        // When
        val intents = events.map { it.toImageToImageIntent() }

        // Then
        assertEquals(
            listOf(
                ImageToImageIntent.UpdateADetailerConfig(config),
                ImageToImageIntent.RefreshADetailerAvailability,
                ImageToImageIntent.OpenADetailerInstallInstructions,
            ),
            intents,
        )
    }

    @Test
    fun `given two prompt tags are still in their editors, the form commits them, expected trimmed tags and cleared editors`() {
        // Given
        val state = ImageToImageState(prompt = "mountain")
        val prompt = mutableStateOf(TextFieldValue(" sunrise "))
        val negative = mutableStateOf(TextFieldValue(" blur "))
        val intents = mutableListOf<ImageToImageIntent>()

        // When
        flushPendingTaggedText(state, prompt, negative) { intents += it }

        // Then
        assertEquals(
            listOf(
                ImageToImageIntent.UpdatePrompt("mountain, sunrise"),
                ImageToImageIntent.UpdateNegativePrompt("blur")
            ),
            intents,
        )
        assertEquals(TextFieldValue(""), prompt.value)
        assertEquals(TextFieldValue(""), negative.value)
    }

    @Test
    fun `given neither prompt editor has a pending tag, the form commits them, expected saved prompts remain untouched`() {
        // Given
        val state = ImageToImageState(prompt = "mountain", negativePrompt = "blur")
        val prompt = mutableStateOf(TextFieldValue(""))
        val negative = mutableStateOf(TextFieldValue(" "))
        val intents = mutableListOf<ImageToImageIntent>()

        // When
        flushPendingTaggedText(state, prompt, negative) { intents += it }

        // Then
        assertTrue(intents.isEmpty())
    }
}
