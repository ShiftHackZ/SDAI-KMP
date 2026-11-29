package com.shifthackz.aisdv1.presentation.generation.widget.input

import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.core.validation.ValidationResult
import com.shifthackz.aisdv1.core.validation.dimension.DimensionValidator
import com.shifthackz.aisdv1.domain.entity.EasyDiffusionHttpFailure
import com.shifthackz.aisdv1.domain.entity.EasyDiffusionProtocolFailure
import com.shifthackz.aisdv1.domain.entity.EasyDiffusionSubmissionFailure
import com.shifthackz.aisdv1.domain.entity.EasyDiffusionTimeoutFailure
import com.shifthackz.aisdv1.domain.entity.ForgeModule
import com.shifthackz.aisdv1.domain.entity.NativeGenerationEngine
import com.shifthackz.aisdv1.domain.entity.NativeGenerationStage
import com.shifthackz.aisdv1.domain.entity.OpenAiCompatibleHttpFailure
import com.shifthackz.aisdv1.domain.entity.OpenAiCompatibleImageFailure
import com.shifthackz.aisdv1.domain.entity.OpenAiOAuthFailure
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.Settings
import com.shifthackz.aisdv1.presentation.components.model.localizedDescription
import com.shifthackz.aisdv1.presentation.generation.img2img.ImageToImageState
import com.shifthackz.aisdv1.presentation.generation.img2img.localizedMessageString
import com.shifthackz.aisdv1.presentation.generation.img2img.localizedMessageText as imageErrorText
import com.shifthackz.aisdv1.presentation.generation.img2img.progressModal
import com.shifthackz.aisdv1.presentation.generation.img2img.validated
import com.shifthackz.aisdv1.presentation.generation.img2img.withSettings
import com.shifthackz.aisdv1.presentation.generation.img2img.withSource
import com.shifthackz.aisdv1.presentation.generation.model.GenerationModal
import com.shifthackz.aisdv1.presentation.generation.txt2img.TextToImageState
import com.shifthackz.aisdv1.presentation.generation.txt2img.localizedMessageText as textErrorText
import com.shifthackz.aisdv1.presentation.generation.txt2img.progressModal
import com.shifthackz.aisdv1.presentation.generation.txt2img.validated
import com.shifthackz.aisdv1.presentation.generation.txt2img.withMnnProfile
import com.shifthackz.aisdv1.presentation.generation.txt2img.withSettings
import com.shifthackz.aisdv1.presentation.generation.txt2img.withSource
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks progress, validation, and form reconciliation policies shared by production generation actions.
 *
 * @author Dmitriy Moroz
 */
class GenerationProviderStateTest {
    private val dimensionValidator = mockk<DimensionValidator> {
        every { this@mockk.invoke(any()) } returns ValidationResult(isValid = true)
    }

    @Test
    fun `given cloud providers return no intermediate progress, generation starts on both forms, expected communicating dialogs`() {
        // Given
        val source = ServerSource.FAL_AI

        // When
        val text = TextToImageState(mode = source).progressModal(false)
        val image = ImageToImageState(mode = source).progressModal(false)

        // Then
        assertEquals(GenerationModal.Communicating(), text)
        assertEquals(GenerationModal.Communicating(), image)
    }

    @Test
    fun `given a self hosted Stable Diffusion provider, generation starts on both forms, expected percentage progress on the request dialogs`() {
        // Given
        val providers = listOf(ServerSource.AUTOMATIC1111, ServerSource.SWARM_UI)

        // When
        val dialogs = providers.flatMap {
            listOf(
                TextToImageState(mode = it).progressModal(false),
                ImageToImageState(mode = it).progressModal(false)
            )
        }

        // Then
        val expected = GenerationModal.Generating(
            title = Localization.string("communicating_progress_title").asUiText(),
            isOverallProgress = true,
        )
        assertEquals(List(4) { expected }, dialogs)
    }

    @Test
    fun `given Easy Diffusion submits a queued job, both forms prepare progress, expected cancellable provider specific dialogs`() {
        // Given
        val source = ServerSource.EASY_DIFFUSION

        // When
        val text = TextToImageState(mode = source).progressModal(false)
        val image = ImageToImageState(mode = source).progressModal(false)

        // Then
        val expected = GenerationModal.Generating(
            title = Localization.string("srv_type_easy_diffusion").asUiText(),
            canCancel = true,
        )
        assertEquals(expected, text)
        assertEquals(expected, image)
    }

