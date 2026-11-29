package com.shifthackz.aisdv1.presentation.configuration.setup.validation

import com.shifthackz.aisdv1.core.validation.di.validatorsModule
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState.AuthType
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState.Modal
import com.shifthackz.aisdv1.presentation.configuration.setup.ServerSetupState.ValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.dsl.koinApplication

/**
 * Checks provider setup decisions and field feedback using the production validators.
 *
 * @author Dmitriy Moroz
 */
class ServerSetupValidationTest {
    private val validators = koinApplication { modules(validatorsModule) }.koin

    @Test
    fun `given AUTOMATIC1111 setup, demo mode is enabled without an endpoint, expected valid form`() {
        // Given
        val state = ServerSetupState(demoMode = true)

        // When
        val result = state.validate()

        // Then
        assertTrue(result.isValid)
        assertEquals(state, result.state)
    }

    @Test
    fun `given AUTOMATIC1111 setup, localhost and complete credentials are entered, expected loopback confirmation`() {
        // Given
        val state = ServerSetupState(
            serverUrl = "http://localhost:7860",
            authType = AuthType.HTTP_BASIC,
            login = "local-user",
            password = "local-password",
        )

        // When
        val result = state.validate()

        // Then
        assertFalse(result.isValid)
        assertEquals(Modal.ConnectLocalHost, result.state.modal)
        assertNull(result.state.serverUrlValidationError)
        assertNull(result.state.passwordValidationError)
    }

    @Test
    fun `given Swarm UI setup, localhost is entered without a Basic Auth password, expected inline feedback before confirmation`() {
        // Given
        val state = ServerSetupState(
            mode = ServerSource.SWARM_UI,
            swarmUiUrl = "http://127.0.0.1:7801",
            authType = AuthType.HTTP_BASIC,
            login = "local-user",
            serverUrlValidationError = ValidationError.EmptyUrl,
        )

        // When
        val result = state.validate()

        // Then
        assertFalse(result.isValid)
        assertEquals(ValidationError.EmptyField, result.state.passwordValidationError)
        assertEquals(ValidationError.EmptyUrl, result.state.serverUrlValidationError)
        assertEquals(Modal.None, result.state.modal)
    }

    @Test
    fun `given remote provider setup, each selected key field is blank, expected only its own inline error`() {
        // Given
        val blankState = ServerSetupState()
        val expectedStates = listOf(
            blankState.copy(
                mode = ServerSource.HORDE,
                hordeApiKeyValidationError = ValidationError.EmptyField
            ),
            blankState.copy(
                mode = ServerSource.HUGGING_FACE,
                huggingFaceApiKeyValidationError = ValidationError.EmptyField
            ),
            blankState.copy(
                mode = ServerSource.OPEN_AI,
                openAiApiKeyValidationError = ValidationError.EmptyField
            ),
            blankState.copy(
                mode = ServerSource.STABILITY_AI,
                stabilityAiApiKeyValidationError = ValidationError.EmptyField
            ),
            blankState.copy(
                mode = ServerSource.FAL_AI,
                falAiApiKeyValidationError = ValidationError.EmptyField
            ),
            blankState.copy(
                mode = ServerSource.ARLI_AI,
                arliAiApiKeyValidationError = ValidationError.EmptyField
            ),
        )

        // When
        val results = expectedStates.map { blankState.copy(mode = it.mode).validate() }

        // Then
        assertTrue(results.none { it.isValid })
        assertEquals(expectedStates, results.map { it.state })
    }

    @Test
    fun `given AI Horde setup, the anonymous key is selected, expected valid form with no custom key`() {
        // Given
        val state = ServerSetupState(mode = ServerSource.HORDE, hordeDefaultApiKey = true)

        // When
        val result = state.validate()

        // Then
        assertTrue(result.isValid)
        assertEquals(state, result.state)
    }

