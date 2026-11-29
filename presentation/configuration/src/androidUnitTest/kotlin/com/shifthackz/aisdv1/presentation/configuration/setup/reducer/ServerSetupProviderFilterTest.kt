package com.shifthackz.aisdv1.presentation.configuration.setup.reducer

import com.shifthackz.aisdv1.domain.entity.FeatureTag
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.ServerSourceReadiness
import com.shifthackz.aisdv1.domain.entity.ServerSourceType
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupIntent
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies discovery filters preserve a selectable provider and leave the setup draft intact.
 *
 * @author Dmitriy Moroz
 */
class ServerSetupProviderFilterTest {
    private var state = ServerSetupState(
        allowedModes = listOf(
            ServerSource.AUTOMATIC1111,
            ServerSource.EASY_DIFFUSION,
            ServerSource.LOCAL_MICROSOFT_ONNX,
            ServerSource.HUGGING_FACE,
        ),
    )
    private val processor = ServerSetupIntentProcessor(
        router = mockk(),
        linksProvider = mockk(),
        currentState = { state },
        updateState = { state = it(state) },
        emitEffect = { error("Filtering must not emit an effect") },
        localModelDownloadClickReducer = { error("Filtering must not open a model download") },
        deleteLocalModel = { _, _ -> error("Filtering must not remove a model") },
        download = { _, _, _ -> error("Filtering must not download a model") },
        validateAndConnectToServer = { error("Filtering must not submit configuration") },
        connectToServer = { error("Filtering must not connect") },
    )

    @Test
    fun `given selected self hosted provider, local type selected, expected first matching local provider selected`() {
        // Given
        state = state.copy(serverUrl = "https://generation.example")

        // When
        processor.process(ServerSetupIntent.UpdateSourceTypeFilter(ServerSourceType.LOCAL))

        // Then
        assertEquals(ServerSourceType.LOCAL, state.sourceTypeFilter)
        assertEquals(ServerSource.LOCAL_MICROSOFT_ONNX, state.mode)
        assertEquals("https://generation.example", state.serverUrl)
    }

    @Test
    fun `given provider matching current filters, another matching filter enabled, expected explicit selection retained`() {
        // Given
        state = state.copy(mode = ServerSource.EASY_DIFFUSION)

        // When
        processor.process(ServerSetupIntent.ToggleSourceReadinessFilter(ServerSourceReadiness.STABLE))
        processor.process(ServerSetupIntent.ToggleSourceTagFilter(FeatureTag.Img2Img))

        // Then
        assertEquals(ServerSource.EASY_DIFFUSION, state.mode)
        assertEquals(setOf(ServerSourceReadiness.STABLE), state.sourceReadinessFilters)
        assertEquals(setOf(FeatureTag.Img2Img), state.sourceTagFilters)
    }

    @Test
    fun `given stable providers only, local type selected, expected impossible filter combination rejected`() {
        // Given
        state = state.copy(sourceReadinessFilters = setOf(ServerSourceReadiness.STABLE))
        val before = state

        // When
        processor.process(ServerSetupIntent.UpdateSourceTypeFilter(ServerSourceType.LOCAL))

        // Then
        assertEquals(before, state)
    }

    @Test
    fun `given local provider filter, stable readiness selected, expected previously visible provider retained`() {
        // Given
        state = state.copy(
            sourceTypeFilter = ServerSourceType.LOCAL,
            mode = ServerSource.LOCAL_MICROSOFT_ONNX,
        )
        val before = state

        // When
        processor.process(ServerSetupIntent.ToggleSourceReadinessFilter(ServerSourceReadiness.STABLE))

        // Then
        assertEquals(before, state)
    }

    @Test
    fun `given beta provider selected, readiness filter toggled off, expected filter cleared and provider retained`() {
        // Given
        state = state.copy(
            mode = ServerSource.LOCAL_MICROSOFT_ONNX,
            sourceReadinessFilters = setOf(ServerSourceReadiness.BETA),
        )

        // When
        processor.process(ServerSetupIntent.ToggleSourceReadinessFilter(ServerSourceReadiness.BETA))

        // Then
        assertTrue(state.sourceReadinessFilters.isEmpty())
        assertEquals(ServerSource.LOCAL_MICROSOFT_ONNX, state.mode)
    }

    @Test
    fun `given image input capability required, hypernetwork filter enabled, expected provider supporting both selected`() {
        // Given
        state = state.copy(
            mode = ServerSource.EASY_DIFFUSION,
            sourceTagFilters = setOf(FeatureTag.Img2Img),
        )

        // When
        processor.process(ServerSetupIntent.ToggleSourceTagFilter(FeatureTag.HyperNetworks))

        // Then
        assertEquals(setOf(FeatureTag.Img2Img, FeatureTag.HyperNetworks), state.sourceTagFilters)
        assertEquals(ServerSource.AUTOMATIC1111, state.mode)
    }

    @Test
    fun `given image input capability required, incompatible offline filter enabled, expected existing filters retained`() {
        // Given
        state = state.copy(sourceTagFilters = setOf(FeatureTag.Img2Img))
        val before = state

        // When
        processor.process(ServerSetupIntent.ToggleSourceTagFilter(FeatureTag.Offline))

        // Then
        assertEquals(before, state)
    }

    @Test
    fun `given image input and hypernetwork filters, one capability removed, expected other capability retained`() {
        // Given
        state = state.copy(sourceTagFilters = setOf(FeatureTag.Img2Img, FeatureTag.HyperNetworks))

        // When
        processor.process(ServerSetupIntent.ToggleSourceTagFilter(FeatureTag.HyperNetworks))

        // Then
        assertEquals(setOf(FeatureTag.Img2Img), state.sourceTagFilters)
        assertEquals(ServerSource.AUTOMATIC1111, state.mode)
    }

    @Test
    fun `given filtered and sorted provider catalog, reset selected, expected filters cleared with search and sort retained`() {
        // Given
        state = state.copy(
            mode = ServerSource.LOCAL_MICROSOFT_ONNX,
            sourceTypeFilter = ServerSourceType.LOCAL,
            sourceReadinessFilters = setOf(ServerSourceReadiness.BETA),
            sourceTagFilters = setOf(FeatureTag.Offline),
        )
        processor.process(ServerSetupIntent.UpdateSourceSearchQuery("onnx"))
        processor.process(ServerSetupIntent.UpdateSourceSortOrder(ServerSetupState.SourceSortOrder.RECENTLY_UPDATED))

        // When
        processor.process(ServerSetupIntent.ResetSourceFilters)

        // Then
        assertNull(state.sourceTypeFilter)
        assertTrue(state.sourceReadinessFilters.isEmpty())
        assertTrue(state.sourceTagFilters.isEmpty())
        assertEquals(ServerSource.LOCAL_MICROSOFT_ONNX, state.mode)
        assertEquals("onnx", state.sourceSearchQuery)
        assertEquals(ServerSetupState.SourceSortOrder.RECENTLY_UPDATED, state.sourceSortOrder)
    }
}
