package com.shifthackz.aisdv1.presentation.generation.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.generation.preview.img2img.ImageGenerationPreview
import com.shifthackz.aisdv1.presentation.generation.preview.img2img.ImageGenerationPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.modal.GenerationModalPreview
import com.shifthackz.aisdv1.presentation.generation.preview.modal.GenerationModalPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.modal.GenerationResultPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.generation.preview.txt2img.TextGenerationPreview
import com.shifthackz.aisdv1.presentation.generation.preview.txt2img.TextGenerationPreviewParameterProvider
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Renders existing Compose preview fixtures and checks the visible state of production screens.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class GenerationPreviewRenderingTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given provider text generation previews, each form renders, expected Generate available on every ready provider`() {
        // Given
        val cases = TextGenerationPreviewParameterProvider().values.filter {
            it.name.startsWith("Provider · ")
        }.toList()
        var current by mutableStateOf(cases.first())

        // When
        compose.setContent {
            key(current.name) { TextGenerationPreview(current) }
        }

        // Then
        for (scenario in cases) {
            compose.runOnUiThread { current = scenario }
            compose.onNodeWithText(Localization.string("action_generate"))
                .assertIsDisplayed()
                .assertIsEnabled()
        }
    }

    @Test
    fun `given provider image generation previews with no source image, each form renders, expected blocked generation or provider configuration`() {
        // Given
        val cases = ImageGenerationPreviewParameterProvider().values.filter {
            it.name.startsWith("Provider · ")
        }.toList()
        val supported = setOf(
            ServerSource.AUTOMATIC1111,
            ServerSource.SWARM_UI,
            ServerSource.EASY_DIFFUSION,
            ServerSource.HORDE,
            ServerSource.HUGGING_FACE,
            ServerSource.STABILITY_AI,
            ServerSource.LOCAL_APPLE_CORE_ML,
            ServerSource.FAL_AI,
            ServerSource.ARLI_AI,
        )
        var current by mutableStateOf(cases.first())

        // When
        compose.setContent {
            key(current.name) { ImageGenerationPreview(current) }
        }

        // Then
        for (scenario in cases) {
            compose.runOnUiThread { current = scenario }
            if (scenario.state.mode in supported) {
                compose.onNodeWithText(Localization.string("action_generate"))
                    .assertIsDisplayed()
                    .assertIsNotEnabled()
            } else {
                compose.onNodeWithText(Localization.string("action_change_configuration"))
                    .assertIsDisplayed()
                    .assertIsEnabled()
                compose.onNodeWithText(Localization.string("action_generate")).assertDoesNotExist()
            }
        }
    }

    @Test
    fun `given text generation preview with invalid dimensions, form renders, expected both validation messages displayed`() {
        // Given
        val scenario = TextGenerationPreviewParameterProvider().values.single {
            it.name == "Dimension validation"
        }

        // When
        compose.setContent { TextGenerationPreview(scenario) }

        // Then
        compose.onNodeWithText("Enter a supported width").assertIsDisplayed()
        compose.onNodeWithText("Enter a supported height").assertIsDisplayed()
    }

    @Test
    fun `given image generation preview with a provider error, form renders, expected error remains visible`() {
        // Given
        val scenario = ImageGenerationPreviewParameterProvider().values.single {
            it.name == "Inline error"
        }

        // When
        compose.setContent { ImageGenerationPreview(scenario) }

        // Then
        compose.onNodeWithText("The source image could not be processed.").assertIsDisplayed()
    }

    @Test
    fun `given completed generation preview with an unsaved result, result renders, expected save and report actions displayed`() {
        // Given
        val scenario = GenerationResultPreviewParameterProvider().values.single {
            it.name == "Single · Save and report"
        }

        // When
        compose.setContent { GenerationModalPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("action_save")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("report_title")).assertIsDisplayed()
    }

    @Test
    fun `given completed generation preview with an already saved result, result renders, expected report shown without a second save`() {
        // Given
        val scenario = GenerationResultPreviewParameterProvider().values.single {
            it.name == "Single · Report only"
        }

        // When
        compose.setContent { GenerationModalPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("action_save")).assertDoesNotExist()
        compose.onNodeWithText(Localization.string("report_title")).assertIsDisplayed()
    }

    @Test
    fun `given failed generation preview, error dialog renders, expected provider message displayed`() {
        // Given
        val scenario = GenerationModalPreviewParameterProvider().values.single {
            it.name == "Generation error"
        }

        // When
        compose.setContent { GenerationModalPreview(scenario) }

        // Then
        compose.onNodeWithText("The provider could not complete this request.").assertIsDisplayed()
    }
}
