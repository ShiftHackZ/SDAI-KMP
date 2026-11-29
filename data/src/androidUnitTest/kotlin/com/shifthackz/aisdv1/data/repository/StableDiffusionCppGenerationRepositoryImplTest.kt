package com.shifthackz.aisdv1.data.repository

import com.shifthackz.aisdv1.data.local.DownloadableModelFileStore
import com.shifthackz.aisdv1.data.mocks.mockLocalAiModel
import com.shifthackz.aisdv1.data.mocks.mockTextToImagePayload
import com.shifthackz.aisdv1.domain.datasource.DownloadableModelDataSource
import com.shifthackz.aisdv1.domain.datasource.GenerationResultDataSource
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.LocalDiffusionStatus
import com.shifthackz.aisdv1.domain.feature.sdxl.StableDiffusionCpp
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Checks SDCPP model path resolution and propagation of native output, progress and errors.
 *
 * @author Dmitriy Moroz
 */
class StableDiffusionCppGenerationRepositoryImplTest {
    private val diffusion = mockk<StableDiffusionCpp>()
    private val models = mockk<DownloadableModelDataSource.Local>()
    private val files = mockk<DownloadableModelFileStore>()
    private val results = mockk<GenerationResultDataSource.Local>()
    private val preferences = mockk<PreferenceManager>(relaxed = true)
    private val work = mockk<BackgroundWorkObserver> {
        every { hasActiveTasks() } returns false
    }
    private val repository = StableDiffusionCppGenerationRepositoryImpl(
        mediaStoreGateway = mockk(),
        localDataSource = results,
        backgroundWorkObserver = work,
        preferenceManager = preferences,
        stableDiffusionCpp = diffusion,
        downloadableLocalDataSource = models,
        modelFileStore = files,
    )

    @Test
    fun `given SDCPP catalog model, generation completes, expected downloaded path and catalog model name retained`() =
        runTest {
            // Given
            val model =
                mockLocalAiModel.copy(id = "sdxl-light", name = "SDXL Light", downloaded = true)
            val payload = mockTextToImagePayload.copy(seed = "14818")
            coEvery { models.getSelectedSdxl() } returns model
            every { files.resolvePath(model) } returns "/catalog/sdxl-light"
            coEvery { diffusion.process(payload, "/catalog/sdxl-light") } returns "c2R4bC1vdXRwdXQ="

            // When
            val result = repository.generateFromText(payload)

            // Then
            assertEquals("c2R4bC1vdXRwdXQ=", result.image)
            assertEquals(payload.seed, result.seed)
            assertEquals("SDXL Light", result.modelName)
            verify(exactly = 0) { files.resolveSingleFilePath(any()) }
        }

    @Test
    fun `given SDCPP custom model selection, generation requested, expected custom file path resolved and provider failure retained`() =
        runTest {
            // Given
            val model = LocalAiModel.CustomSdxl.copy(downloaded = true)
            coEvery { models.getSelectedSdxl() } returns model
            every { preferences.localSdxlCustomModelPath } returns "content://selected/model"
            every { files.resolveSingleFilePath("content://selected/model") } returns "/selected/custom.safetensors"
            val failure = IllegalStateException("Model could not be loaded")
            coEvery {
                diffusion.process(
                    mockTextToImagePayload,
                    "/selected/custom.safetensors"
                )
            } throws failure

            // When
            val error =
                runCatching { repository.generateFromText(mockTextToImagePayload) }.exceptionOrNull()

            // Then
            assertEquals(failure::class, error?.let { it::class })
            assertEquals(failure.message, error?.message)
            verify(exactly = 0) { files.resolvePath(any()) }
            coVerify(exactly = 0) { results.insert(any()) }
        }

    @Test
    fun `given SDCPP catalog download incomplete, generation requested, expected model rejected before resolving files`() =
        runTest {
            // Given
            coEvery { models.getSelectedSdxl() } returns mockLocalAiModel.copy(downloaded = false)

            // When
            val failure =
                runCatching { repository.generateFromText(mockTextToImagePayload) }.exceptionOrNull()

            // Then
            assertEquals("Model not downloaded.", failure?.message)
            verify(exactly = 0) { files.resolvePath(any()) }
            coVerify(exactly = 0) { diffusion.process(any(), any()) }
        }

    @Test
    fun `given running SDCPP generation, progress observed and cancellation requested, expected native operations reached`() =
        runTest {
            // Given
            val progress = LocalDiffusionStatus(4, 15)
            every { diffusion.observeStatus() } returns flowOf(progress)
            coEvery { diffusion.interrupt() } returns Unit

            // When
            val observed = repository.observeStatus().toList()
            repository.interruptGeneration()

            // Then
            assertEquals(listOf(progress), observed)
            coVerify(exactly = 1) { diffusion.interrupt() }
        }
}
