package com.shifthackz.aisdv1.work

import com.shifthackz.aisdv1.core.common.file.FileProviderDescriptor
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.work.mappers.toByteArray
import com.shifthackz.aisdv1.work.mappers.toTextToImagePayload
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks durable worker snapshots and retry slots using the application payload codec and Android AtomicFile.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class GenerationWorkPayloadStoreTest {
    @get:Rule
    val files = TemporaryFolder()

    private val first = "00000000-0000-0000-0000-000000000001"
    private val second = "00000000-0000-0000-0000-000000000002"
    private val retryKey = Constants.FILE_TEXT_TO_IMAGE
    private val original = textWorkPayload

    @Test
    fun `given two queued generations, the later payload updates retry, expected each worker reads its own snapshot`() {
        // Given
        val store = payloadStore()
        val payload = original.copy(prompt = "Mountain sunrise, fine-grained detail. ".repeat(400))
        val next = original.copy(prompt = "Ocean view", sourceSnapshot = ServerSource.SWARM_UI)

        // When
        store.write(first, retryKey, payload.toByteArray())
        store.write(second, retryKey, next.toByteArray())

        // Then
        val recreated = payloadStore()
        assertEquals(
            payload,
            recreated.read(first, retryKey, hasImmutablePayload = true).toTextToImagePayload()
        )
        assertEquals(
            next,
            recreated.read(second, retryKey, hasImmutablePayload = true).toTextToImagePayload()
        )
        assertEquals(next, recreated.latest(retryKey).toTextToImagePayload())
    }

    @Test
    fun `given work queued before immutable snapshots, it reads the legacy slot, expected original stored request decoded`() {
        // Given
        val store = payloadStore()
        store.write(first, retryKey, original.toByteArray())

        // When
        val restored =
            store.read(second, retryKey, hasImmutablePayload = false).toTextToImagePayload()

        // Then
        assertEquals(original, restored)
    }

    @Test
    fun `given a missing immutable snapshot and another job in the retry slot, the worker reads, expected failure instead of replaying another job`() {
        // Given
        val store = payloadStore()
        store.write(first, retryKey, original.toByteArray())

        // When
        assertThrows(IllegalArgumentException::class.java) {
            store.read(
                second,
                retryKey,
                hasImmutablePayload = true
            )
        }

        // Then
        assertEquals(original, store.latest(retryKey).toTextToImagePayload())
    }

    @Test
    fun `given active and inactive worker snapshots, pruning runs, expected only inactive work removed and retry retained`() {
        // Given
        val store = payloadStore()
        val latest = original.copy(seed = "88")
        store.write(first, retryKey, original.toByteArray())
        store.write(second, retryKey, latest.toByteArray())
        val marker =
            files.root.resolve("work/cache-marker.bin").apply { writeText("private cache marker") }

        // When
        store.prune(setOf(first))

        // Then
        assertEquals(
            original,
            store.read(first, retryKey, hasImmutablePayload = true).toTextToImagePayload()
        )
        assertFalse(files.root.resolve("work/$second.bin").exists())
        assertEquals(latest, store.latest(retryKey).toTextToImagePayload())
        assertTrue(marker.isFile)
    }

    @Test
    fun `given a terminal generation, its snapshot is deleted, expected latest retry and another worker preserved`() {
        // Given
        val store = payloadStore()
        val next = original.copy(seed = "88")
        store.write(first, retryKey, original.toByteArray())
        store.write(second, retryKey, next.toByteArray())

        // When
        store.delete(first)

        // Then
        assertFalse(files.root.resolve("work/$first.bin").exists())
        assertEquals(
            next,
            store.read(second, retryKey, hasImmutablePayload = true).toTextToImagePayload()
        )
        assertEquals(next, store.latest(retryKey).toTextToImagePayload())
    }

    @Test
    fun `given a saved retry request, a new empty payload is rejected, expected prior retry and active work retained`() {
        // Given
        val store = payloadStore()
        store.write(first, retryKey, original.toByteArray())

        // When
        assertThrows(IllegalArgumentException::class.java) {
            store.write(
                second,
                retryKey,
                byteArrayOf()
            )
        }

        // Then
        assertFalse(files.root.resolve("work/$second.bin").exists())
        assertEquals(
            original,
            store.read(first, retryKey, hasImmutablePayload = true).toTextToImagePayload()
        )
        assertEquals(original, store.latest(retryKey).toTextToImagePayload())
    }

    /**
     * Opens the production snapshot store with its work cache inside this test's temporary directory.
     *
     * @author Dmitriy Moroz
     */
    private fun payloadStore() = FileGenerationWorkPayloadStore(
        mockk<FileProviderDescriptor> {
            every { workCacheDirPath } returns files.root.resolve("work").absolutePath
        },
    )
}
