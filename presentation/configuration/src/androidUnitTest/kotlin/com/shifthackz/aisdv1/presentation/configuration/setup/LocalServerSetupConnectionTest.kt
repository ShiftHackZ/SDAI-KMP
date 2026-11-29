package com.shifthackz.aisdv1.presentation.configuration.setup

import com.shifthackz.aisdv1.core.common.platform.Platform
import com.shifthackz.aisdv1.domain.entity.Configuration
import com.shifthackz.aisdv1.domain.entity.LocalAiModel
import com.shifthackz.aisdv1.domain.entity.MnnBackend
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.isServerSourceAvailableOnPlatform
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Submits a local generation provider through the same model-selection and validation flow as setup.
 *
 * @param source Local provider selected by the setup wizard.
 * @param type Catalog family owning the available model.
 * @param platform Host platform on which the provider is available.
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(Parameterized::class)
class LocalServerSetupConnectionTest(
    private val source: ServerSource,
    private val type: LocalAiModel.Type,
    private val platform: Platform,
) {
    private val path = "/models/saved-selection"
    private val model = LocalAiModel(
        id = "${type.key}-fixture-model",
        type = type,
        name = "Downloaded model",
        size = "500 MB",
        sources = emptyList(),
        downloaded = true,
    )
    private val configuration = Configuration(
        localMnnModelPath = path,
        localOnnxModelPath = path,
        localMediaPipeModelPath = path,
        localSdxlModelPath = path,
        localCoreMlModelPath = path,
    )

    @Before
    fun allowLocalRuntime() {
        mockkStatic(::isServerSourceAvailableOnPlatform)
        every { isServerSourceAvailableOnPlatform(any()) } returns true
    }

    @After
    fun restoreRuntimeCheck() {
        unmockkStatic(::isServerSourceAvailableOnPlatform)
    }

    @Test
    fun `given an installed local model is selected, Connect is pressed, expected owning provider receives model identity and settings`() =
        runTest {
            // Given
            val local = LocalServerSetupConnections(platform, model)
            ServerSetupConnectionFixture(this, configuration, local).use { fixture ->
                every { fixture.preferences.localMnnBackend } returns MnnBackend.CPU
                fixture.selectProvider(source)
                val selected = fixture.model.state.value.localModels.single { it.id == model.id }
                fixture.model.processIntent(ServerSetupIntent.SelectLocalModel(selected))

                // When
                fixture.submitConnection()

                // Then
                verifyConnection(local)
                verify(exactly = 1) { fixture.router.navigateToPostSetupConfigLoader() }
                verify(exactly = 1) { fixture.preferences.forceSetupAfterUpdate = false }
                assertEquals(ServerSetupState.Modal.None, fixture.model.state.value.modal)
                assertTrue(fixture.errors.isEmpty())
            }
        }

    @Test
    fun `given a local catalog model is not installed, its row is selected and Connect is pressed, expected setup stays on configuration`() =
        runTest {
            // Given
            val local = LocalServerSetupConnections(platform, model.copy(downloaded = false))
            ServerSetupConnectionFixture(this, configuration, local).use { fixture ->
                fixture.selectProvider(source)
                val selected = fixture.model.state.value.localModels.single { it.id == model.id }
                fixture.model.processIntent(ServerSetupIntent.SelectLocalModel(selected))

                // When
                fixture.submitConnection()

                // Then
                verify(exactly = 0) { fixture.router.navigateToPostSetupConfigLoader() }
                assertEquals(ServerSetupState.Step.CONFIGURE, fixture.model.state.value.step)
                assertTrue(fixture.errors.isEmpty())
            }
        }

    /**
     * Checks the selected provider's use case with the model identity and persisted form inputs.
     *
     * @param local Local boundaries supplied to this production setup ViewModel.
     * @author Dmitriy Moroz
     */
    private fun verifyConnection(local: LocalServerSetupConnections) {
        when (source) {
            ServerSource.LOCAL_MNN -> coVerify(exactly = 1) {
                local.mnn(
                    model.id,
                    path,
                    MnnBackend.CPU
                )
            }

            ServerSource.LOCAL_MICROSOFT_ONNX -> coVerify(exactly = 1) {
                local.onnx(
                    model.id,
                    path
                )
            }

            ServerSource.LOCAL_GOOGLE_MEDIA_PIPE -> coVerify(exactly = 1) {
                local.mediaPipe(
                    model.id,
                    path
                )
            }

            ServerSource.LOCAL_STABLE_DIFFUSION_CPP -> coVerify(exactly = 1) {
                local.sdCpp(
                    model.id,
                    path
                )
            }

            ServerSource.LOCAL_APPLE_CORE_ML -> coVerify(exactly = 1) {
                local.coreMl(
                    model.id,
                    path
                )
            }

            ServerSource.LOCAL_APPLE_BONSAI -> coVerify(exactly = 1) { local.bonsai(model.id, "") }
            else -> error("Unsupported local setup fixture: $source")
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun providers(): List<Array<Any>> = listOf(
            arrayOf(ServerSource.LOCAL_MNN, LocalAiModel.Type.Mnn, Platform.ANDROID),
            arrayOf(ServerSource.LOCAL_MICROSOFT_ONNX, LocalAiModel.Type.ONNX, Platform.ANDROID),
            arrayOf(
                ServerSource.LOCAL_GOOGLE_MEDIA_PIPE,
                LocalAiModel.Type.MediaPipe,
                Platform.ANDROID
            ),
            arrayOf(
                ServerSource.LOCAL_STABLE_DIFFUSION_CPP,
                LocalAiModel.Type.Sdxl,
                Platform.ANDROID
            ),
            arrayOf(ServerSource.LOCAL_APPLE_CORE_ML, LocalAiModel.Type.CoreMl, Platform.IOS),
            arrayOf(ServerSource.LOCAL_APPLE_BONSAI, LocalAiModel.Type.Bonsai, Platform.IOS),
        )
    }
}
