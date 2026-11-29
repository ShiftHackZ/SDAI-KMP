package com.shifthackz.aisdv1.presentation.configuration.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.configuration.loader.ConfigurationLoaderScreenContent
import com.shifthackz.aisdv1.presentation.configuration.loader.ConfigurationLoaderState.Status
import com.shifthackz.aisdv1.presentation.configuration.loader.toContentState
import com.shifthackz.aisdv1.presentation.configuration.modal.download.DownloadDialogContent
import com.shifthackz.aisdv1.presentation.configuration.modal.download.DownloadDialogIntent
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises startup progress copy and the model mirror selection controls.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class ConfigurationDownloadAndStartupTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given configuration startup phases, progress changes, expected each phase has its own visible explanation`() {
        // Given
        val labels = mapOf(
            Status.Initializing to "splash_status_initializing",
            Status.Fetching to "splash_status_fetching",
            Status.Failed to "error_title",
            Status.Launching to "splash_status_launching",
        )
        val phases = ConfigurationLoaderPreviewParameterProvider().values.toList()
        var state by mutableStateOf(phases.first())

        // When
        compose.setContent { ConfigurationPreviewTheme { ConfigurationLoaderScreenContent(state.toContentState()) } }

        // Then
        for (phase in phases) {
            compose.runOnUiThread { state = phase }
            compose.onNodeWithText(Localization.string(labels.getValue(phase.status)))
                .assertIsDisplayed()
        }
    }

    @Test
    fun `given multiple download mirrors, a mirror is selected and confirmed, expected exact source URL then download intent`() {
        // Given
        val (_, state) = DownloadSourcePreviewParameterProvider().values.single {
            it.first == "Multiple mirrors"
        }
        val intents = mutableListOf<DownloadDialogIntent>()
        compose.setContent {
            ConfigurationPreviewTheme {
                DownloadDialogContent(
                    state = state,
                    processIntent = intents::add
                )
            }
        }

        // When
        compose.onNodeWithText("huggingface.co").performClick()
        compose.onNodeWithText(Localization.string("download")).performClick()

        // Then
        assertEquals(
            listOf(
                DownloadDialogIntent.SelectSource("https://huggingface.co/example/model/resolve/main/model.zip"),
                DownloadDialogIntent.StartDownload,
            ),
            intents,
        )
        compose.onNodeWithText("github.com").assertIsDisplayed()
        compose.onNodeWithText(Localization.string("title_select_download_source"))
            .assertIsDisplayed()
    }
}