    @Test
    fun `given Core ML starts local generation, both forms prepare progress, expected the Core ML label and cancellation`() {
        // Given
        val source = ServerSource.LOCAL_APPLE_CORE_ML

        // When
        val text = TextToImageState(mode = source, platform = Platform.IOS).progressModal(false)
        val image = ImageToImageState(mode = source, platform = Platform.IOS).progressModal(false)

        // Then
        val expected = GenerationModal.Generating(
            title = Localization.string("communicating_core_ml_title").asUiText(),
            canCancel = true,
        )
        assertEquals(expected, text)
        assertEquals(expected, image)
    }

    @Test
    fun `given Android native generation starts, engines prepare a model on their worker, expected correct engine and cancellable preparing stage`() {
        // Given
        val engines = mapOf(
            ServerSource.LOCAL_MICROSOFT_ONNX to NativeGenerationEngine.ONNX,
            ServerSource.LOCAL_GOOGLE_MEDIA_PIPE to NativeGenerationEngine.MEDIA_PIPE,
            ServerSource.LOCAL_STABLE_DIFFUSION_CPP to NativeGenerationEngine.SDCPP,
            ServerSource.LOCAL_MNN to NativeGenerationEngine.MNN,
            ServerSource.LOCAL_APPLE_BONSAI to NativeGenerationEngine.BONSAI,
        )

        // When
        val dialogs = engines.mapValues { (source, _) ->
            TextToImageState(
                mode = source,
                platform = Platform.ANDROID
            ).progressModal(false) as GenerationModal.Generating
        }

        // Then
        dialogs.forEach { (source, dialog) ->
            assertEquals(engines.getValue(source), dialog.nativeEngine)
            assertEquals(NativeGenerationStage.PREPARING, dialog.nativeStage)
            assertTrue(dialog.canCancel)
            assertEquals(source == ServerSource.LOCAL_MNN, dialog.isOverallProgress)
        }
    }

    @Test
    fun `given iOS starts MNN or Bonsai, native Android staging is absent, expected provider progress reflecting each runtime`() {
        // Given
        val mnn = TextToImageState(mode = ServerSource.LOCAL_MNN, platform = Platform.IOS)
        val bonsai =
            TextToImageState(mode = ServerSource.LOCAL_APPLE_BONSAI, platform = Platform.IOS)

        // When
        val mnnModal = mnn.progressModal(false) as GenerationModal.Generating
        val bonsaiModal = bonsai.progressModal(false) as GenerationModal.Generating
        val cancellableBonsai = bonsai.progressModal(true) as GenerationModal.Generating

        // Then
        assertTrue(mnnModal.canCancel)
        assertTrue(mnnModal.isOverallProgress)
        assertNull(mnnModal.nativeEngine)
        assertNull(mnnModal.nativeStage)
        assertFalse(bonsaiModal.canCancel)
        assertTrue(cancellableBonsai.canCancel)
        assertNull(bonsaiModal.nativeEngine)
        assertNull(bonsaiModal.nativeStage)
    }

    @Test
    fun `given compatible text generation has a missing model and zero dimensions, generation validation runs, expected the provider and size errors`() {
        // Given
        val state = TextToImageState(
            mode = ServerSource.OPEN_AI_COMPATIBLE,
            openAiCompatibleModel = "",
            width = "0",
            height = " ",
        )

        // When
        val result = state.validated(dimensionValidator)

        // Then
        assertEquals(
            Localization.string("open_ai_compatible_model_required").asUiText(),
            result.error
        )
        val sizeError = Localization.string("open_ai_compatible_positive_size").asUiText()
        assertEquals(sizeError, result.widthValidationError)
        assertEquals(sizeError, result.heightValidationError)
    }

    @Test
    fun `given Easy Diffusion dimensions are not multiples of eight, validation runs on both forms, expected alignment feedback before generation`() {
        // Given
        val text =
            TextToImageState(mode = ServerSource.EASY_DIFFUSION, width = "513", height = "512")
        val image = ImageToImageState(
            mode = ServerSource.EASY_DIFFUSION,
            width = "512",
            height = "513",
            imageBase64 = "c291cmNl",
        )

        // When
        val validatedText = text.validated(dimensionValidator)
        val validatedImage = image.validated(dimensionValidator)

        // Then
        val alignmentError = Localization.string("error_size_multiple", 8).asUiText()
        assertEquals(alignmentError, validatedText.widthValidationError)
        assertNull(validatedText.heightValidationError)
        assertNull(validatedImage.widthValidationError)
        assertEquals(alignmentError, validatedImage.heightValidationError)
    }

