@file:OptIn(ExperimentalCoroutinesApi::class)

package com.shifthackz.aisdv1.presentation.components.widget.engine

import androidx.lifecycle.ViewModelStore
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.Configuration
import com.shifthackz.aisdv1.domain.entity.EasyDiffusionConnection
import com.shifthackz.aisdv1.domain.entity.EasyDiffusionModel
import com.shifthackz.aisdv1.domain.entity.HuggingFaceModel
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.Settings
import com.shifthackz.aisdv1.domain.gateway.ProviderSelectionGuard
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.usecase.downloadable.ObserveLocalBonsaiModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.ObserveLocalCoreMlModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.ObserveLocalOnnxModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.downloadable.ObserveLocalSdxlModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.easydiffusion.CaptureEasyDiffusionConnectionUseCase
import com.shifthackz.aisdv1.domain.usecase.easydiffusion.FetchEasyDiffusionModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.easydiffusion.GetEasyDiffusionModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.easydiffusion.SelectEasyDiffusionModelUseCase
import com.shifthackz.aisdv1.domain.usecase.huggingface.FetchHuggingFaceModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.sdmodel.GetStableDiffusionModelsUseCase
import com.shifthackz.aisdv1.domain.usecase.sdmodel.SelectStableDiffusionModelUseCase
import com.shifthackz.aisdv1.domain.usecase.settings.GetConfigurationUseCase
import com.shifthackz.aisdv1.domain.usecase.stabilityai.FetchAndGetStabilityAiEnginesUseCase
import com.shifthackz.aisdv1.domain.usecase.swarmmodel.FetchAndGetSwarmUiModelsUseCase
import com.shifthackz.aisdv1.presentation.components.mocks.mockHuggingFaceModels
import com.shifthackz.aisdv1.presentation.components.mocks.mockLocalAiModels
import com.shifthackz.aisdv1.presentation.components.mocks.mockStabilityAiEngines
import com.shifthackz.aisdv1.presentation.components.mocks.mockStableDiffusionModels
import com.shifthackz.aisdv1.presentation.components.mocks.mockSwarmUiModels
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test

/**
 * Verifies catalog visibility and selection through the model picker's production ViewModel.
 *
 * @author Dmitriy Moroz
 */
class EngineSelectionViewModelTest {

    private val viewModels = ViewModelStore()
    private val testDispatcher = StandardTestDispatcher()
    private val dispatchersProvider = object : DispatchersProvider {
        override val io: CoroutineDispatcher = testDispatcher
        override val ui: CoroutineDispatcher = testDispatcher
        override val immediate: CoroutineDispatcher = testDispatcher
    }
    private val stubSettings = MutableStateFlow(Settings())
    private val stubLocalAiModels = MutableStateFlow<List<LocalAiModel>>(emptyList())
    private val stubLocalCoreMlModels = MutableStateFlow<List<LocalAiModel>>(emptyList())
    private val stubLocalBonsaiModels = MutableStateFlow<List<LocalAiModel>>(emptyList())
    private val stubLocalSdxlModels = MutableStateFlow<List<LocalAiModel>>(emptyList())
    private val stubException = Throwable("Something went wrong.")
    private val stubPreferenceManager = mockk<PreferenceManager>(relaxed = true)
    private val errors = mutableListOf<Throwable>()
    private val stubGetConfigurationUseCase = mockk<GetConfigurationUseCase>()
    private val stubSelectStableDiffusionModelUseCase = mockk<SelectStableDiffusionModelUseCase>()
    private val stubGetStableDiffusionModelsUseCase = mockk<GetStableDiffusionModelsUseCase>()
    private val stubObserveLocalAiModelsUseCase = mockk<ObserveLocalOnnxModelsUseCase>()
    private val stubObserveLocalCoreMlModelsUseCase = mockk<ObserveLocalCoreMlModelsUseCase>()
    private val stubObserveLocalBonsaiModelsUseCase = mockk<ObserveLocalBonsaiModelsUseCase>()
    private val stubObserveLocalSdxlModelsUseCase = mockk<ObserveLocalSdxlModelsUseCase>()
    private val stubFetchAndGetStabilityAiEnginesUseCase =
        mockk<FetchAndGetStabilityAiEnginesUseCase>()
    private val stubFetchHuggingFaceModelsUseCase = mockk<FetchHuggingFaceModelsUseCase>()
    private val stubFetchAndGetSwarmUiModelsUseCase = mockk<FetchAndGetSwarmUiModelsUseCase>()
    private val fetchEasyDiffusionModels = mockk<FetchEasyDiffusionModelsUseCase>()
    private val getEasyDiffusionModels = mockk<GetEasyDiffusionModelsUseCase>()
    private val captureEasyDiffusionConnection = mockk<CaptureEasyDiffusionConnectionUseCase>()
    private val selectEasyDiffusionModel = mockk<SelectEasyDiffusionModelUseCase>()

