package com.shifthackz.aisdv1.work

import androidx.work.WorkInfo
import androidx.work.WorkManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Checks safe disposal of immutable generation inputs after a worker completes or is stopped.
 *
 * @author Dmitriy Moroz
 */
class GenerationWorkPayloadCleanupTest {
    private val work = mockk<WorkManager>()
    private val payloads = mockk<GenerationWorkPayloadStore>(relaxUnitFun = true)
    private val cleanup = GenerationWorkPayloadCleanupImpl({ work }, payloads)
    private val id = UUID.randomUUID()

    @Test
    fun `given a worker returned a terminal result, cleanup runs, expected its snapshot deleted without a database lookup`() =
        runTest {
            // Given
            val completedWork = id

            // When
            cleanup.complete(completedWork, isStopped = false)

            // Then
            verify(exactly = 1) { payloads.delete(completedWork.toString()) }
            verify(exactly = 0) { work.getWorkInfoById(any()) }
        }

    @Test
    fun `given a stopped worker is recorded as cancelled, cleanup runs, expected its snapshot deleted`() =
        runTest {
            // Given
            every { work.getWorkInfoById(id).get() } returns mockk<WorkInfo> {
                every { state } returns WorkInfo.State.CANCELLED
            }

            // When
            cleanup.complete(id, isStopped = true)

            // Then
            verify(exactly = 1) { payloads.delete(id.toString()) }
        }

    @Test
    fun `given a stopped worker is still enqueued, cleanup runs, expected its snapshot retained for recreation`() =
        runTest {
            // Given
            every { work.getWorkInfoById(id).get() } returns mockk<WorkInfo> {
                every { state } returns WorkInfo.State.ENQUEUED
            }

            // When
            cleanup.complete(id, isStopped = true)

            // Then
            verify(exactly = 0) { payloads.delete(any()) }
        }

    @Test
    fun `given a stopped worker is missing from persisted state, cleanup runs, expected its snapshot retained`() =
        runTest {
            // Given
            every { work.getWorkInfoById(id).get() } returns null

            // When
            cleanup.complete(id, isStopped = true)

            // Then
            verify(exactly = 0) { payloads.delete(any()) }
        }

    @Test
    fun `given persisted state cannot be read for a stopped worker, cleanup runs, expected uncertainty to preserve the snapshot`() =
        runTest {
            // Given
            every {
                work.getWorkInfoById(id).get()
            } throws IllegalStateException("Work database closed")

            // When
            cleanup.complete(id, isStopped = true)

            // Then
            verify(exactly = 0) { payloads.delete(any()) }
        }
}
