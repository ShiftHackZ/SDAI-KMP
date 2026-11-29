package com.shifthackz.aisdv1.work

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.Operation
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.work.mappers.toByteArray
import com.shifthackz.aisdv1.work.mappers.toImageToImagePayload
import com.shifthackz.aisdv1.work.mappers.toTextToImagePayload
import com.shifthackz.aisdv1.work.task.ImageToImageTask
import com.shifthackz.aisdv1.work.task.TextToImageTask
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies queue ownership, serialized requests and cancellation ordering at the WorkManager boundary.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BackgroundTaskManagerImplTest {
    private val work = mockk<WorkManager>()
    private val payloads = mockk<GenerationWorkPayloadStore>(relaxUnitFun = true)
    private val observer = mockk<BackgroundWorkObserver>(relaxUnitFun = true)
    private val operation = mockk<Operation> {
        every { result.get() } returns Operation.SUCCESS
    }
    private val requests = mutableListOf<OneTimeWorkRequest>()

    @Test
    fun `given submitted text generation, the worker is scheduled, expected serialized snapshot stored before work is admitted`() =
        runTest {
            // Given
            val manager = manager()
            val payload = textWorkPayload
            val bytes = slot<ByteArray>()

            // When
            manager.scheduleTextToImageTask(payload)
            runCurrent()

            // Then
            val request = requests.single()
            val owner = request.id.toString()
            verifyOrder {
                payloads.write(owner, Constants.FILE_TEXT_TO_IMAGE, capture(bytes))
                observer.claimOwner(owner)
                work.enqueueUniqueWork(
                    Constants.TAG_GENERATION,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
            assertEquals(payload, bytes.captured.toTextToImagePayload())
            assertEquals(TextToImageTask::class.java.name, request.workSpec.workerClassName)
            assertTrue(request.workSpec.input.getBoolean(Constants.IMMUTABLE_PAYLOAD, false))
            assertTrue(Constants.TAG_GENERATION in request.tags)
        }

    @Test
    fun `given submitted inpainting, the worker is scheduled, expected mask and provider snapshot owned by image work`() =
        runTest {
            // Given
            val manager = manager()
            val payload = imageWorkPayload
            val bytes = slot<ByteArray>()

            // When
            manager.scheduleImageToImageTask(payload)
            runCurrent()

            // Then
            val request = requests.single()
            verify {
                payloads.write(
                    request.id.toString(),
                    Constants.FILE_IMAGE_TO_IMAGE,
                    capture(bytes)
                )
            }
            assertEquals(payload, bytes.captured.toImageToImagePayload())
            assertEquals(ImageToImageTask::class.java.name, request.workSpec.workerClassName)
            assertTrue(request.workSpec.input.getBoolean(Constants.IMMUTABLE_PAYLOAD, false))
        }

    @Test
    fun `given saved text work, generation is retried after a previous submission, expected fresh worker ownership with stored inputs`() =
        runTest {
            // Given
            val manager = manager()
            val previous = textWorkPayload
            val retry =
                previous.copy(prompt = "Morning mist", sourceSnapshot = ServerSource.SWARM_UI)
            every { payloads.latest(Constants.FILE_TEXT_TO_IMAGE) } returns retry.toByteArray()
            manager.scheduleTextToImageTask(previous)
            runCurrent()
            val originalOwner = requests.single().id
            val bytes = slot<ByteArray>()

            // When
            val accepted = manager.retryLastTextToImageTask()
            runCurrent()

            // Then
            val request = requests.last()
            assertTrue(accepted.isSuccess)
            assertEquals(2, requests.size)
            assertNotEquals(originalOwner, request.id)
            verify {
                payloads.write(
                    request.id.toString(),
                    Constants.FILE_TEXT_TO_IMAGE,
                    capture(bytes)
                )
            }
            assertEquals(retry, bytes.captured.toTextToImagePayload())
        }

    @Test
    fun `given saved image work, generation is retried, expected image worker with original inpainting inputs`() =
        runTest {
            // Given
            val manager = manager()
            val retry = imageWorkPayload
            every { payloads.latest(Constants.FILE_IMAGE_TO_IMAGE) } returns retry.toByteArray()
            val bytes = slot<ByteArray>()

            // When
            val accepted = manager.retryLastImageToImageTask()
            runCurrent()

            // Then
            val request = requests.single()
            assertTrue(accepted.isSuccess)
            assertEquals(ImageToImageTask::class.java.name, request.workSpec.workerClassName)
            verify {
                payloads.write(
                    request.id.toString(),
                    Constants.FILE_IMAGE_TO_IMAGE,
                    capture(bytes)
                )
            }
            assertEquals(retry, bytes.captured.toImageToImagePayload())
        }

    @Test
    fun `given two submissions before admission runs, both are dispatched, expected only the latest request admitted`() =
        runTest {
            // Given
            val manager = manager()
            val latest = textWorkPayload.copy(prompt = "Morning mist")
            val bytes = slot<ByteArray>()

            // When
            manager.scheduleTextToImageTask(textWorkPayload)
            manager.scheduleTextToImageTask(latest)
            runCurrent()

            // Then
            verify(exactly = 1) {
                payloads.write(
                    requests.single().id.toString(),
                    Constants.FILE_TEXT_TO_IMAGE,
                    capture(bytes)
                )
            }
            assertEquals(latest, bytes.captured.toTextToImagePayload())
        }

    @Test
    fun `given a pending generation is cancelled and a new one is submitted, dispatch runs, expected cancellation before fresh admission`() =
        runTest {
            // Given
            val manager = manager()
            val latest = textWorkPayload.copy(prompt = "Morning mist")
            every { work.cancelAllWork() } returns operation
            val bytes = slot<ByteArray>()

            // When
            manager.scheduleTextToImageTask(textWorkPayload)
            val accepted = manager.cancelAll()
            manager.scheduleTextToImageTask(latest)
            runCurrent()

            // Then
            assertTrue(accepted.isSuccess)
            val request = requests.single()
            verifyOrder {
                work.cancelAllWork()
                payloads.prune(emptySet())
                payloads.write(request.id.toString(), Constants.FILE_TEXT_TO_IMAGE, capture(bytes))
                work.enqueueUniqueWork(
                    Constants.TAG_GENERATION,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
            assertEquals(latest, bytes.captured.toTextToImagePayload())
        }

    @Test
    fun `given active and finished work records, cancellation completes, expected pruning to retain only active request identities`() =
        runTest {
            // Given
            val manager = manager()
            val active = UUID.randomUUID()
            every { work.cancelAllWork() } returns operation
            every { work.getWorkInfosByTag(Constants.TAG_GENERATION).get() } returns listOf(
                mockk<WorkInfo> { every { state } returns WorkInfo.State.SUCCEEDED },
                mockk<WorkInfo> { every { state } returns WorkInfo.State.CANCELLED },
                mockk<WorkInfo> {
                    every { state } returns WorkInfo.State.RUNNING
                    every { id } returns active
                },
            )

            // When
            manager.cancelAll()
            runCurrent()

            // Then
            verify(exactly = 1) { payloads.prune(setOf(active.toString())) }
        }

    @Test
    fun `given payload storage has failed, admission completes, expected failure reported without claiming work`() =
        runTest {
            // Given
            val manager = manager()
            val failure = IOException("Work cache full")
            every { payloads.write(any(), any(), any()) } throws failure

            // When
            manager.scheduleTextToImageTask(textWorkPayload)
            runCurrent()

            // Then
            verify(exactly = 1) { observer.postFailedSignal(failure) }
            verify(exactly = 0) { observer.claimOwner(any()) }
            assertTrue(requests.isEmpty())
        }

    @Test
    fun `given WorkManager cannot cancel existing requests, cancellation completes, expected failure reported without pruning`() =
        runTest {
            // Given
            val manager = manager()
            val failure = IllegalStateException("Work database closed")
            every { work.cancelAllWork().result.get() } throws failure

            // When
            manager.cancelAll()
            runCurrent()

            // Then
            verify(exactly = 1) { observer.postFailedSignal(failure) }
            verify(exactly = 0) { payloads.prune(any()) }
        }

    /**
     * Builds the production dispatcher with a virtual scheduling scope and a controlled WorkManager boundary.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.manager(): BackgroundTaskManagerImpl {
        every { work.enqueueUniqueWork(any(), any(), capture(requests)) } returns operation
        every { work.getWorkInfosByTag(Constants.TAG_GENERATION).get() } returns emptyList()
        return BackgroundTaskManagerImpl({ work }, payloads, observer, this)
    }
}
