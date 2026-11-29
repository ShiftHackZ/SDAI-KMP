package com.shifthackz.aisdv1.feature.onnx.ai.tokenizer

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Checks the full byte-to-Unicode alphabet required by the CLIP tokenizer vocabulary.
 *
 * @author Dmitriy Moroz
 */
class TokenizerByteSetTest {
    @Test
    fun `given CLIP byte encoding, all unsigned byte values are read, expected the reversible vocabulary alphabet`() {
        // Given
        // https://github.com/openai/CLIP/blob/main/clip/simple_tokenizer.py
        val printable = (0x21..0x7e) + (0xa1..0xac) + (0xae..0xff)
        val escaped = (0..0xff).filterNot { it in printable }
        val expected = printable.associateWith { it.toChar().toString() } +
                escaped.mapIndexed { index, byte -> byte to (0x100 + index).toChar().toString() }

        // When
        val actual = TokenizerByteSet.byteEncoder

        // Then
        assertEquals(expected, actual)
        assertEquals(256, actual.values.toSet().size)
    }
}
