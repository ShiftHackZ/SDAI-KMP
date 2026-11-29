package com.shifthackz.aisdv1.presentation.configuration.preview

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
import com.shifthackz.aisdv1.presentation.configuration.setup.content.ServerSetupStrings
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Renders fixed wizard states and verifies visible guidance and consent gating.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class ConfigurationPreviewRenderingTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given remote provider setup previews, each connection form renders, expected the selected provider heading shown`() {
        // Given
        val cases = RemoteSetupPreviewParameterProvider().values.filter {
            it.name.startsWith("Form · ")
        }.toList()
        val strings = ServerSetupStrings()
        val headers = mapOf(
            ServerSource.AUTOMATIC1111 to strings.automaticFormTitle,
            ServerSource.SWARM_UI to strings.swarmFormTitle,
            ServerSource.HORDE to strings.hordeTitle,
            ServerSource.HUGGING_FACE to strings.huggingFaceTitle,
            ServerSource.EASY_DIFFUSION to Localization.string("srv_type_easy_diffusion"),
            ServerSource.OPEN_AI_COMPATIBLE to strings.openAiCompatibleTitle,
            ServerSource.OPEN_AI_OAUTH to Localization.string("srv_type_open_ai_oauth"),
            ServerSource.OPEN_AI to strings.openAiTitle,
            ServerSource.FAL_AI to strings.falAiTitle,
            ServerSource.ARLI_AI to strings.arliAiTitle,
            ServerSource.STABILITY_AI to strings.stabilityTitle,
        )
        var current by mutableStateOf(cases.first())

        // When
        compose.setContent {
            key(current.name) { ServerSetupPreview(current) }
        }

        // Then
        for (scenario in cases) {
            compose.runOnUiThread { current = scenario }
            compose.onNodeWithText(headers.getValue(scenario.state.mode)).assertIsDisplayed()
        }
    }

    @Test
    fun `given provider search preview without matches, source step renders, expected empty state displayed`() {
        // Given
        val scenario =
            SourceSetupPreviewParameterProvider().values.single { it.name == "No search results" }

        // When
        compose.setContent { ServerSetupPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("provider_no_results")).assertIsDisplayed()
    }

    @Test
    fun `given local provider preview with a failed catalog refresh, setup renders, expected the cached installed model remains visible`() {
        // Given
        val scenario = LocalSetupPreviewParameterProvider().values.single {
            it.name == "Failed refresh with cached rows"
        }

        // When
        compose.setContent { ServerSetupPreview(scenario) }

        // Then
        compose.onNodeWithText("Installed sample model").assertIsDisplayed()
    }

    @Test
    fun `given device authorization preview with a pending code, connection form renders, expected code and waiting guidance shown`() {
        // Given
        val scenario = RemoteSetupPreviewParameterProvider().values.single {
            it.name == "OAuth · Awaiting authorization"
        }

        // When
        compose.setContent { ServerSetupPreview(scenario) }

        // Then
        compose.onNodeWithText("SAMPLE-CODE").assertIsDisplayed()
        compose.onNodeWithText(Localization.string("open_ai_oauth_waiting")).assertIsDisplayed()
    }

    @Test
    fun `given demo consent preview with one acknowledgement, dialog renders, expected Continue disabled`() {
        // Given
        val scenario = SetupModalPreviewParameterProvider().values.single {
            it.name == "Demo · First acknowledged"
        }

        // When
        compose.setContent { ServerSetupPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("demo_explanation_title")).assertIsDisplayed()
        compose.onNodeWithText(Localization.string("demo_explanation_continue"))
            .assertIsNotEnabled()
    }

    @Test
    fun `given demo consent preview with both acknowledgements, dialog renders, expected Continue enabled`() {
        // Given
        val scenario =
            SetupModalPreviewParameterProvider().values.single { it.name == "Demo · Both acknowledged" }

        // When
        compose.setContent { ServerSetupPreview(scenario) }

        // Then
        compose.onNodeWithText(Localization.string("demo_explanation_continue")).assertIsEnabled()
    }
}
