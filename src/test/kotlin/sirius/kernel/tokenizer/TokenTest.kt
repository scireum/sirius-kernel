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
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [Token] class.
 */
class TokenTest {

    @Test
    fun `create takes type and position but starts empty`() {
        val token = Token.create(Token.TokenType.STRING, Char('x', 3, 7))

        assertEquals(Token.TokenType.STRING, token.type)
        assertEquals(3, token.line)
        assertEquals(7, token.pos)
        assertEquals("", token.trigger)
        assertEquals("", token.contents)
        assertEquals("", token.source)
    }

    @Test
    fun `createAndFill uses the character as trigger, content and source`() {
        val token = Token.createAndFill(Token.TokenType.SYMBOL, Char('+', 2, 4))

        assertEquals("+", token.trigger)
        assertEquals("+", token.contents)
        assertEquals("+", token.source)
        assertEquals(2, token.line)
        assertEquals(4, token.pos)
    }

    @Test
    fun `the add methods distribute characters to trigger, content and source`() {
        val token = Token.create(Token.TokenType.SPECIAL_ID, Position.UNKNOWN)
            .addToTrigger(Char('$', 1, 1))
            .addToContent(Char('a', 1, 2))
            .addToContent('b')
            .addToSource(Char(':', 1, 4))
            .silentAddToContent('c')

        assertEquals("$", token.trigger)
        assertEquals("abc", token.contents)
        assertEquals("\$ab:", token.source)
    }

    @Test
    fun `setters replace trigger, content and source independently`() {
        val token = Token.createAndFill(Token.TokenType.KEYWORD, Char('x', 1, 1))

        token.setTrigger("if")
        token.setContent("IF")
        token.setSource("IF ")

        assertEquals("if", token.trigger)
        assertEquals("IF", token.contents)
        assertEquals("IF ", token.source)
    }

    @Test
    fun `the trigger is interned`() {
        val token = Token.create(Token.TokenType.SYMBOL, Position.UNKNOWN)
        token.setTrigger(StringBuilder("+").append("=").toString())

        assertSame("+=", token.trigger)
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        SYMBOL | + | true
        SYMBOL | - | false
        ID     | + | false"""
    )
    fun `matches checks type and trigger`(type: Token.TokenType, trigger: String, expected: Boolean) {
        assertEquals(expected, symbol("+").matches(type, trigger))
    }

    @Test
    fun `matches rejects a null trigger only if the type matches`() {
        val token = symbol("+")

        assertFalse(token.matches(Token.TokenType.ID, null))
        assertFailsWith<IllegalArgumentException> { token.matches(Token.TokenType.SYMBOL, null) }
    }

    @ParameterizedTest(name = "triggers {0}: {1}")
    @MethodSource("generator for wasTriggeredBy checks all given triggers and ignores nulls")
    fun `wasTriggeredBy checks all given triggers and ignores nulls`(triggers: Array<String?>, expected: Boolean) {
        assertEquals(expected, symbol("*").wasTriggeredBy(*triggers))
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        a | true
        A | true
        b | false"""
    )
    fun `hasContent compares the content ignoring case`(content: String, expected: Boolean) {
        val token = Token.create(Token.TokenType.ID, Position.UNKNOWN).addToContent('A')

        assertEquals(expected, token.hasContent(content))
    }

    @Test
    fun `hasContent rejects null`() {
        val token = Token.create(Token.TokenType.ID, Position.UNKNOWN).addToContent('A')

        assertFailsWith<IllegalArgumentException> { token.hasContent(null) }
    }

    @ParameterizedTest(name = "{0} token, candidates [{1}]: {2}")
    @CsvSource(
        delimiter = '|', textBlock = """
        SYMBOL  |     | true
        SYMBOL  | ) ( | true
        SYMBOL  | )   | false
        KEYWORD |     | false"""
    )
    fun `isSymbol checks the type and optionally the trigger`(
        type: Token.TokenType,
        candidates: String?,
        expected: Boolean
    ) {
        assertEquals(expected, token(type, "(").isSymbol(*candidates.toCandidates()))
    }

    @ParameterizedTest(name = "{0} token, candidates [{1}]: {2}")
    @CsvSource(
        delimiter = '|', textBlock = """
        KEYWORD |         | true
        KEYWORD | else if | true
        KEYWORD | else    | false
        SYMBOL  |         | false"""
    )
    fun `isKeyword checks the type and optionally the trigger`(
        type: Token.TokenType,
        candidates: String?,
        expected: Boolean
    ) {
        assertEquals(expected, token(type, "if").isKeyword(*candidates.toCandidates()))
    }

    @ParameterizedTest(name = "{0} token, candidates {1}: {2}")
    @MethodSource("generator for isIdentifier checks the type and optionally the content")
    fun `isIdentifier checks the type and optionally the content`(
        type: Token.TokenType,
        candidates: Array<String?>,
        expected: Boolean
    ) {
        val token = Token.create(type, Position.UNKNOWN)
        token.setContent("name")
        token.setTrigger("trigger")

        assertEquals(expected, token.isIdentifier(*candidates))
    }

