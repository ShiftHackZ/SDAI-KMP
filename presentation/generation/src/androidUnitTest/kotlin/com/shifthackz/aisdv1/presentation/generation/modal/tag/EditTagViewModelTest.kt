package com.shifthackz.aisdv1.presentation.generation.modal.tag

import androidx.lifecycle.viewModelScope
import io.mockk.mockk
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.presentation.components.model.ExtraType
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
 * Exercises prompt edits and buffered effects using a single scheduler for the ViewModel lifecycle.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EditTagViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var activeViewModel: EditTagViewModel? = null

    @Before
    fun installDispatcher() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun releaseDispatcher() {
        activeViewModel?.viewModelScope?.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun `given edit tag, initial tag data is loaded, expected prompt and original LoRA tag are retained`() =
        runTest {
            // Given
            // The existing createViewModel fixture receives prompt <lora:tag:1>, negative prompt negative,
            // and the original positive LoRA tag.

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            val expected = EditTagState(
                prompt = "prompt <lora:tag:1>",
                negativePrompt = "negative",
                originalTag = "<lora:tag:1>",
                currentTag = "<lora:tag:1>",
                extraType = ExtraType.Lora,
                isNegative = false,
            )
            val actual = viewModel.state.value
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given edit tag, UpdateTag is received, expected current tag changes and original tag is retained`() =
        runTest {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(EditTagIntent.UpdateTag("<lora:tag_5598:1>"))
            advanceUntilIdle()

            val state = viewModel.state.value
            // Then
            Assert.assertEquals("<lora:tag_5598:1>", state.currentTag)
            Assert.assertEquals("<lora:tag:1>", state.originalTag)
            Assert.assertNotEquals(state.originalTag, state.currentTag)

        }

    @Test
    fun `given edit tag, tag weight increment is received, expected current weight becomes one point twenty five and original tag is retained`() =
        runTest {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(EditTagIntent.Value.Increment)
            advanceUntilIdle()

            val state = viewModel.state.value
            // Then
            Assert.assertEquals("<lora:tag:1.25>", state.currentTag)
            Assert.assertEquals("<lora:tag:1>", state.originalTag)
            Assert.assertNotEquals(state.originalTag, state.currentTag)

        }

    @Test
    fun `given edit tag, tag weight decrement is received, expected current weight becomes zero point seventy five and original tag is retained`() =
        runTest {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(EditTagIntent.Value.Decrement)
            advanceUntilIdle()

            val state = viewModel.state.value
            // Then
            Assert.assertEquals("<lora:tag:0.75>", state.currentTag)
            Assert.assertEquals("<lora:tag:1>", state.originalTag)
            Assert.assertNotEquals(state.originalTag, state.currentTag)

        }

    @Test
    fun `given edit tag, received Action Apply intent, expected ApplyPrompts effect with valid prompt delivered to effect collector`() =
        runTest {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.processIntent(EditTagIntent.Value.Increment)
            // When
            viewModel.processIntent(EditTagIntent.Action.Apply)
            advanceUntilIdle()

            val expected = "prompt <lora:tag:1.25>"
            val actual =
                (withTimeout(1000) { viewModel.effect.first() } as? EditTagEffect.ApplyPrompts)?.prompt
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given edit tag, received Action Delete intent, expected ApplyPrompts effect with prompt that does not contain tag delivered to effect collector`() =
        runTest {
            // Given

            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(EditTagIntent.Action.Delete)
            advanceUntilIdle()

            val expected = "prompt"
            val actual =
                (withTimeout(1000) { viewModel.effect.first() } as? EditTagEffect.ApplyPrompts)?.prompt
            // Then
            Assert.assertEquals(expected, actual)

        }

    @Test
    fun `given a hypernetwork tag belongs to the negative prompt, its numeric value changes then Apply is pressed, expected only negative prompt replaced`() =
        runTest {
            // Given
            val original = "<hyper_net:shadows:0.5>"
            val viewModel = createViewModel(
                prompt = "forest",
                negativePrompt = "blur, $original",
                tag = original,
                isNegative = true,
            )

            // When
            viewModel.processIntent(EditTagIntent.UpdateValue(0.75))
            viewModel.processIntent(EditTagIntent.Action.Apply)
            val effect = withTimeout(1000) { viewModel.effect.first() }

            // Then
            Assert.assertEquals(
                EditTagEffect.ApplyPrompts(
                    "forest",
                    "blur, <hyper_net:shadows:0.75>"
                ), effect
            )
            Assert.assertEquals(original, viewModel.state.value.originalTag)
        }

    @Test
    fun `given an extra tag reaches the maximum weight, increment is requested, expected effective tag left unchanged`() =
        runTest {
            // Given
            val original = "<lora:tag:10>"
            val viewModel = createViewModel(prompt = original, tag = original)

            // When
            viewModel.processIntent(EditTagIntent.Value.Increment)

            // Then
            Assert.assertEquals(original, viewModel.state.value.currentTag)
            Assert.assertEquals(EditTagConstants.EXTRA_MAXIMUM, viewModel.state.value.currentValue)
        }

    @Test
    fun `given the edited tag is plain text, a numeric update is requested, expected text unchanged`() =
        runTest {
            // Given
            val viewModel = createViewModel(prompt = "forest, soft light", tag = "soft light")

            // When
            viewModel.processIntent(EditTagIntent.UpdateValue(2.0))
            viewModel.processIntent(EditTagIntent.Value.Decrement)

            // Then
            Assert.assertEquals("soft light", viewModel.state.value.currentTag)
            Assert.assertNull(viewModel.state.value.currentValue)
        }

    @Test
    fun `given a negative prompt contains a captured tag, Delete is pressed, expected original positive and cleaned negative prompt`() =
        runTest {
            // Given
            val viewModel = createViewModel(
                prompt = "portrait",
                negativePrompt = "blur, grain",
                tag = "grain",
                isNegative = true,
            )

            // When
            viewModel.processIntent(EditTagIntent.Action.Delete)
            val effect = withTimeout(1000) { viewModel.effect.first() }

            // Then
            Assert.assertEquals(EditTagEffect.ApplyPrompts("portrait", "blur"), effect)
        }

    @Test
    fun `given a tag has unapplied edits, Close is pressed, expected Close effect and unchanged captured prompt`() =
        runTest {
            // Given
            val viewModel = createViewModel()
            viewModel.processIntent(EditTagIntent.UpdateTag("draft"))

            // When
            viewModel.processIntent(EditTagIntent.Close)
            val effect = withTimeout(1000) { viewModel.effect.first() }

            // Then
            Assert.assertEquals(EditTagEffect.Close, effect)
            Assert.assertEquals("prompt <lora:tag:1>", viewModel.state.value.prompt)
        }

    /**
     * Starts the production editor with a captured prompt pair and tag.
     *
     * @param prompt Captured positive prompt before editing.
     * @param negativePrompt Captured negative prompt before editing.
     * @param tag Selected original tag.
     * @param isNegative Whether the selected tag is in the negative prompt.
     * @author Dmitriy Moroz
     */
    private fun TestScope.createViewModel(
        prompt: String = "prompt <lora:tag:1>",
        negativePrompt: String = "negative",
        tag: String = "<lora:tag:1>",
        isNegative: Boolean = false,
    ): EditTagViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return EditTagViewModel(
            diagnostics = mockk(relaxed = true),
            dispatchersProvider = testDispatchersProvider(dispatcher),
            prompt = prompt,
            negativePrompt = negativePrompt,
            tag = tag,
            isNegative = isNegative,
        ).also { activeViewModel = it }
    }

    private fun testDispatchersProvider(dispatcher: CoroutineDispatcher) =
        object : DispatchersProvider {
            override val io: CoroutineDispatcher = dispatcher
            override val ui: CoroutineDispatcher = dispatcher
            override val immediate: CoroutineDispatcher = dispatcher
        }
}
