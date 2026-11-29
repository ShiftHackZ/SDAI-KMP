package com.shifthackz.aisdv1.presentation.generation.img2img

import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.core.validation.ValidationResult
import com.shifthackz.aisdv1.core.validation.dimension.DimensionValidator
import com.shifthackz.aisdv1.domain.entity.ForgeModule
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.Settings
import com.shifthackz.aisdv1.presentation.generation.model.GenerationModal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks provider-specific image input requirements, settings changes and progress presentation.
 *
 * @author Dmitriy Moroz
 */
class ImageToImageFormStateTest {
    private val acceptDimensions = DimensionValidator { ValidationResult(isValid = true) }

    @Test
    fun `given image to image on Easy Diffusion, size is not aligned, expected width feedback blocks generation`() {
        // Given
        val state = ImageToImageState(
            mode = ServerSource.EASY_DIFFUSION,
            width = "515",
            height = "512",
            imageBase64 = "aW5wdXQ=",
        )

        // When
        val validated = state.validated(acceptDimensions)

        // Then
        assertEquals(
            Localization.string("error_size_multiple", 8).asUiText(),
            validated.widthValidationError
        )
        assertNull(validated.heightValidationError)
        assertTrue(validated.hasValidationErrors)
    }

    @Test
    fun `given image to image with a text only provider, form validated, expected provider specific feedback`() {
        // Given
        val states = mapOf(
            ServerSource.OPEN_AI to "error_img2img_openai_unsupported",
            ServerSource.OPEN_AI_COMPATIBLE to "open_ai_compatible_img2img_unsupported",
            ServerSource.OPEN_AI_OAUTH to "open_ai_compatible_img2img_unsupported",
            ServerSource.LOCAL_MICROSOFT_ONNX to "error_img2img_local_android_only",
        ).map { (mode, errorKey) -> ImageToImageState(mode = mode) to errorKey }

        // When
        val validated =
            states.map { (state, errorKey) -> state.validated(acceptDimensions) to errorKey }

        // Then
        validated.forEach { (state, errorKey) ->
            assertEquals(Localization.string(errorKey), state.error)
            assertTrue(state.hasValidationErrors)
        }
    }

    @Test
    fun `given image to image with supported provider, input selected after validation, expected missing image error cleared`() {
        // Given
        val missingImage =
            ImageToImageState(mode = ServerSource.AUTOMATIC1111).validated(acceptDimensions)

        // When
        val selected = missingImage.copy(imageBase64 = "aW5wdXQ=").validated(acceptDimensions)

        // Then
        assertEquals(Localization.string("error_img2img_select_input"), missingImage.error)
        assertTrue(missingImage.hasValidationErrors)
        assertNull(selected.error)
        assertFalse(selected.hasValidationErrors)
    }

    @Test
    fun `given Forge configuration and edited image form, provider changes, expected provider controls reconciled and input retained`() {
        // Given
        val module = ForgeModule("Depth", "depth.safetensors")
        val state = ImageToImageState(
            mode = ServerSource.AUTOMATIC1111,
            imageBase64 = "aW5wdXQ=",
            prompt = "Moonlit ocean",
            selectedSampler = "Euler",
            selectedForgeModules = listOf(module),
            aDetailerRefreshing = true,
        )
        val settings = Settings(
            source = ServerSource.EASY_DIFFUSION,
            providerSelectionRevision = 7,
            formAdvancedOptionsAlwaysShow = true,
            formPromptTaggedInput = true,
        )

        // When
        val updated = state.withSettings(
            settings,
            stableDiffusionSamplers = listOf("Euler"),
            forgeModules = listOf(module),
            aDetailerAvailable = true,
            arliAiModels = null,
        )

        // Then
        assertEquals(ServerSource.EASY_DIFFUSION, updated.mode)
        assertEquals(7L, updated.providerSelectionRevision)
        assertEquals(listOf("ddim"), updated.availableSamplers)
        assertEquals("ddim", updated.selectedSampler)
        assertTrue(updated.selectedForgeModules.isEmpty())
        assertFalse(updated.aDetailerRefreshing)
        assertFalse(updated.advancedToggleButtonVisible)
        assertTrue(updated.advancedOptionsVisible)
        assertTrue(updated.formPromptTaggedInput)
        assertEquals(state.imageBase64, updated.imageBase64)
        assertEquals(state.prompt, updated.prompt)
    }

    @Test
    fun `given image generation progress, providers choose different progress models, expected supported progress and cancellation`() {
        // Given
        val state = ImageToImageState()
        val swarm = state.copy(mode = ServerSource.SWARM_UI)
        val easyDiffusion = state.copy(mode = ServerSource.EASY_DIFFUSION)
        val coreMl = state.copy(mode = ServerSource.LOCAL_APPLE_CORE_ML, platform = Platform.IOS)
        val cloud = state.copy(mode = ServerSource.FAL_AI)

        // When
        val swarmModal = swarm.progressModal(canCancelLocalGeneration = false)
        val easyDiffusionModal = easyDiffusion.progressModal(canCancelLocalGeneration = false)
        val coreMlModal = coreMl.progressModal(canCancelLocalGeneration = false)
        val cloudModal = cloud.progressModal(canCancelLocalGeneration = false)

        // Then
        assertEquals(
            GenerationModal.Generating(
                title = Localization.string("communicating_progress_title").asUiText(),
                isOverallProgress = true,
            ),
            swarmModal,
        )
        assertEquals(
            GenerationModal.Generating(
                title = Localization.string("srv_type_easy_diffusion").asUiText(),
                canCancel = true,
            ),
            easyDiffusionModal,
        )
        assertEquals(
            GenerationModal.Generating(
                title = Localization.string("communicating_core_ml_title").asUiText(),
                canCancel = true,
            ),
            coreMlModal,
        )
        assertEquals(GenerationModal.Communicating(), cloudModal)
    }
}
