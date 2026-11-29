package com.shifthackz.aisdv1.presentation.configuration.setup.form.local

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.shifthackz.aisdv1.core.common.file.LOCAL_DIFFUSION_CUSTOM_PATH
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.DownloadState
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.ModelDownloadBatch
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.configuration.preview.ConfigurationPreviewFixtures
import com.shifthackz.aisdv1.presentation.configuration.setup.LocalCatalogStatus
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupIntent
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState
import com.shifthackz.aisdv1.presentation.configuration.setup.component.ServerSetupModal
import com.shifthackz.aisdv1.presentation.configuration.setup.content.ServerSetupStrings
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Drives local model setup actions while retaining catalog and download ownership in the ViewModel.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h1200dp")
class LocalGenerationFormTest {
    @get:Rule
    val compose = createComposeRule()

    private val strings = ServerSetupStrings()
    private val events = mutableListOf<ServerSetupIntent>()
    private val installed = ConfigurationPreviewFixtures.downloaded
    private val available = ConfigurationPreviewFixtures.model
    private val mnn = ConfigurationPreviewFixtures.configure(ServerSource.LOCAL_MNN)

    @Test
    fun `given installed and downloadable MNN models, their row controls are used, expected selection and owned actions sent independently`() {
        // Given
        render(mnn.copy(localMnnModels = listOf(installed, available)))

        // When
        compose.onNodeWithText(installed.name, substring = true).performClick()
        compose.onNodeWithContentDescription(strings.delete).performClick()
        compose.onNodeWithContentDescription(strings.download).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(
                    ServerSetupIntent.SelectLocalModel(installed),
                    ServerSetupIntent.LocalModel.ClickReduce(installed),
                    ServerSetupIntent.LocalModel.ClickReduce(available),
                ),
                events,
            )
        }
    }

    @Test
    fun `given a model transfer and another failed transfer, their actions are selected, expected cancel and retry sent for the correct rows`() {
        // Given
        val downloading = ConfigurationPreviewFixtures.models[2]
        val failed = ConfigurationPreviewFixtures.models[3]
        render(mnn.copy(localMnnModels = listOf(downloading, failed)))

        // When
        compose.onNodeWithContentDescription(strings.cancel).performClick()
        compose.onNodeWithContentDescription(strings.retry).performClick()

        // Then
        compose.onNodeWithText(strings.downloadFailed).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(
                listOf(
                    ServerSetupIntent.LocalModel.ClickReduce(downloading),
                    ServerSetupIntent.LocalModel.ClickReduce(failed),
                ),
                events,
            )
        }
    }

    @Test
    fun `given the MNN catalog refresh failed, Retry is pressed, expected installed model remains available and catalog retry requested`() {
        // Given
        render(
            mnn.copy(
                localMnnModels = listOf(installed, available),
                localCatalogStatuses = mapOf(LocalAiModel.Type.Mnn to LocalCatalogStatus.ERROR),
            )
        )

        // When
        compose.onNodeWithText(Localization.string("retry")).performClick()

        // Then
        compose.onNodeWithText(installed.name, substring = true).assertIsDisplayed()
        compose.onNodeWithText(available.name, substring = true).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(
                listOf(ServerSetupIntent.RetryLocalCatalog(ServerSource.LOCAL_MNN)),
                events
            )
        }
    }

    @Test
    fun `given a batch owns the MNN catalog, a row renders, expected directory deletion and new downloads disabled`() {
        // Given
        val batch = ModelDownloadBatch(
            type = LocalAiModel.Type.Mnn,
            modelId = available.id,
            progress = DownloadState.Downloading(30),
            totalModelCount = 2,
        )

        // When
        render(
            mnn.copy(
                localMnnModels = listOf(installed, available),
                modelDownloadBatches = listOf(batch)
            )
        )

        // Then
        compose.onNodeWithContentDescription(strings.delete).assertIsNotEnabled()
        compose.onNodeWithContentDescription(strings.download).assertIsNotEnabled()
    }

    @Test
    fun `given the custom ONNX path form is visible, the directory is edited and reset, expected both path requests emitted`() {
        // Given
        val state = ConfigurationPreviewFixtures.configure(ServerSource.LOCAL_MICROSOFT_ONNX)
            .copy(localOnnxCustomModel = true, localOnnxCustomModelPath = "/storage/example")
        render(state)

        // When
        compose.onNode(hasSetTextAction()).performTextReplacement("/storage/Download/model")
        compose.onNodeWithContentDescription(strings.reset).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(
                    ServerSetupIntent.SelectLocalModelPath("/storage/Download/model"),
                    ServerSetupIntent.SelectLocalModelPath(LOCAL_DIFFUSION_CUSTOM_PATH),
                ),
                events,
            )
        }
    }

    @Test
    fun `given setup requests an installed catalog model deletion, Yes is pressed, expected exact model and provider included`() {
        // Given
        val modal = ServerSetupState.Modal.DeleteLocalModelConfirm(installed, LocalAiModel.Type.Mnn)
        renderModal(modal)

        // When
        compose.onNodeWithText(Localization.string("yes")).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(
                    ServerSetupIntent.LocalModel.DeleteConfirm(
                        installed,
                        LocalAiModel.Type.Mnn
                    )
                ), events
            )
        }
    }

    @Test
    fun `given a different provider owns downloads, the Switch button is pressed, expected explicit replacement intent`() {
        // Given
        renderModal(ServerSetupState.Modal.SwitchModelDownloads(LocalAiModel.Type.Mnn))

        // When
        compose.onNodeWithText(Localization.string("download_switch_confirm")).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(ServerSetupIntent.ConfirmModelDownloadSwitch),
                events
            )
        }
    }

    /**
     * Mounts the actual provider-specific form using a catalog snapshot.
     *
     * @param state Provider setup state including the current model ownership flags.
     * @author Dmitriy Moroz
     */
    private fun render(state: ServerSetupState) {
        compose.setContent {
            MaterialTheme {
                LocalGenerationForm(state, strings, processIntent = { events.add(it) })
            }
        }
    }

    /**
     * Mounts the production setup confirmation renderer for the selected action.
     *
     * @param modal Model or worker confirmation currently shown by setup.
     * @author Dmitriy Moroz
     */
    private fun renderModal(modal: ServerSetupState.Modal) {
        compose.setContent {
            MaterialTheme {
                ServerSetupModal(modal, strings, processIntent = { events.add(it) })
            }
        }
    }
}
