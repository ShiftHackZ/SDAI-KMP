package com.shifthackz.aisdv1.presentation.report.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.ReportReason
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Checks report progress, category selection and recovery feedback on the compact report screen.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReportPreviewTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given a report with each category selected, the editor renders, expected its category selected and Submit visible`() {
        // Given
        val labels = mapOf(
            ReportReason.InappropriateContent to "report_reason_inappropriate_content",
            ReportReason.Violence to "report_reason_violence",
            ReportReason.HatefulSpeech to "report_reason_hateful_speech",
            ReportReason.IntellectualPropertyInfringement to "report_reason_intellectual",
            ReportReason.AdultContent to "report_reason_adult",
            ReportReason.Other to "report_reason_other",
        )
        val provider = ReportPreviewParameterProvider()
        val cases = provider.values.filter { it.name.startsWith("Reason · ") }.toList()
        var scenario by mutableStateOf(cases.first())

        // When
        compose.setContent { key(scenario.name) { ReportPreview(scenario.state) } }

        // Then
        for (case in cases) {
            compose.runOnUiThread { scenario = case }
            compose.onNodeWithText(Localization.string(labels.getValue(case.state.reason)))
                .assertIsSelected()
            compose.onNodeWithContentDescription(Localization.string("action_generate"))
                .assertIsDisplayed()
            compose.onNodeWithText(Localization.string("report_submit")).assertIsDisplayed()
        }
    }

    @Test
    fun `given a report being submitted, progress becomes completion, expected disabled Submit replaced by Done`() {
        // Given
        val cases = ReportPreviewParameterProvider().values.associateBy { it.name }
        var scenario by mutableStateOf(cases.getValue("Submitting"))

        // When
        compose.setContent { key(scenario.name) { ReportPreview(scenario.state) } }

        // Then
        compose.onNodeWithText(Localization.string("report_submit")).assertIsNotEnabled()
        compose.runOnUiThread { scenario = cases.getValue("Sent confirmation") }
        compose.onNodeWithText(Localization.string("report_sent")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("report_done")).assertIsEnabled()
    }

    @Test
    fun `given a failed report with a saved draft, the error is shown, expected the server detail visible`() {
        // Given
        val scenario =
            ReportPreviewParameterProvider().values.single { it.name == "Detailed failure" }

        // When
        compose.setContent { ReportPreview(scenario.state) }

        // Then
        compose.onNodeWithText("The report could not be sent. Please try again.")
            .assertIsDisplayed()
    }

    @Test
    fun `given an editable report without image bytes, the draft opens, expected description prompt and no thumbnail`() {
        // Given
        val scenario =
            ReportPreviewParameterProvider().values.single { it.name == "Image unavailable" }

        // When
        compose.setContent { ReportPreview(scenario.state) }

        // Then
        compose.onNodeWithText(Localization.string("placeholder_report_details"))
            .assertIsDisplayed()
        compose.onNodeWithContentDescription(Localization.string("action_generate"))
            .assertDoesNotExist()
    }
}
