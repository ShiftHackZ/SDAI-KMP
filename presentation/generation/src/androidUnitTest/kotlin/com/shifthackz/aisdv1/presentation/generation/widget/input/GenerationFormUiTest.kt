package com.shifthackz.aisdv1.presentation.generation.widget.input

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.domain.entity.LocalDiffusionStatus
import com.shifthackz.aisdv1.domain.entity.SdxlBackend
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkLimitExceeded
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkRecommendation
import com.shifthackz.aisdv1.presentation.generation.img2img.ImageInputSection
import com.shifthackz.aisdv1.presentation.generation.img2img.ImageToImageContent
import com.shifthackz.aisdv1.presentation.generation.img2img.ImageToImageIntent
import com.shifthackz.aisdv1.presentation.generation.img2img.ImageToImageState
import com.shifthackz.aisdv1.presentation.generation.img2img.ImageToImageStrings
import com.shifthackz.aisdv1.presentation.generation.model.GenerationModal
import com.shifthackz.aisdv1.presentation.generation.preview.GenerationPreviewFixtures
import com.shifthackz.aisdv1.presentation.generation.preview.GenerationPreviewTheme
import com.shifthackz.aisdv1.presentation.generation.preview.rememberGenerationPreviewBitmap
import com.shifthackz.aisdv1.presentation.generation.txt2img.TextToImageContent
import com.shifthackz.aisdv1.presentation.generation.txt2img.TextToImageIntent
import com.shifthackz.aisdv1.presentation.generation.txt2img.TextToImageState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Drives visible controls on the production generation forms and checks emitted intents.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h1050dp")
class GenerationFormUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val textEvents = mutableListOf<TextToImageIntent>()
    private val imageEvents = mutableListOf<ImageToImageIntent>()

    @Before
    fun selectLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given the text generation tab is open, the menu and Generate are pressed, expected drawer and generation requests`() {
        // Given
        renderText(GenerationPreviewFixtures.text(), useDrawer = true)

        // When
        compose.onNodeWithContentDescription(Localization.string("action_menu")).performClick()
        compose.onNodeWithText(Localization.string("action_generate")).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(TextToImageIntent.OpenDrawer, TextToImageIntent.Generate),
                textEvents
            )
        }
    }

    @Test
    fun `given text generation opened as a secondary screen, Back is pressed, expected navigation Back requested`() {
        // Given
        renderText(GenerationPreviewFixtures.text(), useDrawer = false)

        // When
        compose.onNodeWithContentDescription(Localization.string("action_back")).performClick()

        // Then
        compose.runOnIdle { assertEquals(listOf(TextToImageIntent.NavigateBack), textEvents) }
    }

    @Test
    fun `given the prompt editor is in plain mode, its text is replaced, expected updated prompt dispatched to the form`() {
        // Given
        val state = GenerationPreviewFixtures.text()
        renderText(state, useDrawer = true)

        // When
        compose.onNode(hasSetTextAction() and hasText(state.prompt))
            .performTextReplacement("Afternoon at the lake")

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(TextToImageIntent.UpdatePrompt("Afternoon at the lake")),
                textEvents
            )
        }
    }

    @Test
    fun `given a tagged prompt has pending text, Generate is pressed before submitting the chip, expected the draft committed first`() {
        // Given
        val state = GenerationPreviewFixtures.text().copy(
            mode = ServerSource.HORDE,
            prompt = "mountain",
            negativePrompt = "",
            formPromptTaggedInput = true,
        )
        renderText(state, useDrawer = true)

        // When
        compose.onAllNodes(
            hasSetTextAction(),
            useUnmergedTree = true
        )[0].performTextInput(" warm light ")
        compose.onNodeWithText(Localization.string("action_generate")).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(
                    TextToImageIntent.UpdatePrompt("mountain, warm light"),
                    TextToImageIntent.Generate
                ),
                textEvents,
            )
        }
    }

    @Test
    fun `given image editing is unsupported on the selected provider, the configuration button is pressed, expected only provider setup requested`() {
        // Given
        renderImage(GenerationPreviewFixtures.image(ServerSource.OPEN_AI_COMPATIBLE))

        // When
        compose.onNodeWithText(Localization.string("action_change_configuration")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("open_ai_compatible_img2img_unsupported"))
            .assertIsDisplayed()
        compose.onNodeWithText(Localization.string("action_generate")).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(listOf(ImageToImageIntent.ConfigureProvider), imageEvents)
        }
    }

    @Test
    fun `given image generation needs a source image, gallery camera and random controls are pressed, expected matching acquisition intents`() {
        // Given
        renderImage(GenerationPreviewFixtures.image())

        // When
        compose.onNodeWithText(Localization.string("action_image_picker_gallery")).performClick()
        compose.onNodeWithText(Localization.string("action_image_picker_camera")).performClick()
        compose.onNodeWithText(Localization.string("action_image_picker_random")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("action_generate")).assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(
                listOf(
                    ImageToImageIntent.PickGallery,
                    ImageToImageIntent.PickCamera,
                    ImageToImageIntent.PickRandom
                ),
                imageEvents,
            )
        }
    }

    @Test
    fun `given image generation has an accepted input, Generate is pressed, expected submission and no picker action`() {
        // Given
        renderImage(
            GenerationPreviewFixtures.image()
                .copy(imageBase64 = GenerationPreviewFixtures.ImageBase64)
        )

        // When
        compose.onNodeWithText(Localization.string("action_generate")).performClick()

        // Then
        compose.runOnIdle { assertEquals(listOf(ImageToImageIntent.Generate), imageEvents) }
    }

    @Test
    fun `given image generation is busy, the user presses Generate again, expected disabled submission and no extra request`() {
        // Given
        val state = GenerationPreviewFixtures.image().copy(
            imageBase64 = GenerationPreviewFixtures.ImageBase64,
            generating = true,
        )
        renderImage(state)

        // When
        compose.onNodeWithText(ImageToImageStrings().generating).assertIsNotEnabled().performClick()

        // Then
        compose.runOnIdle { assertEquals(emptyList<ImageToImageIntent>(), imageEvents) }
    }

    @Test
    fun `given a selected image supports a mask, Inpaint and Clear are pressed, expected both image editing intents`() {
        // Given
        renderSelectedImage(ServerSource.AUTOMATIC1111)

        // When
        compose.onNodeWithText(Localization.string("in_paint_title")).performClick()
        compose.onNodeWithText(Localization.string("action_clear")).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(
                    ImageToImageIntent.NavigateToInPaint,
                    ImageToImageIntent.ClearImageInput
                ), imageEvents
            )
        }
    }

    @Test
    fun `given a selected image uses Easy Diffusion, its source card renders, expected Clear available without an Inpaint control`() {
        // Given
        renderSelectedImage(ServerSource.EASY_DIFFUSION)

        // When
        compose.onNodeWithText(Localization.string("action_clear")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("in_paint_title")).assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(ImageToImageIntent.ClearImageInput), imageEvents) }
    }

    @Test
    fun `given a completed text result supports reporting, report and save are pressed, expected the exact generation result in both requests`() {
        // Given
        val result = GenerationPreviewFixtures.result
        val modal =
            GenerationModal.Image.Single(result, autoSaveEnabled = false, reportEnabled = true)
        renderText(GenerationPreviewFixtures.text().copy(screenModal = modal), useDrawer = true)

        // When
        compose.onNodeWithText(Localization.string("report_title")).performClick()
        compose.onNodeWithText(Localization.string("action_save")).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(
                    TextToImageIntent.ReportGenerationResult(result),
                    TextToImageIntent.SaveGenerationResults(listOf(result))
                ),
                textEvents,
            )
        }
    }

    @Test
    fun `given local text generation is running, the user cancels the progress dialog, expected cancellation for the active request`() {
        // Given
        val modal = GenerationModal.Generating(
            canCancel = true,
            status = LocalDiffusionStatus(4, 20),
        )
        val state = GenerationPreviewFixtures.text().copy(generating = true, screenModal = modal)

        // When
        renderText(state, useDrawer = true)
        compose.onNodeWithText(Localization.string("cancel")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("communicating_local_title")).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(TextToImageIntent.CancelGeneration), textEvents) }
    }

    @Test
    fun `given image editing is waiting for a provider, the user cancels the progress dialog, expected cancellation for image editing`() {
        // Given
        val state = GenerationPreviewFixtures.image().copy(
            generating = true,
            screenModal = GenerationModal.Communicating(canCancel = true),
        )

        // When
        renderImage(state)
        compose.onNodeWithText(Localization.string("cancel")).performClick()

        // Then
        compose.runOnIdle { assertEquals(listOf(ImageToImageIntent.CancelGeneration), imageEvents) }
    }

    @Test
    fun `given a text generation failure can be acknowledged, the user presses OK, expected the dialog dismissal intent`() {
        // Given
        val error = "Image generation failed"
        val state = GenerationPreviewFixtures.text()
            .copy(screenModal = GenerationModal.Error(error.asUiText()))

        // When
        renderText(state, useDrawer = true)
        compose.onNodeWithText(Localization.string("ok")).performClick()

        // Then
        compose.onNodeWithText(error).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(TextToImageIntent.DismissModal), textEvents) }
    }

    @Test
    fun `given image editing was scheduled in the background, the notice is acknowledged, expected only dismissal`() {
        // Given
        val state = GenerationPreviewFixtures.image()
            .copy(screenModal = GenerationModal.Background.Scheduled)

        // When
        renderImage(state)
        compose.onNodeWithText(Localization.string("ok")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("interaction_background_scheduled_title"))
            .assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(ImageToImageIntent.DismissModal), imageEvents) }
    }

    @Test
    fun `given background text generation already owns the request, the notice is acknowledged, expected dismissal without starting another request`() {
        // Given
        val state =
            GenerationPreviewFixtures.text().copy(screenModal = GenerationModal.Background.Running)

        // When
        renderText(state, useDrawer = true)
        compose.onNodeWithText(Localization.string("ok")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("interaction_background_running_title"))
            .assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(TextToImageIntent.DismissModal), textEvents) }
    }

    @Test
    fun `given first local text generation requires a benchmark decision, the user accepts, expected benchmark navigation requested`() {
        // Given
        val state = GenerationPreviewFixtures.text()
            .copy(screenModal = GenerationModal.Benchmark.FirstLocalGeneration)

        // When
        renderText(state, useDrawer = true)
        compose.onNodeWithText(Localization.string("yes")).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(TextToImageIntent.RunBenchmarkFromPrompt),
                textEvents
            )
        }
    }

    @Test
    fun `given first local image editing requires a benchmark decision, the user declines, expected image editing skips the benchmark`() {
        // Given
        val state = GenerationPreviewFixtures.image()
            .copy(screenModal = GenerationModal.Benchmark.FirstLocalGeneration)

        // When
        renderImage(state)
        compose.onNodeWithText(Localization.string("no")).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(ImageToImageIntent.SkipBenchmarkPrompt),
                imageEvents
            )
        }
    }

    @Test
    fun `given text generation exceeds benchmark recommendations, the warning actions are selected, expected separate continue dismiss and suppress intents`() {
        // Given
        val recommendation = BenchmarkRecommendation(
            width = 512,
            height = 512,
            samplingSteps = 12,
            cfgScale = 7f,
            batchCount = 1,
            providers = listOf(ServerSource.LOCAL_STABLE_DIFFUSION_CPP),
            backgroundGeneration = false,
            sdxlBackend = SdxlBackend.CPU,
        )
        val modal = GenerationModal.Benchmark.ExceedsRecommendation(
            BenchmarkLimitExceeded.entries,
            recommendation,
        )
        val state = GenerationPreviewFixtures.text().copy(screenModal = modal)

        // When
        renderText(state, useDrawer = true)
        compose.onNodeWithText(Localization.string("yes")).performClick()
        compose.onNodeWithText(Localization.string("no")).performClick()
        compose.onNodeWithText(Localization.string("benchmark_exceeded_do_not_ask")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("benchmark_limit_image_size"), substring = true)
            .assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(
                listOf(
                    TextToImageIntent.ContinueAfterBenchmarkWarning,
                    TextToImageIntent.DismissModal,
                    TextToImageIntent.SuppressBenchmarkWarningAndContinue,
                ),
                textEvents,
            )
        }
    }

    /**
     * Renders the text form in the app theme with observable intents.
     *
     * @param state Captured text generation form state.
     * @param useDrawer Whether the top toolbar opens the main drawer.
     * @author Dmitriy Moroz
     */
    private fun renderText(state: TextToImageState, useDrawer: Boolean) {
        compose.setContent {
            GenerationPreviewTheme {
                TextToImageContent(
                    state = state,
                    processIntent = { textEvents.add(it) },
                    useDrawerNavigation = useDrawer,
                    backgroundWorkContent = {},
                    engineContent = {},
                )
            }
        }
    }

    /**
     * Renders the image form with the real toolbar, fields and source selection card.
     *
     * @param state Captured image generation form state.
     * @author Dmitriy Moroz
     */
    private fun renderImage(state: ImageToImageState) {
        compose.setContent {
            GenerationPreviewTheme {
                ImageToImageContent(
                    state = state,
                    processIntent = { imageEvents.add(it) },
                    useDrawerNavigation = true,
                    backgroundWorkContent = {},
                    engineContent = {},
                )
            }
        }
    }

    /**
     * Renders the production selected-image card with a decoded image and captured mask.
     *
     * @param source Provider responsible for available source actions.
     * @author Dmitriy Moroz
     */
    private fun renderSelectedImage(source: ServerSource) {
        val state = GenerationPreviewFixtures.image(source).copy(
            imageBase64 = GenerationPreviewFixtures.ImageBase64,
            inPaint = GenerationPreviewFixtures.mask,
        )
        compose.setContent {
            GenerationPreviewTheme {
                ImageInputSection(
                    state = state,
                    strings = ImageToImageStrings(),
                    image = rememberGenerationPreviewBitmap(),
                    processIntent = { imageEvents.add(it) },
                    onInPaintClick = { imageEvents.add(ImageToImageIntent.NavigateToInPaint) },
                )
            }
        }
    }
}
