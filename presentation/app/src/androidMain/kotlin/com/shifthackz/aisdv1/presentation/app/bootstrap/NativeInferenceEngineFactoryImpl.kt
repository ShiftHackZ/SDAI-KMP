package com.shifthackz.aisdv1.presentation.app.bootstrap

import android.content.Context
import com.shifthackz.aisdv1.domain.entity.NativeGenerationEngine
import com.shifthackz.aisdv1.domain.entity.NativeGenerationRequest
import com.shifthackz.aisdv1.domain.feature.diffusion.NativeInferenceEngine
import com.shifthackz.aisdv1.feature.bonsai.di.bonsaiInferenceModule
import com.shifthackz.aisdv1.feature.mediapipe.di.mediaPipeInferenceModule
import com.shifthackz.aisdv1.feature.mnn.di.mnnModule
import com.shifthackz.aisdv1.feature.onnx.di.onnxInferenceModule
import com.shifthackz.aisdv1.feature.sdxl.di.sdxlInferenceModule
import org.koin.core.module.Module
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/**
 * The only place that resolves per-job feature dependencies; never installed in the host graph.
 *
 * @param context Child application context used by isolated runtime adapters.
 * @param isDiagnosticsEnabled Enables bounded runtime diagnostics in engines that support them.
 *
 * @author Dmitriy Moroz
 */
internal class NativeInferenceEngineFactoryImpl(
    private val context: Context,
    private val isDiagnosticsEnabled: Boolean
) : NativeInferenceEngineFactory {

    /**
     * Creates a child-only runtime and its independent dependency graph.
     * The caller owns the returned engine and must close it after native execution returns.
     *
     * @param request Immutable job inputs.
     *
     * @author Dmitriy Moroz
     */
    override fun create(request: NativeGenerationRequest): NativeInferenceEngine {
        val graph = koinApplication { modules(modulesFor(request)) }
        return try {
            val engine = graph.koin.get<NativeInferenceEngine> { parametersOf(request.engine) }
            OwnedNativeInferenceEngine(engine, graph)
        } catch (failure: Throwable) {
            graph.close(); throw failure
        }
    }

    /**
     * Selects the child context and the one runtime module that owns the submitted job.
     *
     * @param request Captured engine selection and model path.
     * @author Dmitriy Moroz
     */
    internal fun modulesFor(request: NativeGenerationRequest): List<Module> = listOf(
        module { single<Context> { context } },
        when (request.engine) {
            NativeGenerationEngine.MNN -> mnnModule
            NativeGenerationEngine.ONNX -> onnxInferenceModule(request, isDiagnosticsEnabled)
            NativeGenerationEngine.MEDIA_PIPE -> mediaPipeInferenceModule(context)
            NativeGenerationEngine.SDCPP -> sdxlInferenceModule()
            NativeGenerationEngine.UPSCALER -> if (request.modelPath.endsWith(".mnn")) mnnModule
            else sdxlInferenceModule(isUpscaler = true)

            NativeGenerationEngine.BONSAI -> bonsaiInferenceModule()
        }
    )
}
