package com.shifthackz.aisdv1.feature.onnx.ai.tokenizer

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtSession
import com.shifthackz.aisdv1.feature.onnx.LocalDiffusionContract
import com.shifthackz.aisdv1.feature.onnx.environment.OnnxRunController
import com.shifthackz.aisdv1.feature.onnx.environment.OnnxRuntimeConfiguration
import com.shifthackz.aisdv1.feature.onnx.environment.OnnxSession
import com.shifthackz.aisdv1.feature.onnx.environment.OnnxSessionFactory
import java.io.FileNotFoundException
import java.util.concurrent.CancellationException
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises the Android CLIP vocabulary loader and prompt encoder at the native session boundary.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
class EnglishTextTokenizerTest {
    @get:Rule
    val files = TemporaryFolder()

    private val openedSessions = mutableListOf<Pair<String, Boolean>>()
    private var closedSessions = 0
    private var cancellation: CancellationException? = null
    private lateinit var tokenizer: EnglishTextTokenizer

    @After
    fun closeTokenizer() {
        if (::tokenizer.isInitialized) tokenizer.close()
    }

    @Test
    fun `given competing byte pair merges, uppercase cat is encoded, expected the model ranked whole word token`() {
        // Given
        prepareTokenizer()

        // When
        val ids = tokenizer.encode("  CAT  ")

        // Then
        assertEquals(77, ids.size)
        assertArrayEquals(intArrayOf(49406, 10), ids.copyOf(2))
        assertEquals(setOf(49407), ids.drop(2).toSet())
    }

    @Test
    fun `given mixed vocabulary and Unicode prompt, accented text and fullwidth punctuation are encoded, expected UTF8 tokens and normalized punctuation`() {
        // Given
        prepareTokenizer()

        // When
        val ids = tokenizer.encode("Café！")

        // Then
        assertArrayEquals(intArrayOf(49406, 12, 13, 14, 15, 16, 49407), ids.copyOf(7))
    }

    @Test
    fun `given a prompt longer than the CLIP context, encoding completes, expected truncation to reserve the final end token`() {
        // Given
        prepareTokenizer()
        val prompt = List(90) { "cat" }.joinToString(" ")

        // When
        val ids = tokenizer.encode(prompt)

        // Then
        assertEquals(77, ids.size)
        assertEquals(49406, ids.first())
        assertEquals(List(75) { 10 }, ids.drop(1).dropLast(1))
        assertEquals(49407, ids.last())
    }

    @Test
    fun `given unknown words and a known token, the negative prompt is encoded, expected only vocabulary tokens between start and padding`() {
        // Given
        prepareTokenizer()

        // When
        val ids = tokenizer.createUnconditionalInput("zzz cat zzz")

        // Then
        assertArrayEquals(intArrayOf(49406, 10, 49407), ids.copyOf(3))
        assertEquals(setOf(49407), ids.drop(2).toSet())
    }

    @Test
    fun `given the text encoder is open, initialization repeats and the session is later reopened, expected CPU sessions and cached vocabulary`() {
        // Given
        prepareTokenizer()
        val vocabulary = files.root.resolve(LocalDiffusionContract.TOKENIZER_VOCABULARY)
        val wasVocabularyRemoved = vocabulary.delete()

        // When
        tokenizer.initialize()
        tokenizer.close()
        tokenizer.initialize()
        val ids = tokenizer.encode("cat")

        // Then
        assertTrue(wasVocabularyRemoved)
        assertEquals(List(2) { LocalDiffusionContract.TOKENIZER_MODEL to false }, openedSessions)
        assertEquals(1, closedSessions)
        assertEquals(10, ids[1])
    }

    @Test
    fun `given generation is cancelled before tokenizer initialization, opening is attempted, expected the same cancellation and no session`() {
        // Given
        prepareTokenizer(shouldInitialize = false)
        val failure = CancellationException("Generation cancelled")
        cancellation = failure

        // When
        val thrown = assertThrows(CancellationException::class.java, tokenizer::initialize)

        // Then
        assertSame(failure, thrown)
        assertEquals(emptyList<Pair<String, Boolean>>(), openedSessions)
    }

    @Test
    fun `given a model bundle without merges, initialization fails and the caller closes it, expected file error and session disposal`() {
        // Given
        prepareTokenizer(shouldInitialize = false)
        val merges = files.root.resolve(LocalDiffusionContract.TOKENIZER_MERGES)
        val wasMergesFileRemoved = merges.delete()

        // When
        assertThrows(FileNotFoundException::class.java, tokenizer::initialize)
        tokenizer.close()

        // Then
        assertTrue(wasMergesFileRemoved)
        assertEquals(1, closedSessions)
        assertFalse(merges.exists())
    }

    @Test
    fun `given no prompt tokens for inference, the embedding is requested, expected no tensor or model session`() {
        // Given
        prepareTokenizer(shouldInitialize = false)

        // When
        val result = tokenizer.tensor(null)

        // Then
        assertNull(result)
        assertEquals(emptyList<Pair<String, Boolean>>(), openedSessions)
    }

    /**
     * Writes a small model vocabulary while keeping native inference outside this tokenizer test.
     *
     * @param shouldInitialize Whether to load the vocabulary now or leave initialization to the scenario.
     * @author Dmitriy Moroz
     */
    private fun prepareTokenizer(shouldInitialize: Boolean = true) {
        files.newFolder("tokenizer")
        files.root.resolve(LocalDiffusionContract.TOKENIZER_VOCABULARY).writeText(
            """{"cat</w>":10,"c":11,"ca":12,"f":13,"Ã":14,"©</w>":15,"!</w>":16,"at</w>":17}""",
        )
        files.root.resolve(LocalDiffusionContract.TOKENIZER_MERGES).writeText(
            "#version: 0.2\nc a\nca t</w>\na t</w>\n\n",
        )
        tokenizer = EnglishTextTokenizer(
            ortEnvironmentProvider = { error("Prompt tokenization does not allocate tensors") },
            configuration = OnnxRuntimeConfiguration(files.root.absolutePath, true, false),
            controller = object : OnnxRunController {
                override fun checkActive() {
                    cancellation?.let { throw it }
                }

                override fun cancel() = Unit
                override fun close() = Unit
                override fun run(
                    session: OrtSession,
                    inputs: Map<String, OnnxTensor>
                ): OrtSession.Result =
                    error("Prompt tokenization does not invoke the native text encoder")
            },
            sessionFactory = object : OnnxSessionFactory {
                override fun create(
                    modelFile: String,
                    isAccelerationAllowed: Boolean
                ): OnnxSession {
                    openedSessions += modelFile to isAccelerationAllowed
                    return object : OnnxSession {
                        override val value: OrtSession get() = error("No native inference is active")

                        override fun close() {
                            closedSessions++
                        }
                    }
                }
            },
        )
        if (shouldInitialize) tokenizer.initialize()
    }
}
