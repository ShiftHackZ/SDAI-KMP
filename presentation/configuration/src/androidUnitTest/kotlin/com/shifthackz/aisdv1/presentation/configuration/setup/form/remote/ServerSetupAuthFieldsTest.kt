package com.shifthackz.aisdv1.presentation.configuration.setup.form.remote

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.AuthorizationStorageFailure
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
 * Exercises credentials and explicit recovery through the shared self-hosted setup controls.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w480dp-h950dp")
class ServerSetupAuthFieldsTest {
    @get:Rule
    val compose = createComposeRule()

    private val strings = ServerSetupStrings()
    private val intents = mutableListOf<ServerSetupIntent>()
    private val storageFailure = ServerSetupState(
        authorizationStorageFailure = AuthorizationStorageFailure.Reason.UNAVAILABLE,
    )

    @Before
    fun setLanguage() {
        Localization.setLanguageCode("en")
    }

    @Test
    fun `given anonymous self-hosted setup, Basic Auth is selected, expected selection intent while credential fields remain owner-controlled`() {
        // Given
        val state = ServerSetupState(authType = ServerSetupState.AuthType.ANONYMOUS)

        // When
        render(state)
        compose.onNodeWithText(strings.httpBasic).performClick()

        // Then
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(
                listOf(ServerSetupIntent.UpdateAuthType(ServerSetupState.AuthType.HTTP_BASIC)),
                intents
            )
        }
    }

    @Test
    fun `given a self-hosted provider uses hidden Basic Auth credentials, account name and password are edited, expected separate edits and Reveal intent`() {
        // Given
        val state = mutableStateOf(
            ServerSetupState(
                authType = ServerSetupState.AuthType.HTTP_BASIC,
                passwordVisible = false,
                loginValidationError = ServerSetupState.ValidationError.EmptyField,
            ),
        )
        compose.setContent {
            MaterialTheme {
                Column {
                    AuthFields(state.value, strings) { intent ->
                        intents += intent
                        state.value = when (intent) {
                            is ServerSetupIntent.UpdateLogin -> state.value.copy(
                                login = intent.login,
                                loginValidationError = null,
                            )

                            is ServerSetupIntent.UpdatePassword -> state.value.copy(password = intent.password)
                            else -> state.value
                        }
                    }
                }
            }
        }
        compose.onNodeWithText(Localization.string("error_empty_field")).assertIsDisplayed()

        // When
        compose.onAllNodes(hasSetTextAction())[0].performTextReplacement("operator")
        compose.onAllNodes(hasSetTextAction())[1].performTextReplacement("test-value")
        compose.onNodeWithContentDescription(strings.showPassword).performClick()

        // Then
        compose.onNodeWithText(Localization.string("error_empty_field")).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(
                listOf(
                    ServerSetupIntent.UpdateLogin("operator"),
                    ServerSetupIntent.UpdatePassword("test-value"),
                    ServerSetupIntent.UpdatePasswordVisibility(visible = false),
                ),
                intents,
            )
        }
    }

    @Test
    fun `given a Basic Auth password is visible, the user hides it and selects Anonymous, expected both distinct changes requested`() {
        // Given
        val state = ServerSetupState(
            authType = ServerSetupState.AuthType.HTTP_BASIC,
            password = "test-value",
            passwordVisible = true,
        )

        // When
        render(state)
        compose.onNodeWithContentDescription(strings.hidePassword).performClick()
        compose.onNodeWithText(strings.anonymous).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(
                    ServerSetupIntent.UpdatePasswordVisibility(visible = true),
                    ServerSetupIntent.UpdateAuthType(ServerSetupState.AuthType.ANONYMOUS),
                ),
                intents,
            )
        }
    }

    @Test
    fun `given stored Basic Auth is unavailable, Retry and Reset are pressed, expected separate requests without automatic confirmation`() {
        // Given
        val state = storageFailure

        // When
        render(state)
        compose.onNodeWithText(Localization.string("retry")).performClick()
        compose.onNodeWithText(Localization.string("auth_storage_reset")).performClick()

        // Then
        compose.onNodeWithText(strings.httpBasic).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(
                listOf(
                    ServerSetupIntent.RetryAuthorizationStorage,
                    ServerSetupIntent.RequestAuthorizationReset
                ),
                intents,
            )
        }
    }

    @Test
    fun `given saved credential recovery is busy, the form renders, expected duplicate retry and reset disabled`() {
        // Given
        val state = storageFailure.copy(isAuthorizationStorageBusy = true)

        // When
        render(state)

        // Then
        compose.onNodeWithText(Localization.string("retry")).assertIsNotEnabled()
        compose.onNodeWithText(Localization.string("auth_storage_reset")).assertIsNotEnabled()
    }

    @Test
    fun `given setup asks for explicit credential reset consent, the user confirms, expected only confirmed reset intent`() {
        // Given
        val state = storageFailure.copy(isAuthorizationResetConfirmationVisible = true)

        // When
        render(state)
        compose.onNode(
            hasText(Localization.string("auth_storage_reset")) and hasClickAction() and hasAnyAncestor(
                isDialog()
            ),
        )
            .performClick()

        // Then
        compose.onNodeWithText(Localization.string("auth_storage_reset_confirm"))
            .assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(
                listOf(ServerSetupIntent.ConfirmAuthorizationReset),
                intents
            )
        }
    }

    @Test
    fun `given setup asks for explicit credential reset consent, the user chooses Cancel, expected no accepted reset intent`() {
        // Given
        val state = storageFailure.copy(isAuthorizationResetConfirmationVisible = true)

        // When
        render(state)
        compose.onNodeWithText(Localization.string("cancel")).performClick()

        // Then
        compose.runOnIdle {
            assertEquals(
                listOf(ServerSetupIntent.CancelAuthorizationReset),
                intents
            )
        }
    }

    /**
     * Presents the real credential fields in the shared settings form layout.
     *
     * @param state Current credential availability, mode and validation state.
     *
     * @author Dmitriy Moroz
     */
    private fun render(state: ServerSetupState) {
        compose.setContent {
            MaterialTheme {
                Column {
                    AuthFields(state, strings) { intents += it }
                }
            }
        }
    }
}
