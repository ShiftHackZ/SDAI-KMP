package com.shifthackz.aisdv1.work.task

import android.app.Notification
import android.content.Context
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.shifthackz.aisdv1.core.notification.PushNotificationManager
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.EasyDiffusionProgress
import com.shifthackz.aisdv1.domain.entity.EasyDiffusionWorkOwner
import com.shifthackz.aisdv1.domain.entity.HordeProcessStatus
import com.shifthackz.aisdv1.domain.entity.LocalDiffusionStatus
import com.shifthackz.aisdv1.domain.entity.NativeGenerationEngine
import com.shifthackz.aisdv1.domain.entity.NativeGenerationOwner
import com.shifthackz.aisdv1.domain.entity.NativeGenerationStage
import com.shifthackz.aisdv1.domain.entity.RemoteGenerationProgress
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.TextToImagePayload
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.domain.gateway.NativeGenerationGateway
import com.shifthackz.aisdv1.domain.gateway.RemoteGenerationProgressGateway
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.usecase.easydiffusion.ObserveEasyDiffusionProgressUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ImageToImageUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.InterruptWorkerGenerationUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.ObserveHordeProcessStatusUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.TextToImageUseCase
import com.shifthackz.aisdv1.work.Constants
import com.shifthackz.aisdv1.work.GenerationWorkPayloadCleanup
import com.shifthackz.aisdv1.work.GenerationWorkPayloadStore
import com.shifthackz.aisdv1.work.imageWorkPayload
import com.shifthackz.aisdv1.work.mappers.toByteArray
import com.shifthackz.aisdv1.work.textWorkPayload
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.shifthackz.aisdv1.core.localization.R as LocalizationR

