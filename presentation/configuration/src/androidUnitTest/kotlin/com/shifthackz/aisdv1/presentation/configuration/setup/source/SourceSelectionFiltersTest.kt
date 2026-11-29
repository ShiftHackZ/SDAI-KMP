package com.shifthackz.aisdv1.presentation.configuration.setup.source

import com.shifthackz.aisdv1.domain.entity.FeatureTag
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.ServerSourceReadiness
import com.shifthackz.aisdv1.domain.entity.ServerSourceType
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState.SourceSortOrder
import com.shifthackz.aisdv1.presentation.configuration.setup.content.ServerSetupStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the provider list and available filter choices for the screen's discovery state.
 *
 * @author Dmitriy Moroz
 */
class SourceSelectionFiltersTest {
    private val strings = ServerSetupStrings()
    private val state = ServerSetupState(
        allowedModes = listOf(
            ServerSource.EASY_DIFFUSION,
            ServerSource.AUTOMATIC1111,
            ServerSource.OPEN_AI_COMPATIBLE,
            ServerSource.SWARM_UI,
            ServerSource.LOCAL_MICROSOFT_ONNX,
            ServerSource.FAL_AI,
        ),
    )

    @Test
    fun `given provider search, mixed case words match the key and version, expected only matching allowed sources`() {
        // Given
        val query = state.copy(sourceSearchQuery = "  EASY_DIFFUSION   2026.10  ")

        // When
        val matches = query.visibleSources(strings)

        // Then
        assertEquals(listOf(ServerSource.EASY_DIFFUSION), matches)
    }

    @Test
    fun `given provider search, only one query word matches, expected an empty result`() {
        // Given
        val query = state.copy(sourceSearchQuery = "easy_diffusion unrelated")

        // When
        val matches = query.visibleSources(strings)

        // Then
        assertTrue(matches.isEmpty())
    }

    @Test
    fun `given provider filters, self hosted stable image editing with LoRA is selected, expected only providers with every tag`() {
        // Given
        val filters = state.copy(
            sourceTypeFilter = ServerSourceType.SELF_HOSTED,
            sourceReadinessFilters = setOf(ServerSourceReadiness.STABLE),
            sourceTagFilters = setOf(FeatureTag.Img2Img, FeatureTag.Lora),
        )

        // When
        val matches = filters.visibleSources(strings)

        // Then
        assertEquals(listOf(ServerSource.AUTOMATIC1111, ServerSource.SWARM_UI), matches)
    }

    @Test
    fun `given provider sorting, update date direction changes, expected chronological results with stable ties`() {
        // Given
        val providers = state.copy(allowedModes = state.allowedModes.take(4))

        // When
        val default = providers.visibleSources(strings)
        val recent = providers.copy(sourceSortOrder = SourceSortOrder.RECENTLY_UPDATED)
            .visibleSources(strings)
        val oldest =
            providers.copy(sourceSortOrder = SourceSortOrder.OLDEST_UPDATED).visibleSources(strings)

        // Then
        assertEquals(providers.allowedModes, default)
        assertEquals(
            listOf(
                ServerSource.OPEN_AI_COMPATIBLE,
                ServerSource.EASY_DIFFUSION,
                ServerSource.AUTOMATIC1111,
                ServerSource.SWARM_UI
            ),
            recent,
        )
        assertEquals(
            listOf(
                ServerSource.AUTOMATIC1111,
                ServerSource.SWARM_UI,
                ServerSource.EASY_DIFFUSION,
                ServerSource.OPEN_AI_COMPATIBLE
            ),
            oldest,
        )
    }

    @Test
    fun `given filtered providers, a filter choice would leave no providers, expected unavailable choice while active filters remain removable`() {
        // Given
        val filters = state.copy(
            sourceTypeFilter = ServerSourceType.LOCAL,
            sourceReadinessFilters = setOf(ServerSourceReadiness.BETA),
            sourceTagFilters = setOf(FeatureTag.Offline),
        )

        // When
        val canChooseCloud = filters.isSourceTypeEnabled(ServerSourceType.CLOUD)
        val canChooseImageEditing = filters.isSourceTagEnabled(FeatureTag.Img2Img)
        val canChooseTextGeneration = filters.isSourceTagEnabled(FeatureTag.Txt2Img)
        val canRemoveType = filters.isSourceTypeEnabled(ServerSourceType.LOCAL)
        val canRemoveReadiness = filters.isSourceReadinessEnabled(ServerSourceReadiness.BETA)
        val canRemoveTag = filters.isSourceTagEnabled(FeatureTag.Offline)

        // Then
        assertFalse(canChooseCloud)
        assertFalse(canChooseImageEditing)
        assertTrue(canChooseTextGeneration)
        assertTrue(canRemoveType)
        assertTrue(canRemoveReadiness)
        assertTrue(canRemoveTag)
    }
}
