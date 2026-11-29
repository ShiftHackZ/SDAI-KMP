package com.shifthackz.aisdv1.presentation.configuration.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.model.displayName
import com.shifthackz.aisdv1.presentation.configuration.preview.upscaler.UpscalerSetupPreview
import com.shifthackz.aisdv1.presentation.configuration.preview.upscaler.UpscalerSetupPreviewParameterProvider
import com.shifthackz.aisdv1.presentation.configuration.setup.content.ServerSetupStrings
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks the wizard's provider metadata, download gating and recoverable catalog problems.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class UpscalerSetupPreviewTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given upscaler discovery previews with different search results, the list opens, expected MNN row or empty guidance`() {
        // Given
        val cases = UpscalerSetupPreviewParameterProvider().values.associateBy { it.name }
        var scenario by mutableStateOf(cases.getValue("Search · MNN"))

        // When
        compose.setContent { key(scenario.name) { UpscalerSetupPreview(scenario) } }

        // Then
        val mnn = cases.getValue("Discovery · MNN selected").state.source
        val mnnRow = hasText(mnn.displayName) and !hasSetTextAction()
        compose.onNode(mnnRow).assertIsDisplayed()
        compose.runOnUiThread { scenario = cases.getValue("Search · No matches") }
        compose.onNodeWithText(ServerSetupStrings().sourceNoResults).assertIsDisplayed()
        compose.onNode(mnnRow).assertDoesNotExist()
    }

    @Test
    fun `given upscaler model previews, installed and downloading models are compared, expected setup allowed only for installed selection`() {
        // Given
        val cases = UpscalerSetupPreviewParameterProvider().values.associateBy { it.name }
        var scenario by mutableStateOf(cases.getValue("Setup · ESRGAN"))
        val setup = ServerSetupStrings().setup

        // When
        compose.setContent { key(scenario.name) { UpscalerSetupPreview(scenario) } }

        // Then
        compose.onNodeWithText("Real-ESRGAN Anime 6B").assertIsDisplayed()
        compose.onNodeWithText(setup).assertIsEnabled()
        compose.runOnUiThread { scenario = cases.getValue("Setup · Downloading 45 percent") }
        compose.onNodeWithText("Real-ESRGAN Anime 6B").assertIsDisplayed()
        compose.onNodeWithText(setup).assertIsNotEnabled()
    }

    @Test
    fun `given upscaler catalog refresh failed with cached rows, configure opens, expected retry guidance and installed model available`() {
        // Given
        val scenario = UpscalerSetupPreviewParameterProvider().values.single {
            it.name == "Setup · Cached model and refresh error"
        }

        // When
        compose.setContent { UpscalerSetupPreview(scenario) }

        // Then
        compose.onNodeWithText("Real-ESRGAN Anime 6B").assertIsDisplayed()
        compose.onNodeWithText(Localization.string("local_catalog_error_title")).assertIsDisplayed()
        compose.onNodeWithText(ServerSetupStrings().setup).assertIsEnabled()
    }

    @Test
    fun `given an upscaler model pending removal, the dialog opens, expected confirmation and cancellation visible`() {
        // Given
        val strings = ServerSetupStrings()
        val scenario = UpscalerSetupPreviewParameterProvider().values.single {
            it.name == "Setup · Delete confirmation"
        }

        // When
        compose.setContent { UpscalerSetupPreview(scenario) }

        // Then
        compose.onNodeWithText(strings.deleteLocalModelTitle).assertIsDisplayed()
        compose.onNodeWithText(strings.cancel).assertIsEnabled()
        compose.onNodeWithText(strings.ok).assertIsEnabled()
    }
}
