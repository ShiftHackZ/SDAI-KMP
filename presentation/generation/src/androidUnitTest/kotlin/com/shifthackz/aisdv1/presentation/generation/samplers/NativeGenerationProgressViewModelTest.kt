package com.shifthackz.aisdv1.presentation.generation.samplers

import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.LocalDiffusionStatus
import com.shifthackz.aisdv1.domain.entity.NativeGenerationEngine
import com.shifthackz.aisdv1.domain.entity.NativeGenerationStage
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
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Verifies that the form follows the child generation engine selected by the provider.
 *
 * @param source Users' active local provider selection.
 * @param engine Worker engine producing stage and sampling callbacks for that provider.
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(Parameterized::class)
class NativeGenerationProgressViewModelTest(
    private val source: ServerSource,
    private val engine: NativeGenerationEngine,
) {
    private val dispatcher = StandardTestDispatcher()
    private val streams = GenerationProgressStreams()
    private lateinit var fixture: SamplerRecoveryViewModelFixture

    @Before
    fun initialize() {
        Dispatchers.setMain(dispatcher)
        fixture = SamplerRecoveryViewModelFixture(
            type = AiGenerationResult.Type.TEXT_TO_IMAGE,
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
    fun `given local text generation is running, multiple native engines publish, expected only selected engine stage and counters`() =
        runTest {
            // Given
            every { fixture.preferences.source } returns source
            fixture.settings.value = fixture.settings.value.copy(source = source)
            advanceUntilIdle()
            fixture.process(GenerationInputFormEvent.UpdatePrompt("Bonsai in sunlight"))
            fixture.generate(GenerationPreviewFixtures.ImageBase64)
            advanceUntilIdle()
            val foreignEngine = NativeGenerationEngine.entries.first { it != engine }
            val sampling = LocalDiffusionStatus(current = 3, total = 8)

            // When
            streams.stages.getValue(engine).value = NativeGenerationStage.DENOISING
            streams.nativeProgress.getValue(engine).value = sampling
            streams.stages.getValue(foreignEngine).value = NativeGenerationStage.WRITING_RESULT
            streams.nativeProgress.getValue(foreignEngine).value = LocalDiffusionStatus(8, 8)
            advanceUntilIdle()

            // Then
            val modal = fixture.modal as GenerationModal.Generating
            assertEquals(engine, modal.nativeEngine)
            assertEquals(NativeGenerationStage.DENOISING, modal.nativeStage)
            assertEquals(sampling, modal.status)
            assertTrue(fixture.errors.isEmpty())
        }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun providers(): List<Array<Any>> = listOf(
            arrayOf(ServerSource.LOCAL_MNN, NativeGenerationEngine.MNN),
            arrayOf(ServerSource.LOCAL_MICROSOFT_ONNX, NativeGenerationEngine.ONNX),
            arrayOf(ServerSource.LOCAL_STABLE_DIFFUSION_CPP, NativeGenerationEngine.SDCPP),
            arrayOf(ServerSource.LOCAL_GOOGLE_MEDIA_PIPE, NativeGenerationEngine.MEDIA_PIPE),
            arrayOf(ServerSource.LOCAL_APPLE_BONSAI, NativeGenerationEngine.BONSAI),
        )
    }
}
