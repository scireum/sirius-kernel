/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.tokenizer

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import java.io.IOException
import java.io.Reader
import java.io.StringReader
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [LookaheadReader] class along with the [Char] instances it produces.
 */
class LookaheadReaderTest {

    @Test
    fun `characters are read one by one`() {
        val reader = reader("ab")

        assertEquals('a', reader.consume().value)
        assertEquals('b', reader.consume().value)
        assertTrue(reader.current().isEndOfInput)
    }

    @Test
    fun `lookahead peeks without consuming`() {
        val reader = reader("abc")

        assertEquals('b', reader.next().value)
        assertEquals('c', reader.next(2).value)
        assertEquals('a', reader.current().value)
        assertEquals('a', reader.current().value)

        reader.consume(2)
        assertEquals('c', reader.current().value)
    }

    @Test
    fun `characters know their line and position`() {
        val reader = reader("ab\ncd")
        val positions = mutableListOf<Pair<Int, Int>>()
        while (!reader.current().isEndOfInput) {
            val ch = reader.consume()
            positions.add(ch.line to ch.pos)
        }

        assertEquals(listOf(1 to 1, 1 to 2, 1 to 3, 2 to 1, 2 to 2), positions)
    }

    @Test
    fun `the end of input indicator is created once and positioned after the last character`() {
        val reader = reader("a\nb")
        reader.consume(3)

        val end = reader.current()
        assertTrue(end.isEndOfInput)
        assertEquals(2, end.line)
        assertEquals(1, end.pos)
        assertSame(end, reader.next(5))
        assertSame(end, reader.consume())
    }

    @Test
    fun `consuming beyond the end of input is harmless`() {
        val reader = reader("a")

        reader.consume(5)
        reader.consume(1)

        assertTrue(reader.current().isEndOfInput)
    }

    @Test
    fun `negative offsets and counts are rejected`() {
        val reader = reader("a")

        assertFailsWith<IllegalArgumentException> { reader.next(-1) }
        assertFailsWith<IllegalArgumentException> { reader.consume(-1) }
    }

    @Test
    fun `a null input is rejected`() {
        assertFailsWith<IllegalArgumentException> { LookaheadReader(null) }
    }

    @Test
    fun `read errors are collected as problems and end the input`() {
        val reader = LookaheadReader(FailingReader())

        assertTrue(reader.current().isEndOfInput)
        val problem = reader.problemCollector.single()
        assertEquals(ParseError.Severity.ERROR, problem.severity)
        assertEquals("  1: 0: Boom", problem.message)
    }

    @Test
    fun `an installed problem collector receives read errors`() {
        val collector = mutableListOf<ParseError>()
        val reader = LookaheadReader(FailingReader())
        reader.setProblemCollector(collector)

        reader.current()

        assertSame(collector, reader.problemCollector)
        assertEquals(1, collector.size)
    }

    @Test
    fun `toString describes the buffered characters without reading new ones`() {
        val reader = reader("ab")

        assertEquals("1:0: Buffer empty", reader.toString())
        reader.current()
        assertEquals("1:1: a", reader.toString())
        reader.next()
        assertEquals("1:2: a, b", reader.toString())
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for char classifies digits, letters, whitespace and line breaks")
    fun `char classifies digits, letters, whitespace and line breaks`(
        description: String,
        value: kotlin.Char,
        digit: Boolean,
        letter: Boolean,
        whitespace: Boolean,
        newLine: Boolean,
        endOfInput: Boolean
    ) {
        val ch = Char(value, 1, 1)

        assertEquals(digit, ch.isDigit)
        assertEquals(letter, ch.isLetter)
        assertEquals(whitespace, ch.isWhitespace)
        assertEquals(newLine, ch.isNewLine)
        assertEquals(endOfInput, ch.isEndOfInput)
    }

    @ParameterizedTest(name = "candidates [{0}]: {1}")
    @CsvSource(
        delimiter = '|', textBlock = """
        ab | true
        ac | false
           | false"""
    )
    fun `char is checks against several candidates`(candidates: String?, expected: Boolean) {
        assertEquals(expected, Char('b', 1, 1).`is`(*candidates.orEmpty().toCharArray()))
    }

    @Test
    fun `char is never matches the end of input`() {
        assertFalse(Char('\u0000', 1, 1).`is`('\u0000'))
    }

    @Test
    fun `char renders the end of input specially`() {
        val ch = Char('x', 1, 1)
        val end = Char('\u0000', 1, 1)

        assertEquals("x", ch.toString())
        assertEquals("x", ch.stringValue)
        assertEquals("<End Of Input>", end.toString())
        assertEquals("", end.stringValue)
    }

    /**
     * Creates a reader for the given input.
     */
    private fun reader(input: String) = LookaheadReader(StringReader(input))

    /**
     * A reader which fails on every read, to simulate I/O errors of the underlying input.
     */
    private class FailingReader : Reader() {
        override fun read(buffer: CharArray, offset: Int, length: Int): Int = throw IOException("Boom")

        override fun close() {
            // Nothing to close
        }
    }

    companion object {
        @JvmStatic
        private fun `generator for char classifies digits, letters, whitespace and line breaks`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("digit", '7', true, false, false, false, false),
                Arguments.of("letter", 'ä', false, true, false, false, false),
                Arguments.of("line break", '\n', false, false, true, true, false),
                Arguments.of("space", ' ', false, false, true, false, false),
                Arguments.of("end of input", '\u0000', false, false, false, false, true)
            )
        }
    }
}
