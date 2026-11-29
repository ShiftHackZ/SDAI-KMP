package com.shifthackz.aisdv1.domain.entity.benchmark

import com.shifthackz.aisdv1.domain.entity.SdxlBackend
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.policy.benchmark.BenchmarkRecommendationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies provider eligibility, safe generation settings and displayed estimates from benchmark results.
 *
 * @author Dmitriy Moroz
 */
class BenchmarkRecommendationPolicyTest {

    @Test
    fun `given benchmark recommendation policy, pixel 3a class device, expected conservative provider recommendations`() {
        // Given
        // pixel3a() provides a low-memory Android fixture with the explicit score inputs below.

        // When
        val recommendations = BenchmarkRecommendationPolicy.providerRecommendations(
            deviceInfo = pixel3a(),
            totalScore = 1_200,
            cpuScore = 1_000,
            memoryScore = 900,
            acceleratorScore = 1_100,
        )

        val onnx = recommendations.provider(ServerSource.LOCAL_MICROSOFT_ONNX)
        // Then
        assertTrue(onnx.recommended)
        assertEquals(256, onnx.width)
        assertEquals(256, onnx.height)
        assertEquals(8, onnx.samplingSteps)
        assertEquals(270, onnx.estimatedTimeSeconds)
        assertTrue(BenchmarkProviderIssue.ONNX_SLOW_LOW_MEMORY in onnx.issues)

        val mediaPipe = recommendations.provider(ServerSource.LOCAL_GOOGLE_MEDIA_PIPE)
        assertFalse(mediaPipe.recommended)
        assertTrue(BenchmarkProviderIssue.MEDIAPIPE_UNSTABLE_LOW_MEMORY in mediaPipe.issues)

        val sdxl = recommendations.provider(ServerSource.LOCAL_STABLE_DIFFUSION_CPP)
        assertFalse(sdxl.recommended)
        assertEquals(SdxlBackend.CPU, sdxl.sdxlBackend)
        assertTrue(BenchmarkProviderIssue.SDXL_TINY_EXPERIMENTAL_ONLY in sdxl.issues)

        // When
        val fallback = BenchmarkRecommendationPolicy.fallbackRecommendation(recommendations)
        // Then
        assertEquals(listOf(ServerSource.LOCAL_MICROSOFT_ONNX), fallback.providers)
        assertEquals(256, fallback.width)
        assertEquals(SdxlBackend.CPU, fallback.sdxlBackend)

    }

    @Test
    fun `given benchmark recommendation policy, strong android device with api-only acceleration, expected sdxl avoids hardware backend`() {
        // Given
        // strongAndroid() provides the Android device fixture with detected acceleration APIs and the
        // explicit score inputs below.

        // When
        val recommendations = BenchmarkRecommendationPolicy.providerRecommendations(
            deviceInfo = strongAndroid(),
            totalScore = 4_400,
            cpuScore = 3_400,
            memoryScore = 3_200,
            acceleratorScore = 1_100,
        )

        val sdxl = recommendations.provider(ServerSource.LOCAL_STABLE_DIFFUSION_CPP)
        // Then
        assertTrue(sdxl.recommended)
        assertEquals(SdxlBackend.CPU, sdxl.sdxlBackend)
        assertTrue(BenchmarkProviderIssue.SDXL_BACKEND_NOT_VALIDATED in sdxl.issues)

    }

    @Test
    fun `given benchmark recommendation policy, pixel 3a class device, expected acceleration APIs are not treated as supported backends`() {
        // Given
        // pixel3a() lists Vulkan, OpenCL and NNAPI as detected acceleration APIs.

        // When
        val capabilities = pixel3a().accelerationCapabilities()

        // Then
        assertEquals(
            BenchmarkAccelerationStatus.BACKEND_UNAVAILABLE,
            capabilities.status(BenchmarkAccelerator.VULKAN),
        )
        assertEquals(
            BenchmarkAccelerationStatus.BACKEND_UNAVAILABLE,
            capabilities.status(BenchmarkAccelerator.OPEN_CL),
        )
        assertEquals(
            BenchmarkAccelerationStatus.NOT_RECOMMENDED,
            capabilities.status(BenchmarkAccelerator.NNAPI),
        )
        assertEquals(
            BenchmarkAccelerationStatus.UNAVAILABLE,
            capabilities.status(BenchmarkAccelerator.BONSAI_VULKAN),
        )

    }

