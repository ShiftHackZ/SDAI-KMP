package com.shifthackz.aisdv1.presentation.benchmark

import androidx.lifecycle.viewModelScope
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.mvi.diagnostics.UiDiagnostics
import com.shifthackz.aisdv1.core.navigation.router.BenchmarkRouter
import com.shifthackz.aisdv1.domain.entity.SdxlBackend
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkDeviceInfo
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkPlatform
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkProviderIssue
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkProviderRecommendation
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkRecommendation
import com.shifthackz.aisdv1.domain.entity.benchmark.BenchmarkResult
import com.shifthackz.aisdv1.domain.usecase.benchmark.InspectBenchmarkDeviceUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.ObserveLatestBenchmarkUseCase
import com.shifthackz.aisdv1.domain.usecase.benchmark.RunBenchmarkUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exercises benchmark state, saved result observation and share text through screen intents.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BenchmarkViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val savedResult = MutableStateFlow<BenchmarkResult?>(null)
    private val inspectDevice = mockk<InspectBenchmarkDeviceUseCase>()
    private val observeLatest = mockk<ObserveLatestBenchmarkUseCase>()
    private val runBenchmark = mockk<RunBenchmarkUseCase>()
    private val platformActions = mockk<BenchmarkPlatformActions>()
    private val router = mockk<BenchmarkRouter>(relaxed = true)
    private val errors = mutableListOf<Throwable>()
    private lateinit var viewModel: BenchmarkViewModel

    private val device = BenchmarkDeviceInfo(
        platform = BenchmarkPlatform.ANDROID,
        manufacturer = "Google",
        model = "Pixel 8",
        osVersion = "15",
        cpuName = "Tensor G3",
        cpuCores = 9,
        gpuName = "Mali",
        totalRamMb = 8192,
        availableRamMb = 3120,
        totalVramMb = null,
        availableVramMb = null,
        accelerators = emptyList(),
    )
    private val result = BenchmarkResult(
        id = 7,
        createdAt = 1_700_000_000_000,
        deviceInfo = device,
        cpuScore = 200,
        memoryScore = 120,
        acceleratorScore = 0,
        totalScore = 320,
        estimatedTimeSeconds = 18,
        recommendation = BenchmarkRecommendation(
            width = 512,
            height = 384,
            samplingSteps = 16,
            cfgScale = 7f,
            batchCount = 1,
            providers = listOf(ServerSource.LOCAL_STABLE_DIFFUSION_CPP),
            backgroundGeneration = false,
            sdxlBackend = SdxlBackend.CPU,
        ),
        providerRecommendations = listOf(
            BenchmarkProviderRecommendation(
                provider = ServerSource.LOCAL_STABLE_DIFFUSION_CPP,
                recommended = true,
                width = 512,
                height = 384,
                samplingSteps = 16,
                cfgScale = 7f,
                batchCount = 1,
                estimatedTimeSeconds = 18,
                backgroundGeneration = false,
                sdxlBackend = SdxlBackend.CPU,
            ),
            BenchmarkProviderRecommendation(
                provider = ServerSource.LOCAL_MICROSOFT_ONNX,
                recommended = false,
                width = 0,
                height = 0,
                samplingSteps = 0,
                cfgScale = 0f,
                batchCount = 0,
                estimatedTimeSeconds = 0,
                backgroundGeneration = false,
                sdxlBackend = SdxlBackend.CPU,
                issues = listOf(BenchmarkProviderIssue.LOW_MEMORY),
            ),
        ),
    )

    init {
        every { observeLatest() } returns savedResult
        coEvery { inspectDevice() } returns device
    }

    @After
    fun cancelScreenJobs() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
    }

    @Test
    fun `given benchmark screen, saved result changes, expected screen updates without starting a run`() =
        runTest(dispatcher) {
            // Given
            createViewModel()
            advanceUntilIdle()
            assertNull(viewModel.state.value.latestResult)

            // When
            savedResult.value = result
            advanceUntilIdle()

            // Then
            assertEquals(device, viewModel.state.value.deviceInfo)
            assertEquals(result, viewModel.state.value.latestResult)
            assertFalse(viewModel.state.value.loadingDevice)
            assertFalse(viewModel.state.value.loadingResult)
            coVerify(exactly = 0) { runBenchmark() }
        }

    @Test
    fun `given benchmark already running, run selected again, expected one run and updated measured device`() =
        runTest(dispatcher) {
            // Given
            val pendingResult = CompletableDeferred<BenchmarkResult>()
            val measuredResult = result.copy(deviceInfo = device.copy(availableRamMb = 2048))
            coEvery { runBenchmark() } coAnswers { pendingResult.await() }
            createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(BenchmarkIntent.RunBenchmark)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.running)
            viewModel.processIntent(BenchmarkIntent.RunBenchmark)
            pendingResult.complete(measuredResult)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { runBenchmark() }
            assertFalse(viewModel.state.value.running)
            assertEquals(measuredResult, viewModel.state.value.latestResult)
            assertEquals(measuredResult.deviceInfo, viewModel.state.value.deviceInfo)
        }

    @Test
    fun `given saved benchmark, rerun fails, expected previous result retained and error dismissible`() =
        runTest(dispatcher) {
            // Given
            savedResult.value = result
            val failure = IllegalStateException("Benchmark write failed")
            coEvery { runBenchmark() } throws failure
            createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(BenchmarkIntent.RunBenchmark)
            advanceUntilIdle()
            val failedState = viewModel.state.value
            viewModel.processIntent(BenchmarkIntent.DismissError)

            // Then
            assertEquals(failure.message, failedState.error)
            assertEquals(listOf<Throwable>(failure), errors)
            assertEquals(result, failedState.latestResult)
            assertFalse(failedState.running)
            assertNull(viewModel.state.value.error)
        }

    @Test
    fun `given benchmark storage unavailable, observation fails, expected device summary remains usable`() =
        runTest(dispatcher) {
            // Given
            val failure = IllegalStateException("Benchmark read failed")
            every { observeLatest() } returns flow { throw failure }

            // When
            createViewModel()
            advanceUntilIdle()

            // Then
            assertFalse(viewModel.state.value.loadingResult)
            assertEquals(device, viewModel.state.value.deviceInfo)
            assertEquals(failure.message, viewModel.state.value.error)
            assertEquals(listOf<Throwable>(failure), errors)
        }

    @Test
    fun `given unavailable device metadata, screen opens, expected localized error and completed loading`() =
        runTest(dispatcher) {
            // Given
            val failure = IllegalStateException()
            coEvery { inspectDevice() } throws failure

            // When
            createViewModel()
            advanceUntilIdle()

            // Then
            assertFalse(viewModel.state.value.loadingDevice)
            assertNull(viewModel.state.value.deviceInfo)
            assertEquals(
                Localization.string("benchmark_error_generic"),
                viewModel.state.value.error
            )
            assertEquals(listOf<Throwable>(failure), errors)
        }

    @Test
    fun `given benchmark with recommended and limited providers, share selected, expected score limits and reasons exported`() =
        runTest(dispatcher) {
            // Given
            savedResult.value = result
            val sharedText = mutableListOf<String>()
            coEvery { platformActions.shareText(capture(sharedText)) } returns BenchmarkActionResult.Done
            createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(BenchmarkIntent.ShareResults)
            advanceUntilIdle()

            // Then
            val lines = sharedText.single().lines()
            assertTrue("${Localization.string("benchmark_score")}: 320" in lines)
            assertTrue("${Localization.string("benchmark_device")}: Google Pixel 8" in lines)
            assertTrue("${Localization.string("benchmark_recommended_size")}: 512 x 384" in lines)
            assertTrue("${Localization.string("benchmark_recommended_backend")}: CPU" in lines)
            assertTrue("- ${Localization.string("benchmark_issue_low_memory")}" in lines)
            assertNull(viewModel.state.value.error)
        }

    @Test
    fun `given saved benchmark, platform sharing fails, expected message shown and result retained`() =
        runTest(dispatcher) {
            // Given
            savedResult.value = result
            coEvery { platformActions.shareText(any()) } returns BenchmarkActionResult.Failed("Share unavailable")
            createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(BenchmarkIntent.ShareResults)
            advanceUntilIdle()

            // Then
            assertEquals("Share unavailable", viewModel.state.value.error)
            assertEquals(result, viewModel.state.value.latestResult)
        }

    @Test
    fun `given no saved benchmark, share then back selected, expected navigation without platform share`() =
        runTest(dispatcher) {
            // Given
            createViewModel()
            advanceUntilIdle()

            // When
            viewModel.processIntent(BenchmarkIntent.ShareResults)
            viewModel.processIntent(BenchmarkIntent.NavigateBack)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 0) { platformActions.shareText(any()) }
            verify(exactly = 1) { router.navigateBack() }
        }

    /**
     * Starts the screen with isolated collaborators and one shared virtual scheduler.
     *
     * @author Dmitriy Moroz
     */
    private fun createViewModel() {
        viewModel = BenchmarkViewModel(
            diagnostics = mockk<UiDiagnostics>(relaxed = true),
            dispatchersProvider = object : DispatchersProvider {
                override val io: CoroutineDispatcher = dispatcher
                override val ui: CoroutineDispatcher = dispatcher
                override val immediate: CoroutineDispatcher = dispatcher
            },
            observeLatestBenchmarkUseCase = observeLatest,
            inspectBenchmarkDeviceUseCase = inspectDevice,
            runBenchmarkUseCase = runBenchmark,
            router = router,
            platformActions = platformActions,
            onError = { errors.add(it) },
        )
    }
}
