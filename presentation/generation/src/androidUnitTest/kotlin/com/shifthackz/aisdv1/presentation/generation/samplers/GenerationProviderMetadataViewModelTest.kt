package com.shifthackz.aisdv1.presentation.generation.samplers

import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.ForgeModule
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.StableDiffusionModel
import com.shifthackz.aisdv1.domain.usecase.arliai.FetchAndGetArliAiModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.forgemodule.GetForgeModulesUseCase
import com.shifthackz.aisdv1.domain.usecase.sdscript.IsADetailerAvailableUseCase
import com.shifthackz.aisdv1.presentation.generation.widget.input.GenerationInputFormEvent
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Checks provider metadata discovery and reconciliation through both production generation ViewModels.
 *
 * @param generationType Production generation form initialized for each scenario.
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(Parameterized::class)
class GenerationProviderMetadataViewModelTest(private val generationType: AiGenerationResult.Type) {
    private val dispatcher = StandardTestDispatcher()
    private val getArliModels = mockk<FetchAndGetArliAiModelsUseCase>()
    private val getForgeModules = mockk<GetForgeModulesUseCase>()
    private val getADetailerAvailability = mockk<IsADetailerAvailableUseCase>()
    private lateinit var fixture: SamplerRecoveryViewModelFixture

    @Before
    fun initialize() {
        Dispatchers.setMain(dispatcher)
        coEvery { getForgeModules() } returns emptyList()
        coEvery { getADetailerAvailability() } returns false
        fixture = SamplerRecoveryViewModelFixture(
            type = generationType,
            dispatcher = dispatcher,
            getSamplers = mockk { coEvery { this@mockk.invoke() } returns emptyList() },
            getArliModels = getArliModels,
            getForgeModules = getForgeModules,
            getADetailerAvailability = getADetailerAvailability,
        )
    }

