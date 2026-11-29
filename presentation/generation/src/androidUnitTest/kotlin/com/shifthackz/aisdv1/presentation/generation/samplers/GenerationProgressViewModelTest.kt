package com.shifthackz.aisdv1.presentation.generation.samplers

import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.EasyDiffusionProgress
import com.shifthackz.aisdv1.domain.entity.HordeProcessStatus
import com.shifthackz.aisdv1.domain.entity.LocalDiffusionStatus
import com.shifthackz.aisdv1.domain.entity.RemoteGenerationProgress
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.generation.model.GenerationModal
import com.shifthackz.aisdv1.presentation.generation.preview.GenerationPreviewFixtures
import com.shifthackz.aisdv1.presentation.generation.widget.input.GenerationInputFormEvent
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Drives provider progress through both generation ViewModels after an actual form submission.
 *
 * @param generationType Form whose progress surface is being exercised.
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(Parameterized::class)
class GenerationProgressViewModelTest(private val generationType: AiGenerationResult.Type) {
    private val dispatcher = StandardTestDispatcher()
    private val streams = GenerationProgressStreams()
    private lateinit var fixture: SamplerRecoveryViewModelFixture

    @Before
    fun initialize() {
        Dispatchers.setMain(dispatcher)
        fixture = SamplerRecoveryViewModelFixture(
            type = generationType,
            dispatcher = dispatcher,
            getSamplers = mockk { coEvery { this@mockk.invoke() } returns emptyList() },
            generationProgress = streams,
        )
    }

    @After
    fun close() {
        fixture.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `given SwarmUI is generating from the form, foreground and worker updates arrive, expected only foreground provider progress`() =
        runTest {
            // Given
            start(ServerSource.SWARM_UI)

            // When
            streams.remote.value = listOf(
                RemoteGenerationProgress(ServerSource.SWARM_UI, null, 36),
                RemoteGenerationProgress(ServerSource.SWARM_UI, "background-work", 91),
                RemoteGenerationProgress(ServerSource.AUTOMATIC1111, null, 78),
            )
            advanceUntilIdle()

            // Then
            val modal = fixture.modal as GenerationModal.Generating
            assertEquals(LocalDiffusionStatus(36, 100), modal.status)
            assertTrue(modal.isOverallProgress)
            assertTrue(fixture.errors.isEmpty())
        }

    @Test
    fun `given AUTOMATIC1111 progress is determinate, its tracked job leaves the feed, expected ongoing dialog returns to indeterminate`() =
        runTest {
            // Given
            start(ServerSource.AUTOMATIC1111)
            streams.remote.value =
                listOf(RemoteGenerationProgress(ServerSource.AUTOMATIC1111, null, 50))
            advanceUntilIdle()
            assertEquals(
                LocalDiffusionStatus(50, 100),
                (fixture.modal as GenerationModal.Generating).status
            )

            // When
            streams.remote.value = emptyList()
            advanceUntilIdle()

            // Then
            assertNull((fixture.modal as GenerationModal.Generating).status)
        }

    @Test
    fun `given Easy Diffusion is waiting for sampling, queued then sample updates arrive, expected indeterminate progress replaced by step counts`() =
        runTest {
            // Given
            start(ServerSource.EASY_DIFFUSION)
            streams.easyDiffusion.value = EasyDiffusionProgress(isRunning = true)
            advanceUntilIdle()
            assertNull((fixture.modal as GenerationModal.Generating).status)

            // When
            streams.easyDiffusion.value =
                EasyDiffusionProgress(step = 3, totalSteps = 8, isRunning = true)
            advanceUntilIdle()

            // Then
            val modal = fixture.modal as GenerationModal.Generating
            assertEquals(LocalDiffusionStatus(3, 8), modal.status)
            assertTrue(modal.canCancel)
        }

    @Test
    fun `given Easy Diffusion form generation is cancelled, a later sampling update arrives, expected generation dialog remains closed`() =
        runTest {
            // Given
            start(ServerSource.EASY_DIFFUSION)
            fixture.cancel()
            advanceUntilIdle()

            // When
            streams.easyDiffusion.value =
                EasyDiffusionProgress(step = 7, totalSteps = 8, isRunning = true)
            advanceUntilIdle()

            // Then
            assertEquals(GenerationModal.None, fixture.modal)
            assertTrue(fixture.errors.isEmpty())
        }

    @Test
    fun `given Horde is communicating, its queue status arrives, expected queue position and wait time retained in dialog`() =
        runTest {
            // Given
            start(ServerSource.HORDE)
            val queued = HordeProcessStatus(waitTimeSeconds = 80, queuePosition = 10)

            // When
            streams.horde.value = queued
            advanceUntilIdle()

            // Then
            assertEquals(
                queued,
                (fixture.modal as GenerationModal.Communicating).hordeProcessStatus
            )
        }

    @Test
    fun `given Core ML is sampling, its step feed produces a new value, expected progress updated only for that generation`() =
        runTest {
            // Given
            start(ServerSource.LOCAL_APPLE_CORE_ML)
            val sampling = LocalDiffusionStatus(current = 6, total = 16)

            // When
            streams.coreMl.value = sampling
            advanceUntilIdle()

            // Then
            assertEquals(sampling, (fixture.modal as GenerationModal.Generating).status)
        }

    /**
     * Loads the provider selection, edits the form, and initiates its regular Generate action.
     *
     * @param source Provider whose running progress stream will be used.
     * @author Dmitriy Moroz
     */
    private fun TestScope.start(source: ServerSource) {
        every { fixture.preferences.source } returns source
        fixture.settings.value = fixture.settings.value.copy(source = source)
        advanceUntilIdle()
        fixture.process(GenerationInputFormEvent.UpdatePrompt("Watercolor forest"))
        fixture.generate(GenerationPreviewFixtures.ImageBase64)
        advanceUntilIdle()
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun forms(): List<AiGenerationResult.Type> = listOf(
            AiGenerationResult.Type.TEXT_TO_IMAGE,
            AiGenerationResult.Type.IMAGE_TO_IMAGE,
        )
    }
}
