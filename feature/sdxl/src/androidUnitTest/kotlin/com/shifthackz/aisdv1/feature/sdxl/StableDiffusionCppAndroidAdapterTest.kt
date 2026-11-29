package com.shifthackz.aisdv1.feature.sdxl

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.Base64
import com.shifthackz.aisdv1.domain.entity.LocalDiffusionStatus
import com.shifthackz.aisdv1.domain.entity.NativeGenerationEngine
import com.shifthackz.aisdv1.domain.entity.NativeGenerationRequest
import com.shifthackz.aisdv1.domain.entity.NativeGenerationStage
import com.shifthackz.aisdv1.domain.entity.SdxlBackend
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.TextToImagePayload
import com.shifthackz.aisdv1.feature.sdxl.runtime.StableDiffusionCppBackend
import com.shifthackz.aisdv1.feature.sdxl.runtime.StableDiffusionCppSampler
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Exercises Android request conversion, progress and encoded image handling at the native bridge boundary.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [28],
    manifest = Config.NONE,
    shadows = [ShadowStableDiffusionCppNativeBridge::class],
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StableDiffusionCppAndroidAdapterTest {
    private val runtime = AndroidStableDiffusionCppRuntime()
    private val generator = StableDiffusionCppImpl(runtime)
    private val checkpoint = "/models/selected.gguf"
    private val payload = TextToImagePayload(
        prompt = "Moonlit valley",
        negativePrompt = "noise",
        samplingSteps = 12,
        cfgScale = 6f,
        width = 384,
        height = 512,
        restoreFaces = false,
        seed = "4924974929",
        subSeed = "",
        subSeedStrength = 0f,
        sampler = "  Euler A  ",
        nsfw = false,
        batchCount = 3,
        style = null,
        quality = null,
        openAiModel = null,
        stabilityAiClipGuidance = null,
        stabilityAiStylePreset = null,
        sourceSnapshot = ServerSource.LOCAL_STABLE_DIFFUSION_CPP,
        sdxlBackend = SdxlBackend.OPEN_CL,
    )

    @Before
    fun resetBridge() = ShadowStableDiffusionCppNativeBridge.reset()

    @Test
    fun `given a configured SDXL request, the adapter sends it to the runtime, expected normalized sampler and exact generation inputs`() =
        runTest {
            // Given
            val progress = async(start = CoroutineStart.UNDISPATCHED) {
                generator.observeStatus().take(3).toList()
            }

            // When
            val result = generator.process(payload, checkpoint)

            // Then
            val sent = ShadowStableDiffusionCppNativeBridge.generations.single()
            assertEquals(checkpoint, sent.modelPath)
            assertEquals(payload.prompt, sent.prompt)
            assertEquals(payload.negativePrompt, sent.negativePrompt)
            assertEquals(384, sent.width)
            assertEquals(512, sent.height)
            assertEquals(12, sent.samplingSteps)
            assertEquals(6f, sent.cfgScale)
            assertEquals(4_924_974_929L, sent.seed)
            assertEquals(3, sent.batchCount)
            assertEquals(StableDiffusionCppBackend.OPEN_CL, sent.backend)
            assertEquals(StableDiffusionCppSampler.EULER_A, sent.sampler)
            assertEquals(
                listOf(
                    LocalDiffusionStatus(0, 0),
                    LocalDiffusionStatus(0, 12),
                    LocalDiffusionStatus(2, 7)
                ),
                progress.await(),
            )
            val image = decode(Base64.decode(result, Base64.NO_WRAP))
            try {
                assertEquals(Color.rgb(10, 20, 30), image.getPixel(0, 0))
            } finally {
                image.recycle()
            }
        }

    @Test
    fun `given the editable seed and sampler cannot be parsed and batch is zero, generation is prepared, expected safe runtime defaults`() =
        runTest {
            // Given
            val incomplete = payload.copy(
                seed = "",
                sampler = "unknown",
                batchCount = 0,
                sdxlBackend = SdxlBackend.CPU
            )

            // When
            generator.process(incomplete, checkpoint)

            // Then
            val sent = ShadowStableDiffusionCppNativeBridge.generations.single()
            assertEquals(-1L, sent.seed)
            assertEquals(StableDiffusionCppSampler.EULER, sent.sampler)
            assertEquals(StableDiffusionCppBackend.CPU, sent.backend)
            assertEquals(1, sent.batchCount)
        }

    @Test
    fun `given SDXL bridge returns one grayscale channel, the adapter encodes output, expected grayscale pixels and native dimensions`() =
        runTest {
            // Given
            ShadowStableDiffusionCppNativeBridge.generatedShape = intArrayOf(2, 1, 1)
            ShadowStableDiffusionCppNativeBridge.generatedBytes = byteArrayOf(32, 192.toByte())

            // When
            val encoded = generator.process(payload, checkpoint)

            // Then
            val image = decode(Base64.decode(encoded, Base64.NO_WRAP))
            try {
                assertEquals(2, image.width)
                assertEquals(1, image.height)
                assertEquals(Color.rgb(32, 32, 32), image.getPixel(0, 0))
                assertEquals(Color.rgb(192, 192, 192), image.getPixel(1, 0))
            } finally {
                image.recycle()
            }
        }

    @Test
    fun `given SDXL bridge returns four channels, the adapter encodes output, expected alpha preserved in the PNG`() =
        runTest {
            // Given
            ShadowStableDiffusionCppNativeBridge.generatedShape = intArrayOf(1, 1, 4)
            ShadowStableDiffusionCppNativeBridge.generatedBytes =
                byteArrayOf(255.toByte(), 0, 0, 80)

            // When
            val encoded = generator.process(payload, checkpoint)

            // Then
            val image = decode(Base64.decode(encoded, Base64.NO_WRAP))
            try {
                assertEquals(Color.argb(80, 255, 0, 0), image.getPixel(0, 0))
            } finally {
                image.recycle()
            }
        }

    @Test
    fun `given native generation returns a malformed pixel shape, the adapter decodes output, expected invalid frames rejected`() =
        runTest {
            // Given
            val invalidShapes = listOf(
                intArrayOf(0, 1, 3),
                intArrayOf(1, 1, 2),
                intArrayOf(8192, 8192, 3),
                intArrayOf(8, 4, 3),
            )

            // When
            val results = invalidShapes.map { shape ->
                ShadowStableDiffusionCppNativeBridge.generatedShape = shape
                runCatching { generator.process(payload, checkpoint) }
            }

            // Then
            assertTrue(results.all { it.exceptionOrNull() is IllegalArgumentException })
        }

    @Test
    fun `given the child SDXL engine executes a native attempt, the runtime completes, expected preparing and running stages plus opaque progress`() =
        runTest {
            // Given
            val engine = StableDiffusionCppInferenceEngine(runtime)
            val stages = mutableListOf<NativeGenerationStage>()
            val progress = mutableListOf<LocalDiffusionStatus>()
            val request = NativeGenerationRequest(
                NativeGenerationEngine.SDCPP,
                payload.copy(
                    seed = "bad seed",
                    sampler = "dpmpp2m",
                    sdxlBackend = SdxlBackend.VULKAN
                ),
                checkpoint,
            )

            // When
            engine.interrupt()
            val beforeStart = ShadowStableDiffusionCppNativeBridge.interrupts
            val bytes = engine.generate(request, { progress.add(it) }, { stages.add(it) })
            engine.interrupt()
            engine.close()

            // Then
            val sent = ShadowStableDiffusionCppNativeBridge.generations.single()
            assertEquals(0, beforeStart)
            assertEquals(1, ShadowStableDiffusionCppNativeBridge.interrupts)
            assertEquals(
                listOf(NativeGenerationStage.PREPARING, NativeGenerationStage.RUNNING),
                stages
            )
            assertEquals(listOf(LocalDiffusionStatus(2, 7)), progress)
            assertEquals(1, sent.batchCount)
            assertEquals(-1L, sent.seed)
            assertEquals(StableDiffusionCppBackend.VULKAN, sent.backend)
            assertEquals(StableDiffusionCppSampler.DPMPP2M, sent.sampler)
            val image = decode(bytes)
            try {
                assertEquals(Color.rgb(10, 20, 30), image.getPixel(0, 0))
            } finally {
                image.recycle()
            }
        }

    @Test
    fun `given SDXL status has a subscriber, interruption is requested, expected native cancellation and an idle status`() =
        runTest {
            // Given
            val progress = async(start = CoroutineStart.UNDISPATCHED) {
                generator.observeStatus().take(2).toList()
            }

            // When
            generator.interrupt()

            // Then
            assertEquals(1, ShadowStableDiffusionCppNativeBridge.interrupts)
            assertEquals(List(2) { LocalDiffusionStatus(0, 0) }, progress.await())
        }

    @Test
    fun `given ESRGAN receives a small real source PNG, the child adapter upscales, expected native RGB input and complete enlarged PNG`() =
        runTest {
            // Given
            val engine = EsrganInferenceEngine()
            val stages = mutableListOf<NativeGenerationStage>()
            val progress = mutableListOf<LocalDiffusionStatus>()
            val request = upscaleRequest()
            ShadowStableDiffusionCppNativeBridge.upscaledBytes = ByteArray(4 * 4 * 3) { index ->
                if (index % 3 == 2) 255.toByte() else 0
            }

            // When
            val bytes = engine.generate(request, { progress.add(it) }, { stages.add(it) })
            engine.interrupt()
            engine.close()

            // Then
            val sent = ShadowStableDiffusionCppNativeBridge.upscaleInputs.single()
            assertEquals(checkpoint, sent.modelPath)
            assertEquals(listOf<Byte>(-1, 0, 0), sent.pixels)
            assertEquals(1, sent.width)
            assertEquals(1, sent.height)
            assertEquals(
                listOf(
                    NativeGenerationStage.PREPARING,
                    NativeGenerationStage.RUNNING,
                    NativeGenerationStage.WRITING_RESULT
                ),
                stages,
            )
            assertEquals(listOf(LocalDiffusionStatus(1, 1)), progress)
            assertEquals(1, ShadowStableDiffusionCppNativeBridge.interrupts)
            val image = decode(bytes)
            try {
                assertEquals(4, image.width)
                assertEquals(4, image.height)
                assertEquals(Color.BLUE, image.getPixel(3, 3))
            } finally {
                image.recycle()
            }
        }

    @Test
    fun `given ESRGAN source or requested scale is invalid, the child adapter validates admission, expected no native upscale`() =
        runTest {
            // Given
            val valid = upscaleRequest()
            val requests = listOf(
                valid.copy(upscaleImage = null),
                valid.copy(
                    upscaleImage = Base64.encodeToString(
                        byteArrayOf(1, 2, 3),
                        Base64.NO_WRAP
                    )
                ),
                valid.copy(payload = valid.payload.copy(width = 3)),
            )
            val engine = EsrganInferenceEngine()

            // When
            val results =
                requests.map { request -> runCatching { engine.generate(request, {}, {}) } }
            engine.interrupt()

            // Then
            assertTrue(results.all { it.exceptionOrNull() is IllegalArgumentException })
            assertTrue(ShadowStableDiffusionCppNativeBridge.upscaleInputs.isEmpty())
            assertEquals(0, ShadowStableDiffusionCppNativeBridge.interrupts)
        }

    @Test
    fun `given native ESRGAN returns a wrong output shape, encoding is attempted, expected invalid output rejected before writing`() =
        runTest {
            // Given
            val request = upscaleRequest()
            val stages = mutableListOf<NativeGenerationStage>()
            ShadowStableDiffusionCppNativeBridge.upscaledShape = intArrayOf(3, 4, 3)

            // When
            val result = runCatching {
                EsrganInferenceEngine().generate(request, {}, { stages.add(it) })
            }

            // Then
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertEquals(
                listOf(NativeGenerationStage.PREPARING, NativeGenerationStage.RUNNING),
                stages
            )
        }

    /**
     * Creates a one-pixel PNG and records the normal x4 dimensions in the request.
     *
     * @author Dmitriy Moroz
     */
    private fun upscaleRequest(): NativeGenerationRequest {
        val image = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        val encoded = try {
            image.eraseColor(Color.RED)
            val buffer = ByteArrayOutputStream()
            check(image.compress(Bitmap.CompressFormat.PNG, 100, buffer))
            Base64.encodeToString(buffer.toByteArray(), Base64.NO_WRAP)
        } finally {
            image.recycle()
        }
        return NativeGenerationRequest(
            NativeGenerationEngine.UPSCALER, payload.copy(width = 4, height = 4), checkpoint,
            upscaleImage = encoded,
        )
    }

    /**
     * Opens returned PNG pixels for dimension and channel assertions.
     *
     * @param bytes Encoded image returned by the adapter.
     * @author Dmitriy Moroz
     */
    private fun decode(bytes: ByteArray): Bitmap =
        checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
}