    @ParameterizedTest(name = "{0} token, candidates [{1}]: {2}")
    @CsvSource(
        delimiter = '|', textBlock = """
        SPECIAL_ID |     | true
        SPECIAL_ID | # $ | true
        SPECIAL_ID | #   | false
        SYMBOL     |     | false"""
    )
    fun `isSpecialIdentifier checks the type and optionally the trigger`(
        type: Token.TokenType,
        candidates: String?,
        expected: Boolean
    ) {
        assertEquals(expected, token(type, "$").isSpecialIdentifier(*candidates.toCandidates()))
    }

    @ParameterizedTest(name = "trigger {0}, contents {1}: {2}")
    @MethodSource("generator for isSpecialIdentifierWithContent checks trigger and optionally the exact content")
    fun `isSpecialIdentifierWithContent checks trigger and optionally the exact content`(
        trigger: String,
        contents: Array<String?>,
        expected: Boolean
    ) {
        assertEquals(expected, specialId("$", "var").isSpecialIdentifierWithContent(trigger, *contents))
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        INTEGER            | true  | false | false | true  | false
        DECIMAL            | false | true  | false | true  | false
        SCIENTIFIC_DECIMAL | false | false | true  | true  | false
        STRING             | false | false | false | false | true"""
    )
    fun `number checks distinguish integers, decimals and scientific decimals`(
        type: Token.TokenType,
        integer: Boolean,
        decimal: Boolean,
        scientific: Boolean,
        number: Boolean,
        string: Boolean
    ) {
        val token = Token.create(type, Position.UNKNOWN)

        assertEquals(integer, token.isInteger)
        assertEquals(decimal, token.isDecimal)
        assertEquals(scientific, token.isScientificDecimal)
        assertEquals(number, token.isNumber)
        assertEquals(string, token.isString)
    }

    @Test
    fun `end checks are based on the EOI type`() {
        val end = Token.createAndFill(Token.TokenType.EOI, Char('\u0000', 1, 1))

        assertTrue(end.isEnd)
        assertFalse(end.isNotEnd)
        assertFalse(symbol("+").isEnd)
        assertTrue(symbol("+").isNotEnd)
        assertEquals("", end.contents)
        assertEquals("<End Of Input>", end.source)
    }

    @Test
    fun `toString shows type, source and position`() {
        assertEquals("SYMBOL:+ (1:1)", symbol("+").toString())
    }

    /**
     * Creates a symbol token at the first position with the given trigger.
     */
    private fun symbol(trigger: String): Token {
        val token = Token.create(Token.TokenType.SYMBOL, Char('?', 1, 1))
        token.setTrigger(trigger)
        token.setSource(trigger)
        return token
    }

    /**
     * Creates a token of the given type with the given trigger.
     */
    private fun token(type: Token.TokenType, trigger: String): Token {
        val token = Token.create(type, Position.UNKNOWN)
        token.setTrigger(trigger)
        return token
    }

    /**
     * Creates a special id token with the given trigger and content.
     */
    private fun specialId(trigger: String, content: String): Token {
        val token = Token.create(Token.TokenType.SPECIAL_ID, Position.UNKNOWN)
        token.setTrigger(trigger)
        token.setContent(content)
        return token
    }

    /**
     * Splits space separated candidates from a CSV source into varargs, treating an empty cell as no candidates.
     */
    private fun String?.toCandidates(): Array<String> = this?.split(" ")?.toTypedArray() ?: emptyArray()

    companion object {
        @JvmStatic
        private fun `generator for wasTriggeredBy checks all given triggers and ignores nulls`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(arrayOf("+", null, "*"), true),
                Arguments.of(arrayOf("+", null), false),
                Arguments.of(arrayOf<String?>(), false)
            )
        }

        @JvmStatic
        private fun `generator for isIdentifier checks the type and optionally the content`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(Token.TokenType.ID, arrayOf<String?>(), true),
                Arguments.of(Token.TokenType.ID, arrayOf("other", "name"), true),
                Arguments.of(Token.TokenType.ID, arrayOf("other"), false),
                Arguments.of(Token.TokenType.ID, arrayOf("trigger"), false),
                Arguments.of(Token.TokenType.ID, arrayOf("NAME"), false),
                Arguments.of(Token.TokenType.ID, arrayOf(null, "other"), false),
                Arguments.of(Token.TokenType.SYMBOL, arrayOf<String?>(), false)
            )
        }

        @JvmStatic
        private fun `generator for isSpecialIdentifierWithContent checks trigger and optionally the exact content`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("$", arrayOf<String?>(), true),
                Arguments.of("$", arrayOf(null, "other", "var"), true),
                Arguments.of("$", arrayOf("VAR"), false),
                Arguments.of("#", arrayOf("var"), false)
            )
        }
    }
}