    @Test
    fun `given the current provider cannot edit images, the form is validated, expected matching provider specific feedback`() {
        // Given
        val providers = mapOf(
            ServerSource.OPEN_AI_COMPATIBLE to "open_ai_compatible_img2img_unsupported",
            ServerSource.OPEN_AI_OAUTH to "open_ai_compatible_img2img_unsupported",
            ServerSource.OPEN_AI to "error_img2img_openai_unsupported",
            ServerSource.LOCAL_MICROSOFT_ONNX to "error_img2img_local_android_only",
        )

        // When
        val messages = providers.keys.associateWith { source ->
            ImageToImageState(
                mode = source,
                imageBase64 = "c291cmNl"
            ).validated(dimensionValidator).error
        }

        // Then
        assertEquals(providers.mapValues { Localization.string(it.value) }, messages)
    }

    @Test
    fun `given ArliAI has no model selected, both forms validate a request, expected missing model feedback before dispatch`() {
        // Given
        val text = TextToImageState(mode = ServerSource.ARLI_AI, arliAiModel = "")
        val image = ImageToImageState(
            mode = ServerSource.ARLI_AI,
            arliAiModel = "",
            imageBase64 = "c291cmNl"
        )

        // When
        val textError = text.validated(dimensionValidator).error
        val imageError = image.validated(dimensionValidator).error

        // Then
        val expected = Localization.string("error_invalid")
        assertEquals(expected.asUiText(), textError)
        assertEquals(expected, imageError)
    }

    @Test
    fun `given image editing dimensions are outside bounds, validation runs, expected exact width and height messages`() {
        // Given
        every { dimensionValidator("64") } returns ValidationResult(
            isValid = false, validationError = DimensionValidator.Error.LessThanMinimum(128),
        )
        every { dimensionValidator("8192") } returns ValidationResult(
            isValid = false, validationError = DimensionValidator.Error.BiggerThanMaximum(4096),
        )
        val state = ImageToImageState(width = "64", height = "8192", imageBase64 = "c291cmNl")

        // When
        val result = state.validated(dimensionValidator)

        // Then
        assertEquals("Minimum 128px".asUiText(), result.widthValidationError)
        assertEquals("Maximum 4096px".asUiText(), result.heightValidationError)
        assertNull(result.error)
    }

    @Test
    fun `given Forge metadata changes, both forms reconcile their provider state, expected removed modules dropped and supported modules retained`() {
        // Given
        val removed = ForgeModule("Old model", "/models/removed")
        val active = ForgeModule("Current model", "/models/current")
        val text = TextToImageState(
            selectedForgeModules = listOf(removed, active),
            selectedSampler = "Euler"
        )
        val image = ImageToImageState(
            selectedForgeModules = listOf(removed, active),
            selectedSampler = "Euler"
        )

        // When
        val nextText = text.withSource(
            ServerSource.AUTOMATIC1111,
            listOf("Euler", "DDIM"),
            listOf(active),
            false,
            null
        )
        val nextImage = image.withSource(
            ServerSource.AUTOMATIC1111,
            listOf("Euler", "DDIM"),
            listOf(active),
            false,
            null
        )

        // Then
        assertEquals(listOf(active), nextText.selectedForgeModules)
        assertEquals(listOf(active), nextImage.selectedForgeModules)
        assertEquals("Euler", nextText.selectedSampler)
        assertEquals("Euler", nextImage.selectedSampler)
        assertFalse(nextText.aDetailerAvailable)
        assertFalse(nextImage.aDetailerAvailable)
    }