    @Before
    fun initialize() {
        every {
            stubPreferenceManager.observe()
        } returns stubSettings

        every {
            stubObserveLocalAiModelsUseCase()
        } returns stubLocalAiModels

        every {
            stubObserveLocalCoreMlModelsUseCase()
        } returns stubLocalCoreMlModels

        every {
            stubObserveLocalBonsaiModelsUseCase()
        } returns stubLocalBonsaiModels

        every {
            stubObserveLocalSdxlModelsUseCase()
        } returns stubLocalSdxlModels
    }

    @After
    fun disposeViewModels() {
        viewModels.clear()
    }

    @Test
    fun `given engine selection, initial model queries return the configured catalogs, expected selected A1111 model and custom ONNX model are loaded`() =
        runTest(testDispatcher) {
            // Given

            mockInitialData(DataTestCase.Mock)
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val expected = EngineSelectionState(
                loading = false,
                mode = ServerSource.AUTOMATIC1111,
                sdModels = listOf("title_5598", "title_151297"),
                selectedSdModel = "title_5598",
                hfModels = emptyList(),
                selectedHfModel = HuggingFaceModel.default.alias,
                stEngines = emptyList(),
                selectedStEngine = "5598",
                localAiModels = listOf(LocalAiModel.CustomOnnx),
                selectedLocalAiModelId = "CUSTOM",
                swarmModels = emptyList(),
                selectedSwarmModel = "",
                easyDiffusionSelectionRevision = 0,
            )
            val actual = viewModel.state.value
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given engine selection, initial model queries return empty catalogs, expected empty choices and the default Hugging Face alias`() =
        runTest(testDispatcher) {
            // Given

            mockInitialData(DataTestCase.Empty)
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val expected = EngineSelectionState(
                loading = false,
                mode = ServerSource.AUTOMATIC1111,
                sdModels = emptyList(),
                selectedSdModel = "",
                hfModels = emptyList(),
                selectedHfModel = HuggingFaceModel.default.alias,
                stEngines = emptyList(),
                selectedStEngine = "",
                localAiModels = emptyList(),
                selectedLocalAiModelId = "",
                easyDiffusionSelectionRevision = 0,
            )
            val actual = viewModel.state.value
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given engine selection, initial model queries fail, expected loading ends with empty model choices`() =
        runTest(testDispatcher) {
            // Given

            mockInitialData(DataTestCase.Exception)
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val expected = EngineSelectionState(
                loading = false,
                mode = ServerSource.AUTOMATIC1111,
                sdModels = emptyList(),
                selectedSdModel = "",
                hfModels = emptyList(),
                selectedHfModel = HuggingFaceModel.default.alias,
                stEngines = emptyList(),
                selectedStEngine = "",
                localAiModels = emptyList(),
                selectedLocalAiModelId = "",
                easyDiffusionSelectionRevision = 0,
            )
            val actual = viewModel.state.value
            // Then
            Assert.assertEquals(expected, actual)
            Assert.assertEquals(listOf(stubException), errors)

        }

    @Test
    fun `given engine selection, A1111 model title_151297 is selected, expected selectedSdModel becomes title_151297`() =
        runTest(testDispatcher) {
            // Given

            mockInitialData(DataTestCase.Mock, ServerSource.AUTOMATIC1111)
            val viewModel = createViewModel()
            advanceUntilIdle()

            coEvery {
                stubSelectStableDiffusionModelUseCase(any())
            } returns Unit

            coEvery {
                stubGetStableDiffusionModelsUseCase()
            } returns mockStableDiffusionModels.map { (model, selected) -> model to !selected }

            // When
            viewModel.processIntent(EngineSelectionIntent("title_151297"))
            advanceUntilIdle()

            val state = viewModel.state.value
            // Then
            Assert.assertEquals(false, state.loading)
            Assert.assertEquals(listOf("title_5598", "title_151297"), state.sdModels)
            Assert.assertEquals("title_151297", state.selectedSdModel)

        }

    @Test
    fun `given engine selection, Swarm UI model 151297 is selected, expected swarmUiModel preference becomes 151297`() =
        runTest(testDispatcher) {
            // Given

            mockInitialData(DataTestCase.Mock, ServerSource.SWARM_UI)
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(EngineSelectionIntent("151297"))

            // Then
            verify {
                stubPreferenceManager.swarmUiModel = "151297"
            }

        }

    @Test
    fun `given engine selection, the default Hugging Face model is selected, expected huggingFaceModel preference receives the default alias`() =
        runTest(testDispatcher) {
            // Given

            mockInitialData(DataTestCase.Mock, ServerSource.HUGGING_FACE)
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(EngineSelectionIntent(HuggingFaceModel.default.alias))

            // Then
            verify {
                stubPreferenceManager.huggingFaceModel = HuggingFaceModel.default.alias
            }

        }

    @Test
    fun `given engine selection, Stability AI engine st_5598 is selected, expected stabilityAiEngineId preference becomes st_5598`() =
        runTest(testDispatcher) {
            // Given

            mockInitialData(DataTestCase.Mock, ServerSource.STABILITY_AI)
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(EngineSelectionIntent("st_5598"))

            // Then
            verify {
                stubPreferenceManager.stabilityAiEngineId = "st_5598"
            }

        }

    @Test
    fun `given engine selection, local ONNX model llm_5598 is selected, expected localOnnxModelId preference becomes llm_5598`() =
        runTest(testDispatcher) {
            // Given

            mockInitialData(DataTestCase.Mock, ServerSource.LOCAL_MICROSOFT_ONNX)
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(EngineSelectionIntent("llm_5598"))

            // Then
            verify {
                stubPreferenceManager.localOnnxModelId = "llm_5598"
            }

        }

    @Test
    fun `given a Core ML engine picker, installed supported and unsupported models are loaded, expected only the supported choice visible and selectable`() =
        runTest(testDispatcher) {
            // Given
            val source = ServerSource.LOCAL_APPLE_CORE_ML
            val supported = LocalAiModel.CustomCoreMl.copy(downloaded = true)
            val unsupported = supported.copy(id = "apple-coreml-sdxl-base-original")
            mockInitialData(DataTestCase.Mock, source)
            stubLocalCoreMlModels.value = listOf(supported, unsupported)
            coEvery { stubGetConfigurationUseCase() } returns Configuration(
                source = source,
                localCoreMlModelId = supported.id,
            )

            // When
            val model = createViewModel()
            advanceUntilIdle()
            model.processIntent(EngineSelectionIntent(supported.id))

            // Then
            Assert.assertEquals(listOf(supported), model.state.value.localAiModels)
            Assert.assertEquals(supported.id, model.state.value.selectedLocalAiModelId)
            verify(exactly = 1) { stubPreferenceManager.localCoreMlModelId = supported.id }
            verify(exactly = 0) { stubPreferenceManager.localOnnxModelId = any() }
        }

    @Test
    fun `given a Bonsai engine picker, only one model is installed, expected the installed choice and independent Bonsai preference`() =
        runTest(testDispatcher) {
            // Given
            val source = ServerSource.LOCAL_APPLE_BONSAI
            val installed = LocalAiModel.CustomBonsai.copy(downloaded = true)
            val missing = installed.copy(id = "bonsai-catalog-model", downloaded = false)
            mockInitialData(DataTestCase.Mock, source)
            stubLocalBonsaiModels.value = listOf(missing, installed)
            coEvery { stubGetConfigurationUseCase() } returns Configuration(
                source = source,
                localBonsaiModelId = installed.id,
            )

            // When
            val model = createViewModel()
            advanceUntilIdle()
            model.processIntent(EngineSelectionIntent(installed.id))

            // Then
            Assert.assertEquals(listOf(installed), model.state.value.localAiModels)
            Assert.assertEquals(installed.id, model.state.value.selectedLocalAiModelId)
            verify(exactly = 1) { stubPreferenceManager.localBonsaiModelId = installed.id }
            verify(exactly = 0) { stubPreferenceManager.localCoreMlModelId = any() }
        }

    @Test
    fun `given the stable diffusion cpp engine picker, an installed checkpoint is selected, expected SDXL preference and only that catalog shown`() =
        runTest(testDispatcher) {
            // Given
            val source = ServerSource.LOCAL_STABLE_DIFFUSION_CPP
            val installed = LocalAiModel.CustomSdxl.copy(downloaded = true)
            mockInitialData(DataTestCase.Mock, source)
            stubLocalSdxlModels.value = listOf(installed)
            coEvery { stubGetConfigurationUseCase() } returns Configuration(
                source = source,
                localSdxlModelId = installed.id,
            )

            // When
            val model = createViewModel()
            advanceUntilIdle()
            model.processIntent(EngineSelectionIntent(installed.id))

            // Then
            Assert.assertEquals(listOf(installed), model.state.value.localAiModels)
            Assert.assertEquals(installed.id, model.state.value.selectedLocalAiModelId)
            verify(exactly = 1) { stubPreferenceManager.localSdxlModelId = installed.id }
            verify(exactly = 0) { stubPreferenceManager.localOnnxModelId = any() }
        }

    @Test
    fun `given a selected Easy Diffusion instance, model picker opens, expected catalog and selected model scoped to its connection`() =
        runTest(testDispatcher) {
            // Given
            val connection = mockEasyDiffusionConnection()
            val catalog =
                listOf(EasyDiffusionModel("main", "Main"), EasyDiffusionModel("detail", "Detail"))
            coEvery { getEasyDiffusionModels(connection.url) } returns catalog

            // When
            val model = createViewModel()
            advanceUntilIdle()

            // Then
            val state = model.state.value
            Assert.assertEquals(catalog, state.easyDiffusionModels)
            Assert.assertEquals("main", state.selectedEasyDiffusionModel)
            Assert.assertEquals(connection.url, state.easyDiffusionUrl)
            Assert.assertEquals(connection.selectionRevision, state.easyDiffusionSelectionRevision)
            Assert.assertFalse(state.loading)
            Assert.assertFalse(state.hasEasyDiffusionModelLoadFailed)
            coVerifyOrder {
                fetchEasyDiffusionModels(connection.url)
                getEasyDiffusionModels(connection.url)
            }
        }

    @Test
    fun `given Easy Diffusion discovery fails on first load, explicit Retry succeeds, expected error state replaced by current choices`() =
        runTest(testDispatcher) {
            // Given
            val connection = mockEasyDiffusionConnection()
            val failure = IOException("Catalog offline")
            coEvery { fetchEasyDiffusionModels(connection.url) } throws failure
            val model = createViewModel()
            advanceUntilIdle()
            val failed = model.state.value
            val choices = listOf(EasyDiffusionModel("main", "Main"))
            coEvery { fetchEasyDiffusionModels(connection.url) } returns Unit
            coEvery { getEasyDiffusionModels(connection.url) } returns choices

            // When
            model.processIntent(EngineSelectionIntent(shouldRefresh = true))
            advanceUntilIdle()

            // Then
            Assert.assertTrue(failed.hasEasyDiffusionModelLoadFailed)
            Assert.assertFalse(failed.loading)
            Assert.assertEquals(listOf(failure), errors)
            Assert.assertEquals(choices, model.state.value.easyDiffusionModels)
            Assert.assertFalse(model.state.value.hasEasyDiffusionModelLoadFailed)
            Assert.assertFalse(model.state.value.loading)
            coVerify(exactly = 2) { fetchEasyDiffusionModels(connection.url) }
            coVerify(exactly = 1) { getEasyDiffusionModels(connection.url) }
        }

    @Test
    fun `given Easy Diffusion is replaced during refresh, the old catalog arrives late, expected its choices never published`() =
        runTest(testDispatcher) {
            // Given
            val connection = mockEasyDiffusionConnection()
            val initial = listOf(EasyDiffusionModel("main", "Main"))
            coEvery { getEasyDiffusionModels(connection.url) } returns initial
            val model = createViewModel()
            advanceUntilIdle()
            val pending = CompletableDeferred<List<EasyDiffusionModel>>()
            coEvery { getEasyDiffusionModels(connection.url) } coAnswers { pending.await() }
            model.processIntent(EngineSelectionIntent(shouldRefresh = true))
            runCurrent()

            // When
            every { stubPreferenceManager.easyDiffusionUrl } returns "https://replacement.example.test"
            every { stubPreferenceManager.providerSelectionRevision } returns 9L
            pending.complete(listOf(EasyDiffusionModel("stale", "Stale")))
            runCurrent()

            // Then
            Assert.assertEquals(initial, model.state.value.easyDiffusionModels)
            Assert.assertEquals(
                connection.selectionRevision,
                model.state.value.easyDiffusionSelectionRevision
            )
            Assert.assertTrue(errors.isEmpty())
        }

    @Test
    fun `given an Easy Diffusion model choice is available, the user selects it, expected the exact revision used and persisted selection shown`() =
        runTest(testDispatcher) {
            // Given
            val connection = mockEasyDiffusionConnection()
            val choices =
                listOf(EasyDiffusionModel("main", "Main"), EasyDiffusionModel("detail", "Detail"))
            coEvery { getEasyDiffusionModels(connection.url) } returns choices
            coEvery {
                selectEasyDiffusionModel(
                    "detail",
                    connection.url,
                    connection.selectionRevision
                )
            } coAnswers {
                every { stubPreferenceManager.easyDiffusionModel } returns "detail"
                true
            }
            val model = createViewModel()
            advanceUntilIdle()

            // When
            model.processIntent(EngineSelectionIntent("detail"))
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) {
                selectEasyDiffusionModel(
                    "detail",
                    connection.url,
                    connection.selectionRevision
                )
            }
            Assert.assertEquals("detail", model.state.value.selectedEasyDiffusionModel)
        }

