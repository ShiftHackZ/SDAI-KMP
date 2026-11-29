package com.shifthackz.aisdv1.feature.onnx.ai.scheduler

import com.shifthackz.aisdv1.feature.onnx.LocalDiffusionContract.BETA_SCHEDULER_LINEAR
import com.shifthackz.aisdv1.feature.onnx.LocalDiffusionContract.BETA_SCHEDULER_SQUARED_v2
import com.shifthackz.aisdv1.feature.onnx.entity.LocalDiffusionConfig
import kotlin.math.pow
import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks inference timestep spacing and noise initialization independently of native tensor operations.
 *
 * @author Dmitriy Moroz
 */
class EulerAncestralScheduleTest {
    @Test
    fun `given the default Euler schedule, inference step count is changed, expected descending endpoints and replacement steps`() {
        // Given
        val scheduler = scheduler()

        // When
        val fourSteps = scheduler.setTimeSteps(4)
        val threeSteps = scheduler.setTimeSteps(3)

        // Then
        assertArrayEquals(intArrayOf(999, 666, 333, 0), fourSteps)
        assertArrayEquals(intArrayOf(999, 499, 0), threeSteps)
        assertTrue(scheduler.initNoiseSigma.isFinite())
    }

    @Test
    fun `given Euler schedule with trained betas, noise is initialized, expected sigma from the trained cumulative alpha`() {
        // Given
        val beta = 0.001f
        val config = LocalDiffusionConfig(betaStart = 0.2f, trainedBetas = List(1000) { beta })
        val expectedSigma = sqrt((1f - beta).toDouble().pow(-1000) - 1)

        // When
        val scheduler = scheduler(config)

        // Then
        assertEquals(expectedSigma, scheduler.initNoiseSigma, 0.0001)
    }

    @Test
    fun `given Euler noise schedules, beta spacing varies, expected different initial sigma for scaled linear linear and cosine`() {
        // Given
        val default = LocalDiffusionConfig()

        // When
        val scaled = scheduler(default).initNoiseSigma
        val linear = scheduler(default.copy(betaSchedule = BETA_SCHEDULER_LINEAR)).initNoiseSigma
        val cosine =
            scheduler(default.copy(betaSchedule = BETA_SCHEDULER_SQUARED_v2)).initNoiseSigma

        // Then
        assertTrue(scaled in 14.0..15.0)
        assertTrue(linear > scaled)
        assertTrue(cosine.isFinite() && cosine > linear)
    }

    private fun scheduler(config: LocalDiffusionConfig = LocalDiffusionConfig()) =
        EulerAncestralDiscreteLocalDiffusionScheduler(
            ortEnvironmentProvider = { error("Schedule initialization must not request a native tensor") },
            config = config,
        )
}
