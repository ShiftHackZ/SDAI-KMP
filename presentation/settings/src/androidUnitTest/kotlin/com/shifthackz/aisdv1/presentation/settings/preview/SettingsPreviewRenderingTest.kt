package com.shifthackz.aisdv1.presentation.settings.preview

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.shifthackz.aisdv1.core.localization.Localization
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Renders Settings preview examples through the production list, palette and modal components.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class SettingsPreviewRenderingTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given settings preview catalog, each provider and preference state renders, expected Settings heading visible`() {
        // Given
        val cases = SettingsContentPreviewParameterProvider().values.toList()
        val selected = mutableStateOf(cases.first())

        // When
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                val scenario = selected.value
                key(scenario) { SettingsPreview(scenario) }
            }
        }

        // Then
        for (scenario in cases) {
            compose.runOnUiThread { selected.value = scenario }
            compose.onNodeWithText(Localization.string("title_settings")).assertIsDisplayed()
        }
    }

    @Test
    fun `given settings connection timeout preview on a platform with managed timing, sheet renders, expected platform guidance shown`() {
        // Given
        val scenario = SettingsModalPreviewParameterProvider().values.single {
            it.name == "Connection timeout · Unsupported engine"
        }

        // When
        compose.setContent { SettingsPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("settings_connection_timeout_ios_description"))
            .assertIsDisplayed()
    }

    @Test
    fun `given ONNX preview with NNAPI enabled, settings scrolls to acceleration, expected compatibility warning shown`() {
        // Given
        val scenario = SettingsContentPreviewParameterProvider().values.single {
            it.name == "ONNX · NNAPI warning"
        }
        val warning = Localization.string("settings_item_local_nnapi_warning")

        // When
        compose.setContent { SettingsPreview(scenario) }
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToNode(hasText(warning))

        // Then
        compose.onNodeWithText(warning).assertIsDisplayed()
    }

    @Test
    fun `given settings generation timeout preview, sheet renders, expected generation guidance and unlimited option`() {
        // Given
        val scenario = SettingsModalPreviewParameterProvider().values.single {
            it.name == "Generation timeout · NO_LIMIT"
        }

        // When
        compose.setContent { SettingsPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("settings_generation_timeout_description"))
            .assertIsDisplayed()
        compose.onNodeWithText(Localization.string("settings_generation_timeout_unlimited"))
            .assertIsDisplayed()
    }
}