    @Test
    fun `given an Easy Diffusion selection is stale, unknown and rejected catalog entries are clicked, expected the previous selection retained`() =
        runTest(testDispatcher) {
            // Given
            val connection = mockEasyDiffusionConnection()
            val choices =
                listOf(EasyDiffusionModel("main", "Main"), EasyDiffusionModel("detail", "Detail"))
            coEvery { getEasyDiffusionModels(connection.url) } returns choices
            coEvery {
                selectEasyDiffusionModel(
                    "detail",
                    connection.url,
                    connection.selectionRevision
                )
            } returns false
            val model = createViewModel()
            advanceUntilIdle()

            // When
            model.processIntent(EngineSelectionIntent("missing"))
            model.processIntent(EngineSelectionIntent("detail"))
            advanceUntilIdle()

            // Then
            coVerify(exactly = 0) { selectEasyDiffusionModel("missing", any(), any()) }
            coVerify(exactly = 1) {
                selectEasyDiffusionModel(
                    "detail",
                    connection.url,
                    connection.selectionRevision
                )
            }
            Assert.assertEquals("main", model.state.value.selectedEasyDiffusionModel)
        }

    @Test
    fun `given an A1111 checkpoint switch fails, the user selects a model, expected failure reported and picker unlocked`() =
        runTest(testDispatcher) {
            // Given
            val failure = IOException("Checkpoint unavailable")
            mockInitialData(DataTestCase.Mock)
            val model = createViewModel()
            advanceUntilIdle()
            val selected = model.state.value.sdModels.first()
            coEvery { stubSelectStableDiffusionModelUseCase(selected) } throws failure

            // When
            model.processIntent(EngineSelectionIntent(selected))
            val isSwitching = model.state.value.loading
            advanceUntilIdle()

            // Then
            Assert.assertTrue(isSwitching)
            Assert.assertFalse(model.state.value.loading)
            Assert.assertEquals(listOf(failure), errors)
        }

