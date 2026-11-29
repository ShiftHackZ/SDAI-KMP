package com.shifthackz.aisdv1.data.preference

import com.shifthackz.aisdv1.core.common.file.LOCAL_DIFFUSION_CUSTOM_PATH
import com.shifthackz.aisdv1.core.common.schedulers.SchedulersToken
import com.shifthackz.aisdv1.domain.entity.ColorToken
import com.shifthackz.aisdv1.domain.entity.DarkThemeToken
import com.shifthackz.aisdv1.domain.entity.Grid
import com.shifthackz.aisdv1.domain.entity.HuggingFaceModel
import com.shifthackz.aisdv1.domain.entity.NetworkTimeout
import com.shifthackz.aisdv1.domain.entity.ServerSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert
import org.junit.Before
import org.junit.Test

/**
 * Checks the production preference mapping, durable round-trips and observer invalidation.
 *
 * @author Dmitriy Moroz
 */
class PreferenceManagerImplTest {

    private lateinit var keyValueStore: InMemoryKeyValueStore
    private lateinit var preferenceManager: PreferenceManagerImpl

    @Before
    fun initialize() {
        keyValueStore = InMemoryKeyValueStore()
        preferenceManager = PreferenceManagerImpl(keyValueStore)
    }

    @Test
    fun `given user reads default serverUrl, changes it, expected default value, then changed value, observer emits changed value`() =
        runTest {
            Assert.assertEquals("", preferenceManager.automatic1111ServerUrl)

            preferenceManager.automatic1111ServerUrl = "https://192.168.0.1:7860//"

            Assert.assertEquals(
                "https://192.168.0.1:7860",
                preferenceManager.automatic1111ServerUrl
            )
            Assert.assertEquals(
                "https://192.168.0.1:7860",
                preferenceManager.observe().first().serverUrl
            )
        }

    @Test
    fun `given user reads default demoMode, changes it, expected default value, then changed value, observer emits changed value`() =
        runTest {
            Assert.assertFalse(preferenceManager.demoMode)

            preferenceManager.demoMode = true

            Assert.assertTrue(preferenceManager.demoMode)
            Assert.assertTrue(preferenceManager.observe().first().demoMode)
        }

    @Test
    fun `given user reads default monitorConnectivity, changes it, expected default value, then changed value, observer emits changed value`() =
        runTest {
            preferenceManager.source = ServerSource.AUTOMATIC1111
            Assert.assertFalse(preferenceManager.monitorConnectivity)

            preferenceManager.monitorConnectivity = true

            Assert.assertTrue(preferenceManager.monitorConnectivity)
            Assert.assertTrue(preferenceManager.observe().first().monitorConnectivity)
        }

    @Test
    fun `given source without own server tag, monitorConnectivity remains false`() = runTest {
        preferenceManager.source = ServerSource.HORDE
        preferenceManager.monitorConnectivity = true

        Assert.assertFalse(preferenceManager.monitorConnectivity)
        Assert.assertFalse(preferenceManager.observe().first().monitorConnectivity)
    }

    @Test
    fun `given user reads autoSaveAiResults, changes it, expected changed value, observer emits changed value`() =
        runTest {
            preferenceManager.autoSaveAiResults = false
            Assert.assertFalse(preferenceManager.autoSaveAiResults)

            preferenceManager.autoSaveAiResults = true

            Assert.assertTrue(preferenceManager.autoSaveAiResults)
            Assert.assertTrue(preferenceManager.observe().first().autoSaveAiResults)
        }

    @Test
    fun `given user reads saveToMediaStore, changes it, expected changed value, observer emits changed value`() =
        runTest {
            preferenceManager.saveToMediaStore = false
            Assert.assertFalse(preferenceManager.saveToMediaStore)

            preferenceManager.saveToMediaStore = true

            Assert.assertTrue(preferenceManager.saveToMediaStore)
            Assert.assertTrue(preferenceManager.observe().first().saveToMediaStore)
        }

    @Test
    fun `given user changes form options, expected changed values and observer emits changed values`() =
        runTest {
            preferenceManager.formAdvancedOptionsAlwaysShow = true
            preferenceManager.formPromptTaggedInput = true

            val settings = preferenceManager.observe().first()

            Assert.assertTrue(preferenceManager.formAdvancedOptionsAlwaysShow)
            Assert.assertTrue(preferenceManager.formPromptTaggedInput)
            Assert.assertTrue(settings.formAdvancedOptionsAlwaysShow)
            Assert.assertTrue(settings.formPromptTaggedInput)
        }

