package com.shifthackz.aisdv1.data.repository

import android.graphics.Bitmap
import android.graphics.Color
import com.shifthackz.aisdv1.data.mocks.mockTextToImagePayload
import com.shifthackz.aisdv1.domain.datasource.GenerationResultDataSource
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.OpenAiOAuthFailure
import com.shifthackz.aisdv1.domain.entity.OpenAiOAuthIdentity
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.Settings
import com.shifthackz.aisdv1.domain.feature.work.BackgroundWorkObserver
import com.shifthackz.aisdv1.domain.gateway.ProviderSelectionGuard
import com.shifthackz.aisdv1.domain.preference.PreferenceManager
import com.shifthackz.aisdv1.feature.openaioauth.auth.OAuthSessionManager
import com.shifthackz.aisdv1.feature.openaioauth.model.OAuthFailure
import com.shifthackz.aisdv1.feature.openaioauth.model.OAuthIdentity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.io.ByteArrayOutputStream
import kotlin.io.encoding.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Tests the repository's captured-account checks, image decoding and gallery admission.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OpenAiOAuthGenerationRepositoryImplTest {
    private val identity = OAuthIdentity("test-account", "login-a")
    private val activeIdentity = MutableStateFlow<OAuthIdentity?>(identity)
    private val settings = MutableStateFlow(
        Settings(
            source = ServerSource.OPEN_AI_OAUTH,
            providerSelectionRevision = 7L
        )
    )
    private val preferences = mockk<PreferenceManager>()
    private val gallery = mockk<GenerationResultDataSource.Local>()
    private val workObserver = mockk<BackgroundWorkObserver>()
    private val sessions = mockk<OAuthSessionManager>()
    private val payload = mockTextToImagePayload.copy(
        sourceSnapshot = ServerSource.OPEN_AI_OAUTH,
        providerSelectionRevision = 7L,
        openAiOAuthAccountId = identity.accountId,
        openAiOAuthRevision = identity.revision,
    )
    private val repository = OpenAiOAuthGenerationRepositoryImpl(
        mediaStoreGateway = mockk(),
        localDataSource = gallery,
        preferenceManager = preferences,
        backgroundWorkObserver = workObserver,
        sessions = sessions,
        selectionGuard = ProviderSelectionGuard(),
    )

    @Before
    fun configure() {
        every { preferences.observe() } returns settings
        every { preferences.source } answers { settings.value.source }
        every { preferences.providerSelectionRevision } answers { settings.value.providerSelectionRevision }
        every { preferences.autoSaveAiResults } returns false
        every { preferences.saveToMediaStore } returns false
        every { workObserver.hasActiveTasks() } returns false
        every { sessions.identity } returns activeIdentity
        coEvery { sessions.currentIdentity() } answers { activeIdentity.value }
        coEvery { sessions.withIdentity<AiGenerationResult>(identity, any()) } coAnswers {
            secondArg<suspend () -> AiGenerationResult>().invoke()
        }
    }

    @Test
    fun `given foreground generation produces a different image size, the result is decoded, expected measured dimensions and original submitted account`() =
        runTest {
            // Given
            val png = encodedImage(32, 18)
            coEvery {
                sessions.generate(
                    identity,
                    payload.prompt,
                    payload.width,
                    payload.height
                )
            } returns
                    png.chunked(20).joinToString("\n")

            // When
            val result = repository.generateFromText(payload)

            // Then
            assertEquals(32, result.width)
            assertEquals(18, result.height)
            assertEquals(png, result.image)
            assertEquals(payload.prompt, result.prompt)
            assertEquals(
                OpenAiOAuthIdentity(identity.accountId, identity.revision),
                result.openAiOAuthIdentity
            )
            assertEquals(payload.providerSelectionRevision, result.providerSelectionRevision)
            assertEquals(0L, result.id)
            coVerify(exactly = 0) { gallery.insert(any()) }
        }

    @Test
    fun `given autosave is enabled for OAuth generation, the image completes, expected captured identity persisted with the gallery record`() =
        runTest {
            // Given
            val png = encodedImage(16, 24)
            val saved = slot<AiGenerationResult>()
            every { preferences.autoSaveAiResults } returns true
            coEvery { gallery.insert(capture(saved)) } returns 99L
            coEvery { sessions.generate(identity, any(), any(), any()) } returns png

            // When
            val result = repository.generateFromText(payload)

            // Then
            assertEquals(99L, result.id)
            assertEquals(png, saved.captured.image)
            assertEquals(
                OpenAiOAuthIdentity(identity.accountId, identity.revision),
                saved.captured.openAiOAuthIdentity
            )
            assertEquals(7L, saved.captured.providerSelectionRevision)
            assertEquals(16, saved.captured.width)
            assertEquals(24, saved.captured.height)
            coVerify(exactly = 1) { gallery.insert(any()) }
        }

    @Test
    fun `given legacy OAuth work lacks its account or revision, generation is attempted, expected login required before transport`() =
        runTest {
            // Given
            val queued = listOf(
                payload.copy(openAiOAuthAccountId = null),
                payload.copy(openAiOAuthRevision = null)
            )

            // When
            val results = queued.map { input -> runCatching { repository.generateFromText(input) } }

            // Then
            results.forEach { expectFailure(it, "LOGIN_REQUIRED") }
            coVerify(exactly = 0) { sessions.currentIdentity() }
            coVerify(exactly = 0) { sessions.generate(any(), any(), any(), any()) }
        }

    @Test
    fun `given queued OAuth work belongs to a replaced provider revision, the worker starts, expected stale work rejected before login access`() =
        runTest {
            // Given
            settings.value = settings.value.copy(providerSelectionRevision = 9L)

            // When
            val result = runCatching { repository.generateFromText(payload) }

            // Then
            expectFailure(result, "IDENTITY_CHANGED")
            coVerify(exactly = 0) { sessions.currentIdentity() }
            coVerify(exactly = 0) { sessions.generate(any(), any(), any(), any()) }
        }

    @Test
    fun `given an OAuth repository receives work captured for another source, its payload is read, expected generation refused`() =
        runTest {
            // Given
            val otherProvider = payload.copy(sourceSnapshot = ServerSource.AUTOMATIC1111)

            // When
            val result = runCatching { repository.generateFromText(otherProvider) }

            // Then
            expectFailure(result, "IDENTITY_CHANGED")
            coVerify(exactly = 0) { sessions.generate(any(), any(), any(), any()) }
            coVerify(exactly = 0) { gallery.insert(any()) }
        }

    @Test
    fun `given OAuth returns malformed base64, the image result is read, expected controlled invalid response and no gallery write`() =
        runTest {
            // Given
            coEvery { sessions.generate(identity, any(), any(), any()) } returns "not-valid!"

            // When
            val result = runCatching { repository.generateFromText(payload) }

            // Then
            expectFailure(result, "INVALID_RESPONSE")
            coVerify(exactly = 0) { gallery.insert(any()) }
        }

    @Test
    fun `given OAuth returns valid base64 without an image, the decoder checks its dimensions, expected controlled invalid response`() =
        runTest {
            // Given
            coEvery { sessions.generate(identity, any(), any(), any()) } returns
                    Base64.Default.encode("non-image data".encodeToByteArray())

            // When
            val result = runCatching { repository.generateFromText(payload) }

            // Then
            expectFailure(result, "INVALID_RESPONSE")
            coVerify(exactly = 0) { gallery.insert(any()) }
        }

    @Test
    fun `given the OAuth request is rejected by its service, generation returns a feature failure, expected safe status and no cause chain`() =
        runTest {
            // Given
            coEvery { sessions.generate(identity, any(), any(), any()) } throws OAuthFailure(
                OAuthFailure.Reason.HTTP,
                403
            )

            // When
            val result = runCatching { repository.generateFromText(payload) }

            // Then
            val failure = expectFailure(result, "HTTP")
            assertEquals(403, failure.statusCode)
            assertNull(failure.cause)
            coVerify(exactly = 1) { sessions.generate(identity, any(), any(), any()) }
            coVerify(exactly = 0) { gallery.insert(any()) }
        }

    @Test
    fun `given OAuth generation is in flight, the login is replaced, expected request cancellation and no old account image saved`() =
        runTest {
            // Given
            val entered = CompletableDeferred<Unit>()
            val cancelled = CompletableDeferred<Unit>()
            coEvery { sessions.generate(identity, any(), any(), any()) } coAnswers {
                entered.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    cancelled.complete(Unit)
                }
            }
            val operation = async { runCatching { repository.generateFromText(payload) } }
            entered.await()
            runCurrent()

            // When
            activeIdentity.value = OAuthIdentity(identity.accountId, "new-login")
            val result = operation.await()

            // Then
            expectFailure(result, "IDENTITY_CHANGED")
            assertTrue(cancelled.isCompleted)
            coVerify(exactly = 0) { gallery.insert(any()) }
        }

    @Test
    fun `given the account changes between decoding and gallery insertion, the session guard refuses publication, expected no stale image saved`() =
        runTest {
            // Given
            val png = encodedImage(14, 22)
            every { preferences.autoSaveAiResults } returns true
            coEvery { sessions.generate(identity, any(), any(), any()) } returns png
            coEvery { sessions.withIdentity<AiGenerationResult>(identity, any()) } throws
                    OAuthFailure(OAuthFailure.Reason.IDENTITY_CHANGED)

            // When
            val result = runCatching { repository.generateFromText(payload) }

            // Then
            expectFailure(result, "IDENTITY_CHANGED")
            coVerify(exactly = 0) { gallery.insert(any()) }
        }

    /**
     * Builds a decodable provider image with known dimensions through the Android PNG encoder.
     *
     * @param width Encoded width in pixels.
     * @param height Encoded height in pixels.
     * @author Dmitriy Moroz
     */
    private fun encodedImage(width: Int, height: Int): String {
        val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            image.eraseColor(Color.GREEN)
            val bytes = ByteArrayOutputStream()
            check(image.compress(Bitmap.CompressFormat.PNG, 100, bytes))
            return Base64.Default.encode(bytes.toByteArray())
        } finally {
            image.recycle()
        }
    }

    /**
     * Extracts the domain failure after checking the expected safe category.
     *
     * @param result Completed generation outcome under test.
     * @param category Safe failure category exposed to presentation.
     * @author Dmitriy Moroz
     */
    private fun expectFailure(
        result: Result<AiGenerationResult>,
        category: String
    ): OpenAiOAuthFailure {
        val failure = result.exceptionOrNull() as OpenAiOAuthFailure
        assertEquals(category, failure.category)
        return failure
    }
}