    @Test
    fun `given A1111 uses an unset endpoint, opening the picker completes, expected empty choices without remote discovery`() =
        runTest(testDispatcher) {
            // Given
            mockInitialData(DataTestCase.Empty)
            coEvery { stubGetConfigurationUseCase() } returns Configuration(
                source = ServerSource.AUTOMATIC1111,
                serverUrl = "",
            )

            // When
            val model = createViewModel()
            advanceUntilIdle()

            // Then
            Assert.assertFalse(model.state.value.loading)
            Assert.assertTrue(model.state.value.sdModels.isEmpty())
            coVerify(exactly = 0) { stubGetStableDiffusionModelsUseCase() }
        }

    @Test
    fun `given SwarmUI is configured on mobile loopback, the picker opens, expected no model catalog request`() =
        runTest(testDispatcher) {
            // Given
            mockInitialData(DataTestCase.Mock, ServerSource.SWARM_UI)
            coEvery { stubGetConfigurationUseCase() } returns Configuration(
                source = ServerSource.SWARM_UI,
                swarmUiUrl = "  HTTPS://[::1]:7801  ",
            )

            // When
            val model = createViewModel()
            advanceUntilIdle()

            // Then
            Assert.assertFalse(model.state.value.loading)
            Assert.assertEquals(ServerSource.SWARM_UI, model.state.value.mode)
            Assert.assertTrue(model.state.value.swarmModels.isEmpty())
            coVerify(exactly = 0) { stubFetchAndGetSwarmUiModelsUseCase() }
        }

