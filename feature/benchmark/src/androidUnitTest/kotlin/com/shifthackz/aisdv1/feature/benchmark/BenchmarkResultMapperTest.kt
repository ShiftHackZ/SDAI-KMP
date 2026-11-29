package com.shifthackz.aisdv1.feature.benchmark

import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkAccelerator
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkPlatform
import com.shifthackz.aisdv1.storage.db.persistent.entity.BenchmarkResultEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks storage compatibility of saved hardware measurements and runtime recommendations.
 *
 * @author Dmitriy Moroz
 */
class BenchmarkResultMapperTest {
    private val saved = BenchmarkResultEntity(
        id = 18,
        createdAt = 1_700_000_000_000,
        platform = "ANDROID",
        manufacturer = "Google",
        model = "Pixel 10 Pro",
        osVersion = "Android 16",
        cpuName = "Tensor",
        cpuCores = 8,
        gpuName = "Mali",
        totalRamMb = 12_288,
        availableRamMb = 8_192,
        totalVramMb = 0,
        availableVramMb = 0,
        accelerators = "BONSAI_VULKAN|NNAPI",
        cpuScore = 5_200,
        memoryScore = 4_200,
        acceleratorScore = 480,
        totalScore = 4_500,
        estimatedTimeSeconds = 300,
        recommendedWidth = 512,
        recommendedHeight = 512,
        recommendedSteps = 20,
        recommendedCfg = 7f,
        recommendedBatch = 1,
        recommendedProviders = ServerSource.LOCAL_MICROSOFT_ONNX.key,
        recommendedBackground = false,
        recommendedBackend = "cpu",
        notes = "Completed workload|Measured memory bandwidth",
    )

    @Test
    fun `given a saved Android benchmark, results are reopened, expected measured fields and current recommended estimate`() {
        // Given
        val row = saved

        // When
        val result = row.toDomain()
        val stored = result.toEntity()

        // Then
        assertEquals(row.id, result.id)
        assertEquals(row.createdAt, result.createdAt)
        assertEquals(row.totalScore, result.totalScore)
        assertEquals(row.memoryScore, result.memoryScore)
        assertEquals(
            listOf(BenchmarkAccelerator.BONSAI_VULKAN, BenchmarkAccelerator.NNAPI),
            result.deviceInfo.accelerators
        )
        assertEquals(row.notes.split("|"), result.notes)
        val estimates =
            result.providerRecommendations.filter { it.recommended }.map { it.estimatedTimeSeconds }
        assertTrue(estimates.isNotEmpty())
        assertEquals(estimates.min(), result.estimatedTimeSeconds)
        assertEquals(result, stored.toDomain())
    }

    @Test
    fun `given a benchmark row contains retired hardware labels, the row is decoded, expected unknown platform and known capabilities retained`() {
        // Given
        val row = saved.copy(
            platform = "RETIRED_PLATFORM",
            accelerators = "VULKAN||UNKNOWN_ACCELERATOR|NNAPI",
            totalVramMb = 512,
            availableVramMb = -1,
            notes = "Completed workload||",
        )

        // When
        val result = row.toDomain()
        val stored = result.toEntity()

        // Then
        assertEquals(BenchmarkPlatform.UNKNOWN, result.deviceInfo.platform)
        assertEquals(
            listOf(BenchmarkAccelerator.VULKAN, BenchmarkAccelerator.NNAPI),
            result.deviceInfo.accelerators
        )
        assertEquals(512L, result.deviceInfo.totalVramMb)
        assertNull(result.deviceInfo.availableVramMb)
        assertEquals(0L, stored.availableVramMb)
        assertEquals(row.estimatedTimeSeconds, result.estimatedTimeSeconds)
        assertEquals(listOf("Completed workload"), result.notes)
    }
}
