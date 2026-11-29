package com.shifthackz.aisdv1.work.mappers

import com.shifthackz.aisdv1.domain.entity.FalAiAcceleration
import com.shifthackz.aisdv1.domain.entity.FalAiImageSize
import com.shifthackz.aisdv1.domain.entity.FalAiModel
import com.shifthackz.aisdv1.domain.entity.ImageToImagePayload
import com.shifthackz.aisdv1.domain.entity.Scheduler
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.StabilityAiClipGuidance
import com.shifthackz.aisdv1.domain.entity.StabilityAiStylePreset
import com.shifthackz.aisdv1.domain.entity.UpscalerConfiguration
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Verifies that queued image generation can reconstruct its captured provider and editing inputs.
 *
 * @author Dmitriy Moroz
 */
class ImageToImageWorkPayloadMappersTest {
    private val inpainting = ImageToImagePayload(
        sourceSnapshot = ServerSource.AUTOMATIC1111,
        providerSelectionRevision = 42,
        base64Image = "c291cmNl",
        base64MaskImage = "bWFzaw==",
        denoisingStrength = 0.55f,
        prompt = "Forest at dusk 🌙",
        negativePrompt = "blurry",
        samplingSteps = 24,
        cfgScale = 6.5f,
        width = 640,
        height = 512,
        restoreFaces = true,
        seed = "3909420439",
        subSeed = "93",
        subSeedStrength = 0.2f,
        sampler = "DPM++ 2M",
        scheduler = Scheduler.KARRAS,
        nsfw = false,
        batchCount = 2,
        inPaintingMaskInvert = 1,
        inPaintFullResPadding = 32,
        inPaintingFill = 2,
        inPaintFullRes = true,
        maskBlur = 8,
        stabilityAiClipGuidance = null,
        stabilityAiStylePreset = null,
        upscaler = UpscalerConfiguration("upscaler_mnn_anime_6b", scaleFactor = 2),
    )

    @Test
    fun `given queued inpainting, request includes mask and x2 upscaling, expected full snapshot restored`() {
        // Given
        val payload = inpainting

        // When
        val restored = payload.toByteArray().toImageToImagePayload()

        // Then
        assertEquals(payload, restored)
    }

    @Test
    fun `given queued image editing, Fal AI options are saved, expected endpoint size and acceleration preserved`() {
        // Given
        val payload = inpainting.copy(
            sourceSnapshot = ServerSource.FAL_AI,
            base64MaskImage = "",
            falAiModel = FalAiModel.FLUX_DEV_IMAGE_TO_IMAGE,
            falAiImageSize = FalAiImageSize.SQUARE_HD,
            falAiAcceleration = FalAiAcceleration.HIGH,
            falAiSyncMode = true,
            upscaler = null,
        )

        // When
        val restored = payload.toByteArray().toImageToImagePayload()

        // Then
        assertEquals(payload, restored)
    }

    @Test
    fun `given queued image editing, Stability AI options are saved, expected style and guidance preserved`() {
        // Given
        val payload = inpainting.copy(
            sourceSnapshot = ServerSource.STABILITY_AI,
            stabilityAiClipGuidance = StabilityAiClipGuidance.FAST_BLUE,
            stabilityAiStylePreset = StabilityAiStylePreset.CINEMATIC,
        )

        // When
        val restored = payload.toByteArray().toImageToImagePayload()

        // Then
        assertEquals(payload, restored)
    }

    @Test
    fun `given legacy image work, provider revision scheduler and upscale factor are absent, expected compatible defaults`() {
        // Given
        val fields = Json.parseToJsonElement(inpainting.toByteArray().decodeToString()).jsonObject
        val unsupportedKeys =
            setOf("sourceSnapshot", "providerSelectionRevision", "scheduler", "upscalerScaleFactor")
        val legacy = JsonObject(fields - unsupportedKeys)

        // When
        val restored = legacy.toString().encodeToByteArray().toImageToImagePayload()

        // Then
        assertEquals(
            inpainting.copy(
                sourceSnapshot = null,
                providerSelectionRevision = null,
                scheduler = Scheduler.AUTOMATIC,
                upscaler = UpscalerConfiguration("upscaler_mnn_anime_6b", scaleFactor = 4),
            ),
            restored,
        )
    }

    @Test
    fun `given queued image work, the saved provider is unknown, expected payload rejected`() {
        // Given
        val fields = Json.parseToJsonElement(inpainting.toByteArray().decodeToString()).jsonObject
        val unsupported =
            JsonObject(fields + ("sourceSnapshot" to JsonPrimitive("obsolete-provider")))

        // When
        val restored = unsupported.toString().encodeToByteArray().toImageToImagePayload()

        // Then
        assertNull(restored)
    }
}