    @Test
    fun `given a saved Hugging Face alias is no longer supported and discovery times out, the picker loads, expected supported default choices`() =
        runTest(testDispatcher) {
            // Given
            mockInitialData(DataTestCase.Mock, ServerSource.HUGGING_FACE)
            coEvery { stubGetConfigurationUseCase() } returns Configuration(
                source = ServerSource.HUGGING_FACE,
                huggingFaceModel = "removed-model",
            )
            coEvery { stubFetchHuggingFaceModelsUseCase() } coAnswers { awaitCancellation() }

            // When
            val model = createViewModel()
            advanceUntilIdle()

            // Then
            val state = model.state.value
            Assert.assertFalse(state.loading)
            Assert.assertEquals(HuggingFaceModel.default.alias, state.selectedHfModel)
            Assert.assertEquals(
                HuggingFaceModel.supportedHfInferenceTextToImageModels.map { it.alias },
                state.hfModels,
            )
            Assert.assertTrue(errors.isEmpty())
        }

    @Test
    fun `given a Stability AI key is blank, the model picker opens, expected discovery skipped until configured`() =
        runTest(testDispatcher) {
            // Given
            mockInitialData(DataTestCase.Mock, ServerSource.STABILITY_AI)
            coEvery { stubGetConfigurationUseCase() } returns Configuration(
                source = ServerSource.STABILITY_AI,
                stabilityAiApiKey = " ",
            )

            // When
            val model = createViewModel()
            advanceUntilIdle()

            // Then
            Assert.assertFalse(model.state.value.loading)
            Assert.assertTrue(model.state.value.stEngines.isEmpty())
            coVerify(exactly = 0) { stubFetchAndGetStabilityAiEnginesUseCase() }
        }

