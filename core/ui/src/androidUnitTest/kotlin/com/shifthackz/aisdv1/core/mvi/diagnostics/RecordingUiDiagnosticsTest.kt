package com.shifthackz.aisdv1.core.mvi.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks bounded capture, screen lifecycle and trace correlation without requiring a platform tracer.
 *
 * @author Dmitriy Moroz
 */
class RecordingUiDiagnosticsTest {
    private val trace = TestTrace()

    @Test
    fun `given inactive diagnostics, state and trace observations are attempted, expected no recorded events`() {
        // Given
        val diagnostics = RecordingUiDiagnostics(4, 2, trace)
        val owner = diagnostics.register(UiDiagnosticComponent.ROOT)

        // When
        diagnostics.record(
            owner,
            UiDiagnosticEventType.MUTATION_REQUEST,
            UiDiagnosticSubtree.SCREEN
        )
        val span = diagnostics.beginTrace(
            owner,
            UiDiagnosticSubtree.SCREEN,
            UiDiagnosticOperation.STATE_UPDATE
        )
        diagnostics.finishTrace(span)

        // Then
        assertFalse(diagnostics.captureState.value)
        assertNull(span)
        assertTrue(diagnostics.snapshot().events.isEmpty())
        assertTrue(trace.sections.isEmpty())
    }

    @Test
    fun `given diagnostics with a two event limit, three observations arrive, expected newest events with complete counters`() {
        // Given
        val diagnostics = RecordingUiDiagnostics(2, 2, trace)
        val owner = diagnostics.register(UiDiagnosticComponent.ROOT)
        diagnostics.startCapture()

        // When
        diagnostics.record(
            owner,
            UiDiagnosticEventType.MUTATION_REQUEST,
            UiDiagnosticSubtree.SCREEN
        )
        diagnostics.record(
            owner,
            UiDiagnosticEventType.OBSERVED_EMISSION,
            UiDiagnosticSubtree.SCREEN
        )
        diagnostics.record(
            owner,
            UiDiagnosticEventType.COMPOSITION_COMMIT,
            UiDiagnosticSubtree.SAMPLER_FIELD
        )
        val snapshot = diagnostics.snapshot()

        // Then
        assertEquals(1L, snapshot.droppedEvents)
        assertEquals(
            listOf(
                UiDiagnosticEventType.OBSERVED_EMISSION,
                UiDiagnosticEventType.COMPOSITION_COMMIT
            ),
            snapshot.events.map { it.type },
        )
        assertEquals(listOf(1L, 1L), snapshot.events.map { it.revision })
        val screen = snapshot.counters.single { it.subtree == UiDiagnosticSubtree.SCREEN }
        val sampler = snapshot.counters.single { it.subtree == UiDiagnosticSubtree.SAMPLER_FIELD }
        assertEquals(1L, screen.mutationRequests)
        assertEquals(1L, screen.observedEmissions)
        assertEquals(1L, sampler.compositionCommits)
    }

    @Test
    fun `given diagnostic owner capacity is reached, an older owner records and unregisters, expected replacement owner preserved`() {
        // Given
        val diagnostics = RecordingUiDiagnostics(5, 1, trace)
        diagnostics.startCapture()
        val former = diagnostics.register(UiDiagnosticComponent.ROOT)
        val current = diagnostics.register(UiDiagnosticComponent.EDIT_TAG)

        // When
        diagnostics.unregister(former)
        diagnostics.record(former, UiDiagnosticEventType.INITIAL_STATE, UiDiagnosticSubtree.SCREEN)
        diagnostics.record(current, UiDiagnosticEventType.INITIAL_STATE, UiDiagnosticSubtree.SCREEN)
        val snapshot = diagnostics.snapshot()
        diagnostics.unregister(current)

        // Then
        assertEquals(1L, snapshot.discardedOwners)
        assertEquals(1L, snapshot.droppedEvents)
        assertEquals(current, snapshot.events.single().owner)
        assertTrue(snapshot.counters.all { it.owner == current })
        assertTrue(diagnostics.snapshot().counters.isEmpty())
    }

    @Test
    fun `given a captured platform trace, a later state emission arrives before completion, expected execution retains starting revision`() {
        // Given
        val diagnostics = RecordingUiDiagnostics(5, 2, trace)
        val owner = diagnostics.register(UiDiagnosticComponent.ROOT)
        diagnostics.startCapture()
        diagnostics.record(
            owner,
            UiDiagnosticEventType.OBSERVED_EMISSION,
            UiDiagnosticSubtree.SCREEN
        )

        // When
        val span = diagnostics.beginTrace(
            owner,
            UiDiagnosticSubtree.SAMPLER_FIELD,
            UiDiagnosticOperation.COMPOSE_EXECUTION
        )
        diagnostics.record(
            owner,
            UiDiagnosticEventType.OBSERVED_EMISSION,
            UiDiagnosticSubtree.SCREEN
        )
        diagnostics.finishTrace(span)
        val snapshot = diagnostics.snapshot()

        // Then
        val execution = snapshot.events.last()
        assertEquals(UiDiagnosticEventType.EXECUTION, execution.type)
        assertEquals(1L, execution.revision)
        assertEquals(UiDiagnosticOperation.COMPOSE_EXECUTION, execution.operation)
        assertTrue(checkNotNull(execution.durationNanos) >= 0L)
        assertEquals(
            1L,
            snapshot.counters.single { it.subtree == UiDiagnosticSubtree.SAMPLER_FIELD }.executions
        )
        assertEquals(
            listOf("SDAI/ROOT/SAMPLER_FIELD/COMPOSE_EXECUTION/o$owner/r1", "end"),
            trace.sections
        )
        assertTrue(
            snapshot.toExportText()
                .contains(",$owner,ROOT,SAMPLER_FIELD,EXECUTION,COMPOSE_EXECUTION,1,")
        )
    }

    @Test
    fun `given a trace from a previous capture, recording restarts before completion, expected platform section closes without a stale event`() {
        // Given
        val diagnostics = RecordingUiDiagnostics(5, 2, trace)
        val owner = diagnostics.register(UiDiagnosticComponent.ROOT)
        diagnostics.startCapture()
        val span = diagnostics.beginTrace(
            owner,
            UiDiagnosticSubtree.SCREEN,
            UiDiagnosticOperation.STATE_UPDATE
        )

        // When
        diagnostics.stopCapture()
        diagnostics.startCapture()
        diagnostics.finishTrace(span)

        // Then
        assertEquals(listOf("SDAI/ROOT/SCREEN/STATE_UPDATE/o$owner/r0", "end"), trace.sections)
        assertTrue(diagnostics.snapshot().events.isEmpty())
        assertTrue(diagnostics.snapshot().counters.all { it.executions == 0L })
    }

    private class TestTrace : UiDiagnosticTrace {
        val sections = mutableListOf<String>()

        override fun beginSection(label: String) {
            sections += label
        }

        override fun endSection() {
            sections += "end"
        }
    }
}
