package com.shifthackz.aisdv1.presentation.components.preview

import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.components.preview.action.ActionPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.brand.BrandPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.chart.ChartPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.chip.ChipPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.color.ColorPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.dialog.DialogPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.dropdown.DropdownPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.engine.EnginePreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.feedback.FeedbackPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.help.HelpPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.history.HistoryPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.image.ImagePreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.input.InputPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.item.ItemPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.navigation.NavigationPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.sheet.SheetPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.source.SourcePreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.surface.SurfacePreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.toolbar.ToolbarPreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.usage.UsagePreviewProvider
import com.shifthackz.aisdv1.presentation.components.preview.work.WorkPreviewProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks the scenario selectors used by Android Studio for the shared component catalog.
 *
 * @author Dmitriy Moroz
 */
class ComponentPreviewCatalogTest {
    @Test
    fun `given component preview families, picker scenarios are listed, expected stable nonempty and distinct names per family`() {
        // Given
        val providers = componentPreviewProviders()

        // When
        val families =
            providers.associateWith { provider -> provider.values.map { it.name }.toList() }

        // Then
        for ((provider, labels) in families) {
            val family = provider.javaClass.simpleName
            assertTrue(family, labels.isNotEmpty())
            assertTrue(family, labels.none(String::isBlank))
            assertEquals(family, labels.distinct(), labels)
            assertEquals(family, labels, labels.indices.map { provider.getDisplayName(it) })
        }
    }

    @Test
    fun `given current provider card previews, platform scenarios are listed, expected one example for each provider and platform`() {
        // Given
        val provider = SourcePreviewProvider()

        // When
        val cards =
            provider.values.map { it.name }.filter { it.startsWith("CurrentProviderCard · ") }
                .toSet()

        // Then
        val expected = ServerSource.entries.flatMap { source ->
            Platform.entries.map { platform -> "CurrentProviderCard · ${source.name} · ${platform.name}" }
        }.toSet()
        assertEquals(expected, cards)
    }
}

/**
 * Enumerates the component families that have a named Android Studio preview catalog.
 *
 * @author Dmitriy Moroz
 */
internal fun componentPreviewProviders(): List<ComponentPreviewProvider> = listOf(
    ActionPreviewProvider(),
    BrandPreviewProvider(),
    ChartPreviewProvider(),
    ChipPreviewProvider(),
    ColorPreviewProvider(),
    DialogPreviewProvider(),
    DropdownPreviewProvider(),
    EnginePreviewProvider(),
    FeedbackPreviewProvider(),
    HelpPreviewProvider(),
    HistoryPreviewProvider(),
    ImagePreviewProvider(),
    InputPreviewProvider(),
    ItemPreviewProvider(),
    NavigationPreviewProvider(),
    SheetPreviewProvider(),
    SourcePreviewProvider(),
    SurfacePreviewProvider(),
    ToolbarPreviewProvider(),
    UsagePreviewProvider(),
    WorkPreviewProvider(),
)