    @Test
    fun `given SwarmUI model discovery, unrelated settings change during loading, expected request completes without restarting`() =
        runTest(testDispatcher) {
            // Given
            mockInitialData(DataTestCase.Mock, ServerSource.SWARM_UI)
            val response = CompletableDeferred<Unit>()
            coEvery { stubFetchAndGetSwarmUiModelsUseCase() } coAnswers {
                response.await()
                mockSwarmUiModels
            }
            val model = createViewModel()
            runCurrent()

            // When
            stubSettings.value = stubSettings.value.copy(developerMode = true)
            runCurrent()
            response.complete(Unit)
            advanceUntilIdle()

            // Then
            Assert.assertFalse(model.state.value.loading)
            Assert.assertEquals(mockSwarmUiModels.map { it.name }, model.state.value.swarmModels)
            coVerify(exactly = 1) { stubFetchAndGetSwarmUiModelsUseCase() }
        }

    /**
     * Publishes the same captured connection through configuration, preferences and catalog discovery.
     *
     * @author Dmitriy Moroz
     */
    private fun mockEasyDiffusionConnection(): EasyDiffusionConnection {
        val connection = EasyDiffusionConnection("https://easy.example.test", "main", 7L)
        stubSettings.value = Settings(source = ServerSource.EASY_DIFFUSION)
        coEvery { stubGetConfigurationUseCase() } returns Configuration(
            source = ServerSource.EASY_DIFFUSION,
            easyDiffusionUrl = connection.url,
            easyDiffusionModel = connection.model,
            providerSelectionRevision = connection.selectionRevision,
        )
        every { stubPreferenceManager.source } returns ServerSource.EASY_DIFFUSION
        every { stubPreferenceManager.easyDiffusionUrl } returns connection.url
        every { stubPreferenceManager.easyDiffusionModel } returns connection.model
        every { stubPreferenceManager.providerSelectionRevision } returns connection.selectionRevision
        coEvery {
            captureEasyDiffusionConnection(
                connection.selectionRevision,
                connection.url
            )
        } returns connection
        coEvery { fetchEasyDiffusionModels(connection.url) } returns Unit
        return connection
    }