    @Test
    fun `given user reads default source, changes it, expected default value, then changed value, observer emits changed value`() =
        runTest {
            Assert.assertEquals(ServerSource.AUTOMATIC1111, preferenceManager.source)

            preferenceManager.source = ServerSource.LOCAL_MICROSOFT_ONNX

            Assert.assertEquals(ServerSource.LOCAL_MICROSOFT_ONNX, preferenceManager.source)
            Assert.assertEquals(
                ServerSource.LOCAL_MICROSOFT_ONNX,
                preferenceManager.observe().first().source
            )
        }

    @Test
    fun `given user reads default sdModel, changes it, expected default value, then changed value, observer emits changed value`() =
        runTest {
            Assert.assertEquals("", preferenceManager.sdModel)

            preferenceManager.sdModel = "model1504"

            Assert.assertEquals("model1504", preferenceManager.sdModel)
            Assert.assertEquals("model1504", preferenceManager.observe().first().sdModel)
        }

    @Test
    fun `given user reads default hordeApiKey, changes it, expected default value, then changed value, observer emits changed value`() =
        runTest {
            Assert.assertEquals("", preferenceManager.hordeApiKey)

            preferenceManager.hordeApiKey = "key"

            Assert.assertEquals("key", preferenceManager.hordeApiKey)
            Assert.assertEquals("key", preferenceManager.observe().first().hordeApiKey)
        }

    @Test
    fun `given user reads and changes api keys, expected changed values`() {
        preferenceManager.openAiApiKey = "open-ai-key"
        preferenceManager.huggingFaceApiKey = "hugging-face-key"
        preferenceManager.stabilityAiApiKey = "stability-ai-key"
        preferenceManager.stabilityAiEngineId = "engine-id"

        Assert.assertEquals("open-ai-key", preferenceManager.openAiApiKey)
        Assert.assertEquals("hugging-face-key", preferenceManager.huggingFaceApiKey)
        Assert.assertEquals("stability-ai-key", preferenceManager.stabilityAiApiKey)
        Assert.assertEquals("engine-id", preferenceManager.stabilityAiEngineId)
    }

    @Test
    fun `given user reads default huggingFaceModel, changes it, expected default value, then changed value`() {
        Assert.assertEquals(HuggingFaceModel.default.alias, preferenceManager.huggingFaceModel)

        preferenceManager.huggingFaceModel = "key"

        Assert.assertEquals("key", preferenceManager.huggingFaceModel)
    }

    @Test
    fun `given user changes setup and local model values, expected changed values`() {
        Assert.assertTrue(preferenceManager.forceSetupAfterUpdate)

        preferenceManager.forceSetupAfterUpdate = false
        preferenceManager.localOnnxModelId = "onnx-key"
        preferenceManager.localMediaPipeModelId = "mediapipe-key"
        preferenceManager.localBonsaiModelId = "bonsai-key"
        preferenceManager.localBonsaiCustomModelPath = "/models/bonsai"
        preferenceManager.localOnnxUseNNAPI = true
        preferenceManager.localOnnxAllowCancel = true
        preferenceManager.localOnnxSchedulerThread = SchedulersToken.IO_THREAD

        Assert.assertFalse(preferenceManager.forceSetupAfterUpdate)
        Assert.assertEquals("onnx-key", preferenceManager.localOnnxModelId)
        Assert.assertEquals("mediapipe-key", preferenceManager.localMediaPipeModelId)
        Assert.assertEquals("bonsai-key", preferenceManager.localBonsaiModelId)
        Assert.assertEquals("/models/bonsai", preferenceManager.localBonsaiCustomModelPath)
        Assert.assertTrue(preferenceManager.localOnnxUseNNAPI)
        Assert.assertTrue(preferenceManager.localOnnxAllowCancel)
        Assert.assertEquals(SchedulersToken.IO_THREAD, preferenceManager.localOnnxSchedulerThread)
    }

    @Test
    fun `given user changes local NNAPI, expected observer emits changed value`() = runTest {
        preferenceManager.localOnnxUseNNAPI = true

        Assert.assertTrue(preferenceManager.observe().first().localUseNNAPI)
    }