    @Test
    fun `given benchmark recommendation policy, pixel 3a class device with bonsai vulkan probe, expected bonsai compute is separate`() {
        // Given
        // pixel3a() supplies the baseline device and the copied accelerator list below adds the Bonsai
        // Vulkan probe.

        // When
        val capabilities = pixel3a()
            .copy(accelerators = pixel3a().accelerators + BenchmarkAccelerator.BONSAI_VULKAN)
            .accelerationCapabilities()

        // Then
        assertEquals(
            BenchmarkAccelerationStatus.BACKEND_UNAVAILABLE,
            capabilities.status(BenchmarkAccelerator.VULKAN),
        )
        assertEquals(
            BenchmarkAccelerationStatus.SUPPORTED,
            capabilities.status(BenchmarkAccelerator.BONSAI_VULKAN),
        )

    }

    @Test
    fun `given benchmark recommendation policy, high score ios device, expected core ml and bonsai recommendations`() {
        // Given
        // iphone() supplies the iOS fixture with Metal, Core ML and Neural Engine acceleration APIs.

        // When
        val recommendations = BenchmarkRecommendationPolicy.providerRecommendations(
            deviceInfo = iphone(),
            totalScore = 7_200,
            cpuScore = 5_800,
            memoryScore = 5_200,
            acceleratorScore = 3_600,
        )

        val coreMl = recommendations.provider(ServerSource.LOCAL_APPLE_CORE_ML)
        // Then
        assertTrue(coreMl.recommended)
        assertEquals(512, coreMl.width)
        assertEquals(512, coreMl.height)
        assertEquals(50, coreMl.samplingSteps)
        assertEquals(45, coreMl.estimatedTimeSeconds)
        assertTrue(coreMl.backgroundGeneration)

        val bonsai = recommendations.provider(ServerSource.LOCAL_APPLE_BONSAI)
        assertTrue(bonsai.recommended)
        assertEquals(512, bonsai.width)
        assertEquals(512, bonsai.height)
        assertEquals(20, bonsai.samplingSteps)
        assertEquals(17, bonsai.estimatedTimeSeconds)
        assertTrue(bonsai.backgroundGeneration)

    }

    @Test
    fun `given benchmark recommendation policy, iPhone 17 Pro fixture is scored, expected Core ML and Bonsai are recommended`() {
        // Given
        // iphone17Pro() supplies the iOS device fixture and the explicit score inputs below.

        // When
        val recommendations = BenchmarkRecommendationPolicy.providerRecommendations(
            deviceInfo = iphone17Pro(),
            totalScore = 3_428,
            cpuScore = 2_300,
            memoryScore = 2_100,
            acceleratorScore = 3_580,
        )

        val coreMl = recommendations.provider(ServerSource.LOCAL_APPLE_CORE_ML)
        // Then
        assertTrue(coreMl.recommended)
        assertEquals(512, coreMl.width)
        assertEquals(512, coreMl.height)
        assertEquals(50, coreMl.samplingSteps)
        assertEquals(45, coreMl.estimatedTimeSeconds)
        assertTrue(coreMl.backgroundGeneration)

        val bonsai = recommendations.provider(ServerSource.LOCAL_APPLE_BONSAI)
        assertTrue(bonsai.recommended)
        assertEquals(512, bonsai.width)
        assertEquals(512, bonsai.height)
        assertEquals(20, bonsai.samplingSteps)
        assertEquals(17, bonsai.estimatedTimeSeconds)
        assertTrue(bonsai.backgroundGeneration)

    }

    @Test
    fun `given benchmark recommendation policy, ios device without metal, expected bonsai is not recommended`() {
        // Given
        // iphone() supplies the iOS fixture and the copied accelerator list below retains Core ML without
        // Metal.

        // When
        val recommendations = BenchmarkRecommendationPolicy.providerRecommendations(
            deviceInfo = iphone().copy(accelerators = listOf(BenchmarkAccelerator.CORE_ML)),
            totalScore = 7_200,
            cpuScore = 5_800,
            memoryScore = 5_200,
            acceleratorScore = 3_600,
        )

        val bonsai = recommendations.provider(ServerSource.LOCAL_APPLE_BONSAI)
        // Then
        assertFalse(bonsai.recommended)
        assertTrue(BenchmarkProviderIssue.ACCELERATOR_API_NOT_AVAILABLE in bonsai.issues)

    }