    /**
     * Configures the provider snapshot plus available and saved choices when the model picker opens.
     *
     * @param testCase Catalog availability to exercise.
     * @param source Provider selected in persisted configuration.
     * @author Dmitriy Moroz
     */
    private fun mockInitialData(
        testCase: DataTestCase,
        source: ServerSource = ServerSource.AUTOMATIC1111,
    ) {
        stubSettings.value = Settings(source = source)

        when (testCase) {
            DataTestCase.Mock -> coEvery {
                stubGetConfigurationUseCase()
            } returns Configuration(
                serverUrl = if (source == ServerSource.AUTOMATIC1111) {
                    "https://a1111.example.com"
                } else {
                    ""
                },
                swarmUiUrl = if (source == ServerSource.SWARM_UI) {
                    "https://swarm.example.com"
                } else {
                    ""
                },
                huggingFaceModel = HuggingFaceModel.default.alias,
                stabilityAiApiKey = if (source == ServerSource.STABILITY_AI) {
                    "stub-api-key"
                } else {
                    ""
                },
                stabilityAiEngineId = "5598",
                swarmUiModel = "5598",
                localOnnxModelId = "CUSTOM",
                source = source,
            )

            DataTestCase.Empty -> coEvery {
                stubGetConfigurationUseCase()
            } returns Configuration()

            DataTestCase.Exception -> coEvery {
                stubGetConfigurationUseCase()
            } throws stubException
        }

        when (testCase) {
            DataTestCase.Mock -> coEvery {
                stubGetStableDiffusionModelsUseCase()
            } returns mockStableDiffusionModels

            DataTestCase.Empty -> coEvery {
                stubGetStableDiffusionModelsUseCase()
            } returns emptyList()

            DataTestCase.Exception -> coEvery {
                stubGetStableDiffusionModelsUseCase()
            } throws stubException
        }

        coEvery {
            stubFetchHuggingFaceModelsUseCase()
        } coAnswers {
            when (testCase) {
                DataTestCase.Mock -> mockHuggingFaceModels
                DataTestCase.Empty -> emptyList()
                DataTestCase.Exception -> throw stubException
            }
        }

        coEvery {
            stubFetchAndGetStabilityAiEnginesUseCase()
        } coAnswers {
            when (testCase) {
                DataTestCase.Mock -> mockStabilityAiEngines
                DataTestCase.Empty -> emptyList()
                DataTestCase.Exception -> throw stubException
            }
        }

        coEvery {
            stubFetchAndGetSwarmUiModelsUseCase()
        } coAnswers {
            when (testCase) {
                DataTestCase.Mock -> mockSwarmUiModels
                DataTestCase.Empty -> emptyList()
                DataTestCase.Exception -> throw stubException
            }
        }

        stubLocalAiModels.value = when (testCase) {
            DataTestCase.Mock -> mockLocalAiModels
            DataTestCase.Empty -> emptyList()
            DataTestCase.Exception -> emptyList()
        }
        stubLocalSdxlModels.value = emptyList()
        stubLocalBonsaiModels.value = emptyList()
    }

