package com.shifthackz.aisdv1.data.preference

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.shifthackz.aisdv1.domain.entity.AuthorizationStorageFailure
import com.shifthackz.aisdv1.domain.entity.Configuration
import com.shifthackz.aisdv1.domain.entity.HuggingFaceModel
import com.shifthackz.aisdv1.domain.entity.MnnBackend
import com.shifthackz.aisdv1.domain.entity.ServerSource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Exercises Android preference persistence, trusted reads and retry through the application's store.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class AndroidKeyValueStoreTest {
    private val suite = "checked-settings-test"
    private lateinit var raw: SharedPreferences
    private lateinit var controlled: ControlledPreferences
    private lateinit var store: KeyValueStore

    @Before
    fun createStore() {
        val application = RuntimeEnvironment.getApplication()
        raw = application.getSharedPreferences(suite, Context.MODE_PRIVATE)
        check(raw.edit().clear().commit())
        controlled = ControlledPreferences(raw)
        val context = object : ContextWrapper(application) {
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences {
                check(name == suite && mode == Context.MODE_PRIVATE)
                return controlled
            }
        }
        startKoin { modules(module { single<Context> { context } }) }
        store = createKeyValueStore(suite)
    }

    @After
    fun clearDependencies() {
        stopKoin()
    }

    @Test
    fun `given a new preferences owner, defaults are read then explicitly saved, expected presence and values across reopening`() {
        // Given
        val initialKeys = listOf("name", "enabled", "count").filter(store::contains)

        // When
        store.putString("name", "")
        store.putBoolean("enabled", false)
        store.putInt("count", 0)
        val reopened = createKeyValueStore(suite)

        // Then
        assertTrue(initialKeys.isEmpty())
        assertTrue(listOf("name", "enabled", "count").all(reopened::contains))
        assertEquals("", reopened.getString("name", "default"))
        assertFalse(reopened.getBoolean("enabled", true))
        assertEquals(0, reopened.getInt("count", 33))
        assertFalse(reopened.retryPendingWrite())
    }

    @Test
    fun `given all typed portable preferences change together, a settings batch is saved, expected the entire replacement visible to a new owner`() {
        // Given
        store.putString("theme", "light")
        store.putBoolean("autoplay", true)
        store.putInt("grid", 2)

        // When
        store.putSettingsDurably(
            strings = mapOf("theme" to "dark"),
            booleans = mapOf("autoplay" to false),
            integers = mapOf("grid" to 4),
        )
        val reopened = createKeyValueStore(suite)

        // Then
        assertEquals("dark", reopened.getString("theme"))
        assertFalse(reopened.getBoolean("autoplay"))
        assertEquals(4, reopened.getInt("grid"))
        assertFalse(store.retryPendingWrite())
    }

    @Test
    fun `given platform memory changes during a failed disk write, the app reads settings, expected the original trusted values`() {
        // Given
        store.putString("theme", "light")
        store.putBoolean("autoplay", true)
        store.putInt("grid", 2)
        controlled.shouldFailCommit = true

        // When
        assertThrows(IllegalStateException::class.java) {
            store.putSettingsDurably(
                strings = mapOf("theme" to "dark"),
                booleans = mapOf("autoplay" to false),
                integers = mapOf("grid" to 4),
            )
        }

        // Then
        assertEquals("dark", raw.getString("theme", null))
        assertFalse(raw.getBoolean("autoplay", true))
        assertEquals(4, raw.getInt("grid", 0))
        assertEquals("light", store.getString("theme"))
        assertTrue(store.getBoolean("autoplay"))
        assertEquals(2, store.getInt("grid"))
        assertTrue(listOf("theme", "autoplay", "grid").all(store::contains))
    }

    @Test
    fun `given a failed write introduced new entries, app readers query them, expected absent trusted keys and caller defaults`() {
        // Given
        controlled.shouldFailCommit = true

        // When
        assertThrows(IllegalStateException::class.java) {
            store.putSettingsDurably(
                strings = mapOf("theme" to "dark"),
                booleans = mapOf("autoplay" to false),
                integers = mapOf("grid" to 4),
            )
        }

        // Then
        assertTrue(listOf("theme", "autoplay", "grid").all(raw::contains))
        assertTrue(listOf("theme", "autoplay", "grid").none(store::contains))
        assertEquals("system", store.getString("theme", "system"))
        assertTrue(store.getBoolean("autoplay", true))
        assertEquals(3, store.getInt("grid", 3))
    }

    @Test
    fun `given a typed batch is pending retry, conflicting and unrelated writes are attempted, expected only the pending keys protected`() {
        // Given
        controlled.shouldFailCommit = true
        assertThrows(IllegalStateException::class.java) {
            store.putSettingsDurably(
                mapOf("theme" to "dark"),
                mapOf("autoplay" to false),
                mapOf("grid" to 4)
            )
        }

        // When
        val rejectedString = assertThrows(AuthorizationStorageFailure::class.java) {
            store.putString(
                "theme",
                "light"
            )
        }
        val rejectedBoolean = assertThrows(AuthorizationStorageFailure::class.java) {
            store.putBoolean(
                "autoplay",
                true
            )
        }
        val rejectedInteger =
            assertThrows(AuthorizationStorageFailure::class.java) { store.putInt("grid", 2) }
        val rejectedBatch = assertThrows(AuthorizationStorageFailure::class.java) {
            store.putSettingsDurably(
                mapOf("theme" to "night"),
                mapOf("autoplay" to false),
                mapOf("grid" to 4)
            )
        }
        store.putString("language", "en")
        controlled.shouldFailCommit = false
        val retried = store.retryPendingWrite()

        // Then
        assertTrue(listOf(rejectedString, rejectedBoolean, rejectedInteger, rejectedBatch).all {
            it.reason == AuthorizationStorageFailure.Reason.PERSISTENCE
        })
        assertTrue(retried)
        assertEquals("en", store.getString("language"))
        assertEquals("dark", store.getString("theme"))
        assertFalse(store.getBoolean("autoplay", true))
        assertEquals(4, store.getInt("grid"))
        assertFalse(store.retryPendingWrite())
    }

    @Test
    fun `given a durable write is still in progress, the app reads and tries another batch, expected trusted reads and conflicting batch rejected`() {
        // Given
        store.putString("provider", "previous")
        var duringCommit: String? = null
        var rejected: AuthorizationStorageFailure? = null
        controlled.onCommit = {
            duringCommit = store.getString("provider")
            rejected = assertThrows(AuthorizationStorageFailure::class.java) {
                store.putStringDurably("other", "new")
            }
        }

        // When
        store.putStringDurably("provider", "current")

        // Then
        assertEquals("previous", duringCommit)
        assertEquals(AuthorizationStorageFailure.Reason.PERSISTENCE, rejected?.reason)
        assertEquals("current", store.getString("provider"))
        assertFalse(store.contains("other"))
    }

    @Test
    fun `given configuration includes independent endpoints and local models, saving and reopening completes, expected complete configuration and authorization marker`() {
        // Given
        val configuration = Configuration(
            source = ServerSource.EASY_DIFFUSION,
            serverUrl = "https://a1111.example.test//api/",
            swarmUiUrl = "https://swarm.example.test//api/",
            swarmUiModel = "swarm-model",
            easyDiffusionUrl = "https://easy.example.test/prefix/",
            easyDiffusionModel = "folder/checkpoint",
            openAiCompatibleUrl = "https://compatible.example.test/v1",
            openAiCompatibleModel = "compatible-model",
            huggingFaceModel = HuggingFaceModel.default.alias,
            localMnnBackend = MnnBackend.OPENCL,
            localMnnModelId = "mnn-model",
            localMnnActivationId = "mnn-activation",
            localMnnCustomActivationId = "mnn-custom",
            localMediaPipeModelId = "media-model",
            localCoreMlModelId = "core-model",
            localBonsaiModelId = "bonsai-model",
            localSdxlModelId = "sdxl-model",
            demoMode = true,
        )

        // When
        KeyValueConfigurationStore(store).commitConfiguration(configuration, "commit-1")
        val reopened = KeyValueConfigurationStore(createKeyValueStore(suite))

        // Then
        assertEquals("commit-1", reopened.getAuthorizationCommitId())
        assertEquals(ServerSource.EASY_DIFFUSION, reopened.source)
        assertEquals(1L, reopened.providerSelectionRevision)
        assertEquals("https://a1111.example.test/api", reopened.automatic1111ServerUrl)
        assertEquals("https://swarm.example.test/api", reopened.swarmUiServerUrl)
        assertEquals(configuration.easyDiffusionUrl, reopened.easyDiffusionUrl)
        assertEquals(configuration.easyDiffusionModel, reopened.easyDiffusionModel)
        assertEquals(configuration.swarmUiModel, reopened.swarmUiModel)
        assertEquals(configuration.openAiCompatibleUrl, reopened.openAiCompatibleUrl)
        assertEquals(configuration.openAiCompatibleModel, reopened.openAiCompatibleModel)
        assertEquals(configuration.huggingFaceModel, reopened.huggingFaceModel)
        assertEquals(configuration.localMnnBackend, reopened.localMnnBackend)
        assertEquals(configuration.localMnnModelId, reopened.localMnnModelId)
        assertEquals(configuration.localMnnActivationId, reopened.localMnnActivationId)
        assertEquals(configuration.localMnnCustomActivationId, reopened.localMnnCustomActivationId)
        assertEquals(configuration.localMediaPipeModelId, reopened.localMediaPipeModelId)
        assertEquals(configuration.localCoreMlModelId, reopened.localCoreMlModelId)
        assertEquals(configuration.localBonsaiModelId, reopened.localBonsaiModelId)
        assertEquals(configuration.localSdxlModelId, reopened.localSdxlModelId)
        assertTrue(reopened.demoMode)
    }

    @Test
    fun `given multiple saved cloud provider credentials, their independent settings are edited, expected each value retained across reopening`() {
        // Given
        val settings = KeyValueConfigurationStore(store)
        val defaultModel = settings.openAiCompatibleModel

        // When
        settings.hordeApiKey = "horde-test"
        settings.openAiApiKey = "openai-test"
        settings.openAiCompatibleUrl = "https://images.example.test/custom/v1"
        settings.openAiCompatibleApiKey = "compatible-test"
        settings.openAiCompatibleModel = "custom-model"
        settings.huggingFaceApiKey = "huggingface-test"
        settings.huggingFaceModel = "custom-alias"
        settings.stabilityAiApiKey = "stability-test"
        settings.stabilityAiEngineId = "stable-diffusion"
        settings.falAiApiKey = "fal-test"
        settings.arliAiApiKey = "arli-test"
        val reopened = KeyValueConfigurationStore(createKeyValueStore(suite))

        // Then
        assertEquals("gpt-image-2", defaultModel)
        assertEquals("horde-test", reopened.hordeApiKey)
        assertEquals("openai-test", reopened.openAiApiKey)
        assertEquals("https://images.example.test/custom/v1", reopened.openAiCompatibleUrl)
        assertEquals("compatible-test", reopened.openAiCompatibleApiKey)
        assertEquals("custom-model", reopened.openAiCompatibleModel)
        assertEquals("huggingface-test", reopened.huggingFaceApiKey)
        assertEquals("custom-alias", reopened.huggingFaceModel)
        assertEquals("stability-test", reopened.stabilityAiApiKey)
        assertEquals("stable-diffusion", reopened.stabilityAiEngineId)
        assertEquals("fal-test", reopened.falAiApiKey)
        assertEquals("arli-test", reopened.arliAiApiKey)
    }

    @Test
    fun `given independent self hosted provider settings, addresses and local selections are saved, expected provider roots normalized and model paths retained exactly`() {
        // Given
        val settings = KeyValueConfigurationStore(store)

        // When
        settings.automatic1111ServerUrl = "https://images.example.test//automatic/"
        settings.swarmUiServerUrl = "http://images.example.test//swarm/"
        settings.swarmUiModel = "swarm-checkpoint"
        settings.demoMode = true
        settings.localOnnxModelId = "onnx-storage"
        settings.localOnnxModelPath = "/models/ONNX"
        settings.localMediaPipeModelId = "media-pipe-storage"
        settings.localMediaPipeModelPath = "/models/MediaPipe"
        settings.localSdxlModelId = "sdxl-storage"
        settings.localSdxlModelPath = "/models/SDXL"
        settings.localCoreMlModelId = "coreml-storage"
        settings.localCoreMlModelPath = "/models/Core ML"
        settings.localBonsaiModelId = "bonsai-storage"
        settings.localBonsaiModelPath = "/models/Bonsai"
        settings.localMnnModelId = "mnn-storage"
        settings.localMnnModelPath = "/models/MNN"
        settings.localMnnCustomActivationId = "custom-manifest"
        settings.localMnnActivationId = "active-manifest"
        settings.localMnnBackend = MnnBackend.OPENCL
        val reopened = KeyValueConfigurationStore(createKeyValueStore(suite))

        // Then
        assertEquals("https://images.example.test/automatic", reopened.automatic1111ServerUrl)
        assertEquals("http://images.example.test/swarm", reopened.swarmUiServerUrl)
        assertEquals("swarm-checkpoint", reopened.swarmUiModel)
        assertTrue(reopened.demoMode)
        assertEquals("onnx-storage", reopened.localOnnxModelId)
        assertEquals("/models/ONNX", reopened.localOnnxModelPath)
        assertEquals("media-pipe-storage", reopened.localMediaPipeModelId)
        assertEquals("/models/MediaPipe", reopened.localMediaPipeModelPath)
        assertEquals("sdxl-storage", reopened.localSdxlModelId)
        assertEquals("/models/SDXL", reopened.localSdxlModelPath)
        assertEquals("coreml-storage", reopened.localCoreMlModelId)
        assertEquals("/models/Core ML", reopened.localCoreMlModelPath)
        assertEquals("bonsai-storage", reopened.localBonsaiModelId)
        assertEquals("/models/Bonsai", reopened.localBonsaiModelPath)
        assertEquals("mnn-storage", reopened.localMnnModelId)
        assertEquals("/models/MNN", reopened.localMnnModelPath)
        assertEquals("custom-manifest", reopened.localMnnCustomActivationId)
        assertEquals("active-manifest", reopened.localMnnActivationId)
        assertEquals(MnnBackend.OPENCL, reopened.localMnnBackend)
    }

    @Test
    fun `given an active Easy Diffusion configuration cannot be committed, the same write is retried, expected the marker and revision advance once`() {
        // Given
        val settings = KeyValueConfigurationStore(store)
        val first = Configuration(
            source = ServerSource.EASY_DIFFUSION,
            easyDiffusionUrl = "https://easy.example.test",
            easyDiffusionModel = "old",
        )
        settings.commitConfiguration(first, "old-marker")
        val originalRevision = settings.providerSelectionRevision
        val changed = first.copy(easyDiffusionModel = "new")
        controlled.shouldFailCommit = true

        // When
        val rejected = assertThrows(AuthorizationStorageFailure::class.java) {
            settings.commitConfiguration(changed, "new-marker")
        }
        val whilePending = settings.providerSelectionRevision
        val checkpointWhilePending = settings.easyDiffusionModel
        val markerError = assertThrows(AuthorizationStorageFailure::class.java) {
            settings.getAuthorizationCommitId()
        }
        controlled.shouldFailCommit = false
        val didRetry = settings.retryPendingConfiguration()
        settings.commitConfiguration(changed, "same-provider-marker")

        // Then
        assertEquals(AuthorizationStorageFailure.Reason.PERSISTENCE, rejected.reason)
        assertEquals(AuthorizationStorageFailure.Reason.PERSISTENCE, markerError.reason)
        assertEquals(originalRevision, whilePending)
        assertEquals("old", checkpointWhilePending)
        assertTrue(didRetry)
        assertEquals(originalRevision + 1, settings.providerSelectionRevision)
        assertEquals("new", settings.easyDiffusionModel)
        assertEquals("same-provider-marker", settings.getAuthorizationCommitId())
        assertFalse(settings.retryPendingConfiguration())
    }
}

/**
 * Injects a commit refusal after the Android preferences cache receives the candidate.
 *
 * @param delegate Isolated preferences instance owned by this test process.
 * @author Dmitriy Moroz
 */
private class ControlledPreferences(private val delegate: SharedPreferences) :
    SharedPreferences by delegate {
    var shouldFailCommit = false
    var onCommit: () -> Unit = {}

    override fun edit(): SharedPreferences.Editor {
        val editor = delegate.edit()
        return object : SharedPreferences.Editor by editor {
            override fun commit(): Boolean {
                onCommit()
                val persisted = editor.commit()
                return persisted && !shouldFailCommit
            }
        }
    }
}
