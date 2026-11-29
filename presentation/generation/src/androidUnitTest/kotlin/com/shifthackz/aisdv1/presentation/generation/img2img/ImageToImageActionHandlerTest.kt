package com.shifthackz.aisdv1.presentation.generation.img2img

import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.core.navigation.router.ImageToImageRouter
import com.shifthackz.aisdv1.core.validation.ValidationResult
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.ImageToImagePayload
import com.shifthackz.aisdv1.domain.entity.SdxlBackend
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkLimitExceeded
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkRecommendation
import com.shifthackz.aisdv1.domain.entity.benchmark.LocalGenerationGateResult
import com.shifthackz.aisdv1.domain.feature.work.BackgroundTaskManager
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.domain.interactor.wakelock.WakeLockInterActor
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.usecase.benchmark.EvaluateGenerationBenchmarkUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.RecordBenchmarkPromptAnswerUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.SuppressBenchmarkWarningsUseCase
import com.shifthackz.aisdv1.domain.usecase.caching.SaveLastResultToCacheUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.GetRandomImageUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ImageToImageUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.InterruptSourceGenerationUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.SaveGenerationResultUseCase
import com.shifthackz.aisdv1.domain.usecase.wakelock.AcquireWakelockUseCase
import com.shifthackz.aisdv1.domain.usecase.wakelock.ReleaseWakeLockUseCase
import com.shifthackz.aisdv1.presentation.components.core.GenerationPlatformServices
import com.shifthackz.aisdv1.presentation.components.image.ImageSaveResult
import com.shifthackz.aisdv1.presentation.components.image.ImageSaver
import com.shifthackz.aisdv1.presentation.components.image.ImageShareResult
import com.shifthackz.aisdv1.presentation.components.image.ImageSharer
import com.shifthackz.aisdv1.presentation.components.widget.image.OriginalImageBudget
import com.shifthackz.aisdv1.presentation.generation.model.GenerationModal
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the image-to-image action contract across admission, generation, selection and export.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ImageToImageActionHandlerTest {
    private val input =
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jV1sAAAAASUVORK5CYII="
    private var state = ImageToImageState(
        imageBase64 = input,
        prompt = " Watercolor mountains ",
        providerSelectionRevision = 3,
    )
    private val generation = mockk<ImageToImageUseCase>()
    private val persist = mockk<SaveGenerationResultUseCase>()
    private val cache = mockk<SaveLastResultToCacheUseCase>()
    private val interrupt = mockk<InterruptSourceGenerationUseCase>(relaxed = true)
    private val preferences = mockk<PreferenceManager>(relaxed = true)
    private val backgroundTasks = mockk<BackgroundTaskManager>(relaxed = true)
    private val backgroundObserver = mockk<BackgroundWorkObserver>(relaxed = true)
    private val platform = mockk<GenerationPlatformServices>(relaxed = true)
    private val benchmark = mockk<EvaluateGenerationBenchmarkUseCase>()
    private val recordBenchmarkAnswer = mockk<RecordBenchmarkPromptAnswerUseCase>(relaxed = true)
    private val suppressBenchmarkWarnings = mockk<SuppressBenchmarkWarningsUseCase>(relaxed = true)
    private val acquireWakeLock = mockk<AcquireWakelockUseCase> {
        every { this@mockk(any()) } returns Result.success(Unit)
    }
    private val releaseWakeLock = mockk<ReleaseWakeLockUseCase> {
        every { this@mockk() } returns Result.success(Unit)
    }
    private val picker = mockk<ImageToImagePlatformActions>()
    private val randomImage = mockk<GetRandomImageUseCase>()
    private val imageSaver = mockk<ImageSaver>()
    private val imageSharer = mockk<ImageSharer>()
    private val router = mockk<ImageToImageRouter>(relaxed = true)
    private val errors = mutableListOf<Throwable>()
    private val result = AiGenerationResult(
        id = 0,
        image = input,
        inputImage = input,
        createdAt = 1_700_000_000_000,
        type = AiGenerationResult.Type.IMAGE_TO_IMAGE,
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
        denoisingStrength = 0.75f,
        hidden = false,
    )

    @Test
    fun `given image to image with no selected image, Generate pressed, expected missing input feedback`() =
        runTest {
            // Given
            state = state.copy(imageBase64 = "")
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(Localization.string("error_img2img_select_input"), state.error)
            assertFalse(state.generating)
            coVerify(exactly = 0) { generation(any()) }
            verify(exactly = 0) { backgroundObserver.hasActiveTasks() }
        }

    @Test
    fun `given image to image with work already running, Generate pressed, expected active work dialog`() =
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
            coVerify(exactly = 0) { generation(any()) }
            verify(exactly = 0) { backgroundTasks.scheduleImageToImageTask(any()) }
        }

    @Test
    fun `given background image to image enabled, form changes after Generate, expected original request scheduled`() =
        runTest {
            // Given
            every { platform.supportsBackgroundGeneration } returns true
            every { preferences.backgroundGeneration } returns true
            val payload = slot<ImageToImagePayload>()
            every { backgroundTasks.scheduleImageToImageTask(capture(payload)) } returns Unit
            val handler = createHandler()

            // When
            handler.generate()
            state = state.copy(prompt = "Edited during scheduling", providerSelectionRevision = 4)
            advanceUntilIdle()

            // Then
            assertEquals(result.prompt, payload.captured.prompt)
            assertEquals(3L, payload.captured.providerSelectionRevision)
            assertEquals(ServerSource.AUTOMATIC1111, payload.captured.sourceSnapshot)
            assertEquals(GenerationModal.Background.Scheduled, state.screenModal)
            assertFalse(state.generating)
            verify(exactly = 1) { backgroundObserver.refreshStatus() }
            coVerify(exactly = 0) { generation(any()) }
        }

    @Test
    fun `given image to image autosave, generation returns new and existing images, expected only new image persisted`() =
        runTest {
            // Given
            val existing = result.copy(id = 42)
            val saved = result.copy(id = 81)
            every { preferences.autoSaveAiResults } returns true
            coEvery { generation(any()) } returns listOf(existing, result)
            coEvery { persist(result) } returns saved.id
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Image.Batch(listOf(existing, saved), true),
                state.screenModal
            )
            assertFalse(state.generating)
            coVerify(exactly = 1) { persist(result) }
            coVerify(exactly = 0) { persist(existing) }
            verify(exactly = 1) { releaseWakeLock() }
        }

    @Test
    fun `given foreground image to image, provider fails, expected error dialog and wake lock released`() =
        runTest {
            // Given
            val error = IllegalStateException("Image could not be generated")
            coEvery { generation(any()) } throws error
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Error(error.message.orEmpty().asUiText()),
                state.screenModal
            )
            assertEquals(listOf<Throwable>(error), errors)
            assertFalse(state.generating)
            verify(exactly = 1) { releaseWakeLock() }
            verify(exactly = 1) { platform.showGenerationFailed() }
        }

    @Test
    fun `given foreground image to image on the original provider, user cancels, expected provider interrupted and no error`() =
        runTest {
            // Given
            every { preferences.source } returns ServerSource.AUTOMATIC1111
            every { preferences.providerSelectionRevision } returns 3
            coEvery { generation(any()) } coAnswers { awaitCancellation() }
            val handler = createHandler()
            handler.generate()
            advanceUntilIdle()
            assertTrue(state.generating)

            // When
            handler.cancelGeneration()
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.None, state.screenModal)
            assertFalse(state.generating)
            assertTrue(errors.isEmpty())
            coVerify(exactly = 1) { interrupt(ServerSource.AUTOMATIC1111) }
            verify(exactly = 1) { releaseWakeLock() }
        }

    @Test
    fun `given Easy Diffusion image to image, user cancels, expected cancellation without legacy provider interrupt`() =
        runTest {
            // Given
            state = state.copy(mode = ServerSource.EASY_DIFFUSION)
            every { preferences.source } returns ServerSource.EASY_DIFFUSION
            every { preferences.providerSelectionRevision } returns 3
            coEvery { generation(any()) } coAnswers { awaitCancellation() }
            val handler = createHandler()
            handler.generate()
            advanceUntilIdle()
            assertTrue(state.generating)

            // When
            handler.cancelGeneration()
            advanceUntilIdle()

            // Then
            assertFalse(state.generating)
            assertTrue(errors.isEmpty())
            coVerify(exactly = 0) { interrupt(any()) }
            verify(exactly = 1) { releaseWakeLock() }
        }

    @Test
    fun `given first local image to image benchmark prompt, user skips after editing, expected captured form submitted`() =
        runTest {
            // Given
            state = state.copy(mode = ServerSource.LOCAL_APPLE_CORE_ML, platform = Platform.IOS)
            coEvery { benchmark(any()) } returns LocalGenerationGateResult.AskRunBenchmark
            val payload = slot<ImageToImagePayload>()
            coEvery { generation(capture(payload)) } returns listOf(result)
            val handler = createHandler()
            handler.generate()
            advanceUntilIdle()
            assertEquals(GenerationModal.Benchmark.FirstLocalGeneration, state.screenModal)
            coVerify(exactly = 0) { generation(any()) }
            state = state.copy(prompt = "Edited during benchmark prompt")

            // When
            handler.skipBenchmarkPrompt()
            advanceUntilIdle()

            // Then
            assertEquals(ServerSource.LOCAL_APPLE_CORE_ML, payload.captured.sourceSnapshot)
            assertEquals(result.prompt, payload.captured.prompt)
            assertEquals(GenerationModal.Image.Single(result, false, true), state.screenModal)
            verify(exactly = 1) { recordBenchmarkAnswer() }
        }

    @Test
    fun `given local image to image exceeds device recommendation, user continues and suppresses warnings, expected confirmed request submitted`() =
        runTest {
            // Given
            val source = ServerSource.LOCAL_APPLE_CORE_ML
            state =
                state.copy(mode = source, platform = Platform.IOS, width = "1024", height = "768")
            val recommendation = BenchmarkRecommendation(
                width = 512,
                height = 512,
                samplingSteps = 20,
                cfgScale = 7f,
                batchCount = 1,
                providers = listOf(source),
                backgroundGeneration = false,
                sdxlBackend = SdxlBackend.AUTO,
            )
            val reasons = listOf(BenchmarkLimitExceeded.IMAGE_SIZE)
            coEvery { benchmark(any()) } returns LocalGenerationGateResult.ConfirmExceedsRecommendation(
                reasons, recommendation
            )
            val payload = slot<ImageToImagePayload>()
            coEvery { generation(capture(payload)) } returns listOf(result)
            val handler = createHandler()
            handler.generate()
            advanceUntilIdle()
            assertEquals(
                GenerationModal.Benchmark.ExceedsRecommendation(reasons, recommendation),
                state.screenModal
            )
            coVerify(exactly = 0) { generation(any()) }

            // When
            state = state.copy(width = "512")
            handler.continueAfterBenchmarkWarning(suppressFutureWarnings = true)
            advanceUntilIdle()

            // Then
            assertEquals(1024, payload.captured.width)
            assertEquals(768, payload.captured.height)
            assertEquals(GenerationModal.Image.Single(result, false, true), state.screenModal)
            verify(exactly = 1) { suppressBenchmarkWarnings() }
        }

    @Test
    fun `given local image to image, benchmark lookup fails, expected generation can still complete`() =
        runTest {
            // Given
            state = state.copy(mode = ServerSource.LOCAL_APPLE_CORE_ML, platform = Platform.IOS)
            val failure = IllegalStateException("Benchmark results unavailable")
            coEvery { benchmark(any()) } throws failure
            coEvery { generation(any()) } returns listOf(result)
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.Image.Single(result, false, true), state.screenModal)
            assertEquals(listOf<Throwable>(failure), errors)
            assertFalse(state.generating)
            coVerify(exactly = 1) { generation(any()) }
        }

    @Test
    fun `given background image to image enabled, scheduling fails, expected visible error and no foreground fallback`() =
        runTest {
            // Given
            val failure = IllegalStateException("Background work unavailable")
            every { platform.supportsBackgroundGeneration } returns true
            every { preferences.backgroundGeneration } returns true
            every { backgroundTasks.scheduleImageToImageTask(any()) } throws failure
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Error(failure.message.orEmpty().asUiText()),
                state.screenModal
            )
            assertEquals(failure.message, errors.single().message)
            assertFalse(state.generating)
            coVerify(exactly = 0) { generation(any()) }
            verify(exactly = 0) { acquireWakeLock(any()) }
        }

    @Test
    fun `given image to image with previous results, replacement selected, expected old results cleared`() =
        runTest {
            // Given
            state = state.copy(imageBase64 = "", results = listOf(result))
            coEvery { picker.pickImage(ImageToImagePickSource.Gallery, true) } returns
                    ImageToImagePickResult.Selected(input)
            val handler = createHandler()

            // When
            handler.pickImage(ImageToImagePickSource.Gallery)
            advanceUntilIdle()

            // Then
            assertEquals(input, state.imageBase64)
            assertTrue(state.results.isEmpty())
            assertFalse(state.pickingImage)
        }

    @Test
    fun `given image to image with an existing input, picker cancelled, expected input and results retained`() =
        runTest {
            // Given
            state = state.copy(results = listOf(result))
            coEvery {
                picker.pickImage(
                    ImageToImagePickSource.Camera,
                    true
                )
            } returns ImageToImagePickResult.Cancelled
            val handler = createHandler()

            // When
            handler.pickImage(ImageToImagePickSource.Camera)
            advanceUntilIdle()

            // Then
            assertEquals(input, state.imageBase64)
            assertEquals(listOf(result), state.results)
            assertFalse(state.pickingImage)
        }

    @Test
    fun `given random image acquisition, download fails, expected existing input and visible error`() =
        runTest {
            // Given
            val error = IllegalStateException("Random image unavailable")
            coEvery { randomImage() } throws error
            val handler = createHandler()

            // When
            handler.pickRandomImage()
            advanceUntilIdle()

            // Then
            assertEquals(input, state.imageBase64)
            assertEquals(error.message, state.error)
            assertEquals(listOf<Throwable>(error), errors)
            assertFalse(state.pickingImage)
        }

    @Test
    fun `given image editing is generating, random and gallery inputs are requested, expected neither input replaces the captured source`() =
        runTest {
            // Given
            state = state.copy(generating = true, results = listOf(result))
            val handler = createHandler()

            // When
            handler.pickRandomImage()
            handler.pickImage(ImageToImagePickSource.Gallery)
            advanceUntilIdle()

            // Then
            assertEquals(input, state.imageBase64)
            assertEquals(listOf(result), state.results)
            assertFalse(state.pickingImage)
            coVerify(exactly = 0) { randomImage() }
            coVerify(exactly = 0) { picker.pickImage(any(), any()) }
        }

    @Test
    fun `given a newly generated edited image, its preview cannot be prepared, expected error feedback without navigation`() =
        runTest {
            // Given
            val failure = IllegalStateException("Preview storage unavailable")
            coEvery { cache(result) } throws failure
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
    fun `given unsaved image to image result, preview selected, expected cached identity used for navigation`() =
        runTest {
            // Given
            val cached = result.copy(id = 11)
            state = state.copy(screenModal = GenerationModal.Image.Single(result, false, true))
            coEvery { cache(result) } returns cached
            val handler = createHandler()

            // When
            handler.viewGenerationResult(result)
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.None, state.screenModal)
            verify(exactly = 1) { router.navigateToGalleryDetails(cached.id) }
        }

    @Test
    fun `given image to image result, report selected and cache write fails, expected failure shown without navigating`() =
        runTest {
            // Given
            val failure = IllegalStateException("Result cache unavailable")
            coEvery { cache(result) } throws failure
            val handler = createHandler()

            // When
            handler.reportGenerationResult(result)
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Error(failure.message.orEmpty().asUiText()),
                state.screenModal
            )
            assertEquals(listOf<Throwable>(failure), errors)
            verify(exactly = 0) { router.navigateToReportImage(any()) }
        }

    @Test
    fun `given unsaved image to image result, gallery save fails, expected result dialog replaced by error`() =
        runTest {
            // Given
            val error = IllegalStateException("Gallery is unavailable")
            state = state.copy(screenModal = GenerationModal.Image.Single(result, false, true))
            coEvery { persist(result) } throws error
            val handler = createHandler()

            // When
            handler.saveGenerationResults(listOf(result))
            advanceUntilIdle()

            // Then
            assertEquals(
                GenerationModal.Error(error.message.orEmpty().asUiText()),
                state.screenModal
            )
            assertEquals(listOf<Throwable>(error), errors)
        }

    @Test
    fun `given result image export, save is in progress and Share is pressed, expected export completes without overlapping share`() =
        runTest {
            // Given
            coEvery { imageSaver.save(input) } returns ImageSaveResult.Saved
            val handler = createHandler()

            // When
            handler.saveImage(input)
            handler.shareImage(input)
            advanceUntilIdle()

            // Then
            assertEquals(Localization.string("message_image_saved"), state.message)
            assertFalse(state.savingImage)
            coVerify(exactly = 0) { imageSharer.share(any()) }
        }

    @Test
    fun `given result image sharing, platform cannot open a share sheet, expected visible error and idle state`() =
        runTest {
            // Given
            coEvery { imageSharer.share(input) } returns ImageShareResult.Unsupported
            val handler = createHandler()

            // When
            handler.shareImage(input)
            advanceUntilIdle()

            // Then
            assertEquals(Localization.string("error_image_sharing_unavailable"), state.error)
            assertFalse(state.sharingImage)
        }

    @Test
    fun `given an open input picker, user requests a second source, expected only the first picker opens`() =
        runTest {
            // Given
            coEvery { picker.pickImage(ImageToImagePickSource.Gallery, true) } returns
                    ImageToImagePickResult.Selected(input)
            val handler = createHandler()

            // When
            handler.pickImage(ImageToImagePickSource.Gallery)
            handler.pickImage(ImageToImagePickSource.Camera)
            handler.pickRandomImage()
            advanceUntilIdle()

            // Then
            assertEquals(input, state.imageBase64)
            assertFalse(state.pickingImage)
            coVerify(exactly = 1) { picker.pickImage(any(), any()) }
            coVerify(exactly = 0) { randomImage() }
        }

    @Test
    fun `given image to image without camera support, Camera pressed, expected current input retained with an availability error`() =
        runTest {
            // Given
            coEvery { picker.pickImage(ImageToImagePickSource.Camera, true) } returns
                    ImageToImagePickResult.Unsupported
            val handler = createHandler()

            // When
            handler.pickImage(ImageToImagePickSource.Camera)
            advanceUntilIdle()

            // Then
            assertEquals(input, state.imageBase64)
            assertFalse(state.pickingImage)
            assertEquals(Localization.string("error_image_picking_unavailable"), state.error)
        }

    @Test
    fun `given image to image picker cannot read the selection, picker returns failure, expected its error and previous results retained`() =
        runTest {
            // Given
            val message = "Unable to read the selected image"
            state = state.copy(results = listOf(result))
            coEvery { picker.pickImage(ImageToImagePickSource.Gallery, true) } returns
                    ImageToImagePickResult.Failed(message)
            val handler = createHandler()

            // When
            handler.pickImage(ImageToImagePickSource.Gallery)
            advanceUntilIdle()

            // Then
            assertEquals(input, state.imageBase64)
            assertEquals(listOf(result), state.results)
            assertEquals(message, state.error)
            assertFalse(state.pickingImage)
        }

    @Test
    fun `given first local image to image benchmark prompt, user selects Run benchmark, expected benchmark opens without generating`() =
        runTest {
            // Given
            state = state.copy(mode = ServerSource.LOCAL_APPLE_CORE_ML, platform = Platform.IOS)
            coEvery { benchmark(any()) } returns LocalGenerationGateResult.AskRunBenchmark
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
            coVerify(exactly = 0) { generation(any()) }
        }

    @Test
    fun `given a dismissed image to image benchmark prompt, a late skip arrives, expected no pending generation starts`() =
        runTest {
            // Given
            state = state.copy(mode = ServerSource.LOCAL_APPLE_CORE_ML, platform = Platform.IOS)
            coEvery { benchmark(any()) } returns LocalGenerationGateResult.AskRunBenchmark
            val handler = createHandler()
            handler.generate()
            advanceUntilIdle()

            // When
            handler.dismissBenchmarkDialog()
            handler.skipBenchmarkPrompt()
            advanceUntilIdle()

            // Then
            assertFalse(state.generating)
            assertEquals(GenerationModal.None, state.screenModal)
            coVerify(exactly = 0) { generation(any()) }
        }

    @Test
    fun `given benchmark-approved local image to image, another job starts during admission, expected active work dialog`() =
        runTest {
            // Given
            state = state.copy(mode = ServerSource.LOCAL_APPLE_CORE_ML, platform = Platform.IOS)
            every { backgroundObserver.hasActiveTasks() } returnsMany listOf(false, true)
            coEvery { benchmark(any()) } returns LocalGenerationGateResult.Ready
            val handler = createHandler()

            // When
            handler.generate()
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.Background.Running, state.screenModal)
            assertFalse(state.generating)
            coVerify(exactly = 0) { generation(any()) }
            verify(exactly = 0) { acquireWakeLock(any()) }
        }

    @Test
    fun `given an existing gallery image to image result, Report pressed, expected navigation with its saved identity`() =
        runTest {
            // Given
            val saved = result.copy(id = 41)
            state = state.copy(screenModal = GenerationModal.Image.Single(saved, true, true))
            coEvery { cache(saved) } returns saved
            val handler = createHandler()

            // When
            handler.reportGenerationResult(saved)
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.None, state.screenModal)
            verify(exactly = 1) { router.navigateToReportImage(saved.id) }
            coVerify(exactly = 1) { cache(saved) }
        }

    @Test
    fun `given a mix of unsaved and saved image to image results, Save pressed, expected only the new result persisted`() =
        runTest {
            // Given
            val existing = result.copy(id = 11)
            state = state.copy(
                screenModal = GenerationModal.Image.Batch(
                    listOf(result, existing),
                    false
                )
            )
            coEvery { persist(result) } returns 42
            val handler = createHandler()

            // When
            handler.saveGenerationResults(listOf(result, existing))
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.None, state.screenModal)
            assertEquals(Localization.string("success"), state.message)
            coVerify(exactly = 1) { persist(result) }
            coVerify(exactly = 0) { persist(existing) }
        }

    @Test
    fun `given image to image output on an unsupported media saver, Save pressed, expected unavailable feedback`() =
        runTest {
            // Given
            coEvery { imageSaver.save(input) } returns ImageSaveResult.Unsupported
            val handler = createHandler()

            // When
            handler.saveImage(input)
            advanceUntilIdle()

            // Then
            assertEquals(Localization.string("error_image_saving_unavailable"), state.error)
            assertFalse(state.savingImage)
        }

    @Test
    fun `given image to image media saver failure without a message, Save pressed, expected fallback error and idle state`() =
        runTest {
            // Given
            coEvery { imageSaver.save(input) } throws IllegalStateException()
            val handler = createHandler()

            // When
            handler.saveImage(input)
            advanceUntilIdle()

            // Then
            assertEquals(Localization.string("error_unable_to_save_image"), state.error)
            assertFalse(state.savingImage)
        }

    @Test
    fun `given the media saver returns an export failure for an edited image, the user saves, expected its message and idle save state`() =
        runTest {
            // Given
            val message = "Media storage is full"
            coEvery { imageSaver.save(input) } returns ImageSaveResult.Failed(message)
            val handler = createHandler()

            // When
            handler.saveImage(input)
            advanceUntilIdle()

            // Then
            assertEquals(message, state.error)
            assertFalse(state.savingImage)
        }

    @Test
    fun `given image to image output ready to share, share sheet accepts image, expected feedback and idle state`() =
        runTest {
            // Given
            coEvery { imageSharer.share(input) } returns ImageShareResult.Sent
            val handler = createHandler()

            // When
            handler.shareImage(input)
            advanceUntilIdle()

            // Then
            assertEquals(Localization.string("message_share_sheet_opened"), state.message)
            assertFalse(state.sharingImage)
        }

    @Test
    fun `given image to image output share fails, share service throws, expected platform error and idle state`() =
        runTest {
            // Given
            val failure = IllegalStateException("Share target unavailable")
            coEvery { imageSharer.share(input) } throws failure
            val handler = createHandler()

            // When
            handler.shareImage(input)
            advanceUntilIdle()

            // Then
            assertEquals(failure.message, state.error)
            assertFalse(state.sharingImage)
        }

    /**
     * Drives the production action handler and its coroutine ownership using one virtual scheduler.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.createHandler(): ImageToImageActionHandler {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return ImageToImageActionHandler(
            dispatchersProvider = object : DispatchersProvider {
                override val io = dispatcher
                override val ui = dispatcher
                override val immediate = dispatcher
            },
            originalImageBudget = OriginalImageBudget(encodedChars = 4096, maxPixels = 512L * 512),
            getRandomImageUseCase = randomImage,
            imageToImageUseCase = generation,
            saveGenerationResultUseCase = persist,
            saveLastResultToCacheUseCase = cache,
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
            dimensionValidator = mockk {
                every { this@mockk(any()) } returns ValidationResult(
                    isValid = true
                )
            },
            evaluateGenerationBenchmarkUseCase = { benchmark },
            recordBenchmarkPromptAnswerUseCase = { recordBenchmarkAnswer },
            suppressBenchmarkWarningsUseCase = { suppressBenchmarkWarnings },
            imageSaver = imageSaver,
            imageSharer = imageSharer,
            router = router,
            platformActions = picker,
            currentState = { state },
            emitState = { state = it },
            updateState = { state = it(state) },
            launch = { context, start, block -> launch(context, start, block) },
            onError = { errors.add(it) },
        )
    }
}
