package com.shifthackz.aisdv1.presentation.report

import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.common.appbuild.BuildType
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.core.model.asUiText
import com.shifthackz.aisdv1.core.navigation.router.ReportRouter
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.ReportReason
import com.shifthackz.aisdv1.domain.usecase.caching.GetLastResultFromCacheUseCase
import com.shifthackz.aisdv1.domain.usecase.generation.GetGenerationResultUseCase
import com.shifthackz.aisdv1.domain.usecase.report.SendReportUseCase
import com.shifthackz.aisdv1.presentation.components.model.ErrorState
import com.shifthackz.aisdv1.presentation.report.preview.ReportPreviewFixtures
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks report state, image selection and failure recovery at the ViewModel boundary.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReportViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = object : DispatchersProvider {
        override val io: CoroutineDispatcher = dispatcher
        override val ui: CoroutineDispatcher = dispatcher
        override val immediate: CoroutineDispatcher = dispatcher
    }
    private val saved = mockk<GetGenerationResultUseCase>()
    private val cached = mockk<GetLastResultFromCacheUseCase>()
    private val submit = mockk<SendReportUseCase>()
    private val router = mockk<ReportRouter>(relaxUnitFun = true)
    private val failures = mutableListOf<Throwable>()
    private val image = AiGenerationResult(
        id = 7L,
        image = ReportPreviewFixtures.ready.imageBase64,
        inputImage = "",
        createdAt = 1_700_000_000_000L,
        type = AiGenerationResult.Type.TEXT_TO_IMAGE,
        prompt = "checkerboard",
        negativePrompt = "",
        width = 32,
        height = 32,
        samplingSteps = 20,
        cfgScale = 7f,
        restoreFaces = false,
        sampler = "Euler",
        seed = "17",
        subSeed = "",
        subSeedStrength = 0f,
        denoisingStrength = 0f,
        hidden = false,
    )

    @Test
    fun `given a saved gallery image report, description and reason are submitted, expected the exact image and draft sent`() =
        runTest(dispatcher) {
            // Given
            coEvery { saved(image.id) } returns image
            coEvery { submit(any(), any(), any()) } returns Unit
            val model = viewModel(itemId = image.id)
            runCurrent()
            val description = "Unexpected watermark"
            val reason = ReportReason.IntellectualPropertyInfringement

            // When
            model.processIntent(ReportIntent.UpdateText(description))
            model.processIntent(ReportIntent.UpdateReason(reason))
            model.processIntent(ReportIntent.Submit)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 1) { submit(description, reason, image.image) }
            coVerify(exactly = 0) { cached() }
            assertTrue(model.state.value.reportSent)
            assertFalse(model.state.value.loading)
            assertTrue(failures.isEmpty())
        }

    @Test
    fun `given a report for an unsaved image, route opens and Back is pressed, expected cached image and return action`() =
        runTest(dispatcher) {
            // Given
            coEvery { cached() } returns image
            val model = viewModel(itemId = 0L)

            // When
            runCurrent()
            model.processIntent(ReportIntent.NavigateBack)

            // Then
            assertEquals(image.image, model.state.value.imageBase64)
            coVerify(exactly = 0) { saved(any()) }
            verify(exactly = 1) { router.navigateBack() }
        }

    @Test
    fun `given a report submission failure, the error is dismissed, expected description retained for retry`() =
        runTest(dispatcher) {
            // Given
            val failure = IllegalStateException("Report temporarily unavailable")
            coEvery { saved(image.id) } returns image
            coEvery { submit(any(), any(), any()) } throws failure
            val model = viewModel(itemId = image.id)
            runCurrent()
            model.processIntent(ReportIntent.UpdateText("Details for retry"))

            // When
            model.processIntent(ReportIntent.Submit)
            advanceUntilIdle()
            val submitted = model.state.value
            model.processIntent(ReportIntent.DismissError)

            // Then
            assertEquals(
                ErrorState.WithMessage(failure.message.orEmpty().asUiText()),
                submitted.error
            )
            assertFalse(submitted.loading)
            assertFalse(submitted.reportSent)
            val reported = failures.single()
            assertTrue(reported is IllegalStateException)
            assertEquals(failure.message, reported.message)
            assertEquals("Details for retry", model.state.value.text)
            assertEquals(ErrorState.None, model.state.value.error)
        }

    @Test
    fun `given Play report submission, the deadline elapses, expected loading ends and completion is shown`() =
        runTest(dispatcher) {
            // Given
            coEvery { saved(image.id) } returns image
            coEvery { submit(any(), any(), any()) } coAnswers { awaitCancellation() }
            val model = viewModel(itemId = image.id, distribution = BuildType.PLAY)
            runCurrent()

            // When
            model.processIntent(ReportIntent.Submit)
            advanceUntilIdle()

            // Then
            assertFalse(model.state.value.loading)
            assertTrue(model.state.value.reportSent)
            assertEquals(ErrorState.None, model.state.value.error)
            assertEquals(1, failures.size)
        }

    /**
     * Starts the report model with deterministic dispatch and records errors from the screen lifecycle.
     *
     * @param itemId Gallery ID or unsaved-result sentinel supplied to the report route.
     * @param distribution Build type determining how submission failures appear.
     * @author Dmitriy Moroz
     */
    private fun viewModel(itemId: Long, distribution: BuildType = BuildType.FULL) = ReportViewModel(
        diagnostics = mockk(relaxed = true),
        itemId = itemId,
        dispatchersProvider = dispatchers,
        sendReportUseCase = submit,
        getGenerationResultUseCase = saved,
        getLastResultFromCacheUseCase = cached,
        router = router,
        buildInfoProvider = object : BuildInfoProvider by BuildInfoProvider.stub {
            override val type = distribution
        },
        onError = failures::add,
    )
}