    @Test
    fun `given an unknown benchmark platform, provider recommendation is requested, expected safe defaults without a local provider`() {
        // Given
        val device = strongAndroid().copy(platform = BenchmarkPlatform.UNKNOWN)

        // When
        val providers = recommendationsFor(device, totalScore = 5_200)
        val fallback = BenchmarkRecommendationPolicy.fallbackRecommendation(providers)

        // Then
        assertTrue(providers.isEmpty())
        assertEquals(emptyList<ServerSource>(), fallback.providers)
        assertEquals(256, fallback.width)
        assertEquals(256, fallback.height)
        assertEquals(8, fallback.samplingSteps)
        assertEquals(6f, fallback.cfgScale)
        assertEquals(1, fallback.batchCount)
        assertFalse(fallback.backgroundGeneration)
        assertEquals(SdxlBackend.CPU, fallback.sdxlBackend)
    }

    @Test
    fun `given the primary recommended profile contains zero dimensions and steps, fallback is requested, expected invalid fields replaced independently`() {
        // Given
        val primary = recommendationsFor(strongAndroid(), totalScore = 4_400)
            .first().copy(width = 0, height = 384, samplingSteps = 0, cfgScale = 0f, batchCount = 0)

        // When
        val fallback = BenchmarkRecommendationPolicy.fallbackRecommendation(listOf(primary))

        // Then
        assertEquals(listOf(primary.provider), fallback.providers)
        assertEquals(256, fallback.width)
        assertEquals(384, fallback.height)
        assertEquals(8, fallback.samplingSteps)
        assertEquals(6f, fallback.cfgScale)
        assertEquals(1, fallback.batchCount)
    }

    @Test
    fun `given Android hardware has sufficient memory but a low score, the model profile is chosen, expected small ONNX settings with a score warning`() {
        // Given
        val device = strongAndroid()

        // When
        val result = recommendationsFor(device, totalScore = 1_200)
        val onnx = result.provider(ServerSource.LOCAL_MICROSOFT_ONNX)

        // Then
        assertEquals(256, onnx.width)
        assertEquals(8, onnx.samplingSteps)
        assertEquals(listOf(BenchmarkProviderIssue.LOW_SCORE), onnx.issues)
        assertFalse(result.provider(ServerSource.LOCAL_STABLE_DIFFUSION_CPP).recommended)
    }

    @Test
    fun `given Android scores below the MediaPipe and SDXL thresholds, benchmark completes, expected intermediate ONNX and low score warnings`() {
        // Given
        val device = strongAndroid()

        // When
        val result = recommendationsFor(device, totalScore = 2_100)
        val onnx = result.provider(ServerSource.LOCAL_MICROSOFT_ONNX)
        val mediaPipe = result.provider(ServerSource.LOCAL_GOOGLE_MEDIA_PIPE)
        val sdxl = result.provider(ServerSource.LOCAL_STABLE_DIFFUSION_CPP)

        // Then
        assertEquals(384, onnx.width)
        assertEquals(12, onnx.samplingSteps)
        assertEquals(47, onnx.estimatedTimeSeconds)
        assertFalse(mediaPipe.recommended)
        assertEquals(listOf(BenchmarkProviderIssue.LOW_SCORE), mediaPipe.issues)
        assertFalse(sdxl.recommended)
        assertEquals(listOf(BenchmarkProviderIssue.LOW_SCORE), sdxl.issues)
    }

    @Test
    fun `given an Android device can run local models at a moderate score, profiles are chosen, expected foreground generation with reduced MediaPipe and SDXL sizes`() {
        // Given
        val device = strongAndroid().copy(totalRamMb = 8_192L)

        // When
        val result = recommendationsFor(device, totalScore = 2_900)
        val mediaPipe = result.provider(ServerSource.LOCAL_GOOGLE_MEDIA_PIPE)
        val sdxl = result.provider(ServerSource.LOCAL_STABLE_DIFFUSION_CPP)

        // Then
        assertTrue(mediaPipe.recommended)
        assertEquals(384, mediaPipe.width)
        assertEquals(14, mediaPipe.samplingSteps)
        assertFalse(mediaPipe.backgroundGeneration)
        assertTrue(sdxl.recommended)
        assertEquals(256, sdxl.width)
        assertEquals(10, sdxl.samplingSteps)
        assertFalse(sdxl.backgroundGeneration)
        assertEquals(SdxlBackend.CPU, sdxl.sdxlBackend)
    }