    @Test
    fun `given user changes design options, expected changed values and observer emits changed values`() =
        runTest {
            preferenceManager.designUseSystemColorPalette = true
            preferenceManager.designUseSystemDarkTheme = false
            preferenceManager.designDarkTheme = false
            preferenceManager.designColorToken = "${ColorToken.PEACH}"
            preferenceManager.designDarkThemeToken = "${DarkThemeToken.MOCHA}"

            val settings = preferenceManager.observe().first()

            Assert.assertTrue(preferenceManager.designUseSystemColorPalette)
            Assert.assertFalse(preferenceManager.designUseSystemDarkTheme)
            Assert.assertFalse(preferenceManager.designDarkTheme)
            Assert.assertEquals("${ColorToken.PEACH}", preferenceManager.designColorToken)
            Assert.assertEquals("${DarkThemeToken.MOCHA}", preferenceManager.designDarkThemeToken)
            Assert.assertTrue(settings.designUseSystemColorPalette)
            Assert.assertFalse(settings.designUseSystemDarkTheme)
            Assert.assertFalse(settings.designDarkTheme)
            Assert.assertEquals("${ColorToken.PEACH}", settings.designColorToken)
            Assert.assertEquals("${DarkThemeToken.MOCHA}", settings.designDarkThemeToken)
        }

    @Test
    fun `given user changes background and gallery values, expected changed values and observer emits changed values`() =
        runTest {
            preferenceManager.backgroundGeneration = true
            preferenceManager.backgroundProcessCount = 3
            preferenceManager.galleryGrid = Grid.Fixed3

            val settings = preferenceManager.observe().first()

            Assert.assertTrue(preferenceManager.backgroundGeneration)
            Assert.assertEquals(3, preferenceManager.backgroundProcessCount)
            Assert.assertEquals(Grid.Fixed3, preferenceManager.galleryGrid)
            Assert.assertTrue(settings.backgroundGeneration)
            Assert.assertEquals(Grid.Fixed3, settings.galleryGrid)
        }

    @Test
    fun `given user changes language, expected changed value and observer emits changed value`() =
        runTest {
            preferenceManager.languageCode = "uk"

            val settings = preferenceManager.observe().first()

            Assert.assertEquals("uk", preferenceManager.languageCode)
            Assert.assertEquals("uk", settings.languageCode)
        }

    @Test
    fun `given performance overlay preferences, no choice is saved, expected overlay enabled in getter and snapshot`() =
        runTest {
            // Given
            val freshPreferences = PreferenceManagerImpl(keyValueStore)

            // When
            val snapshot = freshPreferences.observe().first()

            // Then
            Assert.assertTrue(freshPreferences.shouldShowPerformanceOverlay)
            Assert.assertTrue(snapshot.shouldShowPerformanceOverlay)
        }

    @Test
    fun `given performance overlay preferences, disabled choice is saved then manager recreated, expected disabled choice preserved`() =
        runTest {
            // Given
            preferenceManager.shouldShowPerformanceOverlay = false

            // When
            val recreated = PreferenceManagerImpl(keyValueStore)
            val snapshot = recreated.observe().first()

            // Then
            Assert.assertFalse(recreated.shouldShowPerformanceOverlay)
            Assert.assertFalse(snapshot.shouldShowPerformanceOverlay)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `given performance overlay preferences, user disables then reenables, expected live observer and durable choice updated`() =
        runTest {
            // Given
            val values = mutableListOf<Boolean>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                preferenceManager.observe().collect { values.add(it.shouldShowPerformanceOverlay) }
            }

            // When
            preferenceManager.shouldShowPerformanceOverlay = false
            preferenceManager.shouldShowPerformanceOverlay = true

            // Then
            Assert.assertEquals(listOf(true, false, true), values)
            Assert.assertTrue(PreferenceManagerImpl(keyValueStore).shouldShowPerformanceOverlay)
        }

    @Test
    fun `given text and image forms have independent sampling preferences, changes are persisted then reopened, expected each form restores its own settings`() {
        // Given
        preferenceManager.textToImageSamplingSteps = 48
        preferenceManager.textToImageCfgScale = 0f
        preferenceManager.imageToImageSamplingSteps = 16
        preferenceManager.imageToImageCfgScale = 5.75f

        // When
        val reopened = PreferenceManagerImpl(keyValueStore)

        // Then
        Assert.assertEquals(48, reopened.textToImageSamplingSteps)
        Assert.assertEquals(0f, reopened.textToImageCfgScale, 0f)
        Assert.assertEquals(16, reopened.imageToImageSamplingSteps)
        Assert.assertEquals(5.75f, reopened.imageToImageCfgScale, 0f)
    }

