/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.commons

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.io.StringWriter
import java.nio.charset.StandardCharsets
import java.util.stream.Stream
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * Tests the [Streams] class.
 */
class StreamsTest {

    @Test
    fun transferTest() {
        val testString = "Hello from the other side..."
        val source = ByteArrayInputStream(testString.toByteArray(StandardCharsets.UTF_8))
        val target = ByteArrayOutputStream()
        Streams.transfer(source, target)
        assertEquals(testString, String(target.toByteArray(), StandardCharsets.UTF_8))
    }

    @Test
    fun largeTransferTest() {
        val builder = StringBuilder()
        builder.append("Hello World".repeat(10000))
        val testString = builder.toString()
        val source = ByteArrayInputStream(testString.toByteArray(StandardCharsets.UTF_8))
        val target = ByteArrayOutputStream()
        Streams.transfer(source, target)
        assertEquals(testString, String(target.toByteArray(), StandardCharsets.UTF_8))
    }

    @ParameterizedTest
    @ValueSource(ints = [20000, 0])
    fun `transfer reports the number of transferred bytes`(size: Int) {
        val data = ByteArray(size) { it.toByte() }
        val target = ByteArrayOutputStream()
        assertEquals(size.toLong(), Streams.transfer(ByteArrayInputStream(data), target))
        assertContentEquals(data, target.toByteArray())
    }

    @ParameterizedTest
    @ValueSource(ints = [10000, 0])
    fun `exhaust reads the stream to its end and counts the bytes`(size: Int) {
        val source = ByteArrayInputStream(ByteArray(size))
        assertEquals(size.toLong(), Streams.exhaust(source))
        assertEquals(-1, source.read())
    }

    @ParameterizedTest(name = "[{index}] \"{0}\"")
    @ValueSource(strings = ["Hällo", ""])
    fun `toByteArray returns the complete contents`(contents: String) {
        val data = contents.toByteArray(StandardCharsets.UTF_8)
        assertContentEquals(data, Streams.toByteArray(ByteArrayInputStream(data)))
    }

    @Test
    fun `transfer copies characters from a reader to a writer`() {
        val text = "Hällo Wörld ".repeat(1000)
        val target = StringWriter()
        assertEquals(text.length.toLong(), Streams.transfer(StringReader(text), target))
        assertEquals(text, target.toString())
    }

    @ParameterizedTest(name = "[{index}] \"{0}\"")
    @ValueSource(strings = ["Line 1\nLine 2", ""])
    fun `readToString returns the complete contents of a reader`(contents: String) {
        assertEquals(contents, Streams.readToString(StringReader(contents)))
    }

    @ParameterizedTest(name = "[{index}] {1}")
    @MethodSource("generator for readLines splits on all kinds of line breaks")
    fun `readLines splits on all kinds of line breaks`(input: String, expected: List<String>) {
        assertEquals(expected, Streams.readLines(StringReader(input)))
    }

    @Test
    fun `the BOM constant is the zero width no-break space`() {
        assertEquals(0xFEFF, Streams.UNICODE_BOM_CHARACTER)
    }

    companion object {
        @JvmStatic
        private fun `generator for readLines splits on all kinds of line breaks`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("a\nb\r\nc\rd", listOf("a", "b", "c", "d")),
                Arguments.of("a\n\nb\n", listOf("a", "", "b")),
                Arguments.of("", emptyList<String>())
            )
        }
    }
}
