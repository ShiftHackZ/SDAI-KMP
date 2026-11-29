package com.shifthackz.aisdv1.core.mvi

import androidx.lifecycle.ViewModelStore
import com.shifthackz.aisdv1.core.mvi.diagnostics.NoOpUiDiagnostics
import com.shifthackz.aisdv1.core.mvi.diagnostics.RecordingUiDiagnostics
import com.shifthackz.aisdv1.core.mvi.diagnostics.UiDiagnosticComponent
import com.shifthackz.aisdv1.core.mvi.diagnostics.UiDiagnosticEventType
import com.shifthackz.aisdv1.core.mvi.diagnostics.UiDiagnosticTrace
import com.shifthackz.aisdv1.core.mvi.diagnostics.UiDiagnostics
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks the lifecycle and state/effect delivery shared by the app's ViewModels.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BaseMviViewModelTest {
    private val store = ViewModelStore()
    private val trace = object : UiDiagnosticTrace {
        override fun beginSection(label: String) = Unit
        override fun endSection() = Unit
    }

    @After
    fun clearModels() {
        store.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun `given a screen attaches before capture begins, diagnostics starts and state changes, expected one initial observation and one later emission`() =
        runTest {
            // Given
            val diagnostics = RecordingUiDiagnostics(32, 1, trace)
            val model = model(diagnostics)
            model.attachDiagnostics()
            runCurrent()

            // When
            diagnostics.startCapture()
            runCurrent()
            model.processIntent(Intent.Increment)
            runCurrent()

            // Then
            val observations = diagnostics.snapshot().events.map { it.type }.filter {
                it == UiDiagnosticEventType.INITIAL_STATE || it == UiDiagnosticEventType.OBSERVED_EMISSION
            }
            assertEquals(
                listOf(
                    UiDiagnosticEventType.INITIAL_STATE,
                    UiDiagnosticEventType.OBSERVED_EMISSION
                ),
                observations,
            )
            assertEquals(listOf(false, true), model.captureChanges)
            assertEquals(State(1), model.state.value)
        }

    @Test
    fun `given a screen has two diagnostic consumers, one detaches twice and the second later detaches, expected observation stops only after the last consumer`() =
        runTest {
            // Given
            val diagnostics = RecordingUiDiagnostics(32, 1, trace)
            val model = model(diagnostics)
            val first = model.attachDiagnostics()
            val second = model.attachDiagnostics()
            diagnostics.startCapture()
            runCurrent()

            // When
            first()
            first()
            model.processIntent(Intent.Increment)
            runCurrent()
            second()
            model.processIntent(Intent.Increment)
            runCurrent()

            // Then
            val events = diagnostics.snapshot().events
            assertEquals(1, events.count { it.type == UiDiagnosticEventType.INITIAL_STATE })
            assertEquals(1, events.count { it.type == UiDiagnosticEventType.OBSERVED_EMISSION })
            assertEquals(State(2), model.state.value)
        }

    @Test
    fun `given a screen observes diagnostic capture, capture stops and restarts, expected the current state observed once on restart`() =
        runTest {
            // Given
            val diagnostics = RecordingUiDiagnostics(32, 1, trace)
            val model = model(diagnostics)
            model.attachDiagnostics()
            diagnostics.startCapture()
            runCurrent()

            // When
            diagnostics.stopCapture()
            runCurrent()
            model.processIntent(Intent.Increment)
            runCurrent()
            diagnostics.startCapture()
            runCurrent()

            // Then
            assertEquals(listOf(true, false, true), model.captureChanges)
            assertEquals(
                listOf(UiDiagnosticEventType.INITIAL_STATE),
                diagnostics.snapshot().events.map { it.type },
            )
            assertEquals(State(1), model.state.value)
        }

    @Test
    fun `given a screen owns a diagnostic registration, the ViewModel is cleared then detached, expected no retained owner or new observer`() =
        runTest {
            // Given
            val diagnostics = RecordingUiDiagnostics(32, 1, trace)
            val model = model(diagnostics)
            val detach = model.attachDiagnostics()
            diagnostics.startCapture()
            runCurrent()

            // When
            store.clear()
            detach()
            model.attachDiagnostics()()
            diagnostics.stopCapture()
            runCurrent()

            // Then
            assertTrue(diagnostics.snapshot().counters.isEmpty())
            assertEquals(listOf(true), model.captureChanges)
        }

    @Test
    fun `given diagnostics is unsupported, normal screen intents update state and publish an effect, expected effect delivered with no capture observer`() =
        runTest {
            // Given
            val model = model(NoOpUiDiagnostics)
            val detach = model.attachDiagnostics()

            // When
            model.processIntent(Intent.Increment)
            model.processIntent(Intent.Notify)
            runCurrent()
            val effect = model.effect.first()
            detach()

            // Then
            assertEquals(State(1), model.state.value)
            assertEquals(Effect.Updated, effect)
            assertTrue(model.captureChanges.isEmpty())
        }

    /**
     * Installs a lifecycle-owned ViewModel on the same test dispatcher as its effects.
     *
     * @param diagnostics Production capture implementation or disabled platform binding.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.model(diagnostics: UiDiagnostics): TestViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        return TestViewModel(diagnostics, dispatcher).also { store.put("screen", it) }
    }

    private data class State(val updates: Int) : MviState

    private enum class Intent : MviIntent { Increment, Notify }

    private enum class Effect : MviEffect { Updated }

    /**
     * Drives normal state mutations and effects while exposing only capture changes to assertions.
     *
     * @param diagnostics Diagnostics implementation registered through the normal ViewModel contract.
     * @param dispatcher Scheduler used by the screen effect dispatcher.
     *
     * @author Dmitriy Moroz
     */
    private class TestViewModel(diagnostics: UiDiagnostics, dispatcher: CoroutineDispatcher) :
        BaseMviViewModel<State, Intent, Effect>(
            diagnostics,
            UiDiagnosticComponent.ROOT,
            State(0),
            dispatcher,
        ) {
        val captureChanges = mutableListOf<Boolean>()

        override fun processIntent(intent: Intent) {
            when (intent) {
                Intent.Increment -> updateState { it.copy(updates = it.updates + 1) }
                Intent.Notify -> emitEffect(Effect.Updated)
            }
        }

        override fun onDiagnosticCaptureChanged(isCapturing: Boolean) {
            captureChanges += isCapturing
        }
    }
}