    @Test
    fun `given older sampling preferences contain invalid persisted values, generation settings are read, expected defaults restored independently`() {
        // Given
        preferenceManager.textToImageSamplingSteps = 0
        preferenceManager.imageToImageSamplingSteps = -1
        preferenceManager.textToImageCfgScale = Float.NaN
        preferenceManager.imageToImageCfgScale = -2f

        // When
        val reopened = PreferenceManagerImpl(keyValueStore)

        // Then
        Assert.assertEquals(20, reopened.textToImageSamplingSteps)
        Assert.assertEquals(20, reopened.imageToImageSamplingSteps)
        Assert.assertEquals(7f, reopened.textToImageCfgScale, 0f)
        Assert.assertEquals(7f, reopened.imageToImageCfgScale, 0f)
    }

    @Test
    fun `given connection and generation use separate time limits, user picks finite and unlimited values, expected both published and persisted`() =
        runTest {
            // Given
            val previous = preferenceManager.observe().first()

            // When
            preferenceManager.connectionTimeout = NetworkTimeout.FIVE_MINUTES
            preferenceManager.generationRequestTimeout = NetworkTimeout.NO_LIMIT
            val current = PreferenceManagerImpl(keyValueStore).observe().first()

            // Then
            Assert.assertEquals(NetworkTimeout.TWO_MINUTES, previous.connectionTimeout)
            Assert.assertEquals(NetworkTimeout.TWO_MINUTES, previous.generationRequestTimeout)
            Assert.assertEquals(NetworkTimeout.FIVE_MINUTES, current.connectionTimeout)
            Assert.assertEquals(NetworkTimeout.NO_LIMIT, current.generationRequestTimeout)
        }

    @Test
    fun `given setup was saved with separate AUTOMATIC1111 and SwarmUI connections, provider preferences are reopened, expected each prefix and model retained`() {
        // Given
        preferenceManager.automatic1111ServerUrl = "https://generation.example.test/a1111/"
        preferenceManager.sdModel = "a1111-checkpoint"
        preferenceManager.swarmUiServerUrl = "https://generation.example.test/swarm//"
        preferenceManager.swarmUiModel = "swarm-checkpoint"

        // When
        val reopened = PreferenceManagerImpl(keyValueStore)

        // Then
        Assert.assertEquals(
            "https://generation.example.test/a1111",
            reopened.automatic1111ServerUrl
        )
        Assert.assertEquals("a1111-checkpoint", reopened.sdModel)
        Assert.assertEquals("https://generation.example.test/swarm", reopened.swarmUiServerUrl)
        Assert.assertEquals("swarm-checkpoint", reopened.swarmUiModel)
    }

    @Test
    fun `given the user customizes local provider folders and an upscaler, preferences reopen, expected independent model choices`() {
        // Given
        Assert.assertEquals(LOCAL_DIFFUSION_CUSTOM_PATH, preferenceManager.localOnnxCustomModelPath)
        Assert.assertEquals(
            LOCAL_DIFFUSION_CUSTOM_PATH,
            preferenceManager.localMediaPipeCustomModelPath
        )
        Assert.assertEquals(LOCAL_DIFFUSION_CUSTOM_PATH, preferenceManager.localSdxlCustomModelPath)
        Assert.assertEquals(
            LOCAL_DIFFUSION_CUSTOM_PATH,
            preferenceManager.localCoreMlCustomModelPath
        )
        preferenceManager.localOnnxCustomModelPath = "/models/onnx"
        preferenceManager.localMediaPipeCustomModelPath = "/models/mediapipe"
        preferenceManager.localSdxlCustomModelPath = "/models/sdcpp"
        preferenceManager.localCoreMlCustomModelPath = "/models/coreml"
        preferenceManager.localSdxlModelId = "catalog-gguf"
        preferenceManager.localCoreMlModelId = "catalog-coreml"
        preferenceManager.upscalerModelId = "catalog-upscaler"

        // When
        val reopened = PreferenceManagerImpl(keyValueStore)

        // Then
        Assert.assertEquals("/models/onnx", reopened.localOnnxCustomModelPath)
        Assert.assertEquals("/models/mediapipe", reopened.localMediaPipeCustomModelPath)
        Assert.assertEquals("/models/sdcpp", reopened.localSdxlCustomModelPath)
        Assert.assertEquals("/models/coreml", reopened.localCoreMlCustomModelPath)
        Assert.assertEquals("catalog-gguf", reopened.localSdxlModelId)
        Assert.assertEquals("catalog-coreml", reopened.localCoreMlModelId)
        Assert.assertEquals("catalog-upscaler", reopened.upscalerModelId)
    }

