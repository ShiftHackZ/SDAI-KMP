package com.shifthackz.aisdv1.presentation.benchmark.preview

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.shifthackz.aisdv1.core.localization.Localization
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies benchmark result and in-progress rendering using the screen's existing preview fixtures.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class BenchmarkPreviewRenderingTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given benchmark preview with a stored result, summary renders, expected score and last run visible`() {
        // Given
        val scenario = BenchmarkPreviewParameterProvider().values.single {
            it.name == "Score and last run"
        }

        // When
        compose.setContent { BenchmarkPreview(scenario) }

        // Then
        compose.onNodeWithText("975").assertIsDisplayed()
        compose.onNodeWithText(Localization.string("benchmark_last_run")).assertIsDisplayed()
    }

    @Test
    fun `given benchmark preview with a running measurement, screen renders, expected a second run unavailable`() {
        // Given
        val scenario = BenchmarkPreviewParameterProvider().values.single {
            it.name == "Running again with stored result"
        }

        // When
        compose.setContent { BenchmarkPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("benchmark_running")).assertIsNotEnabled()
    }

    @Test
    fun `given benchmark preview with a local provider caution, recommendations render, expected the backend warning shown`() {
        // Given
        val scenario = BenchmarkPreviewParameterProvider().values.single {
            it.name == "Recommended with caution notes"
        }

        // When
        compose.setContent { BenchmarkPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("benchmark_issue_sdxl_backend_not_validated"))
            .assertIsDisplayed()
    }
}
