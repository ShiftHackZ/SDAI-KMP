package com.shifthackz.aisdv1.feature.benchmark

import com.shifthackz.aisdv1.core.common.time.TimeProvider
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkAccelerator
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkDeviceInfo
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exercises the production workload and recommendation scoring with a fixed elapsed time.
 *
 * @author Dmitriy Moroz
 */
class BenchmarkScoreEngineTest {
    private val device = BenchmarkDeviceInfo(
        platform = BenchmarkPlatform.ANDROID,
        manufacturer = "Google",
        model = "Pixel 10 Pro",
        osVersion = "Android 16",
        cpuName = "Tensor",
        cpuCores = 8,
        gpuName = "Mali",
        totalRamMb = 12_288,
        availableRamMb = 8_192,
        totalVramMb = null,
        availableVramMb = null,
        accelerators = emptyList(),
    )

    @Test
    fun `given benchmark scoring, Android advertises Bonsai Vulkan and raw acceleration APIs, expected credit only for Bonsai`() {
        // Given
        val acceleratedDevice = device.copy(
            accelerators = listOf(
                BenchmarkAccelerator.VULKAN,
                BenchmarkAccelerator.BONSAI_VULKAN,
                BenchmarkAccelerator.OPEN_CL,
                BenchmarkAccelerator.NNAPI,
            ),
            acceleratorDiagnostics = listOf("Vulkan runtime probe succeeded"),
        )

        // When
        val baseline = engine().score(device)
        val result = engine().score(acceleratedDevice)

        // Then
        assertEquals(acceleratedDevice, result.deviceInfo)
        assertEquals(1_700_000_000_000L, result.createdAt)
        assertEquals(baseline.cpuScore, result.cpuScore)
        assertEquals(baseline.memoryScore, result.memoryScore)
        assertEquals(480, result.acceleratorScore)
        assertTrue(result.totalScore > baseline.totalScore)
        assertTrue(result.notes.contains("Vulkan runtime probe succeeded"))
        assertTrue(result.notes.any { it.contains("not validated") })
    }

    @Test
    fun `given benchmark scoring, a memory constrained Pixel 3a is measured, expected conservative ONNX settings`() {
        // Given
        val pixel = device.copy(model = "Pixel 3a", totalRamMb = 3_580, availableRamMb = 1_100)
        val otherAndroid = pixel.copy(model = "Generic Android")

        // When
        val result = engine().score(pixel)
        val baseline = engine().score(otherAndroid)

        // Then
        val onnx =
            result.providerRecommendations.single { it.provider == ServerSource.LOCAL_MICROSOFT_ONNX }
        assertTrue(result.totalScore < baseline.totalScore)
        assertTrue(onnx.recommended)
        assertEquals(256, onnx.width)
        assertEquals(256, onnx.height)
        assertEquals(8, onnx.samplingSteps)
        assertFalse(result.recommendation.backgroundGeneration)
    }

    @Test
    fun `given benchmark scoring, an iPhone has Metal and Core ML, expected iOS recommendations and fastest supported estimate`() {
        // Given
        val iphone = device.copy(
            platform = BenchmarkPlatform.IOS,
            manufacturer = "Apple",
            model = "iPhone 17 Pro",
            osVersion = "iOS 26",
            cpuName = "Apple Silicon",
            gpuName = "Apple GPU",
            accelerators = listOf(
                BenchmarkAccelerator.METAL,
                BenchmarkAccelerator.CORE_ML,
                BenchmarkAccelerator.NEURAL_ENGINE,
            ),
        )

        // When
        val result = engine().score(iphone)

        // Then
        val supported = result.providerRecommendations.filter { it.recommended }
        assertEquals(3_580, result.acceleratorScore)
        assertTrue(supported.any { it.provider == ServerSource.LOCAL_APPLE_CORE_ML })
        assertEquals(supported.minOf { it.estimatedTimeSeconds }, result.estimatedTimeSeconds)
    }

    @Test
    fun `given benchmark scoring, hardware support is unknown, expected a positive fallback estimate`() {
        // Given
        val unknown = device.copy(
            platform = BenchmarkPlatform.UNKNOWN,
            cpuCores = 0,
            totalRamMb = 0,
            availableRamMb = 0,
            totalVramMb = 512,
        )

        // When
        val result = engine().score(unknown)

        // Then
        assertEquals(250, result.acceleratorScore)
        assertTrue(result.totalScore in 150..12_000)
        assertTrue(result.estimatedTimeSeconds > 0)
        assertTrue(result.providerRecommendations.none { it.recommended })
        assertTrue(result.notes.any { it.contains("No supported local hardware") })
        assertFalse(result.notes.any { it.startsWith("VRAM") })
    }

    private fun engine() = BenchmarkScoreEngine(
        object : TimeProvider {
            private var elapsedNanos = 0L
            override fun nanoTime(): Long = elapsedNanos.also { elapsedNanos += 1_000_000_000L }
            override fun currentTimeMillis(): Long = 1_700_000_000_000L
        },
    )
}