    @Test
    fun `given a high scoring Android device without NNAPI, its profiles are chosen, expected larger SDXL profile and unavailable MediaPipe`() {
        // Given
        val device = strongAndroid().copy(accelerators = listOf(BenchmarkAccelerator.OPEN_CL))

        // When
        val result = recommendationsFor(device, totalScore = 5_400)
        val mediaPipe = result.provider(ServerSource.LOCAL_GOOGLE_MEDIA_PIPE)
        val sdxl = result.provider(ServerSource.LOCAL_STABLE_DIFFUSION_CPP)

        // Then
        assertFalse(mediaPipe.recommended)
        assertEquals(listOf(BenchmarkProviderIssue.ACCELERATOR_API_NOT_AVAILABLE), mediaPipe.issues)
        assertEquals(512, sdxl.width)
        assertEquals(18, sdxl.samplingSteps)
        assertTrue(sdxl.backgroundGeneration)
        assertEquals(SdxlBackend.CPU, sdxl.sdxlBackend)
    }

    @Test
    fun `given a midrange iOS device supports Core ML and Metal, profiles are chosen, expected distinct step counts with background support`() {
        // Given
        val device = iphone().copy(model = "iPhone 14", totalRamMb = 6_144L)

        // When
        val result = recommendationsFor(device, totalScore = 4_300)
        val coreMl = result.provider(ServerSource.LOCAL_APPLE_CORE_ML)
        val bonsai = result.provider(ServerSource.LOCAL_APPLE_BONSAI)

        // Then
        assertEquals(512, coreMl.width)
        assertEquals(30, coreMl.samplingSteps)
        assertEquals(39, coreMl.estimatedTimeSeconds)
        assertTrue(coreMl.backgroundGeneration)
        assertEquals(512, bonsai.width)
        assertEquals(16, bonsai.samplingSteps)
        assertEquals(17, bonsai.estimatedTimeSeconds)
        assertTrue(bonsai.backgroundGeneration)
    }

    @Test
    fun `given a low memory iOS device has Metal without Core ML, profiles are chosen, expected small foreground Bonsai and unavailable Core ML`() {
        // Given
        val device = iphone().copy(
            model = "iPhone 12 mini",
            totalRamMb = 3_850L,
            accelerators = listOf(BenchmarkAccelerator.METAL),
        )

        // When
        val result = recommendationsFor(device, totalScore = 2_800)
        val coreMl = result.provider(ServerSource.LOCAL_APPLE_CORE_ML)
        val bonsai = result.provider(ServerSource.LOCAL_APPLE_BONSAI)

        // Then
        assertFalse(coreMl.recommended)
        assertEquals(listOf(BenchmarkProviderIssue.ACCELERATOR_API_NOT_AVAILABLE), coreMl.issues)
        assertTrue(bonsai.recommended)
        assertEquals(384, bonsai.width)
        assertEquals(8, bonsai.samplingSteps)
        assertEquals(9, bonsai.estimatedTimeSeconds)
        assertFalse(bonsai.backgroundGeneration)
    }

    @Test
    fun `given a four gigabyte iOS device has both runtime APIs, profiles are chosen, expected medium step budgets without background generation`() {
        // Given
        val device = iphone().copy(model = "iPhone 12", totalRamMb = 4_096L)

        // When
        val result = recommendationsFor(device, totalScore = 3_500)
        val coreMl = result.provider(ServerSource.LOCAL_APPLE_CORE_ML)
        val bonsai = result.provider(ServerSource.LOCAL_APPLE_BONSAI)

        // Then
        assertEquals(384, coreMl.width)
        assertEquals(20, coreMl.samplingSteps)
        assertFalse(coreMl.backgroundGeneration)
        assertEquals(384, bonsai.width)
        assertEquals(12, bonsai.samplingSteps)
        assertFalse(bonsai.backgroundGeneration)
    }

    @Test
    fun `given iOS reports host sized memory and Android reports too little memory, policy reads installed RAM, expected platform bounds applied`() {
        // Given
        val ios = iphone().copy(totalRamMb = 32_768L)
        val android = strongAndroid().copy(totalRamMb = 0, availableRamMb = 256L)

        // When
        val iosRam = BenchmarkRecommendationPolicy.effectiveRamMb(ios)
        val androidRam = BenchmarkRecommendationPolicy.effectiveRamMb(android)

        // Then
        assertEquals(8_192L, iosRam)
        assertEquals(512L, androidRam)
    }

    @Test
    fun `given only the GPU name identifies a Pixel 3a class device, the benchmark chooses settings, expected the conservative ONNX profile`() {
        // Given
        val device = strongAndroid().copy(model = "Unknown model", gpuName = "Qualcomm Adreno 615")

        // When
        val result = recommendationsFor(device, totalScore = 4_400)
        val onnx = result.provider(ServerSource.LOCAL_MICROSOFT_ONNX)

        // Then
        assertEquals(256, onnx.width)
        assertEquals(8, onnx.samplingSteps)
        assertEquals(listOf(BenchmarkProviderIssue.ONNX_SLOW_LOW_MEMORY), onnx.issues)
    }