    @Test
    fun `given the previously selected ArliAI checkpoint disappeared, settings change provider, expected current catalog and advanced form preference applied`() {
        // Given
        val settings = Settings(
            source = ServerSource.ARLI_AI,
            arliAiModel = "removed",
            formAdvancedOptionsAlwaysShow = true,
            formPromptTaggedInput = true,
        )
        val catalog = listOf("first-current", "second-current")
        val text = TextToImageState(prompt = "A lake", advancedOptionsVisible = false)
        val image = ImageToImageState(prompt = "A lake", advancedOptionsVisible = false)

        // When
        val nextText = text.withSettings(settings, null, null, null, catalog)
        val nextImage = image.withSettings(settings, null, null, null, catalog)

        // Then
        assertEquals(catalog, nextText.arliAiModels)
        assertEquals(catalog, nextImage.arliAiModels)
        assertEquals("first-current", nextText.arliAiModel)
        assertEquals("first-current", nextImage.arliAiModel)
        assertEquals("A lake", nextText.prompt)
        assertEquals("A lake", nextImage.prompt)
        assertTrue(nextText.advancedOptionsVisible && nextImage.advancedOptionsVisible)
        assertFalse(nextText.advancedToggleButtonVisible || nextImage.advancedToggleButtonVisible)
        assertTrue(nextText.formPromptTaggedInput && nextImage.formPromptTaggedInput)
    }

    @Test
    fun `given unsupported values are restored for MNN, form reconciliation applies the MNN profile, expected only accepted generation controls`() {
        // Given
        val state = TextToImageState(
            mode = ServerSource.LOCAL_MNN,
            width = "768",
            height = "1024",
            cfgScale = 12f,
            samplingSteps = 80,
            negativePrompt = "old negative",
            selectedSampler = "Euler",
            batchCount = 4,
            restoreFaces = true,
        )

        // When
        val result = state.withMnnProfile()

        // Then
        assertEquals("512", result.width)
        assertEquals("512", result.height)
        assertEquals(7.5f, result.cfgScale)
        assertEquals(50, result.samplingSteps)
        assertEquals("", result.negativePrompt)
        assertEquals("PNDM", result.selectedSampler)
        assertEquals(1, result.batchCount)
        assertFalse(result.restoreFaces)
    }

    @Test
    fun `given Easy Diffusion errors arrive from submission polling and response parsing, both forms render errors, expected controlled feedback for each category`() {
        // Given
        val cause = IOException("Hidden transport details")
        val scenarios = listOf(
            EasyDiffusionSubmissionFailure(cause) to "easy_diffusion_submission_unknown",
            EasyDiffusionTimeoutFailure(cause) to "easy_diffusion_timeout",
            EasyDiffusionHttpFailure(503) to "easy_diffusion_failure",
            EasyDiffusionProtocolFailure(cause) to "easy_diffusion_failure",
        )

        // When
        val actual = scenarios.map { (failure, _) ->
            Triple(
                failure.textErrorText(),
                failure.imageErrorText(),
                failure.localizedMessageString()
            )
        }

        // Then
        val expected = scenarios.map { (_, key) ->
            val label = Localization.string(key)
            Triple(label.asUiText(), label.asUiText(), label)
        }
        assertEquals(expected, actual)
    }

    @Test
    fun `given OpenAI compatible and OAuth requests fail, text generation maps the failures, expected safe provider feedback`() {
        // Given
        val http = OpenAiCompatibleHttpFailure(401)
        val oauth = OpenAiOAuthFailure("LOGIN_REQUIRED")

        // When
        val feedback = listOf(
            http.textErrorText(),
            oauth.textErrorText(),
            OpenAiCompatibleImageFailure().textErrorText()
        )

        // Then
        assertEquals(
            listOf(
                http.localizedDescription().asUiText(),
                oauth.localizedDescription().asUiText(),
                Localization.string("open_ai_compatible_image_failure").asUiText(),
            ),
            feedback,
        )
    }

    @Test
    fun `given an unexpected generation failure has no message or indicates low memory, both forms report it, expected useful safe feedback`() {
        // Given
        val failures = listOf(
            IOException(),
            IOException("OutOfMemoryError: allocation failed"),
            IOException("Connection closed")
        )
        val expected = listOf(
            Localization.string("error_invalid"),
            Localization.string("error_generation_out_of_memory"),
            "Connection closed",
        )

        // When
        val text = failures.map { it.textErrorText() }
        val image = failures.map { it.imageErrorText() }
        val rawImage = failures.map { it.localizedMessageString() }

        // Then
        assertEquals(expected.map { it.asUiText() }, text)
        assertEquals(expected.map { it.asUiText() }, image)
        assertEquals(expected, rawImage)
    }
}
