package com.shifthackz.aisdv1.presentation.generation.modal.extras

import androidx.lifecycle.viewModelScope
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.usecase.sdhypernet.FetchAndGetHyperNetworksUseCase
import com.shifthackz.aisdv1.domain.usecase.sdlora.FetchAndGetLorasUseCase
import com.shifthackz.aisdv1.presentation.generation.mocks.mockStableDiffusionHyperNetworks
import com.shifthackz.aisdv1.presentation.generation.mocks.mockStableDiffusionLoras
import com.shifthackz.aisdv1.presentation.components.model.ErrorState
import com.shifthackz.aisdv1.presentation.components.model.ExtraType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test


/**
 * Exercises LoRA and hypernetwork prompts with deterministic catalog and effect dispatch.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExtrasViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private var activeViewModel: ExtrasViewModel? = null
    private val stubException = Throwable("Something went wrong.")
    private val stubFetchAndGetLorasUseCase = mockk<FetchAndGetLorasUseCase>()
    private val stubFetchAndGetHyperNetworksUseCase = mockk<FetchAndGetHyperNetworksUseCase>()
    private val stubPreferenceManager = mockk<PreferenceManager>()
    private val errors = mutableListOf<Throwable>()

    @Before
    fun initialize() {
        Dispatchers.setMain(dispatcher)
        every {
            stubPreferenceManager.source
        } returns ServerSource.AUTOMATIC1111
    }

    @After
    fun close() {
        activeViewModel?.viewModelScope?.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun `given update data, fetch loras successful, expected UI state with loras list`() = runTest {
        // Given

        mockInitialData()
        // When
        val viewModel = createViewModel()
        advanceUntilIdle()

        val expected = ExtrasState(
            loading = false,
            error = ErrorState.None,
            prompt = "prompt <lora:alias_5598:1>",
            negativePrompt = "negative",
            type = ExtraType.Lora,
            loras = listOf(
                ExtraItemUi(
                    type = ExtraType.Lora,
                    key = "name_5598_Lora_0",
                    name = "name_5598",
                    alias = "alias_5598",
                    isApplied = true,
                    value = "1",
                ),
                ExtraItemUi(
                    type = ExtraType.Lora,
                    key = "name_151297_Lora_1",
                    name = "name_151297",
                    alias = "alias_151297",
                    isApplied = false,
                    value = null,
                ),
            ),
        )
        val actual = viewModel.state.value
        // Then
        Assert.assertEquals(expected.type, actual.type)
        Assert.assertEquals(expected.error, actual.error)
        Assert.assertEquals(expected.prompt, actual.prompt)
        Assert.assertEquals(expected.negativePrompt, actual.negativePrompt)
        Assert.assertEquals(expected.type, actual.type)
        Assert.assertEquals(expected.loras, actual.loras)

    }

    @Test
    fun `given update data, fetch loras failed, expected UI state with Generic error`() = runTest {
        // Given

        coEvery {
            stubFetchAndGetLorasUseCase()
        } throws stubException

        // When
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        Assert.assertEquals(false, viewModel.state.value.loading)
        Assert.assertEquals(ErrorState.Generic, viewModel.state.value.error)

    }

    @Test
    fun `given extras, received ApplyPrompts intent, expected ApplyPrompts effect delivered to effect collector`() =
        runTest {
            // Given

            mockInitialData()
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(ExtrasIntent.ApplyPrompts)
            advanceUntilIdle()

            val expected = ExtrasEffect.ApplyPrompts(
                prompt = "prompt <lora:alias_5598:1>",
                negativePrompt = "negative",
            )
            val actual = withTimeout(1000) { viewModel.effect.first() }
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given extras, received Close intent, expected Close effect delivered to effect collector`() =
        runTest {
            // Given

            mockInitialData()
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(ExtrasIntent.Close)
            advanceUntilIdle()

            val expected = ExtrasEffect.Close
            val actual = withTimeout(1000) { viewModel.effect.first() }
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given extras, received ToggleItem intent, expected prompt updated in UI state`() =
        runTest {
            // Given

            mockInitialData()
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val item = viewModel.state.value.loras.first()
            viewModel.processIntent(ExtrasIntent.ToggleItem(item))
            advanceUntilIdle()

            val state = viewModel.state.value
            // Then
            Assert.assertEquals("prompt", state.prompt)

        }

    @Test
    fun `given a hypernetwork catalog opens, existing and new network choices are toggled, expected prompt preserves chosen network name`() =
        runTest {
            // Given
            mockInitialData()
            val names = mockStableDiffusionHyperNetworks.map { it.name }
            val prompts = createViewModel(
                type = ExtraType.HyperNet,
                prompt = "forest, <hyper_net:${names.first()}:0.5>",
            )
            advanceUntilIdle()
            val (existing, replacement) = prompts.state.value.loras
            Assert.assertTrue(existing.isApplied)
            Assert.assertEquals("0.5", existing.value)
            Assert.assertNull(existing.alias)

            // When
            prompts.processIntent(ExtrasIntent.ToggleItem(existing))
            prompts.processIntent(ExtrasIntent.ToggleItem(replacement))
            prompts.processIntent(ExtrasIntent.ApplyPrompts)
            val effect = withTimeout(1000) { prompts.effect.first() }

            // Then
            Assert.assertEquals(
                ExtrasEffect.ApplyPrompts("forest, <hyper_net:${names.last()}:1>", "negative"),
                effect,
            )
            Assert.assertFalse(prompts.state.value.loras.first().isApplied)
            Assert.assertTrue(prompts.state.value.loras.last().isApplied)
            coVerify(exactly = 0) { stubFetchAndGetLorasUseCase() }
            coVerify(exactly = 1) { stubFetchAndGetHyperNetworksUseCase() }
        }

    @Test
    fun `given the provider cannot load hypernetworks, its chooser finishes loading, expected visible catalog failure and original cause`() =
        runTest {
            // Given
            val failure = IllegalStateException("Hypernetwork catalog unavailable")
            coEvery { stubFetchAndGetHyperNetworksUseCase() } throws failure

            // When
            val viewModel = createViewModel(type = ExtraType.HyperNet)
            advanceUntilIdle()

            // Then
            Assert.assertFalse(viewModel.state.value.loading)
            Assert.assertEquals(ErrorState.Generic, viewModel.state.value.error)
            Assert.assertEquals(listOf<Throwable>(failure), errors)
            coVerify(exactly = 0) { stubFetchAndGetLorasUseCase() }
        }

    /**
     * Supplies independent provider catalogs for each extra category.
     *
     * @author Dmitriy Moroz
     */
    private fun mockInitialData() {
        coEvery {
            stubFetchAndGetLorasUseCase()
        } returns mockStableDiffusionLoras

        coEvery {
            stubFetchAndGetHyperNetworksUseCase()
        } returns mockStableDiffusionHyperNetworks
    }

    /**
     * Starts the actual extra chooser with a saved prompt and selected extra category.
     *
     * @param type Category whose catalog is requested.
     * @param prompt Original positive prompt containing any applied extras.
     * @author Dmitriy Moroz
     */
    private fun TestScope.createViewModel(
        type: ExtraType = ExtraType.Lora,
        prompt: String = "prompt <lora:alias_5598:1>",
    ): ExtrasViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return ExtrasViewModel(
            diagnostics = mockk(relaxed = true),
            dispatchersProvider = testDispatchersProvider(dispatcher),
            fetchAndGetLorasUseCase = stubFetchAndGetLorasUseCase,
            fetchAndGetHyperNetworksUseCase = stubFetchAndGetHyperNetworksUseCase,
            preferenceManager = stubPreferenceManager,
            prompt = prompt,
            negativePrompt = "negative",
            type = type,
            onError = errors::add,
        ).also { activeViewModel = it }
    }

    private fun testDispatchersProvider(dispatcher: CoroutineDispatcher) =
        object : DispatchersProvider {
            override val io: CoroutineDispatcher = dispatcher
            override val ui: CoroutineDispatcher = dispatcher
            override val immediate: CoroutineDispatcher = dispatcher
        }
}
