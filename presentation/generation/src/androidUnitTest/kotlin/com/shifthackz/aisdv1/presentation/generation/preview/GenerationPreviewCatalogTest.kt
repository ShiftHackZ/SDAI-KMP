package com.shifthackz.aisdv1.presentation.generation.preview

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.shifthackz.aisdv1.domain.entity.FalAiModel
import com.shifthackz.aisdv1.domain.entity.NativeGenerationEngine
import com.shifthackz.aisdv1.domain.entity.NativeGenerationStage
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkLimitExceeded
import com.shifthackz.aisdv1.presentation.generation.model.GenerationModal
import com.shifthackz.aisdv1.presentation.generation.preview.editor.GenerationEditorPreviewCase
import com.shifthackz.aisdv1.presentation.generation.preview.editor.GenerationEditorPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.img2img.ImageGenerationPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.modal.GenerationModalPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.txt2img.TextGenerationPreviewParameterProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps Android Studio previews aligned with provider, inference progress and warning contracts.
 *
 * @author Dmitriy Moroz
 */
class GenerationPreviewCatalogTest {
    @Test
    fun `given text generation preview catalog, provider cases are listed, expected one labeled case for every provider`() {
        // Given
        val provider = TextGenerationPreviewParameterProvider()

        // When
        val cases = provider.namedCases { it.name }
        val providers = cases.filter { it.name.startsWith("Provider · ") }.map { it.state.mode }

        // Then
        assertEquals(ServerSource.entries.toList(), providers)
        assertTrue(cases.any { it.state.widthValidationError != null && it.state.heightValidationError != null })
        assertTrue(cases.any { it.state.isLoadingSamplers })
        assertTrue(cases.any { it.state.hasSamplerLoadFailed && it.state.availableSamplers.isEmpty() })
    }

    @Test
    fun `given image generation preview catalog, provider and Fal cases are inspected, expected supported model ranges and mask capabilities`() {
        // Given
        val provider = ImageGenerationPreviewParameterProvider()

        // When
        val cases = provider.namedCases { it.name }
        val providers = cases.filter { it.name.startsWith("Provider · ") }.map { it.state.mode }
        val endpoints = cases.filter { it.name.startsWith("Fal endpoint · ") }.map { it.state }
        val masked = cases.single { it.name == "Source with mask" }.state

        // Then
        assertEquals(ServerSource.entries.toList(), providers)
        assertEquals(FalAiModel.imageToImage, endpoints.map { it.falAiModel })
        for (state in endpoints) {
            val model = state.falAiModel
            assertTrue(state.samplingSteps in model.minInferenceSteps..model.maxInferenceSteps)
            assertTrue(state.cfgScale in model.minGuidanceScale..model.maxGuidanceScale)
            assertTrue(state.falAiAcceleration in model.supportedAccelerations)
        }
        assertTrue(masked.hasInputImage && masked.inPaint.hasMask && masked.sourceSupportsInPaint)
        assertEquals(
            setOf(ServerSource.LOCAL_APPLE_CORE_ML, ServerSource.EASY_DIFFUSION),
            cases.filter { it.state.hasInputImage && !it.state.sourceSupportsInPaint }
                .map { it.state.mode }.toSet(),
        )
    }

    @Test
    fun `given generation progress preview catalog, native and warning cases are inspected, expected every phase engine and warning represented`() {
        // Given
        val provider = GenerationModalPreviewParameterProvider()

        // When
        val cases = provider.namedCases { it.name }
        val stages = cases.filter { it.name.startsWith("Native stage · ") }
            .map { (it.modal as GenerationModal.Generating).nativeStage }
        val engines = cases.filter { it.name.startsWith("Engine counter policy · ") }
            .map { (it.modal as GenerationModal.Generating).nativeEngine }
        val warnings = cases.filter { it.name.startsWith("Benchmark warning · ") }
            .map { (it.modal as GenerationModal.Benchmark.ExceedsRecommendation).reasons.single() }

        // Then
        assertEquals(NativeGenerationStage.entries.toList(), stages)
        assertEquals(NativeGenerationEngine.entries.toList(), engines)
        assertEquals(BenchmarkLimitExceeded.entries.toList(), warnings)
    }

    @Test
    fun `given tag editor preview catalog, weights are read, expected plain tags and supported weight limits represented`() {
        // Given
        val provider = GenerationEditorPreviewParameterProvider()

        // When
        val tags =
            provider.namedCases { it.name }.filterIsInstance<GenerationEditorPreviewCase.Tag>()
        val weights = tags.associate { it.name to it.state.currentValue }

        // Then
        assertTrue(tags.any { it.state.currentTag.isBlank() && it.state.extraType == null })
        assertEquals(null, weights.getValue("Tag · Plain"))
        assertEquals(0.8, weights.getValue("Tag · LoRA weight"))
        assertEquals(1.25, weights.getValue("Tag · Hypernetwork weight"))
        assertEquals(-10.0, weights.getValue("Tag · Minimum weight"))
        assertEquals(10.0, weights.getValue("Tag · Maximum weight"))
    }

    /**
     * Resolves the catalog using the same names an editor uses to identify previews.
     *
     * @param label Scenario name used by the preview picker.
     * @author Dmitriy Moroz
     */
    private fun <T> PreviewParameterProvider<T>.namedCases(label: (T) -> String): List<T> {
        val cases = values.toList()
        val labels = cases.map(label)
        assertEquals(labels, labels.distinct())
        assertEquals(labels, cases.indices.map { getDisplayName(it) })
        return cases
    }
}
