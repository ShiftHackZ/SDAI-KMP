package com.shifthackz.aisdv1.feature.onnx.ai.scheduler

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import com.shifthackz.aisdv1.feature.onnx.LocalDiffusionContract.PREDICTION_EPSILON
import com.shifthackz.aisdv1.feature.onnx.entity.Array3D
import com.shifthackz.aisdv1.feature.onnx.entity.LocalDiffusionConfig
import com.shifthackz.aisdv1.feature.onnx.entity.LocalDiffusionTensor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * Verifies scheduler math and tensor ownership using the matching host ONNX Runtime.
 *
 * @author Dmitriy Moroz
 */
class EulerAncestralTensorTest {
    private val environment = OrtEnvironment.getEnvironment()
    private val config = LocalDiffusionConfig(predictionType = PREDICTION_EPSILON)
    private val shape = longArrayOf(1, 1, 1, 3)

    @Test
    fun `given a latent sample is prepared for the first Euler step, model input is scaled, expected normalized values and original tensor retained`() {
        // Given
        val scheduler = EulerAncestralDiscreteLocalDiffusionScheduler({ environment }, config)
        scheduler.setTimeSteps(2)
        val values = floatArrayOf(1.25f, -2f, 0.5f)
        val divisor = sqrt(1 + scheduler.initNoiseSigma * scheduler.initNoiseSigma)

        // When
        sample(values).use { original ->
            scheduler.scaleModelInput(original, stepIndex = 0).use { scaled ->
                // Then
                assertArrayEquals(shape, scaled.shape)
                assertArrayEquals(
                    FloatArray(values.size) { (values[it] / divisor).toFloat() },
                    scaled.tensor.values(),
                    0.00001f
                )
                assertArrayEquals(values, original.tensor.values(), 0f)
                assertFalse(original.tensor.isClosed)
            }
        }
    }

    @Test
    fun `given an epsilon prediction at the final Euler step, the scheduler advances the latent, expected deterministic denoising with matching shape`() {
        // Given
        val scheduler = EulerAncestralDiscreteLocalDiffusionScheduler({ environment }, config)
        val steps = scheduler.setTimeSteps(2)
        val values = floatArrayOf(1f, -2f, 0.5f)
        val epsilon = floatArrayOf(0.5f, -0.25f, 1f)
        val sigma = sqrt(config.betaStart / (1f - config.betaStart))
        val expected = FloatArray(values.size) { values[it] - epsilon[it] * sigma }

        // When
        sample(values).use { input ->
            sample(epsilon).use { prediction ->
                scheduler.step(prediction, stepIndex = steps.lastIndex, sample = input)
                    .use { output ->
                        // Then
                        assertArrayEquals(shape, output.shape)
                        assertArrayEquals(expected, output.tensor.values(), 0.00001f)
                        assertArrayEquals(values, input.tensor.values(), 0f)
                        assertArrayEquals(epsilon, prediction.tensor.values(), 0f)
                    }
            }
        }
    }

    @Test
    fun `given an owned diffusion tensor wraps a native value, the owner closes it twice, expected one closed tensor and no second native disposal`() {
        // Given
        val original = sample(floatArrayOf(1f, 2f, 3f))

        // When
        original.close()
        original.close()

        // Then
        assertTrue(original.tensor.isClosed)
    }

    @Test
    fun `given a tensor snapshot shares its native value and backing array, wrapper identity is compared, expected dimension contents checked`() {
        // Given
        sample(floatArrayOf(1f, 2f, 3f)).use { original ->
            val sameShape = original.copy(shape = shape.copyOf())
            val unrelatedShape = original.copy(shape = longArrayOf(1, 1, 3, 1))
            val noShape = original.copy(shape = null)

            // When
            val equivalent = original == sameShape
            val different = original == unrelatedShape

            // Then
            assertTrue(equivalent)
            assertEquals(original.hashCode(), sameShape.hashCode())
            assertFalse(different)
            assertFalse(original.equals(noShape))
            assertFalse(noShape.equals(original))
        }
    }

    /**
     * Owns a native rank-four latent or model prediction together with its scheduler backing array.
     *
     * @param values One row of latent coordinates.
     *
     * @author Dmitriy Moroz
     */
    private fun sample(values: FloatArray): LocalDiffusionTensor<Array3D<FloatArray>> {
        val backing = arrayOf(arrayOf(arrayOf(values.copyOf())))
        return LocalDiffusionTensor(OnnxTensor.createTensor(environment, backing), backing, shape)
    }

    /**
     * Copies the normalized floating-point values before the native tensor is closed.
     *
     * @author Dmitriy Moroz
     */
    private fun OnnxTensor.values(): FloatArray =
        floatBuffer.let { buffer -> FloatArray(buffer.remaining()).also(buffer::get) }
}
