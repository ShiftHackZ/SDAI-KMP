package com.shifthackz.aisdv1.feature.sdxl

import com.shifthackz.aisdv1.feature.sdxl.runtime.StableDiffusionCppBackend
import com.shifthackz.aisdv1.feature.sdxl.runtime.StableDiffusionCppRequest
import com.shifthackz.aisdv1.feature.sdxl.runtime.StableDiffusionCppSampler
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/**
 * Supplies native response fixtures at the JNI boundary so Android adapters can be tested on the JVM.
 *
 * @author Dmitriy Moroz
 */
@Implements(StableDiffusionCppNativeBridge::class)
internal class ShadowStableDiffusionCppNativeBridge {
    @Implementation
    fun ensureLoaded() = Unit

    @Implementation
    fun generate(
        modelPath: String,
        prompt: String,
        negativePrompt: String,
        width: Int,
        height: Int,
        samplingSteps: Int,
        cfgScale: Float,
        seed: Long,
        batchCount: Int,
        backend: Int,
        sampler: Int,
        shape: IntArray,
        callback: StableDiffusionCppNativeBridge.ProgressCallback,
    ): ByteArray {
        generations += StableDiffusionCppRequest(
            modelPath = modelPath,
            prompt = prompt,
            negativePrompt = negativePrompt,
            width = width,
            height = height,
            samplingSteps = samplingSteps,
            cfgScale = cfgScale,
            seed = seed,
            batchCount = batchCount,
            backend = StableDiffusionCppBackend.entries[backend],
            sampler = StableDiffusionCppSampler.entries[sampler],
        )
        callback.onProgress(2, 7)
        generatedShape.copyInto(shape)
        return generatedBytes
    }

    @Implementation
    fun upscale(
        modelPath: String,
        pixels: ByteArray,
        width: Int,
        height: Int,
        shape: IntArray
    ): ByteArray {
        upscaleInputs += UpscaleInput(modelPath, pixels.toList(), width, height)
        upscaledShape.copyInto(shape)
        return upscaledBytes
    }

    @Implementation
    fun interrupt() {
        interrupts++
    }

    companion object {
        val generations = mutableListOf<StableDiffusionCppRequest>()
        val upscaleInputs = mutableListOf<UpscaleInput>()
        var generatedShape = intArrayOf(1, 1, 3)
        var generatedBytes = byteArrayOf(10, 20, 30)
        var upscaledShape = intArrayOf(4, 4, 3)
        var upscaledBytes = ByteArray(4 * 4 * 3)
        var interrupts = 0

        /**
         * Restores independent defaults before each Android adapter scenario.
         *
         * @author Dmitriy Moroz
         */
        fun reset() {
            generations.clear()
            upscaleInputs.clear()
            generatedShape = intArrayOf(1, 1, 3)
            generatedBytes = byteArrayOf(10, 20, 30)
            upscaledShape = intArrayOf(4, 4, 3)
            upscaledBytes = ByteArray(4 * 4 * 3)
            interrupts = 0
        }
    }

    /**
     * Records the checkpoint and packed RGB data received by the native upscaler.
     *
     * @param modelPath Captured upscaler checkpoint path.
     * @param pixels Packed RGB bytes in row-major order.
     * @param width Source image width.
     * @param height Source image height.
     * @author Dmitriy Moroz
     */
    data class UpscaleInput(
        val modelPath: String,
        val pixels: List<Byte>,
        val width: Int,
        val height: Int
    )
}
