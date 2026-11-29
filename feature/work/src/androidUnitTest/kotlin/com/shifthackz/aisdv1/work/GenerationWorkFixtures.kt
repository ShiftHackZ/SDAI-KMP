package com.shifthackz.aisdv1.work

import com.shifthackz.aisdv1.domain.entity.ImageToImagePayload
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.TextToImagePayload

/**
 * Captured text-to-image request used by scheduling and worker snapshot tests.
 *
 * @author Dmitriy Moroz
 */
internal val textWorkPayload = TextToImagePayload(
    prompt = "Mountain sunrise",
    negativePrompt = "blur",
    samplingSteps = 20,
    cfgScale = 7f,
    width = 512,
    height = 768,
    restoreFaces = false,
    seed = "42",
    subSeed = "",
    subSeedStrength = 0f,
    sampler = "Euler",
    nsfw = false,
    batchCount = 1,
    style = null,
    quality = null,
    openAiModel = null,
    stabilityAiClipGuidance = null,
    stabilityAiStylePreset = null,
    sourceSnapshot = ServerSource.AUTOMATIC1111,
    providerSelectionRevision = 7L,
)

/**
 * Captured image-to-image request with a distinct inpainting mask and provider revision.
 *
 * @author Dmitriy Moroz
 */
internal val imageWorkPayload = ImageToImagePayload(
    sourceSnapshot = ServerSource.AUTOMATIC1111,
    providerSelectionRevision = 8L,
    base64Image = "c291cmNl",
    base64MaskImage = "bWFzaw==",
    denoisingStrength = 0.55f,
    prompt = "Forest at dusk",
    negativePrompt = "blur",
    samplingSteps = 24,
    cfgScale = 6.5f,
    width = 640,
    height = 512,
    restoreFaces = true,
    seed = "42",
    subSeed = "93",
    subSeedStrength = 0.2f,
    sampler = "Euler",
    nsfw = false,
    batchCount = 2,
    inPaintingMaskInvert = 1,
    inPaintFullResPadding = 32,
    inPaintingFill = 2,
    inPaintFullRes = true,
    maskBlur = 8,
    stabilityAiClipGuidance = null,
    stabilityAiStylePreset = null,
)