    @Test
    fun `given provider credentials and checkpoint choices are distinct, edited settings are reopened, expected each provider keeps its own values`() =
        runTest {
            // Given
            preferenceManager.openAiApiKey = "official-fixture"
            preferenceManager.openAiCompatibleUrl = "https://images.example.test/gateway/v1"
            preferenceManager.openAiCompatibleApiKey = "compatible-fixture"
            preferenceManager.openAiCompatibleModel = "custom-image-model"
            preferenceManager.falAiApiKey = "fal-fixture"
            preferenceManager.arliAiApiKey = "arli-fixture"
            preferenceManager.arliAiModel = "arli-checkpoint"

            // When
            val reopened = PreferenceManagerImpl(keyValueStore)
            val snapshot = reopened.observe().first()

            // Then
            Assert.assertEquals("official-fixture", reopened.openAiApiKey)
            Assert.assertEquals(
                "https://images.example.test/gateway/v1",
                reopened.openAiCompatibleUrl
            )
            Assert.assertEquals("compatible-fixture", reopened.openAiCompatibleApiKey)
            Assert.assertEquals("custom-image-model", reopened.openAiCompatibleModel)
            Assert.assertEquals("fal-fixture", reopened.falAiApiKey)
            Assert.assertEquals("arli-fixture", reopened.arliAiApiKey)
            Assert.assertEquals("arli-checkpoint", snapshot.arliAiModel)
        }

    @Test
    fun `given benchmark prompts and screen dimming are configured, choices are written and opened again, expected durable independent flags`() =
        runTest {
            // Given
            Assert.assertFalse(preferenceManager.localGenerationBenchmarkPromptAnswered)
            Assert.assertFalse(preferenceManager.benchmarkRecommendationWarningSuppressed)
            Assert.assertFalse(preferenceManager.shouldDimScreen)

            // When
            preferenceManager.localGenerationBenchmarkPromptAnswered = true
            preferenceManager.benchmarkRecommendationWarningSuppressed = true
            preferenceManager.shouldDimScreen = true
            val reopened = PreferenceManagerImpl(keyValueStore)

            // Then
            Assert.assertTrue(reopened.localGenerationBenchmarkPromptAnswered)
            Assert.assertTrue(reopened.benchmarkRecommendationWarningSuppressed)
            Assert.assertTrue(reopened.observe().first().shouldDimScreen)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `given an active Settings observer, a configuration transaction writes storage directly and refreshes, expected latest snapshot emitted`() =
        runTest {
            // Given
            val urls = mutableListOf<String>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                preferenceManager.observe().collect { urls.add(it.serverUrl) }
            }
            val revisedUrl = "https://restored.example.test/generation"
            keyValueStore.putConfigurationDurably(
                mapOf(PreferenceManagerImpl.KEY_SERVER_URL to revisedUrl),
                emptyMap(),
            )
            Assert.assertEquals(listOf(""), urls)

            // When
            preferenceManager.refresh()

            // Then
            Assert.assertEquals(listOf("", revisedUrl), urls)
        }

    /**
     * Applies the platform preference contract in memory for round-trip and observer tests.
     *
     * @author Dmitriy Moroz
     */
    private class InMemoryKeyValueStore : KeyValueStore {
        override fun retryPendingWrite(): Boolean = false
        override fun contains(key: String): Boolean =
            key in strings || key in booleans || key in ints

        override fun putSettingsDurably(
            strings: Map<String, String>,
            booleans: Map<String, Boolean>,
            integers: Map<String, Int>
        ) {
            this.strings.putAll(strings)
            this.booleans.putAll(booleans)
            this.ints.putAll(integers)
        }

        override fun putConfigurationDurably(
            strings: Map<String, String>,
            booleans: Map<String, Boolean>
        ) {
            strings.forEach { (key, value) -> putString(key, value) }
            booleans.forEach { (key, value) -> putBoolean(key, value) }
        }

        private val strings = mutableMapOf<String, String>()
        private val booleans = mutableMapOf<String, Boolean>()
        private val ints = mutableMapOf<String, Int>()

        override fun getString(key: String, default: String): String = strings[key] ?: default

        override fun putString(key: String, value: String) {
            strings[key] = value
        }

        override fun getBoolean(key: String, default: Boolean): Boolean = booleans[key] ?: default

        override fun putBoolean(key: String, value: Boolean) {
            booleans[key] = value
        }

        override fun getInt(key: String, default: Int): Int = ints[key] ?: default

        override fun putInt(key: String, value: Int) {
            ints[key] = value
        }
    }
}
