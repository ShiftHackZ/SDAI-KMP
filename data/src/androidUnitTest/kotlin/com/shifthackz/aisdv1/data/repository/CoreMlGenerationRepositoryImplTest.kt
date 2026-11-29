package com.shifthackz.aisdv1.data.repository

import com.shifthackz.aisdv1.core.common.file.FileProviderDescriptor
import com.shifthackz.aisdv1.data.mocks.mockImageToImagePayload
import com.shifthackz.aisdv1.data.mocks.mockLocalAiModel
import com.shifthackz.aisdv1.data.mocks.mockTextToImagePayload
import com.shifthackz.aisdv1.domain.datasource.DownloadableModelDataSource
import com.shifthackz.aisdv1.domain.datasource.GenerationResultDataSource
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.LocalDiffusionStatus
import com.shifthackz.aisdv1.domain.feature.coreml.CoreMlDiffusion
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Verifies selected model admission, inference handoff and result metadata for Core ML.
 *
 * @author Dmitriy Moroz
 */
class CoreMlGenerationRepositoryImplTest {
    private val diffusion = mockk<CoreMlDiffusion>()
    private val modelStore = mockk<DownloadableModelDataSource.Local>()
    private val results = mockk<GenerationResultDataSource.Local>()
    private val preferences = mockk<PreferenceManager>(relaxed = true)
    private val model = mockLocalAiModel.copy(
        id = "coreml-sd15",
        type = LocalAiModel.Type.CoreMl,
        downloaded = true,
    )
    private val files = mockk<FileProviderDescriptor> {
        every { localModelDirPath } returns "/models"
    }
    private val work = mockk<BackgroundWorkObserver> {
        every { hasActiveTasks() } returns false
    }
    private val repository = CoreMlGenerationRepositoryImpl(
        mediaStoreGateway = mockk(),
        localDataSource = results,
        backgroundWorkObserver = work,
        preferenceManager = preferences,
        coreMlDiffusion = diffusion,
        downloadableLocalDataSource = modelStore,
        fileProviderDescriptor = files,
    )

    @Test
    fun `given supported downloaded Core ML model, text generation completes, expected selected path and text metadata`() =
        runTest {
            // Given
            val payload =
                mockTextToImagePayload.copy(prompt = "Botanical illustration", seed = "927")
            coEvery { modelStore.getSelectedCoreMl() } returns model
            coEvery { diffusion.process(payload, "/models/${model.id}") } returns "dGV4dC1pbWFnZQ=="

            // When
            val result = repository.generateFromText(payload)

            // Then
            assertEquals(AiGenerationResult.Type.TEXT_TO_IMAGE, result.type)
            assertEquals(payload.prompt, result.prompt)
            assertEquals(payload.seed, result.seed)
            assertEquals("", result.inputImage)
            assertEquals("dGV4dC1pbWFnZQ==", result.image)
            coVerify(exactly = 0) { results.insert(any()) }
        }

    @Test
    fun `given Core ML image request, generation completes with autosave enabled, expected original and denoising persisted`() =
        runTest {
            // Given
            val payload = mockImageToImagePayload.copy(
                base64Image = "b3JpZ2luYWw=",
                denoisingStrength = 0.45f
            )
            val persisted = mutableListOf<AiGenerationResult>()
            every { preferences.autoSaveAiResults } returns true
            coEvery { modelStore.getSelectedCoreMl() } returns model
            coEvery { diffusion.process(payload, "/models/${model.id}") } returns "b3V0cHV0"
            coEvery { results.insert(capture(persisted)) } returns 123L

            // When
            val result = repository.generateFromImage(payload)

            // Then
            assertEquals(123L, result.id)
            assertEquals(AiGenerationResult.Type.IMAGE_TO_IMAGE, result.type)
            assertEquals(payload.base64Image, persisted.single().inputImage)
            assertEquals(payload.denoisingStrength, persisted.single().denoisingStrength, 0f)
            assertEquals("b3V0cHV0", persisted.single().image)
        }

    @Test
    fun `given unsupported Core ML model, text generation requested, expected model rejected before native processing`() =
        runTest {
            // Given
            coEvery { modelStore.getSelectedCoreMl() } returns model.copy(
                id = "apple-coreml-sdxl-base-original",
            )

            // When
            val failure =
                runCatching { repository.generateFromText(mockTextToImagePayload) }.exceptionOrNull()

            // Then
            assertEquals("Selected Core ML model is not supported.", failure?.message)
            coVerify(exactly = 0) { diffusion.process(mockTextToImagePayload, any()) }
        }

    @Test
    fun `given Core ML catalog model still missing, both generation modes requested, expected download errors before inference`() =
        runTest {
            // Given
            coEvery { modelStore.getSelectedCoreMl() } returns model.copy(downloaded = false)

            // When
            val textError =
                runCatching { repository.generateFromText(mockTextToImagePayload) }.exceptionOrNull()
            val imageError =
                runCatching { repository.generateFromImage(mockImageToImagePayload) }.exceptionOrNull()

            // Then
            assertEquals("Model not downloaded.", textError?.message)
            assertEquals("Model not downloaded.", imageError?.message)
            coVerify(exactly = 0) { diffusion.process(mockTextToImagePayload, any()) }
            coVerify(exactly = 0) { diffusion.process(mockImageToImagePayload, any()) }
        }

    @Test
    fun `given active Core ML work, progress observed and cancellation fails, expected underlying progress and failure forwarded`() =
        runTest {
            // Given
            val progress = listOf(LocalDiffusionStatus(1, 4), LocalDiffusionStatus(2, 4))
            every { diffusion.observeStatus() } returns flowOf(*progress.toTypedArray())
            val failure = IllegalStateException("Native cancellation failed")
            coEvery { diffusion.interrupt() } throws failure

            // When
            val observed = repository.observeStatus().toList()
            val error = runCatching { repository.interruptGeneration() }.exceptionOrNull()

            // Then
            assertEquals(progress, observed)
            assertSame(failure, error)
        }
}