    /**
     * Registers the picker with a store so each test cancels its long-lived collectors.
     *
     * @author Dmitriy Moroz
     */
    private fun createViewModel() = EngineSelectionViewModel(
        fetchEasyDiffusionModelsUseCase = fetchEasyDiffusionModels,
        getEasyDiffusionModelsUseCase = getEasyDiffusionModels,
        captureEasyDiffusionConnectionUseCase = captureEasyDiffusionConnection,
        selectEasyDiffusionModelUseCase = selectEasyDiffusionModel,
        providerSelectionGuard = ProviderSelectionGuard(),
        diagnostics = mockk(relaxed = true),
        dispatchersProvider = dispatchersProvider,
        preferenceManager = stubPreferenceManager,
        getConfigurationUseCase = stubGetConfigurationUseCase,
        selectStableDiffusionModelUseCase = stubSelectStableDiffusionModelUseCase,
        getStableDiffusionModelsUseCase = stubGetStableDiffusionModelsUseCase,
        observeLocalMnnModelsUseCase = mockk {
            every { this@mockk.invoke() } returns flowOf(
                emptyList()
            )
        },
        selectMnnModelUseCase = mockk(),
        observeLocalOnnxModelsUseCase = stubObserveLocalAiModelsUseCase,
        observeLocalCoreMlModelsUseCase = stubObserveLocalCoreMlModelsUseCase,
        observeLocalBonsaiModelsUseCase = stubObserveLocalBonsaiModelsUseCase,
        observeLocalSdxlModelsUseCase = stubObserveLocalSdxlModelsUseCase,
        fetchAndGetStabilityAiEnginesUseCase = stubFetchAndGetStabilityAiEnginesUseCase,
        getHuggingFaceModelsUseCase = stubFetchHuggingFaceModelsUseCase,
        fetchAndGetSwarmUiModelsUseCase = stubFetchAndGetSwarmUiModelsUseCase,
        onError = { errors.add(it) },
    ).also { viewModels.put("enginePicker", it) }

    private enum class DataTestCase {
        Mock,
        Empty,
        Exception,
    }
}
