package com.shifthackz.aisdv1.presentation.generation.modal.embedding

import androidx.lifecycle.viewModelScope
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.domain.usecase.sdembedding.FetchAndGetEmbeddingsUseCase
import com.shifthackz.aisdv1.presentation.generation.mocks.mockEmbeddings
import com.shifthackz.aisdv1.presentation.generation.modal.extras.ExtrasEffect
import com.shifthackz.aisdv1.presentation.components.model.ErrorState
import io.mockk.coEvery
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
 * Exercises independent prompt toggles and effect delivery from the production embedding editor.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EmbeddingViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private var activeViewModel: EmbeddingViewModel? = null
    private val stubException = Throwable("Something went wrong.")
    private val stubFetchAndGetEmbeddingsUseCase = mockk<FetchAndGetEmbeddingsUseCase>()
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
    fun `given update data, fetch embeddings successful, expected UI state with embeddings list`() =
        runTest {
            // Given

            coEvery {
                stubFetchAndGetEmbeddingsUseCase()
            } returns mockEmbeddings

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val expected = EmbeddingState(
                loading = false,
                error = ErrorState.None,
                prompt = "prompt",
                negativePrompt = "negative",
                embeddings = listOf(
                    EmbeddingItemUi(
                        keyword = "5598",
                        isInPrompt = false,
                        isInNegativePrompt = false,
                    ),
                    EmbeddingItemUi(
                        keyword = "151297",
                        isInPrompt = false,
                        isInNegativePrompt = false,
                    ),
                ),
                selector = true,
            )
            val actual = viewModel.state.value
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given update data, fetch embeddings failed, expected UI state with Generic error`() =
        runTest {
            // Given

            coEvery {
                stubFetchAndGetEmbeddingsUseCase()
            } throws stubException

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            // Then
            Assert.assertEquals(ErrorState.Generic, viewModel.state.value.error)
            Assert.assertFalse(viewModel.state.value.loading)
            Assert.assertEquals(listOf(stubException), errors)

        }

    @Test
    fun `given embedding, received ApplyNewPrompts intent, expected ApplyPrompts effect delivered to effect collector`() =
        runTest {
            // Given

            coEvery {
                stubFetchAndGetEmbeddingsUseCase()
            } returns mockEmbeddings
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(EmbeddingIntent.ApplyNewPrompts)
            advanceUntilIdle()

            val expected = ExtrasEffect.ApplyPrompts("prompt", "negative")
            val actual = withTimeout(1000) { viewModel.effect.first() }
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given embedding, received ChangeSelector intent, expected selector field updated in UI state from intent`() =
        runTest {
            // Given

            coEvery {
                stubFetchAndGetEmbeddingsUseCase()
            } returns mockEmbeddings
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(EmbeddingIntent.ChangeSelector(false))
            advanceUntilIdle()

            // Then
            Assert.assertFalse(viewModel.state.value.selector)

        }

    @Test
    fun `given embedding, received Close intent, expected Close effect delivered to effect collector`() =
        runTest {
            // Given

            coEvery {
                stubFetchAndGetEmbeddingsUseCase()
            } returns mockEmbeddings
            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(EmbeddingIntent.Close)
            advanceUntilIdle()

            val expected = ExtrasEffect.Close
            val actual = withTimeout(1000) { viewModel.effect.first() }
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given embedding, received ToggleItem intent, expected item from intent isInNegativePrompt changed in UI state`() =
        runTest {
            // Given

            coEvery {
                stubFetchAndGetEmbeddingsUseCase()
            } returns mockEmbeddings
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.processIntent(EmbeddingIntent.ChangeSelector(false))

            val embedding = EmbeddingItemUi(
                keyword = "5598",
                isInPrompt = false,
                isInNegativePrompt = false,
            )
            val intent = EmbeddingIntent.ToggleItem(embedding)
            // When
            viewModel.processIntent(intent)
            advanceUntilIdle()

            val expected = listOf(
                EmbeddingItemUi(
                    keyword = "5598",
                    isInPrompt = false,
                    isInNegativePrompt = true,
                ),
                EmbeddingItemUi(
                    keyword = "151297",
                    isInPrompt = false,
                    isInNegativePrompt = false,
                ),
            )
            val actual = viewModel.state.value.embeddings
            // Then
            Assert.assertEquals(expected, actual)
            Assert.assertEquals("prompt", viewModel.state.value.prompt)
            Assert.assertEquals("negative, 5598", viewModel.state.value.negativePrompt)

        }

    @Test
    fun `given the same embedding is present in both prompts, positive occurrence is removed, expected negative occurrence and other entries preserved`() =
        runTest {
            // Given
            coEvery { stubFetchAndGetEmbeddingsUseCase() } returns mockEmbeddings
            val viewModel = createViewModel(
                prompt = "landscape, 5598",
                negativePrompt = "grain, 5598, 151297",
            )
            advanceUntilIdle()
            val item = viewModel.state.value.embeddings.first()
            Assert.assertTrue(item.isInPrompt)
            Assert.assertTrue(item.isInNegativePrompt)

            // When
            viewModel.processIntent(EmbeddingIntent.ToggleItem(item))
            viewModel.processIntent(EmbeddingIntent.ApplyNewPrompts)
            val effect = withTimeout(1000) { viewModel.effect.first() }

            // Then
            Assert.assertEquals(
                ExtrasEffect.ApplyPrompts("landscape", "grain, 5598, 151297"),
                effect
            )
            Assert.assertEquals(
                listOf(
                    EmbeddingItemUi("5598", isInPrompt = false, isInNegativePrompt = true),
                    EmbeddingItemUi("151297", isInPrompt = false, isInNegativePrompt = true),
                ),
                viewModel.state.value.embeddings,
            )
        }

    @Test
    fun `given an Easy Diffusion prompt has no positive text, an embedding is selected, expected embedding inserted as the whole positive prompt`() =
        runTest {
            // Given
            every { stubPreferenceManager.source } returns ServerSource.EASY_DIFFUSION
            coEvery { stubFetchAndGetEmbeddingsUseCase() } returns mockEmbeddings
            val viewModel = createViewModel(prompt = "")
            advanceUntilIdle()
            val item = viewModel.state.value.embeddings.last()

            // When
            viewModel.processIntent(EmbeddingIntent.ToggleItem(item))

            // Then
            Assert.assertEquals(ServerSource.EASY_DIFFUSION, viewModel.state.value.source)
            Assert.assertEquals("151297", viewModel.state.value.prompt)
            Assert.assertEquals("negative", viewModel.state.value.negativePrompt)
            Assert.assertTrue(viewModel.state.value.embeddings.last().isInPrompt)
        }

    /**
     * Starts the production embedding editor with a captured prompt pair and controlled metadata.
     *
     * @param prompt Initial positive prompt.
     * @param negativePrompt Initial negative prompt.
     * @author Dmitriy Moroz
     */
    private fun TestScope.createViewModel(
        prompt: String = "prompt",
        negativePrompt: String = "negative",
    ): EmbeddingViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return EmbeddingViewModel(
            diagnostics = mockk(relaxed = true),
            dispatchersProvider = testDispatchersProvider(dispatcher),
            fetchAndGetEmbeddingsUseCase = stubFetchAndGetEmbeddingsUseCase,
            preferenceManager = stubPreferenceManager,
            prompt = prompt,
            negativePrompt = negativePrompt,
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
