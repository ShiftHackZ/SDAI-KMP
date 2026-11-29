package com.shifthackz.aisdv1.presentation.configuration.setup.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.presentation.configuration.preview.ConfigurationPreviewFixtures
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupIntent
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState
import com.shifthackz.aisdv1.presentation.configuration.setup.content.ServerSetupStrings
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks setup confirmation, dismissal and error handling at the dialog event boundary.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class ServerSetupModalTest {
    @get:Rule
    val compose = createComposeRule()

    private val strings = ServerSetupStrings()
    private val events = mutableListOf<ServerSetupIntent>()

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given model downloads belong to another provider, the switch is confirmed, expected confirmation intent`() {
        // Given
        val modal = ServerSetupState.Modal.SwitchModelDownloads(LocalAiModel.Type.Mnn)

        // When
        render(modal)
        compose.onNodeWithText(Localization.string("download_switch_confirm")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("download_switch_message")).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(
                listOf(ServerSetupIntent.ConfirmModelDownloadSwitch),
                events
            )
        }
    }

    @Test
    fun `given model downloads belong to another provider, the user closes the warning, expected dismissal without confirmation`() {
        // Given
        val modal = ServerSetupState.Modal.SwitchModelDownloads(LocalAiModel.Type.Mnn)

        // When
        render(modal)
        compose.onNodeWithText(Localization.string("close")).performClick()

        // Then
        compose.runOnIdle { assertEquals(listOf(ServerSetupIntent.DismissDialog), events) }
    }

    @Test
    fun `given a server does not support discovery, the user acknowledges the warning, expected unverified connection intent`() {
        // Given
        val modal = ServerSetupState.Modal.ConnectionUnverified

        // When
        render(modal)
        compose.onNodeWithText(strings.ok).performClick()

        // Then
        compose.onNodeWithText(strings.connectionUnverifiedText).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf(ServerSetupIntent.AcknowledgeUnverifiedConnection), events)
        }
    }

    @Test
    fun `given setup offers a local host connection, the user confirms, expected a connection request`() {
        // Given
        val modal = ServerSetupState.Modal.ConnectLocalHost

        // When
        render(modal)
        compose.onNodeWithText(strings.connect).performClick()

        // Then
        compose.onNodeWithText(strings.connectLocalHostText).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(ServerSetupIntent.ConnectToLocalHost), events) }
    }

    @Test
    fun `given setup offers a local host connection, the user cancels, expected only dismissal`() {
        // Given
        val modal = ServerSetupState.Modal.ConnectLocalHost

        // When
        render(modal)
        compose.onNodeWithText(strings.cancel).performClick()

        // Then
        compose.runOnIdle { assertEquals(listOf(ServerSetupIntent.DismissDialog), events) }
    }

    @Test
    fun `given a local model is awaiting deletion confirmation, the user confirms, expected the captured model and provider in the intent`() {
        // Given
        val model = ConfigurationPreviewFixtures.downloaded
        val owner = LocalAiModel.Type.Mnn
        val modal = ServerSetupState.Modal.DeleteLocalModelConfirm(model, owner)

        // When
        render(modal)
        compose.onNodeWithText(Localization.string("yes")).performClick()

        // Then
        compose.onNodeWithText(model.name, substring = true).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf(ServerSetupIntent.LocalModel.DeleteConfirm(model, owner)), events)
        }
    }

    @Test
    fun `given a downloaded catalog model is awaiting confirmation, the user declines deletion, expected dismissal without a delete intent`() {
        // Given
        val modal = ServerSetupState.Modal.DeleteLocalModelConfirm(
            ConfigurationPreviewFixtures.downloaded,
            LocalAiModel.Type.Mnn,
        )

        // When
        render(modal)
        compose.onNodeWithText(Localization.string("no")).performClick()

        // Then
        compose.runOnIdle { assertEquals(listOf(ServerSetupIntent.DismissDialog), events) }
    }

    @Test
    fun `given the setup connection returns a user-facing error, feedback is acknowledged, expected failure details and only dismissal`() {
        // Given
        val modal = ServerSetupState.Modal.Error("The server is unavailable")

        // When
        render(modal)
        compose.onNodeWithText(strings.ok).performClick()

        // Then
        compose.onNodeWithText(modal.message).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(ServerSetupIntent.DismissDialog), events) }
    }

    @Test
    fun `given setup is connecting to a provider, the progress dialog shows, expected active communication feedback`() {
        // Given
        val modal = ServerSetupState.Modal.Communicating

        // When
        render(modal)

        // Then
        compose.onNodeWithText(strings.communicatingTitle).assertIsDisplayed()
        compose.onNodeWithText(strings.communicatingSubtitle).assertIsDisplayed()
    }

    /**
     * Hosts the setup modal with application wording and records its events.
     *
     * @param modal Confirmation, error or progress currently owned by setup.
     *
     * @author Dmitriy Moroz
     */
    private fun render(modal: ServerSetupState.Modal) {
        compose.setContent {
            MaterialTheme {
                ServerSetupModal(modal, strings) { events += it }
            }
        }
    }
}
