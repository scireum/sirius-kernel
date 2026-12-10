/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.tokenizer

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [ParseException] and [ParseError] classes.
 */
class ParseExceptionTest {

    @Test
    fun `errors with a known position prefix the message with line and position`() {
        val position = Char('x', 12, 3)
        val error = ParseError.error(position, "Broken")

        assertEquals(" 12: 3: Broken", error.message)
        assertEquals(ParseError.Severity.ERROR, error.severity)
        assertSame(position, error.position)
        assertEquals("ERROR  12: 3: Broken", error.toString())
    }

    @Test
    fun `warnings with a known position prefix the message with line and position`() {
        val warning = ParseError.warning(Char('x', 1, 10), "Careful")

        assertEquals("  1:10: Careful", warning.message)
        assertEquals(ParseError.Severity.WARNING, warning.severity)
        assertEquals("WARNING   1:10: Careful", warning.toString())
    }

    @Test
    fun `problems at an unknown position keep the plain message`() {
        assertEquals("Broken", ParseError.error(Position.UNKNOWN, "Broken").message)
        assertEquals("Careful", ParseError.warning(Position.UNKNOWN, "Careful").message)
        assertEquals(0, Position.UNKNOWN.line)
        assertEquals(0, Position.UNKNOWN.pos)
    }

    @Test
    fun `an exception for a single error uses its message`() {
        val exception = ParseException.create(listOf(ParseError.error(Position.UNKNOWN, "Broken")))

        assertEquals("Broken", exception.message)
        assertEquals("ERROR Broken", exception.toString())
    }

    @Test
    fun `an exception for several errors counts them and reports the first`() {
        val exception = ParseException.create(
            listOf(
                ParseError.error(Position.UNKNOWN, "First"),
                ParseError.warning(Position.UNKNOWN, "Second")
            )
        )

        assertEquals("2 errors occurred. First: First", exception.message)
        assertEquals("ERROR First\nWARNING Second", exception.toString())
        assertEquals(2, exception.errors.size)
    }

    @Test
    fun `an exception without errors reports an unknown error`() {
        val exception = ParseException.create(emptyList())

        assertEquals("An unknown error occurred", exception.message)
        assertEquals("", exception.toString())
        assertTrue(exception.errors.isEmpty())
    }

    @Test
    fun `the errors of an exception cannot be modified`() {
        val exception = ParseException.create(mutableListOf(ParseError.error(Position.UNKNOWN, "Broken")))

        @Suppress("UNCHECKED_CAST")
        val errors = exception.errors as MutableList<ParseError>
        assertFailsWith<UnsupportedOperationException> { errors.clear() }
    }
}