    @After
    fun close() {
        fixture.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `given ArliAI settings, the advertised catalog includes fallback names and repeats, expected usable choices and saved model`() =
        runTest {
            // Given
            every { fixture.preferences.arliAiModel } returns "model-name"
            coEvery { getArliModels() } returns listOf(
                model(title = "catalog-title", modelName = "ignored-name"),
                model(modelName = "model-name"),
                model(filename = "file-fallback"),
                model(title = "catalog-title"),
                model(),
            )

            // When
            fixture.settings.value = fixture.settings.value.copy(source = ServerSource.ARLI_AI)
            advanceUntilIdle()

            // Then
            assertEquals(
                listOf("catalog-title", "model-name", "file-fallback"),
                fixture.state.arliAiModels
            )
            assertEquals("model-name", fixture.state.arliAiModel)
            assertTrue(fixture.errors.isEmpty())
        }

    @Test
    fun `given a loaded ArliAI catalog, an unrelated preference changes, expected only one fetch for the active account`() =
        runTest {
            // Given
            coEvery { getArliModels() } returns listOf(model(title = "checkpoint"))
            fixture.settings.value = fixture.settings.value.copy(source = ServerSource.ARLI_AI)
            advanceUntilIdle()

            // When
            fixture.settings.value = fixture.settings.value.copy(providerSelectionRevision = 4L)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { getArliModels() }
            assertEquals(listOf("checkpoint"), fixture.state.arliAiModels)
        }

    @Test
    fun `given an ArliAI catalog is already loaded, the API credential changes, expected new choices and obsolete checkpoint replaced`() =
        runTest {
            // Given
            every { fixture.preferences.arliAiApiKey } returns "initial-account"
            every { fixture.preferences.arliAiModel } returns "old-model"
            coEvery { getArliModels() } returnsMany listOf(
                listOf(model(title = "old-model")),
                listOf(model(title = "replacement-model")),
            )
            fixture.settings.value = fixture.settings.value.copy(source = ServerSource.ARLI_AI)
            advanceUntilIdle()

            // When
            every { fixture.preferences.arliAiApiKey } returns "replacement-account"
            fixture.settings.value = fixture.settings.value.copy(providerSelectionRevision = 2L)
            advanceUntilIdle()

            // Then
            assertEquals(listOf("replacement-model"), fixture.state.arliAiModels)
            assertEquals("replacement-model", fixture.state.arliAiModel)
            coVerify(exactly = 2) { getArliModels() }
        }

    @Test
    fun `given ArliAI model discovery failed, the provider is reselected, expected the failure recorded and retry populates catalog`() =
        runTest {
            // Given
            val failure = IllegalStateException("ArliAI catalog temporarily unavailable")
            coEvery { getArliModels() } throws failure
            fixture.settings.value = fixture.settings.value.copy(source = ServerSource.ARLI_AI)
            advanceUntilIdle()
            assertEquals(failure.message, fixture.errors.single().message)
            assertTrue(fixture.state.arliAiModels.isEmpty())
            fixture.settings.value = fixture.settings.value.copy(source = ServerSource.HORDE)
            advanceUntilIdle()
            coEvery { getArliModels() } returns listOf(model(title = "recovered-model"))

            // When
            fixture.settings.value = fixture.settings.value.copy(source = ServerSource.ARLI_AI)
            advanceUntilIdle()

            // Then
            assertEquals(listOf("recovered-model"), fixture.state.arliAiModels)
            assertEquals("recovered-model", fixture.state.arliAiModel)
            coVerify(exactly = 2) { getArliModels() }
        }

    @Test
    fun `given Forge module metadata is loaded, switching endpoints replaces its catalog, expected only new endpoint modules shown`() =
        runTest {
            // Given
            val initial = ForgeModule("Initial VAE", "/models/initial.safetensors")
            val replacement = ForgeModule("Replacement VAE", "/models/replacement.safetensors")
            coEvery { getForgeModules() } returnsMany listOf(listOf(initial), listOf(replacement))
            advanceUntilIdle()
            assertEquals(listOf(initial), fixture.state.availableForgeModules)
            if (generationType == AiGenerationResult.Type.TEXT_TO_IMAGE) {
                fixture.process(GenerationInputFormEvent.UpdateForgeModules(listOf(initial)))
                assertEquals(listOf(initial), fixture.state.selectedForgeModules)
            }

            // When
            fixture.settings.value =
                fixture.settings.value.copy(serverUrl = "http://forge-second.example.test")
            advanceUntilIdle()

            // Then
            assertEquals(listOf(replacement), fixture.state.availableForgeModules)
            assertTrue(fixture.state.selectedForgeModules.isEmpty())
            coVerify(exactly = 2) { getForgeModules() }
        }

    @Test
    fun `given a Forge endpoint metadata request fails, the first load completes, expected other extension metadata remains available`() =
        runTest {
            // Given
            val failure = IllegalStateException("Forge modules unavailable")
            coEvery { getForgeModules() } throws failure
            coEvery { getADetailerAvailability() } returns true

            // When
            advanceUntilIdle()

            // Then
            assertTrue(fixture.state.availableForgeModules.isEmpty())
            assertTrue(fixture.state.aDetailerAvailable)
            assertFalse(fixture.state.aDetailerRefreshing)
            assertEquals(failure.message, fixture.errors.single().message)
        }

    @Test
    fun `given ADetailer detection failed on setup, manual refresh is requested, expected availability updates on retry`() =
        runTest {
            // Given
            val failure = IllegalStateException("Extension discovery failed")
            coEvery { getADetailerAvailability() } throws failure
            advanceUntilIdle()
            assertEquals(failure.message, fixture.errors.single().message)
            assertFalse(fixture.state.aDetailerAvailable)
            val response = CompletableDeferred<Boolean>()
            coEvery { getADetailerAvailability() } coAnswers { response.await() }

            // When
            fixture.process(GenerationInputFormEvent.RefreshADetailerAvailability)
            runCurrent()
            assertTrue(fixture.state.aDetailerRefreshing)
            response.complete(true)
            advanceUntilIdle()

            // Then
            assertTrue(fixture.state.aDetailerAvailable)
            assertFalse(fixture.state.aDetailerRefreshing)
            coVerify(exactly = 2) { getADetailerAvailability() }
        }

    /**
     * Creates decoded provider metadata with just the fields supplied in the scenario.
     *
     * @param title Preferred human-facing model identifier.
     * @param modelName Alternate checkpoint name when no title is present.
     * @param filename Last available identifier when both name fields are blank.
     * @author Dmitriy Moroz
     */
    private fun model(
        title: String = "",
        modelName: String = "",
        filename: String = "",
    ) = StableDiffusionModel(title, modelName, "", "", filename, "")

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun forms(): List<AiGenerationResult.Type> = listOf(
            AiGenerationResult.Type.TEXT_TO_IMAGE,
            AiGenerationResult.Type.IMAGE_TO_IMAGE,
        )
    }
}
