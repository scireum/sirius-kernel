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
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.NullAndEmptySource
import org.junit.jupiter.params.provider.ValueSource
import java.util.stream.Stream
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests the [CommandParser] class.
 */
class CommandParserTest {

    @Test
    fun `the first token is the command and the remaining ones are arguments`() {
        val parser = CommandParser("ls -l /tmp")

        assertEquals("ls", parser.parseCommand())
        assertEquals(listOf("-l", "/tmp"), parser.args)
        assertContentEquals(arrayOf("-l", "/tmp"), parser.argArray)
    }

    @Test
    fun `arguments are separated by any amount of whitespace`() {
        val parser = CommandParser("  echo \t a\n\nb  ")

        assertEquals("echo", parser.parseCommand())
        assertEquals(listOf("a", "b"), parser.args)
    }

    @Test
    fun `a command without arguments has an empty argument list`() {
        val parser = CommandParser("pwd")

        assertEquals(emptyList(), parser.args)
        assertEquals(0, parser.argArray.size)
        assertEquals("pwd", parser.parseCommand())
    }

    @ParameterizedTest(name = "[{index}] \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = ["   "])
    fun `empty and blank inputs have no command`(input: String?) {
        val parser = CommandParser(input)

        assertNull(parser.parseCommand())
        assertTrue(parser.args.isEmpty())
    }

    @Test
    fun `a quoted argument may contain whitespace`() {
        val parser = CommandParser("echo \"hello world\"")

        assertEquals(listOf("hello world"), parser.args)
    }

    @Test
    fun `the command itself may be quoted`() {
        assertEquals("my tool", CommandParser("\"my tool\"").parseCommand())
    }

    @Test
    fun `a backslash escapes the next character within quotes`() {
        val parser = CommandParser("echo \"say \\\"hi\\\" \\\\o/\"")

        assertEquals(listOf("say \"hi\" \\o/"), parser.args)
    }

    @Test
    fun `a backslash outside of quotes is kept literally`() {
        assertEquals(listOf("a\\b"), CommandParser("echo a\\b").args)
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        echo "open end  | open end
        echo "trailing\ | trailing"""
    )
    fun `an unterminated quote or trailing backslash ends the argument at the end of input`(
        input: String,
        expected: String
    ) {
        assertEquals(listOf(expected), CommandParser(input).args)
    }

    @Test
    fun `empty quoted arguments are dropped`() {
        assertEquals(emptyList(), CommandParser("echo \"\"").args)
    }

    @Test
    fun `the returned argument list cannot be modified`() {
        @Suppress("UNCHECKED_CAST")
        val args = CommandParser("echo a").args as MutableList<String>

        assertFailsWith<UnsupportedOperationException> { args.add("b") }
    }

    @ParameterizedTest(name = "{0} has the arguments {1}")
    @MethodSource("generator for arguments following a quoted argument are parsed normally")
    fun `arguments following a quoted argument are parsed normally`(input: String, expected: List<String>) {
        assertEquals(expected, CommandParser(input).args)
    }

    companion object {
        @JvmStatic
        private fun `generator for arguments following a quoted argument are parsed normally`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("cmd \"a b\" c", listOf("a b", "c")),
                Arguments.of("cmd \"a\" \"b\"", listOf("a", "b"))
            )
        }
    }
}