    @Test
    fun `given tiny and oversized generation requests, the benchmark estimates duration, expected bounded seconds for both`() {
        // Given
        val device = strongAndroid()

        // When
        val tiny = BenchmarkRecommendationPolicy.estimateGenerationSeconds(
            ServerSource.LOCAL_MICROSOFT_ONNX, 64, 64, 1, 10_000, device
        )
        val oversized = BenchmarkRecommendationPolicy.estimateGenerationSeconds(
            ServerSource.LOCAL_STABLE_DIFFUSION_CPP, 2_048, 2_048, 100, 300, device
        )

        // Then
        assertEquals(8, tiny)
        assertEquals(900, oversized)
    }

    /**
     * Keeps component scores fixed while a scenario varies the device or total benchmark score.
     *
     * @param device Captured hardware capabilities and memory.
     * @param totalScore Combined benchmark workload score.
     * @author Dmitriy Moroz
     */
    private fun recommendationsFor(device: BenchmarkDeviceInfo, totalScore: Int) =
        BenchmarkRecommendationPolicy.providerRecommendations(
            deviceInfo = device,
            totalScore = totalScore,
            cpuScore = 2_000,
            memoryScore = 1_800,
            acceleratorScore = 1_100,
        )

    private fun List<BenchmarkProviderRecommendation>.provider(
        source: ServerSource,
    ): BenchmarkProviderRecommendation =
        first { it.provider == source }

    private fun List<BenchmarkAccelerationCapability>.status(
        accelerator: BenchmarkAccelerator,
    ): BenchmarkAccelerationStatus =
        first { it.accelerator == accelerator }.status

    private fun pixel3a() = BenchmarkDeviceInfo(
        platform = BenchmarkPlatform.ANDROID,
        manufacturer = "Google",
        model = "Pixel 3a XL",
        osVersion = "Android 12",
        cpuName = "Qualcomm Technologies, Inc SDM670",
        cpuCores = 8,
        gpuName = "sargo / Adreno 615",
        totalRamMb = 3_580,
        availableRamMb = 1_100,
        totalVramMb = null,
        availableVramMb = null,
        accelerators = listOf(
            BenchmarkAccelerator.VULKAN,
            BenchmarkAccelerator.OPEN_CL,
            BenchmarkAccelerator.NNAPI,
        ),
    )

    private fun strongAndroid() = BenchmarkDeviceInfo(
        platform = BenchmarkPlatform.ANDROID,
        manufacturer = "Google",
        model = "Pixel 10 Pro",
        osVersion = "Android 16",
        cpuName = "Tensor G6",
        cpuCores = 10,
        gpuName = "Mali-GPU",
        totalRamMb = 12_288,
        availableRamMb = 8_000,
        totalVramMb = null,
        availableVramMb = null,
        accelerators = listOf(
            BenchmarkAccelerator.VULKAN,
            BenchmarkAccelerator.OPEN_CL,
            BenchmarkAccelerator.NNAPI,
        ),
    )

    private fun iphone() = BenchmarkDeviceInfo(
        platform = BenchmarkPlatform.IOS,
        manufacturer = "Apple",
        model = "iPhone 17 Pro",
        osVersion = "iOS 20",
        cpuName = "Apple Silicon",
        cpuCores = 8,
        gpuName = "Apple GPU",
        totalRamMb = 8_192,
        availableRamMb = 6_000,
        totalVramMb = null,
        availableVramMb = null,
        accelerators = listOf(
            BenchmarkAccelerator.METAL,
            BenchmarkAccelerator.CORE_ML,
            BenchmarkAccelerator.NEURAL_ENGINE,
        ),
    )

    private fun iphone17Pro() = BenchmarkDeviceInfo(
        platform = BenchmarkPlatform.IOS,
        manufacturer = "Apple",
        model = "iPhone 17 Pro",
        osVersion = "iOS 20",
        cpuName = "Apple A19 Pro",
        cpuCores = 8,
        gpuName = "Apple A19 Pro GPU",
        totalRamMb = 11_721,
        availableRamMb = 8_000,
        totalVramMb = null,
        availableVramMb = null,
        accelerators = listOf(
            BenchmarkAccelerator.METAL,
            BenchmarkAccelerator.CORE_ML,
            BenchmarkAccelerator.NEURAL_ENGINE,
        ),
    )
}