/**
 * Exercises the production worker entry points with captured request data and controlled provider boundaries.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
class GenerationWorkerRequestTest {
    private val id = UUID.randomUUID()
    private val context = mockk<Context> { every { getString(any()) } returns "Generation" }
    private val notification = mockk<Notification>()
    private val notifications = mockk<PushNotificationManager>(relaxUnitFun = true) {
        every { createNotification(any<String>(), any(), any()) } returns notification
        every { createProgressNotification(any(), any(), any()) } returns notification
    }
    private val preferences = mockk<PreferenceManager> {
        every { source } returns ServerSource.HUGGING_FACE
    }
    private val textGeneration = mockk<TextToImageUseCase>()
    private val imageGeneration = mockk<ImageToImageUseCase>()
    private val payloads = mockk<GenerationWorkPayloadStore>()
    private val cleanup = mockk<GenerationWorkPayloadCleanup>(relaxUnitFun = true)
    private val observer = mockk<BackgroundWorkObserver>(relaxUnitFun = true) {
        every { publishForOwner(id.toString(), any()) } answers {
            secondArg<() -> Unit>().invoke()
            true
        }
    }
    private val interrupt = mockk<InterruptWorkerGenerationUseCase>(relaxUnitFun = true)
    private val remoteProgress = mockk<RemoteGenerationProgressGateway>()
    private val easyDiffusionProgress = mockk<ObserveEasyDiffusionProgressUseCase>()
    private val hordeProgress = mockk<ObserveHordeProcessStatusUseCase>()
    private val nativeProgress = mockk<NativeGenerationGateway>()

    @Test
    fun `given queued text work belongs to a superseded worker, the worker starts, expected it to leave payload and status alone`() =
        runTest {
            // Given
            every { observer.publishForOwner(any(), any()) } returns false
            val worker = textWorker()

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.failure(), result)
            verify(exactly = 0) { payloads.read(any(), any(), any()) }
            verify(exactly = 0) { observer.refreshStatus() }
            coVerify(exactly = 0) { textGeneration(any()) }
            coVerify(exactly = 0) { cleanup.complete(any(), any()) }
        }

    @Test
    fun `given immutable text work, generation succeeds, expected captured provider owner keys and terminal cleanup`() =
        runTest {
            // Given
            val payload = textWorkPayload.copy(sourceSnapshot = ServerSource.HUGGING_FACE)
            val image = mockk<AiGenerationResult>()
            var nativeAttemptKeys = emptyList<String>()
            var remoteOwner: String? = null
            every {
                payloads.read(
                    id.toString(),
                    Constants.FILE_TEXT_TO_IMAGE,
                    true
                )
            } returns payload.toByteArray()
            coEvery { textGeneration(payload) } coAnswers {
                val workContext = currentCoroutineContext()
                val nativeOwner = checkNotNull(workContext[NativeGenerationOwner])
                nativeAttemptKeys = List(2) { nativeOwner.nextKey() }
                remoteOwner = workContext[EasyDiffusionWorkOwner]?.id
                listOf(image)
            }
            val worker = textWorker()

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.success(), result)
            assertEquals(listOf("$id:0", "$id:1"), nativeAttemptKeys)
            assertEquals(id.toString(), remoteOwner)
            verify(exactly = 1) { observer.postSuccessSignal(listOf(image)) }
            coVerify(exactly = 1) { cleanup.complete(id, false) }
        }

    @Test
    fun `given queued text work with no stored payload, the worker starts, expected an observable failure and cleanup`() =
        runTest {
            // Given
            val failure = IOException("Generation snapshot missing")
            every {
                payloads.read(
                    id.toString(),
                    Constants.FILE_TEXT_TO_IMAGE,
                    true
                )
            } throws failure
            val worker = textWorker()

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.failure(), result)
            verify(exactly = 1) { observer.postFailedSignal(failure) }
            coVerify(exactly = 0) { textGeneration(any()) }
            coVerify(exactly = 1) { cleanup.complete(id, false) }
        }

    @Test
    fun `given interrupted ONNX text work, WorkManager recreates the worker, expected no implicit native replay`() =
        runTest {
            // Given
            val payload = textWorkPayload.copy(sourceSnapshot = ServerSource.LOCAL_MICROSOFT_ONNX)
            every {
                payloads.read(
                    id.toString(),
                    Constants.FILE_TEXT_TO_IMAGE,
                    true
                )
            } returns payload.toByteArray()
            val worker = textWorker(attempts = 1)

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.failure(), result)
            verify { observer.postFailedSignal(match { it.message == "Interrupted native work requires an explicit retry." }) }
            coVerify(exactly = 0) { textGeneration(any()) }
            coVerify(exactly = 1) { cleanup.complete(id, false) }
        }

    @Test
    fun `given an inpainting request queued before immutable storage, the provider processes it, expected legacy payload and owner preserved`() =
        runTest {
            // Given
            val payload = imageWorkPayload.copy(sourceSnapshot = ServerSource.HUGGING_FACE)
            val image = mockk<AiGenerationResult>()
            var owner: String? = null
            every {
                payloads.read(
                    id.toString(),
                    Constants.FILE_IMAGE_TO_IMAGE,
                    false
                )
            } returns payload.toByteArray()
            coEvery { imageGeneration(payload) } coAnswers {
                owner = currentCoroutineContext()[EasyDiffusionWorkOwner]?.id
                listOf(image)
            }
            val worker = imageWorker(hasSnapshot = false)

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.success(), result)
            assertEquals(id.toString(), owner)
            verify(exactly = 1) { observer.postSuccessSignal(listOf(image)) }
            coVerify(exactly = 1) { cleanup.complete(id, false) }
        }

    @Test
    fun `given image work with an unreadable serialized request, the worker starts, expected parse failure without provider dispatch`() =
        runTest {
            // Given
            every {
                payloads.read(
                    id.toString(),
                    Constants.FILE_IMAGE_TO_IMAGE,
                    true
                )
            } returns byteArrayOf()
            val worker = imageWorker()
            val failure = mutableListOf<Throwable>()

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.failure(), result)
            verify(exactly = 1) { observer.postFailedSignal(capture(failure)) }
            assertNotNull(failure.single().message)
            coVerify(exactly = 0) { imageGeneration(any()) }
            coVerify(exactly = 1) { cleanup.complete(id, false) }
        }

    @Test
    fun `given a valid inpainting request, the provider rejects it, expected its error published before cleanup`() =
        runTest {
            // Given
            val payload = imageWorkPayload.copy(sourceSnapshot = ServerSource.HUGGING_FACE)
            val failure = IOException("Provider request rejected")
            every {
                payloads.read(
                    id.toString(),
                    Constants.FILE_IMAGE_TO_IMAGE,
                    true
                )
            } returns payload.toByteArray()
            coEvery { imageGeneration(payload) } throws failure
            val worker = imageWorker()

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.failure(), result)
            coVerifyOrder {
                observer.postFailedSignal(match { it is IOException && it.message == failure.message })
                cleanup.complete(id, false)
            }
        }

    @Test
    fun `given text generation is interrupted while running, cancellation propagates, expected worker owned cancellation and cleanup`() =
        runTest {
            // Given
            val payload = textWorkPayload.copy(sourceSnapshot = ServerSource.HUGGING_FACE)
            val failure = CancellationException("User cancelled")
            every {
                payloads.read(
                    id.toString(),
                    Constants.FILE_TEXT_TO_IMAGE,
                    true
                )
            } returns payload.toByteArray()
            coEvery { textGeneration(payload) } throws failure
            val worker = textWorker()

            // When
            val result = runCatching { worker.doWork() }

            // Then
            val thrown = result.exceptionOrNull()
            assertTrue(thrown is CancellationException)
            assertEquals(failure.message, thrown?.message)
            coVerify(exactly = 1) { interrupt(ServerSource.HUGGING_FACE, id.toString()) }
            verify(exactly = 1) { observer.postCancelSignal() }
            coVerify(exactly = 1) { cleanup.complete(id, false) }
        }

    @Test
    fun `given a SwarmUI worker, the progress feed includes other owners and providers, expected only this request's percentage published`() =
        runTest {
            // Given
            val progress = observePercentage()
            val payload = textWorkPayload.copy(sourceSnapshot = ServerSource.SWARM_UI)
            every { remoteProgress.observe() } returns flowOf(
                listOf(
                    RemoteGenerationProgress(ServerSource.SWARM_UI, id.toString(), 45),
                    RemoteGenerationProgress(ServerSource.SWARM_UI, "superseded-worker", 93),
                    RemoteGenerationProgress(ServerSource.AUTOMATIC1111, id.toString(), 75),
                )
            )
            val worker = textWorkerWithProgress(payload, progress)

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.success(), result)
            assertEquals(45, progress.await())
            verify(exactly = 1) { observer.postProgressMessage(any(), any(), 45) }
            verify(exactly = 1) { observer.postProgressMessage(any(), any(), any()) }
        }

    @Test
    fun `given a queued Easy Diffusion worker, idle foreign and own statuses arrive, expected only its own indeterminate progress`() =
        runTest {
            // Given
            val progress = observePercentage()
            val payload = textWorkPayload.copy(sourceSnapshot = ServerSource.EASY_DIFFUSION)
            every { easyDiffusionProgress() } returns flowOf(
                EasyDiffusionProgress(step = 4, totalSteps = 5, ownerId = id.toString()),
                EasyDiffusionProgress(
                    step = 2,
                    totalSteps = 5,
                    isRunning = true,
                    ownerId = "other"
                ),
                EasyDiffusionProgress(isRunning = true, ownerId = id.toString()),
            )
            val worker = textWorkerWithProgress(payload, progress)

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.success(), result)
            assertEquals(null, progress.await())
            verify(exactly = 1) { observer.postProgressMessage(any(), any(), any()) }
        }

    @Test
    fun `given an Easy Diffusion worker sampling an image, a step update arrives, expected current and total steps plus percentage`() =
        runTest {
            // Given
            val progress = observePercentage()
            val payload = textWorkPayload.copy(sourceSnapshot = ServerSource.EASY_DIFFUSION)
            every {
                context.getString(LocalizationR.string.communicating_status_steps, "3", "4")
            } returns "Step 3 of 4"
            every { easyDiffusionProgress() } returns flowOf(
                EasyDiffusionProgress(
                    step = 3,
                    totalSteps = 4,
                    isRunning = true,
                    ownerId = id.toString()
                )
            )
            val worker = textWorkerWithProgress(payload, progress)

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.success(), result)
            assertEquals(75, progress.await())
            verify(exactly = 1) { observer.postProgressMessage(any(), "Step 3 of 4", 75) }
        }

    @Test
    fun `given a Stable Diffusion cpp worker is denoising, the last step arrives, expected the displayed percentage capped at completion`() =
        runTest {
            // Given
            val progress = observePercentage()
            val payload =
                textWorkPayload.copy(sourceSnapshot = ServerSource.LOCAL_STABLE_DIFFUSION_CPP)
            every {
                context.getString(LocalizationR.string.communicating_status_steps, "11", "10")
            } returns "Step 11 of 10"
            every { nativeProgress.observeStage(NativeGenerationEngine.SDCPP) } returns
                    flowOf(NativeGenerationStage.DENOISING)
            every { nativeProgress.observeStatus(NativeGenerationEngine.SDCPP) } returns
                    flowOf(LocalDiffusionStatus(current = 11, total = 10))
            val worker = textWorkerWithProgress(payload, progress)

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.success(), result)
            assertEquals(100, progress.await())
            verify(exactly = 1) {
                observer.postProgressMessage(
                    any(),
                    "Generation\nStep 11 of 10",
                    100
                )
            }
        }

    @Test
    fun `given a MediaPipe worker reports raw sampling counts, progress is published, expected indeterminate percent for that engine`() =
        runTest {
            // Given
            val progress = observePercentage()
            val payload =
                textWorkPayload.copy(sourceSnapshot = ServerSource.LOCAL_GOOGLE_MEDIA_PIPE)
            every {
                context.getString(LocalizationR.string.communicating_status_steps, "2", "5")
            } returns "Step 2 of 5"
            every { nativeProgress.observeStage(NativeGenerationEngine.MEDIA_PIPE) } returns
                    flowOf(NativeGenerationStage.DENOISING)
            every { nativeProgress.observeStatus(NativeGenerationEngine.MEDIA_PIPE) } returns
                    flowOf(LocalDiffusionStatus(current = 2, total = 5))
            val worker = textWorkerWithProgress(payload, progress)

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.success(), result)
            assertEquals(null, progress.await())
            verify(exactly = 1) { observer.postProgressMessage(any(), any(), any()) }
        }

    @Test
    fun `given a Horde worker is queued, wait and queue position arrive, expected both shown in active work status`() =
        runTest {
            // Given
            val progress = CompletableDeferred<String>()
            val payload = textWorkPayload.copy(sourceSnapshot = ServerSource.HORDE)
            every { hordeProgress() } returns flowOf(
                HordeProcessStatus(
                    waitTimeSeconds = 83,
                    queuePosition = 9
                )
            )
            every {
                context.getString(LocalizationR.string.communicating_status_queue, "9")
            } returns "Queue position 9"
            every {
                context.getString(LocalizationR.string.communicating_wait_time, any())
            } returns "Estimated wait 83 seconds"
            every {
                observer.postStatusMessage(
                    any(),
                    match { it.startsWith("Queue position") })
            } answers {
                progress.complete(secondArg())
            }
            val worker = textWorkerWithProgress(payload, progress)

            // When
            val result = worker.doWork()

            // Then
            assertEquals(Result.success(), result)
            assertEquals("Queue position 9\nEstimated wait 83 seconds", progress.await())
        }

    @Test
    fun `given remote text generation lost observer ownership, cancellation arrives, expected replacement remains uninterrupted`() =
        runTest {
            // Given
            val payload = textWorkPayload.copy(sourceSnapshot = ServerSource.HUGGING_FACE)
            every {
                payloads.read(
                    id.toString(),
                    Constants.FILE_TEXT_TO_IMAGE,
                    true
                )
            } returns payload.toByteArray()
            coEvery { textGeneration(payload) } coAnswers {
                every { observer.publishForOwner(id.toString(), any()) } returns false
                throw CancellationException("Superseded worker")
            }
            val worker = textWorker()

            // When
            val result = runCatching { worker.doWork() }

            // Then
            assertTrue(result.exceptionOrNull() is CancellationException)
            coVerify(exactly = 0) { interrupt(any(), any()) }
            verify(exactly = 0) { observer.postCancelSignal() }
            coVerify(exactly = 1) { cleanup.complete(id, false) }
        }

    /**
     * Records the first progress update published by the worker's separate observation coroutine.
     *
     * @author Dmitriy Moroz
     */
    private fun observePercentage(): CompletableDeferred<Int?> {
        val progress = CompletableDeferred<Int?>()
        every { observer.postProgressMessage(any(), any(), any()) } answers {
            progress.complete(thirdArg())
        }
        return progress
    }

    /**
     * Keeps the captured request running until the worker publishes the provider update.
     *
     * @param payload Text generation request persisted by the worker.
     * @param progress Update observed on the worker's real background dispatcher.
     * @author Dmitriy Moroz
     */
    private fun textWorkerWithProgress(
        payload: TextToImagePayload,
        progress: CompletableDeferred<*>
    ) =
        textWorker().also {
            every {
                payloads.read(
                    id.toString(),
                    Constants.FILE_TEXT_TO_IMAGE,
                    true
                )
            } returns payload.toByteArray()
            coEvery { textGeneration(payload) } coAnswers {
                withContext(Dispatchers.Default) { withTimeout(5000) { progress.await() } }
                emptyList()
            }
        }

    /**
     * Creates parameters for a worker as passed by its WorkManager request.
     *
     * @param attempts Number of previous starts of this work ID.
     * @param hasSnapshot Whether the request uses the per-worker file format.
     * @author Dmitriy Moroz
     */
    private fun parameters(attempts: Int, hasSnapshot: Boolean) =
        mockk<WorkerParameters>(relaxed = true) {
            every { id } returns this@GenerationWorkerRequestTest.id
            every { inputData } returns workDataOf(Constants.IMMUTABLE_PAYLOAD to hasSnapshot)
            every { runAttemptCount } returns attempts
        }

    /**
     * Opens a text worker using the same request and progress contracts as WorkManager.
     *
     * @param attempts Number of previous starts of this work ID.
     * @author Dmitriy Moroz
     */
    private fun textWorker(attempts: Int = 0) = TextToImageTask(
        context = context,
        workerParameters = parameters(attempts, hasSnapshot = true),
        pushNotificationManager = notifications,
        activityIntentProvider = mockk(),
        observeHordeProcessStatusUseCase = hordeProgress,
        remoteGenerationProgressGateway = remoteProgress,
        observeEasyDiffusionProgressUseCase = easyDiffusionProgress,
        interruptWorkerGenerationUseCase = interrupt,
        preferenceManager = preferences,
        backgroundWorkObserver = observer,
        textToImageUseCase = textGeneration,
        payloads = payloads,
        payloadCleanup = cleanup,
        nativeGateway = nativeProgress,
    )

    /**
     * Opens an image worker with the persisted payload format selected by the caller.
     *
     * @param hasSnapshot Whether the request uses the per-worker file format.
     * @author Dmitriy Moroz
     */
    private fun imageWorker(hasSnapshot: Boolean = true) = ImageToImageTask(
        context = context,
        workerParameters = parameters(attempts = 0, hasSnapshot = hasSnapshot),
        pushNotificationManager = notifications,
        activityIntentProvider = mockk(),
        preferenceManager = preferences,
        observeHordeProcessStatusUseCase = mockk(),
        remoteGenerationProgressGateway = mockk(),
        observeEasyDiffusionProgressUseCase = mockk(),
        interruptWorkerGenerationUseCase = interrupt,
        backgroundWorkObserver = observer,
        imageToImageUseCase = imageGeneration,
        payloads = payloads,
        payloadCleanup = cleanup,
        nativeGateway = mockk(),
    )
}
