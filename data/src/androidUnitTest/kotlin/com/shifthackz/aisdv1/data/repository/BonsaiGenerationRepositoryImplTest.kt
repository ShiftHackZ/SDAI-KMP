package com.shifthackz.aisdv1.data.repository

import com.shifthackz.aisdv1.core.common.file.FileProviderDescriptor
import com.shifthackz.aisdv1.data.mocks.mockLocalAiModel
import com.shifthackz.aisdv1.data.mocks.mockTextToImagePayload
import com.shifthackz.aisdv1.domain.datasource.DownloadableModelDataSource
import com.shifthackz.aisdv1.domain.datasource.GenerationResultDataSource
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.LocalDiffusionStatus
import com.shifthackz.aisdv1.domain.feature.bonsai.BonsaiDiffusion
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks Bonsai model resolution, native outcome handling and gallery persistence.
 *
 * @author Dmitriy Moroz
 */
class BonsaiGenerationRepositoryImplTest {
    private val diffusion = mockk<BonsaiDiffusion>()
    private val modelStore = mockk<DownloadableModelDataSource.Local>()
    private val results = mockk<GenerationResultDataSource.Local>()
    private val preferences = mockk<PreferenceManager>(relaxed = true)
    private val catalogModel = mockLocalAiModel.copy(
        id = "bonsai-illustration",
        type = LocalAiModel.Type.Bonsai,
        downloaded = true,
    )
    private val payload =
        mockTextToImagePayload.copy(prompt = "Botanical illustration", seed = "679")
    private val repository = BonsaiGenerationRepositoryImpl(
        mediaStoreGateway = mockk(),
        localDataSource = results,
        backgroundWorkObserver = mockk<BackgroundWorkObserver> {
            every { hasActiveTasks() } returns false
        },
        preferenceManager = preferences,
        bonsaiDiffusion = diffusion,
        downloadableLocalDataSource = modelStore,
        fileProviderDescriptor = mockk<FileProviderDescriptor> {
            every { localModelDirPath } returns "/models"
        },
    )

    @Test
    fun `given a downloaded Bonsai model, generation returns an image, expected app-owned model path and submitted metadata retained`() =
        runTest {
            // Given
            coEvery { modelStore.getSelectedBonsai() } returns catalogModel
            coEvery { diffusion.process(payload, "/models/${catalogModel.id}") } returns "aW1hZ2U="

            // When
            val result = repository.generateFromText(payload)

            // Then
            assertEquals(AiGenerationResult.Type.TEXT_TO_IMAGE, result.type)
            assertEquals(payload.prompt, result.prompt)
            assertEquals(payload.seed, result.seed)
            assertEquals(payload.width, result.width)
            assertEquals(payload.height, result.height)
            assertEquals("aW1hZ2U=", result.image)
            coVerify(exactly = 0) { results.insert(any()) }
        }

    @Test
    fun `given a custom Bonsai model uses a selected directory, generation completes, expected the configured path and one saved result`() =
        runTest {
            // Given
            val directory = "/storage/Download/Bonsai"
            val inserted = mutableListOf<AiGenerationResult>()
            every { preferences.localBonsaiCustomModelPath } returns directory
            every { preferences.autoSaveAiResults } returns true
            coEvery { modelStore.getSelectedBonsai() } returns LocalAiModel.CustomBonsai
            coEvery { diffusion.process(payload, directory) } returns "aW1hZ2U="
            coEvery { results.insert(capture(inserted)) } returns 24L

            // When
            val result = repository.generateFromText(payload)

            // Then
            assertEquals(24L, result.id)
            assertEquals(payload.prompt, inserted.single().prompt)
            assertEquals("", inserted.single().inputImage)
            assertEquals("aW1hZ2U=", inserted.single().image)
        }

    @Test
    fun `given the selected Bonsai catalog model is missing locally, generation is requested, expected download failure before native processing`() =
        runTest {
            // Given
            coEvery { modelStore.getSelectedBonsai() } returns catalogModel.copy(downloaded = false)

            // When
            val failure = runCatching { repository.generateFromText(payload) }.exceptionOrNull()

            // Then
            assertEquals("Model not downloaded.", failure?.message)
            coVerify(exactly = 0) { diffusion.process(any(), any()) }
            coVerify(exactly = 0) { results.insert(any()) }
        }

    @Test
    fun `given a Bonsai generation is canceled by its engine, the repository receives cancellation, expected no gallery data persisted`() =
        runTest {
            // Given
            val cancellation = CancellationException("Image generation canceled")
            every { preferences.autoSaveAiResults } returns true
            coEvery { modelStore.getSelectedBonsai() } returns catalogModel
            coEvery { diffusion.process(payload, "/models/${catalogModel.id}") } throws cancellation

            // When
            val failure = runCatching { repository.generateFromText(payload) }.exceptionOrNull()

            // Then
            assertTrue(failure is CancellationException)
            assertEquals(cancellation.message, failure?.message)
            coVerify(exactly = 0) { results.insert(any()) }
        }

    @Test
    fun `given Bonsai generation publishes steps, the caller observes and interrupts it, expected original steps and one runtime interruption`() =
        runTest {
            // Given
            val stages = listOf(LocalDiffusionStatus(1, 4), LocalDiffusionStatus(2, 4))
            every { diffusion.observeStatus() } returns flowOf(*stages.toTypedArray())
            coEvery { diffusion.interrupt() } returns Unit

            // When
            val observed = repository.observeStatus().toList()
            repository.interruptGeneration()

            // Then
            assertEquals(stages, observed)
            coVerify(exactly = 1) { diffusion.interrupt() }
        }
}
