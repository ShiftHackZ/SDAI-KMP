package com.shifthackz.aisdv1.presentation.generation.txt2img

import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.core.navigation.router.TextToImageRouter
import com.shifthackz.aisdv1.core.validation.ValidationResult
import com.shifthackz.aisdv1.core.validation.dimension.DimensionValidator
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.OpenAiOAuthFailure
import com.shifthackz.aisdv1.domain.entity.OpenAiOAuthIdentity
import com.shifthackz.aisdv1.domain.entity.SdxlBackend
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.TextToImagePayload
import com.shifthackz.aisdv1.domain.entity.UpscalerConfiguration
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkRecommendation
import com.shifthackz.aisdv1.domain.entity.benchmark.LocalGenerationGateResult
import com.shifthackz.aisdv1.domain.feature.openaioauth.OpenAiOAuthGateway
import com.shifthackz.aisdv1.domain.feature.work.BackgroundTaskManager
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.domain.gateway.ProviderSelectionGuard
import com.shifthackz.aisdv1.domain.interactor.wakelock.WakeLockInterActor
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.usecase.benchmark.EvaluateGenerationBenchmarkUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.RecordBenchmarkPromptAnswerUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.SuppressBenchmarkWarningsUseCase
import com.shifthackz.aisdv1.domain.usecase.caching.SaveLastResultToCacheUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.InterruptSourceGenerationUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.SaveGenerationResultUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.TextToImageUseCase
import com.shifthackz.aisdv1.domain.usecase.wakelock.AcquireWakelockUseCase
import com.shifthackz.aisdv1.domain.usecase.wakelock.ReleaseWakeLockUseCase
import com.shifthackz.aisdv1.presentation.components.core.GenerationPlatformServices
import com.shifthackz.aisdv1.presentation.components.image.ImageSaveResult
import com.shifthackz.aisdv1.presentation.components.image.ImageSaver
import com.shifthackz.aisdv1.presentation.components.image.ImageShareResult
import com.shifthackz.aisdv1.presentation.components.image.ImageSharer
import com.shifthackz.aisdv1.presentation.generation.model.GenerationModal
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exercises generation admission, captured requests and result handling at the action boundary.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TextToImageActionHandlerTest {
    private var state =
        TextToImageState(prompt = " Watercolor mountains ", providerSelectionRevision = 3)
    private val generateImages = mockk<TextToImageUseCase>()
    private val persistResult = mockk<SaveGenerationResultUseCase>()
    private val cacheResult = mockk<SaveLastResultToCacheUseCase>()
    private val imageSaver = mockk<ImageSaver>()
    private val imageSharer = mockk<ImageSharer>()
    private val router = mockk<TextToImageRouter>(relaxUnitFun = true)
    private val interrupt = mockk<InterruptSourceGenerationUseCase>(relaxed = true)
    private val preferences = mockk<PreferenceManager>(relaxed = true)
    private val backgroundTasks = mockk<BackgroundTaskManager>(relaxed = true)
    private val backgroundObserver = mockk<BackgroundWorkObserver>(relaxed = true)
    private val acquireWakeLock = mockk<AcquireWakelockUseCase>()
    private val releaseWakeLock = mockk<ReleaseWakeLockUseCase>()
    private val platform = mockk<GenerationPlatformServices>(relaxed = true)
    private val validateDimension = mockk<DimensionValidator>()
    private val evaluateBenchmark = mockk<EvaluateGenerationBenchmarkUseCase>()
    private val recordBenchmarkAnswer = mockk<RecordBenchmarkPromptAnswerUseCase>(relaxed = true)
    private val suppressBenchmarkWarnings =
        mockk<SuppressBenchmarkWarningsUseCase>(relaxUnitFun = true)
    private val oauth = mockk<OpenAiOAuthGateway>()
    private val errors = mutableListOf<Throwable>()
    private val result = AiGenerationResult(
        id = 0,
        image = "",
        inputImage = "",
        createdAt = 1_700_000_000_000,
        type = AiGenerationResult.Type.TEXT_TO_IMAGE,
        prompt = "Watercolor mountains",
        negativePrompt = "",
        width = 512,
        height = 512,
        samplingSteps = 20,
        cfgScale = 7f,
        restoreFaces = false,
        sampler = "Euler",
        seed = "12345",
        subSeed = "",
        subSeedStrength = 0f,
        denoisingStrength = 0f,
        hidden = false,
    )

    init {
        every { validateDimension("512") } returns ValidationResult(isValid = true)
        every { preferences.source } returns ServerSource.AUTOMATIC1111
        every { preferences.providerSelectionRevision } returns 3
        every { acquireWakeLock(any()) } returns Result.success(Unit)
        every { releaseWakeLock() } returns Result.success(Unit)
    }

    @Test
    fun `given invalid width, generate selected, expected validation feedback and no provider work`() =
        runTest {
            // Given
            state = state.copy(width = "")
            every { validateDimension("") } returns ValidationResult(
                isValid = false,
                validationError = DimensionValidator.Error.Empty,
            )
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertNotNull(state.widthValidationError)
            assertFalse(state.generating)
            coVerify(exactly = 0) { generateImages(any()) }
            verify(exactly = 0) { backgroundObserver.hasActiveTasks() }
        }

    @Test
    fun `given active background work, generate selected, expected running status without a second request`() =
        runTest {
            // Given
            every { backgroundObserver.hasActiveTasks() } returns true
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.Background.Running, state.screenModal)
            assertFalse(state.generating)
            coVerify(exactly = 0) { generateImages(any()) }
            verify(exactly = 0) { backgroundTasks.scheduleTextToImageTask(any()) }
        }

    @Test
    fun `given background generation enabled, generate selected, expected captured provider payload scheduled`() =
        runTest {
            // Given
            every { platform.supportsBackgroundGeneration } returns true
            every { preferences.backgroundGeneration } returns true
            val payloads = mutableListOf<TextToImagePayload>()
            every { backgroundTasks.scheduleTextToImageTask(capture(payloads)) } returns Unit
            val handler = createHandler()

            // When
            handler.generate()
            state = state.copy(prompt = "Edited while scheduling")
            advanceUntilIdle()

            // Then
            val scheduled = payloads.single()
            assertEquals("Watercolor mountains", scheduled.prompt)
            assertEquals(ServerSource.AUTOMATIC1111, scheduled.sourceSnapshot)
            assertEquals(3L, scheduled.providerSelectionRevision)
            assertEquals(GenerationModal.Background.Scheduled, state.screenModal)
            assertFalse(state.generating)
            coVerify(exactly = 0) { generateImages(any()) }
        }

    @Test
    fun `given autosave and mixed result identities, generation completes, expected only new result written to gallery`() =
        runTest {
            // Given
            val saved = result.copy(id = 42)
            val persisted = result.copy(id = 81)
            every { preferences.autoSaveAiResults } returns true
            coEvery { generateImages(any()) } returns listOf(saved, result)
            coEvery { persistResult(result) } returns persisted.id
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Image.Batch(listOf(saved, persisted), true),
                state.screenModal
            )
            assertFalse(state.generating)
            coVerify(exactly = 1) { persistResult(result) }
            coVerify(exactly = 0) { persistResult(saved) }
            verify(exactly = 1) { platform.showGenerationSucceeded() }
        }

    @Test
    fun `given foreground generation running, provider fails, expected wake lock released and visible error`() =
        runTest {
            // Given
            val failure = IllegalStateException("Provider response unavailable")
            coEvery { generateImages(any()) } throws failure
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertFalse(state.generating)
            assertEquals(
                GenerationModal.Error(failure.message.orEmpty().asUiText()),
                state.screenModal
            )
            assertEquals(listOf<Throwable>(failure), errors)
            verify(exactly = 1) { releaseWakeLock() }
            verify(exactly = 1) { platform.showGenerationFailed() }
        }

    @Test
    fun `given active generation after provider replacement, cancel selected, expected local job cancellation only`() =
        runTest {
            // Given
            coEvery { generateImages(any()) } coAnswers { awaitCancellation() }
            val handler = createHandler()
            handler.generate()
            advanceUntilIdle()
            assertTrue(state.generating)
            every { preferences.providerSelectionRevision } returns 4

            // When
            handler.cancelGeneration()
            advanceUntilIdle()

            // Then
            assertFalse(state.generating)
            assertEquals(GenerationModal.None, state.screenModal)
            assertTrue(errors.isEmpty())
            verify(exactly = 1) { releaseWakeLock() }
            coVerify(exactly = 0) { interrupt(any()) }
            verify(exactly = 0) { platform.showGenerationFailed() }
        }

    @Test
    fun `given active generation with original provider, cancel selected, expected original provider interrupted`() =
        runTest {
            // Given
            coEvery { generateImages(any()) } coAnswers { awaitCancellation() }
            val handler = createHandler()
            handler.generate()
            advanceUntilIdle()

            // When
            handler.cancelGeneration()
            advanceUntilIdle()

            // Then
            assertFalse(state.generating)
            coVerify(exactly = 1) { interrupt(ServerSource.AUTOMATIC1111) }
            verify(exactly = 1) { releaseWakeLock() }
        }

    @Test
    fun `given first local request awaiting benchmark choice, skip selected after editing, expected original request submitted`() =
        runTest {
            // Given
            state = state.copy(mode = ServerSource.LOCAL_MICROSOFT_ONNX)
            coEvery { evaluateBenchmark(any()) } returns LocalGenerationGateResult.AskRunBenchmark
            val payloads = mutableListOf<TextToImagePayload>()
            coEvery { generateImages(capture(payloads)) } returns listOf(result)
            val handler = createHandler()
            handler.generate()
            advanceUntilIdle()
            assertEquals(GenerationModal.Benchmark.FirstLocalGeneration, state.screenModal)
            coVerify(exactly = 0) { generateImages(any()) }
            state = state.copy(prompt = "Edited during benchmark prompt")

            // When
            handler.skipBenchmarkPrompt()
            advanceUntilIdle()

            // Then
            assertEquals("Watercolor mountains", payloads.single().prompt)
            assertEquals(ServerSource.LOCAL_MICROSOFT_ONNX, payloads.single().sourceSnapshot)
            assertEquals("Edited during benchmark prompt", state.prompt)
            assertEquals(GenerationModal.Image.Single(result, false, true), state.screenModal)
            verify(exactly = 1) { recordBenchmarkAnswer() }
        }

    @Test
    fun `given unsaved text generation result, user opens details, expected the cached identity used for navigation`() =
        runTest {
            // Given
            val cached = result.copy(id = 17L)
            coEvery { cacheResult(result) } returns cached
            state = state.copy(screenModal = GenerationModal.Image.Single(result, false, true))
            val handler = createHandler()

            // When
            handler.viewGenerationResult(result)
            advanceUntilIdle()

            // Then
            verify(exactly = 1) { router.navigateToGalleryDetails(cached.id) }
            assertEquals(GenerationModal.None, state.screenModal)
        }

    @Test
    fun `given text generation result cannot be cached, user opens Report, expected visible error and no route change`() =
        runTest {
            // Given
            val failure = IllegalStateException("Result is unavailable")
            coEvery { cacheResult(result) } throws failure
            val handler = createHandler()

            // When
            handler.reportGenerationResult(result)
            advanceUntilIdle()

            // Then
            verify(exactly = 0) { router.navigateToReportImage(any()) }
            assertEquals(
                GenerationModal.Error(failure.message.orEmpty().asUiText()),
                state.screenModal
            )
            assertEquals(listOf<Throwable>(failure), errors)
        }

    @Test
    fun `given saved and new text generation results, user saves both, expected only the new result written`() =
        runTest {
            // Given
            val existing = result.copy(id = 8L)
            coEvery { persistResult(result) } returns 9L
            val handler = createHandler()

            // When
            handler.saveGenerationResults(listOf(existing, result))
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { persistResult(result) }
            coVerify(exactly = 0) { persistResult(existing) }
            assertEquals(Localization.string("success").asUiText(), state.message)
        }

    @Test
    fun `given a new text generation result cannot be saved, the user saves the result, expected failure feedback without a false success message`() =
        runTest {
            // Given
            val failure = IOException("Gallery storage is unavailable")
            coEvery { persistResult(result) } throws failure
            val handler = createHandler()

            // When
            handler.saveGenerationResults(listOf(result))
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Error(failure.message.orEmpty().asUiText()),
                state.screenModal
            )
            assertEquals(null, state.message)
            assertEquals(listOf(failure), errors)
        }

    @Test
    fun `given a text generation result cannot be prepared for details, the user opens its preview, expected a visible error and the route remains unchanged`() =
        runTest {
            // Given
            val failure = IOException("Unable to prepare preview")
            coEvery { cacheResult(result) } throws failure
            val handler = createHandler()

            // When
            handler.viewGenerationResult(result)
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Error(failure.message.orEmpty().asUiText()),
                state.screenModal
            )
            assertEquals(listOf(failure), errors)
            verify(exactly = 0) { router.navigateToGalleryDetails(any()) }
        }

    @Test
    fun `given a text generation result is accepted for reporting, the user selects Report, expected the dialog closes and the cached result opens`() =
        runTest {
            // Given
            val cached = result.copy(id = 33)
            coEvery { cacheResult(result) } returns cached
            state = state.copy(screenModal = GenerationModal.Image.Single(result, false, true))
            val handler = createHandler()

            // When
            handler.reportGenerationResult(result)
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.None, state.screenModal)
            verify(exactly = 1) { router.navigateToReportImage(cached.id) }
            assertTrue(errors.isEmpty())
        }

    @Test
    fun `given the native media saver rejects the output, the user saves the image, expected the returned failure and save state cleared`() =
        runTest {
            // Given
            val failure = "Media destination unavailable"
            coEvery { imageSaver.save(result.image) } returns ImageSaveResult.Failed(failure)
            val handler = createHandler()

            // When
            handler.saveImage(result.image)
            advanceUntilIdle()

            // Then
            assertEquals(failure.asUiText(), state.error)
            assertFalse(state.savingImage)
        }

    @Test
    fun `given the native media saver throws without details, an image is exported, expected fallback feedback and save state cleared`() =
        runTest {
            // Given
            coEvery { imageSaver.save(result.image) } throws IOException()
            val handler = createHandler()

            // When
            handler.saveImage(result.image)
            advanceUntilIdle()

            // Then
            assertEquals(Localization.string("error_unable_to_save_image").asUiText(), state.error)
            assertFalse(state.savingImage)
        }

    @Test
    fun `given the share action is accepted, the user presses Share twice before completion, expected one handoff and success feedback`() =
        runTest {
            // Given
            coEvery { imageSharer.share(result.image) } returns ImageShareResult.Sent
            val handler = createHandler()

            // When
            handler.shareImage(result.image)
            handler.shareImage(result.image)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { imageSharer.share(result.image) }
            assertEquals(Localization.string("success").asUiText(), state.message)
            assertFalse(state.sharingImage)
        }

    @Test
    fun `given text generation output is being exported, Share is pressed, expected one completed export without a share request`() =
        runTest {
            // Given
            val image = result.image
            coEvery { imageSaver.save(image) } returns ImageSaveResult.Saved
            val handler = createHandler()

            // When
            handler.saveImage(image)
            handler.shareImage(image)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { imageSaver.save(image) }
            coVerify(exactly = 0) { imageSharer.share(any()) }
            assertFalse(state.savingImage)
            assertEquals(Localization.string("success").asUiText(), state.message)
        }

    @Test
    fun `given text generation output is ready, unsupported Share is requested, expected error and sharing state cleared`() =
        runTest {
            // Given
            coEvery { imageSharer.share(result.image) } returns ImageShareResult.Unsupported
            val handler = createHandler()

            // When
            handler.shareImage(result.image)
            advanceUntilIdle()

            // Then
            assertFalse(state.sharingImage)
            assertEquals(
                Localization.string("error_image_sharing_unavailable").asUiText(),
                state.error
            )
        }

    @Test
    fun `given upscaling is enabled above its input limit, Generate is pressed, expected size error before scheduling or dispatch`() =
        runTest {
            // Given
            state = state.copy(
                width = "1536",
                upscaler = UpscalerConfiguration("upscaler_mnn_anime_6b")
            )
            every { validateDimension("1536") } returns ValidationResult(isValid = true)
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Error(
                    Localization.string("error_upscaler_generation_size").asUiText()
                ),
                state.screenModal,
            )
            assertFalse(state.generating)
            coVerify(exactly = 0) { generateImages(any()) }
            verify(exactly = 0) { backgroundTasks.scheduleTextToImageTask(any()) }
        }

    @Test
    fun `given a text generation request is pending dispatch, Generate is pressed twice, expected one request and one completed dialog`() =
        runTest {
            // Given
            coEvery { generateImages(any()) } returns listOf(result)
            val handler = createHandler()

            // When
            handler.generate()
            handler.generate()
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { generateImages(any()) }
            assertEquals(GenerationModal.Image.Single(result, false, true), state.screenModal)
            assertFalse(state.generating)
        }

    @Test
    fun `given a text request is queued for foreground dispatch, the user immediately cancels, expected no provider call or interruption`() =
        runTest {
            // Given
            val handler = createHandler()

            // When
            handler.generate()
            handler.cancelGeneration()
            advanceUntilIdle()

            // Then
            coVerify(exactly = 0) { generateImages(any()) }
            coVerify(exactly = 0) { interrupt(any()) }
            assertFalse(state.generating)
            assertEquals(GenerationModal.None, state.screenModal)
        }

    @Test
    fun `given text generation returns no images, the provider call completes, expected an invalid result dialog and released wake lock`() =
        runTest {
            // Given
            coEvery { generateImages(any()) } returns emptyList()
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Error(Localization.string("error_invalid").asUiText()),
                state.screenModal
            )
            assertFalse(state.generating)
            assertTrue(state.results.isEmpty())
            verify(exactly = 1) { releaseWakeLock() }
        }

    @Test
    fun `given the first local request prompts for a benchmark, Run Benchmark is chosen, expected navigation and pending generation discarded`() =
        runTest {
            // Given
            state = state.copy(mode = ServerSource.LOCAL_MICROSOFT_ONNX)
            coEvery { evaluateBenchmark(any()) } returns LocalGenerationGateResult.AskRunBenchmark
            val handler = createHandler()
            handler.generate()
            advanceUntilIdle()

            // When
            handler.runBenchmarkFromPrompt()
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.None, state.screenModal)
            verify(exactly = 1) { recordBenchmarkAnswer() }
            verify(exactly = 1) { router.navigateToBenchmark() }
            coVerify(exactly = 0) { generateImages(any()) }
        }

    @Test
    fun `given a local benchmark warning is shown, the user continues and suppresses warnings, expected the accepted request submitted once`() =
        runTest {
            // Given
            state = state.copy(mode = ServerSource.LOCAL_MICROSOFT_ONNX, width = "1024")
            every { validateDimension("1024") } returns ValidationResult(isValid = true)
            val recommendation = BenchmarkRecommendation(
                width = 512,
                height = 512,
                samplingSteps = 20,
                cfgScale = 6f,
                batchCount = 1,
                providers = listOf(ServerSource.LOCAL_MICROSOFT_ONNX),
                backgroundGeneration = false,
                sdxlBackend = SdxlBackend.CPU,
            )
            val warning =
                LocalGenerationGateResult.ConfirmExceedsRecommendation(emptyList(), recommendation)
            coEvery { evaluateBenchmark(any()) } returns warning
            val requests = mutableListOf<TextToImagePayload>()
            coEvery { generateImages(capture(requests)) } returns listOf(result)
            val handler = createHandler()
            handler.generate()
            advanceUntilIdle()
            val dialog = state.screenModal

            // When
            state = state.copy(width = "768")
            handler.continueAfterBenchmarkWarning(suppressFutureWarnings = true)
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Benchmark.ExceedsRecommendation(
                    emptyList(),
                    recommendation
                ), dialog
            )
            assertEquals(1024, requests.single().width)
            assertEquals("768", state.width)
            verify(exactly = 1) { suppressBenchmarkWarnings() }
        }

    @Test
    fun `given local benchmark lookup fails, Generate waits for the gate, expected the failure reported and generation proceeds`() =
        runTest {
            // Given
            state = state.copy(mode = ServerSource.LOCAL_MICROSOFT_ONNX)
            val failure = IOException("Benchmark unavailable")
            coEvery { evaluateBenchmark(any()) } throws failure
            coEvery { generateImages(any()) } returns listOf(result)
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.Image.Single(result, false, true), state.screenModal)
            assertEquals(listOf(failure), errors)
            coVerify(exactly = 1) { generateImages(any()) }
        }

    @Test
    fun `given an OAuth result belongs to the current login and selection, generation completes, expected the captured result displayed`() =
        runTest {
            // Given
            val identity = selectOAuth()
            val completed =
                result.copy(openAiOAuthIdentity = identity, providerSelectionRevision = 3L)
            coEvery { generateImages(any()) } returns listOf(completed)
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.Image.Single(completed, false, true), state.screenModal)
            assertFalse(state.generating)
            coVerify(exactly = 1) { oauth.withIdentity<Unit>(identity, any()) }
            assertTrue(errors.isEmpty())
        }

    @Test
    fun `given an OAuth response belongs to an earlier login, generation completes, expected stale result withheld and identity error shown`() =
        runTest {
            // Given
            val identity = selectOAuth()
            val stale = result.copy(
                openAiOAuthIdentity = identity.copy(revision = "earlier"),
                providerSelectionRevision = 3L
            )
            coEvery { generateImages(any()) } returns listOf(stale)
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            val failure = errors.single() as OpenAiOAuthFailure
            assertEquals("IDENTITY_CHANGED", failure.category)
            assertTrue(state.screenModal is GenerationModal.Error)
            assertTrue(state.results.isEmpty())
            assertFalse(state.generating)
        }

    @Test
    fun `given result export is unavailable, Save is pressed, expected localized feedback and export becomes idle`() =
        runTest {
            // Given
            coEvery { imageSaver.save(result.image) } returns ImageSaveResult.Unsupported
            val handler = createHandler()

            // When
            handler.saveImage(result.image)
            advanceUntilIdle()

            // Then
            assertEquals(
                Localization.string("error_image_saving_unavailable").asUiText(),
                state.error
            )
            assertFalse(state.savingImage)
        }

    @Test
    fun `given the share implementation throws without details, Share is pressed, expected localized fallback and share becomes idle`() =
        runTest {
            // Given
            coEvery { imageSharer.share(result.image) } throws IOException()
            val handler = createHandler()

            // When
            handler.shareImage(result.image)
            advanceUntilIdle()

            // Then
            assertEquals(Localization.string("error_unable_to_share_image").asUiText(), state.error)
            assertFalse(state.sharingImage)
        }

    /**
     * Supplies a fixed submitted identity scoped to the current provider revision.
     *
     * @author Dmitriy Moroz
     */
    private fun selectOAuth(): OpenAiOAuthIdentity {
        val identity = OpenAiOAuthIdentity("test-account", "active")
        state = state.copy(
            mode = ServerSource.OPEN_AI_OAUTH,
            openAiOAuthAccountId = identity.accountId,
            openAiOAuthRevision = identity.revision,
        )
        every { preferences.source } returns ServerSource.OPEN_AI_OAUTH
        coEvery { oauth.withIdentity<Unit>(identity, any()) } coAnswers {
            secondArg<suspend () -> Unit>().invoke()
        }
        return identity
    }

    /**
     * Uses one virtual scheduler for the production action's foreground and cleanup jobs.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.createHandler(): TextToImageActionHandler {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return TextToImageActionHandler(
            openAiOAuthGateway = oauth,
            providerSelectionGuard = ProviderSelectionGuard(),
            dispatchersProvider = object : DispatchersProvider {
                override val io = dispatcher
                override val ui = dispatcher
                override val immediate = dispatcher
            },
            textToImageUseCase = generateImages,
            saveGenerationResultUseCase = persistResult,
            saveLastResultToCacheUseCase = cacheResult,
            interruptSourceGenerationUseCase = interrupt,
            preferenceManager = preferences,
            backgroundTaskManager = backgroundTasks,
            backgroundWorkObserver = backgroundObserver,
            wakeLockInterActor = object : WakeLockInterActor {
                override val acquireWakelockUseCase = acquireWakeLock
                override val releaseWakeLockUseCase = releaseWakeLock
            },
            platformServices = platform,
            buildInfoProvider = mockk {
                every { platform } returns Platform.ANDROID
                every { type } returns BuildType.FULL
            },
            dimensionValidator = validateDimension,
            evaluateGenerationBenchmarkUseCase = { evaluateBenchmark },
            recordBenchmarkPromptAnswerUseCase = { recordBenchmarkAnswer },
            suppressBenchmarkWarningsUseCase = { suppressBenchmarkWarnings },
            imageSaver = imageSaver,
            imageSharer = imageSharer,
            router = router,
            currentState = { state },
            emitState = { state = it },
            updateState = { state = it(state) },
            launch = { context, start, block -> launch(context, start, block) },
            onError = { errors.add(it) },
        )
    }
}