    @Test
    fun `given OpenAI compatible and Easy Diffusion setup, endpoints are corrected, expected old inline errors cleared`() {
        // Given
        val state = ServerSetupState(
            openAiCompatibleUrl = " https://example.com/llm/v1 ",
            openAiCompatibleUrlValidationError = ValidationError.InvalidUrl,
            easyDiffusionUrl = " https://example.com/diffusion ",
            easyDiffusionUrlValidationError = ValidationError.InvalidUrl,
        )

        // When
        val compatible = state.copy(mode = ServerSource.OPEN_AI_COMPATIBLE).validate()
        val easyDiffusion = state.copy(mode = ServerSource.EASY_DIFFUSION).validate()

        // Then
        assertTrue(compatible.isValid)
        assertNull(compatible.state.openAiCompatibleUrlValidationError)
        assertEquals(ValidationError.InvalidUrl, compatible.state.easyDiffusionUrlValidationError)
        assertTrue(easyDiffusion.isValid)
        assertNull(easyDiffusion.state.easyDiffusionUrlValidationError)
        assertEquals(
            ValidationError.InvalidUrl,
            easyDiffusion.state.openAiCompatibleUrlValidationError
        )
    }

    @Test
    fun `given ChatGPT account setup, login is missing or in progress, expected connection blocked until login completes`() {
        // Given
        val state = ServerSetupState(mode = ServerSource.OPEN_AI_OAUTH)
        val signedIn = state.copy(openAiOAuthAccount = "account@example.com")

        // When
        val signedOutResult = state.validate()
        val busyResult = signedIn.copy(openAiOAuthBusy = true).validate()
        val signedInResult = signedIn.validate()

        // Then
        assertFalse(signedOutResult.isValid)
        assertFalse(busyResult.isValid)
        assertTrue(signedInResult.isValid)
    }

    @Test
    fun `given catalog model setup, the selected model is downloaded, expected valid selection for each local provider`() {
        // Given
        val selected = ServerSetupState.LocalModel(
            id = "catalog-model",
            name = "Catalog model",
            size = "1 GB",
            selected = true,
            downloaded = true,
        )
        val state = ServerSetupState(
            localMnnModels = listOf(selected),
            localOnnxModels = listOf(selected),
            localMediaPipeModels = listOf(selected),
            localSdxlModels = listOf(selected),
            localCoreMlModels = listOf(selected),
            localBonsaiModels = listOf(selected),
        )
        val sources = listOf(
            ServerSource.LOCAL_MNN,
            ServerSource.LOCAL_MICROSOFT_ONNX,
            ServerSource.LOCAL_GOOGLE_MEDIA_PIPE,
            ServerSource.LOCAL_STABLE_DIFFUSION_CPP,
            ServerSource.LOCAL_APPLE_CORE_ML,
            ServerSource.LOCAL_APPLE_BONSAI,
        )

        // When
        val results = sources.map { state.copy(mode = it).validate() }

        // Then
        assertTrue(results.all { it.isValid })
        assertEquals(sources, results.map { it.state.mode })
    }

    @Test
    fun `given ONNX catalog setup, one model is selected and another is downloaded, expected connection blocked`() {
        // Given
        val selected =
            ServerSetupState.LocalModel("selected", "Selected model", "1 GB", selected = true)
        val downloaded =
            ServerSetupState.LocalModel("downloaded", "Downloaded model", "1 GB", downloaded = true)
        val state = ServerSetupState(
            mode = ServerSource.LOCAL_MICROSOFT_ONNX,
            localOnnxModels = listOf(selected, downloaded),
        )

        // When
        val result = state.validate()

        // Then
        assertFalse(result.isValid)
        assertEquals(state, result.state)
    }

    @Test
    fun `given MNN custom model setup, a relative path is replaced by an absolute path, expected inline error cleared`() {
        // Given
        val state = ServerSetupState(
            mode = ServerSource.LOCAL_MNN,
            isLocalMnnCustomModel = true,
            localMnnCustomModelPath = "Downloads/model",
        )

        // When
        val invalid = state.validate()
        val corrected =
            invalid.state.copy(localMnnCustomModelPath = "/storage/emulated/0/Download/model")
                .validate()

        // Then
        assertFalse(invalid.isValid)
        assertEquals(ValidationError.InvalidUrl, invalid.state.localCustomMnnPathValidationError)
        assertTrue(corrected.isValid)
        assertNull(corrected.state.localCustomMnnPathValidationError)
    }

    private fun ServerSetupState.validate() =
        validateServerSetup(validators.get(), validators.get(), validators.get())
}
