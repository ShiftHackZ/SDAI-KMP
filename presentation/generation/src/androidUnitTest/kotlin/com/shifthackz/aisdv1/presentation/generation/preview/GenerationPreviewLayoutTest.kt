package com.shifthackz.aisdv1.presentation.generation.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.generation.preview.editor.GenerationEditorPreview
import com.shifthackz.aisdv1.presentation.generation.preview.editor.GenerationEditorPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.img2img.ImageGenerationPreview
import com.shifthackz.aisdv1.presentation.generation.preview.img2img.ImageGenerationPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.inpaint.InPaintPreview
import com.shifthackz.aisdv1.presentation.generation.preview.inpaint.InPaintPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.modal.GenerationModalPreview
import com.shifthackz.aisdv1.presentation.generation.preview.modal.GenerationModalPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.modal.GenerationResultPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.txt2img.TextGenerationPreview
import com.shifthackz.aisdv1.presentation.generation.preview.txt2img.TextGenerationPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.upscaler.UpscalerComponentPreview
import com.shifthackz.aisdv1.presentation.generation.preview.upscaler.UpscalerComponentPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.upscaler.UpscalerScreenPreview
import com.shifthackz.aisdv1.presentation.generation.preview.upscaler.UpscalerScreenPreviewParameterProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks that generation preview bodies render visible controls or status in inspection mode.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w360dp-h800dp")
class GenerationPreviewLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `given generation form and catalog previews, scenarios render at compact width, expected visible labels controls or progress`() {
        // Given
        Localization.setLanguageCode("en")
        // The tag dialog does not settle when switched in this preview host. Its fixtures have a separate test.
        val catalogEditors =
            previewScenes(GenerationEditorPreviewParameterProvider()) { GenerationEditorPreview(it) }
                .filterNot { it.name.startsWith("Tag · ") }
        val scenes =
            previewScenes(TextGenerationPreviewParameterProvider()) { TextGenerationPreview(it) } +
                    previewScenes(ImageGenerationPreviewParameterProvider()) {
                        ImageGenerationPreview(
                            it
                        )
                    } + catalogEditors +
                    previewScenes(InPaintPreviewParameterProvider()) { InPaintPreview(it) } +
                    previewScenes(UpscalerScreenPreviewParameterProvider()) {
                        UpscalerScreenPreview(
                            it
                        )
                    } +
                    previewScenes(UpscalerComponentPreviewParameterProvider()) {
                        UpscalerComponentPreview(
                            it
                        )
                    }

        // When
        val selected = showPreviews(scenes)

        // Then
        assertVisibleContent(scenes, selected)
    }

    @Test
    fun `given generation operation and result previews, each scenario renders at compact width, expected visible labels controls or progress`() {
        // Given
        Localization.setLanguageCode("en")
        val scenes =
            previewScenes(GenerationModalPreviewParameterProvider()) { GenerationModalPreview(it) } +
                    previewScenes(GenerationResultPreviewParameterProvider()) {
                        GenerationModalPreview(
                            it
                        )
                    }

        // When
        val selected = showPreviews(scenes)

        // Then
        assertVisibleContent(scenes, selected)
    }

    /**
     * Uses the IDE's inspection flag and resets remembered layout state between scenarios.
     *
     * @param scenes Ordered named previews to render.
     * @author Dmitriy Moroz
     */
    private fun showPreviews(scenes: List<GenerationPreviewScene>) =
        mutableStateOf(scenes.first()).also { selected ->
            compose.mainClock.autoAdvance = false
            compose.setContent {
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    val scene = selected.value
                    key(scene) { scene.content() }
                }
            }
        }

    /**
     * Checks rendered semantics, including dialogs that compose in a separate root.
     *
     * @param scenes Ordered named previews to verify.
     * @param selected Scenario currently composed in the test view.
     * @author Dmitriy Moroz
     */
    private fun assertVisibleContent(
        scenes: List<GenerationPreviewScene>,
        selected: MutableState<GenerationPreviewScene>,
    ) {
        val renderedContent = SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) or
                SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription) or
                SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo) or
                SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)
        for (scene in scenes) {
            val nodes = try {
                compose.runOnUiThread { selected.value = scene }
                compose.mainClock.advanceTimeBy(320)
                compose.onAllNodes(renderedContent, useUnmergedTree = true).fetchSemanticsNodes()
            } catch (error: RuntimeException) {
                throw AssertionError("Unable to render preview ${scene.name}", error)
            }
            val hasVisibleContent =
                nodes.any { it.boundsInWindow.width > 0 && it.boundsInWindow.height > 0 }
            assertTrue(scene.name, hasVisibleContent)
        }
    }

    /**
     * Captures the provider's label with the real preview body for diagnostic failures.
     *
     * @param provider Preview parameters exposed to the IDE.
     * @param content Rendering entry point for the provider's scenario type.
     * @author Dmitriy Moroz
     */
    private fun <T> previewScenes(
        provider: PreviewParameterProvider<T>,
        content: @Composable (T) -> Unit,
    ): List<GenerationPreviewScene> = provider.values.mapIndexed { index, value ->
        GenerationPreviewScene(requireNotNull(provider.getDisplayName(index))) {
            content(value)
        }
    }.toList()
}

/**
 * Captured preview entry point to render independently of the live application state.
 *
 * @param name IDE label identifying a fixture.
 * @param content Composable entry point for the chosen fixture.
 * @author Dmitriy Moroz
 */
private class GenerationPreviewScene(val name: String, val content: @Composable () -> Unit)
