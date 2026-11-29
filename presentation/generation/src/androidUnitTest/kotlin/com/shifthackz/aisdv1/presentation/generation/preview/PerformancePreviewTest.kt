package com.shifthackz.aisdv1.presentation.generation.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.generation.preview.performance.PerformancePreview
import com.shifthackz.aisdv1.presentation.generation.preview.performance.PerformancePreviewParameterProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

/**
 * Checks resource chart accessibility labels across complete and partial measurements.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w360dp-h800dp")
class PerformancePreviewTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `given performance histories with missing readings, graphs render, expected only available CPU values announced`() {
        // Given
        Localization.setLanguageCode("en")
        val cases =
            PerformancePreviewParameterProvider().values.filter { it.samples.isNotEmpty() }.toList()
        var scenario by mutableStateOf(cases.first())
        val cpu = Localization.string("performance_cpu")
        val memory = Localization.string("performance_ram")
        val app = Localization.string("performance_this_app")
        val total = Localization.string("performance_total")

        // When
        compose.setContent { key(scenario.name) { PerformancePreview(scenario) } }

        // Then
        for (case in cases) {
            compose.runOnUiThread { scenario = case }
            val latest = case.samples.last()
            val label = listOfNotNull(
                cpu,
                latest.cpuPercent?.let { "$app: ${it.roundToInt()}%" },
                latest.deviceCpuPercent?.let { "$total: ${it.roundToInt()}%" },
            ).joinToString(", ")
            compose.onNodeWithContentDescription(label).assertIsDisplayed()
            compose.onNodeWithText(memory).assertIsDisplayed()
        }
    }

    @Test
    fun `given an empty performance history, the panel renders, expected no CPU or RAM chart`() {
        // Given
        Localization.setLanguageCode("en")
        val scenario = PerformancePreviewParameterProvider().values.single { it.samples.isEmpty() }

        // When
        compose.setContent { PerformancePreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("performance_cpu")).assertDoesNotExist()
        compose.onNodeWithText(Localization.string("performance_ram")).assertDoesNotExist()
    }
}
