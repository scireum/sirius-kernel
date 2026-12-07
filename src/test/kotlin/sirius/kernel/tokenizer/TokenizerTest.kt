/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.tokenizer

import org.junit.jupiter.api.assertTimeoutPreemptively
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import java.io.Reader
import java.io.StringReader
import java.time.Duration
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [Tokenizer] class.
 */
class TokenizerTest {

    @Test
    fun `letters start identifiers which may continue with digits and underscores`() {
        val tokens = tokenize("hello  world_2 x")

        assertEquals(listOf("hello", "world_2", "x"), tokens.map { it.contents })
        assertTrue(tokens.all { it.isIdentifier() })
        assertTrue(tokens[0].isIdentifier("hello"))
        assertFalse(tokens[0].isIdentifier("world_2"))
    }

    @Test
    fun `digits become INTEGER tokens`() {
        val token = tokenize("4711").single()

        assertTrue(token.isInteger())
        assertTrue(token.isNumber())
        assertEquals("4711", token.contents)
        assertEquals("4711", token.source)
    }

    @Test
    fun `numbers with a decimal point become DECIMAL tokens`() {
        val token = tokenize("3.1415").single()

        assertTrue(token.isDecimal())
        assertTrue(token.isNumber())
        assertEquals("3.1415", token.contents)
    }

    @Test
    fun `a trailing decimal point still yields a DECIMAL token`() {
        val tokens = tokenize("1.foo")

        assertTrue(tokens[0].isDecimal())
        assertEquals("1.", tokens[0].contents)
        assertTrue(tokens[1].isIdentifier("foo"))
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        -5  | INTEGER
        -.5 | DECIMAL"""
    )
    fun `a minus directly before a digit starts a negative number`(input: String, type: Token.TokenType) {
        val token = tokenize(input).single()

        assertEquals(type, token.type)
        assertEquals(input, token.contents)
    }

    @Test
    fun `a minus followed by whitespace is a symbol`() {
        val tokens = tokenize("a - b")

        assertEquals(3, tokens.size)
        assertTrue(tokens[1].isSymbol("-"))
    }

    @Test
    fun `a minus directly before a digit binds to the number even after an operand`() {
        val tokens = tokenize("3-5")

        assertEquals(listOf("3", "-5"), tokens.map { it.contents })
        assertTrue(tokens.all { it.isInteger() })
    }

    @Test
    fun `grouping separators are kept in the source but dropped from the content`() {
        val token = tokenize("1_000_000").single()

        assertTrue(token.isInteger())
        assertEquals("1000000", token.contents)
        assertEquals("1_000_000", token.source)
    }

    @Test
    fun `a grouping separator not followed by a digit ends the number`() {
        val tokens = tokenize("1_ a")

        assertEquals("1", tokens[0].contents)
        assertTrue(tokens[1].isSymbol("_"))
    }

    @Test
    fun `a second decimal separator is reported as an error`() {
        val tokenizer = tokenizer("1.2.3")
        val token = tokenizer.consume()

        assertTrue(token.isDecimal())
        assertEquals("1.2.3", token.source)
        assertEquals(1, tokenizer.problemCollector.size)
        assertEquals("  1: 4: Unexpected decimal separators", tokenizer.problemCollector[0].message)
    }

    @ParameterizedTest
    @ValueSource(strings = ["3e5", "1.5e-3", "2e+7"])
    fun `numbers with an exponent become SCIENTIFIC_DECIMAL tokens`(input: String) {
        val token = tokenize(input).single()

        assertTrue(token.isScientificDecimal())
        assertTrue(token.isNumber())
        assertEquals(input, token.contents)
        assertEquals(input, token.source)
    }

    @Test
    fun `the alternate exponent separator is normalized to the primary one in the content`() {
        val token = tokenize("3E5").single()

        assertTrue(token.isScientificDecimal())
        assertEquals("3e5", token.contents)
    }

    @Test
    fun `an exponent separator not followed by a digit or sign ends the number`() {
        val tokens = tokenize("3ex")

        assertTrue(tokens[0].isInteger())
        assertEquals("3", tokens[0].contents)
        assertTrue(tokens[1].isIdentifier("ex"))
    }

    @Test
    fun `a decimal separator after the exponent is reported as an error`() {
        val tokenizer = tokenizer("1e2.5")
        val token = tokenizer.consume()

        assertTrue(token.isScientificDecimal())
        assertEquals(1, tokenizer.problemCollector.size)
        assertEquals("  1: 4: Unexpected decimal separators", tokenizer.problemCollector[0].message)
    }

    @Test
    fun `decimal and grouping separators can be localized`() {
        val tokenizer = tokenizer("1.000,5")
        tokenizer.decimalSeparator = ','
        tokenizer.groupingSeparator = '.'

        val token = tokenizer.consume()

        assertEquals(',', tokenizer.decimalSeparator)
        assertEquals('.', tokenizer.groupingSeparator)
        assertEquals('.', tokenizer.effectiveDecimalSeparator)
        assertTrue(token.isDecimal())
        assertEquals("1000.5", token.contents)
        assertEquals("1.000,5", token.source)
    }

    @Test
    fun `the effective decimal separator is used in the content of decimals`() {
        val tokenizer = tokenizer("1.5")
        tokenizer.effectiveDecimalSeparator = ','

        assertEquals(',', tokenizer.effectiveDecimalSeparator)
        assertEquals("1,5", tokenizer.consume().contents)
    }

    @Test
    fun `scientific notation separators can be replaced`() {
        val tokenizer = tokenizer("2x3 2X3 2e3")
        tokenizer.scientificNotationSeparator = 'x'
        tokenizer.alternateScientificNotationSeparator = 'X'

        assertEquals('x', tokenizer.scientificNotationSeparator)
        assertEquals('X', tokenizer.alternateScientificNotationSeparator)
        assertEquals("2x3", tokenizer.consume().contents)
        assertEquals("2x3", tokenizer.consume().contents)
        assertEquals("2", tokenizer.consume().contents)
        assertTrue(tokenizer.consume().isIdentifier("e3"))
    }

    @Test
    fun `double quoted strings support escapes`() {
        val token = tokenize(""""a\nb\rc\\d"""").single()

        assertTrue(token.isString())
        assertTrue(token.wasTriggeredBy("\""))
        assertEquals("a\nb\rc\\d", token.contents)
        assertEquals(""""a\nb\rc\\d"""", token.source)
    }

    @Test
    fun `an escaped delimiter becomes part of the string content`() {
        assertEquals("a\"b", tokenize(""""a\"b"""").single().contents)
    }

    @Test
    fun `an unsupported escape sequence is reported as an error`() {
        val tokenizer = tokenizer(""""a\xb"""")
        val token = tokenizer.consume()

        assertTrue(token.isString())
        assertEquals(1, tokenizer.problemCollector.size)
        assertEquals(ParseError.Severity.ERROR, tokenizer.problemCollector[0].severity)
        assertTrue(tokenizer.problemCollector[0].message.contains("as escaped character"))
    }

    @Test
    fun `single quoted strings do not support escapes`() {
        val token = tokenize("""'a\n'""").single()

        assertTrue(token.isString())
        assertTrue(token.wasTriggeredBy("'"))
        assertEquals("a\\n", token.contents)
    }

    @Test
    fun `an unterminated string is reported as an error`() {
        val tokenizer = tokenizer("\"abc\nx")
        val token = tokenizer.consume()

        assertEquals("abc", token.contents)
        assertTrue(tokenizer.consume().isIdentifier("x"))
        assertEquals("  1: 5: Premature end of string constant", tokenizer.problemCollector.single().message)
    }

    @Test
    fun `string delimiters can be replaced`() {
        val tokenizer = tokenizer("`a\\`b` \"c\" 'd'")
        tokenizer.clearStringDelimiters()
        tokenizer.addStringDelimiter('`', '\\')
        tokenizer.addUnescapedStringDelimiter('\'')

        assertEquals("a`b", tokenizer.consume().contents)
        assertTrue(tokenizer.consume().isSymbol("\""))
        assertTrue(tokenizer.consume().isIdentifier("c"))
        assertTrue(tokenizer.consume().isSymbol("\""))
        val unescaped = tokenizer.consume()
        assertTrue(unescaped.isString())
        assertEquals("d", unescaped.contents)
    }

    @Test
    fun `special id starters create SPECIAL_ID tokens`() {
        val tokenizer = tokenizer("\$var #tag \$")
        tokenizer.addSpecialIdStarter('$')
        tokenizer.addSpecialIdStarter('#')

        val variable = tokenizer.consume()
        assertTrue(variable.isSpecialIdentifier())
        assertTrue(variable.isSpecialIdentifier("$"))
        assertFalse(variable.isSpecialIdentifier("#"))
        assertEquals("var", variable.contents)
        assertEquals("\$var", variable.source)
        assertTrue(variable.isSpecialIdentifierWithContent("$", "var"))

        assertTrue(tokenizer.consume().isSpecialIdentifierWithContent("#", "tag"))

        val bare = tokenizer.consume()
        assertTrue(bare.isSpecialIdentifier("$"))
        assertEquals("", bare.contents)
    }

    @Test
    fun `special id terminators turn an identifier into a SPECIAL_ID`() {
        val tokenizer = tokenizer("name: value")
        tokenizer.addSpecialIdTerminator(':')

        val token = tokenizer.consume()

        assertTrue(token.isSpecialIdentifier(":"))
        assertEquals("name", token.contents)
        assertEquals("name:", token.source)
        assertEquals(1, token.pos)
        assertTrue(tokenizer.consume().isIdentifier("value"))
    }

    @Test
    fun `keywords are detected case-insensitively by default`() {
        val tokenizer = tokenizer("IF if iff")
        tokenizer.addKeyword("if")

        assertFalse(tokenizer.isKeywordsCaseSensitive)
        val upper = tokenizer.consume()
        assertTrue(upper.isKeyword())
        assertTrue(upper.isKeyword("if"))
        assertEquals("IF", upper.contents)
        assertEquals("IF", upper.source)
        assertTrue(tokenizer.consume().isKeyword("if"))
        assertTrue(tokenizer.consume().isIdentifier("iff"))
    }

    @Test
    fun `keywords can be made case-sensitive`() {
        val tokenizer = tokenizer("If if")
        tokenizer.isKeywordsCaseSensitive = true
        tokenizer.addKeyword("If")

        assertTrue(tokenizer.isKeywordsCaseSensitive)
        assertTrue(tokenizer.consume().isKeyword("If"))
        assertTrue(tokenizer.consume().isIdentifier())
    }

    @Test
    fun `brackets are always single character symbols`() {
        val tokens = tokenize("(([]{}))")

        assertEquals(listOf("(", "(", "[", "]", "{", "}", ")", ")"), tokens.map { it.trigger })
        assertTrue(tokens.all { it.isSymbol() })
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        **  | **
        &&  | &&
        '||' | '||'
        <=  | <=
        !=  | !=
        ==  | ==
        +=  | +=
        *   | *
        &   | &
        *** | ** *"""
    )
    fun `operators combine into multi character symbols`(input: String, expectedTriggers: String) {
        assertEquals(expectedTriggers.split(" "), tokenize(input).map { it.trigger })
    }

    @Test
    fun `operators which do not combine are split into separate symbols`() {
        assertEquals(listOf("+", "-"), tokenize("+-").map { it.trigger })
    }

    @Test
    fun `a single pipe is treated as bracket unless disabled`() {
        val tokens = tokenize("|x|")
        assertEquals(listOf("|", "x", "|"), tokens.map { it.source })

        val tokenizer = tokenizer("|x")
        tokenizer.isTreatSinglePipeAsBracket = false
        assertFalse(tokenizer.isTreatSinglePipeAsBracket)
        assertTrue(tokenizer.consume().isSymbol("|"))
    }

    @Test
    fun `line comments are skipped up to the end of the line`() {
        val tokens = tokenize("a // ignored b\nc // trailing")

        assertEquals(listOf("a", "c"), tokens.map { it.contents })
        assertEquals(2, tokens[1].line)
    }

    @Test
    fun `line comments can be replaced or disabled`() {
        val hashComment = tokenizer("a # b")
        hashComment.lineComment = "#"
        assertEquals("#", hashComment.lineComment)
        assertTrue(hashComment.consume().isIdentifier("a"))
        assertTrue(hashComment.atEnd())

        val noComment = tokenizer("a // b")
        noComment.lineComment = null
        assertEquals(listOf("a", "/", "/", "b"), drain(noComment).map { it.source })
    }

    @Test
    fun `block comments are skipped`() {
        assertEquals(listOf("a", "b"), tokenize("a /* x\n * y */ b").map { it.contents })
    }

    @Test
    fun `block comment delimiters can be replaced`() {
        val tokenizer = tokenizer("a {- x -} b")
        tokenizer.blockCommentStart = "{-"
        tokenizer.blockCommentEnd = "-}"

        assertEquals("{-", tokenizer.blockCommentStart)
        assertEquals("-}", tokenizer.blockCommentEnd)
        assertEquals(listOf("a", "b"), drain(tokenizer).map { it.contents })
    }

    @Test
    fun `an unterminated block comment is reported as an error`() {
        val tokenizer = tokenizer("a /* x")

        assertEquals(1, drain(tokenizer).size)
        assertEquals("  1: 6: Premature end of block comment", tokenizer.problemCollector.single().message)
    }

    @Test
    fun `control characters are reported and skipped`() {
        val tokenizer = tokenizer("\u0001 a")

        assertTrue(tokenizer.consume().isIdentifier("a"))
        val problem = tokenizer.problemCollector.single()
        assertEquals(ParseError.Severity.ERROR, problem.severity)
        assertTrue(problem.message.startsWith("  1: 1: Invalid character in input"))
    }

    @Test
    fun `tokens know their line and position`() {
        val tokens = tokenize("a\n  bc\n\"x\"")

        assertEquals(listOf(1 to 1, 2 to 3, 3 to 1), tokens.map { it.line to it.pos })
    }

    @Test
    fun `the end of input is signalled by a constant EOI token`() {
        val tokenizer = tokenizer("a")

        assertTrue(tokenizer.more())
        assertFalse(tokenizer.atEnd())
        tokenizer.consume()

        assertFalse(tokenizer.more())
        assertTrue(tokenizer.atEnd())
        val end = tokenizer.current()
        assertTrue(end.isEnd())
        assertFalse(end.isNotEnd())
        assertSame(end, tokenizer.next())
        assertSame(end, tokenizer.consume())
    }

    @ParameterizedTest
    @ValueSource(strings = ["", " \t\n "])
    fun `empty and blank inputs yield only the end of input`(input: String) {
        assertTrue(tokenizer(input).atEnd())
    }

    @Test
    fun `lookahead does not consume tokens`() {
        val tokenizer = tokenizer("a b c")

        assertEquals("b", tokenizer.next().contents)
        assertEquals("c", tokenizer.next(2).contents)
        assertTrue(tokenizer.next(3).isEnd())
        assertEquals("a", tokenizer.current().contents)

        tokenizer.consume(2)
        assertEquals("c", tokenizer.current().contents)
    }

    @Test
    fun `consuming several tokens at once fetches tokens beyond the lookahead buffer`() {
        val tokenizer = tokenizer("a b c d")
        tokenizer.consume(3)

        assertEquals("d", tokenizer.current().contents)

        tokenizer.consume(10)
        assertTrue(tokenizer.atEnd())
    }

    @Test
    fun `negative offsets and counts are rejected`() {
        val tokenizer = tokenizer("a")

        assertFailsWith<IllegalArgumentException> { tokenizer.next(-1) }
        assertFailsWith<IllegalArgumentException> { tokenizer.consume(-1) }
    }

    @Test
    fun `consuming an expected symbol or keyword advances the tokenizer`() {
        val tokenizer = tokenizer("( select")
        tokenizer.addKeyword("select")

        tokenizer.consumeExpectedSymbol("(")
        tokenizer.consumeExpectedKeyword("select")

        assertTrue(tokenizer.atEnd())
        assertTrue(tokenizer.problemCollector.isEmpty())
    }

    @Test
    fun `an unexpected symbol or keyword is reported without consuming the token`() {
        val tokenizer = tokenizer("x")

        tokenizer.consumeExpectedSymbol("(")
        tokenizer.consumeExpectedKeyword("select")

        assertTrue(tokenizer.current().isIdentifier("x"))
        assertEquals(
            listOf(
                "  1: 1: Unexpected token: 'x'. Expected: '('",
                "  1: 1: Unexpected token: 'x'. Expected: 'select'"
            ),
            tokenizer.problemCollector.map { it.message })
    }

    @Test
    fun `throwOnError ignores warnings but throws on errors`() {
        val tokenizer = tokenizer("a")

        tokenizer.throwOnError()
        tokenizer.addWarning(tokenizer.current(), "Suspicious %s", "a")
        tokenizer.throwOnError()

        tokenizer.addError(Position.UNKNOWN, "Broken %d", 42)
        val exception = assertFailsWith<ParseException> { tokenizer.throwOnError() }
        assertEquals(2, exception.errors.size)
        assertEquals("  1: 1: Suspicious a", exception.errors[0].message)
        assertEquals("Broken 42", exception.errors[1].message)
    }

    @Test
    fun `throwOnErrorOrWarning throws on warnings as well`() {
        val tokenizer = tokenizer("a")

        tokenizer.throwOnErrorOrWarning()
        tokenizer.addWarning(Position.UNKNOWN, "Careful")

        val exception = assertFailsWith<ParseException> { tokenizer.throwOnErrorOrWarning() }
        assertEquals("Careful", exception.message)
    }

    @Test
    fun `an installed problem collector also receives errors of the underlying reader`() {
        val collector = mutableListOf<ParseError>()
        val tokenizer = Tokenizer(FailingReader())
        tokenizer.setProblemCollector(collector)

        assertTrue(tokenizer.atEnd())
        assertSame(collector, tokenizer.problemCollector)
        assertEquals("  1: 0: Boom", collector.single().message)
    }

    @Test
    fun `toString describes the buffered tokens without fetching new ones`() {
        val tokenizer = tokenizer("a b")

        assertEquals("No Token fetched...", tokenizer.toString())
        tokenizer.current()
        assertEquals("Current: ID:a (1:1)", tokenizer.toString())
        tokenizer.next()
        assertEquals("Current: ID:a (1:1), Next: ID:b (1:3)", tokenizer.toString())
    }

    @Test
    fun `the end of input token carries the end of input marker as source`() {
        val tokenizer = tokenizer("x")
        tokenizer.consume()

        val end = tokenizer.current()
        assertEquals("", end.contents)
        assertEquals("<End Of Input>", end.source)
        tokenizer.consumeExpectedSymbol(")")
        assertEquals(
            "  1: 1: Unexpected token: '<End Of Input>'. Expected: ')'",
            tokenizer.problemCollector.single().message
        )
    }

    @Test
    fun `a second exponent separator is reported as an error and consumed`() {
        val tokenizer = tokenizer("1e2e3")

        val token = assertTimeoutPreemptively(Duration.ofSeconds(2)) { tokenizer.consume() }

        assertTrue(token.isScientificDecimal())
        assertEquals("1e23", token.contents)
        assertEquals("1e2e3", token.source)
        assertEquals("  1: 4: Unexpected scientific notation separators", tokenizer.problemCollector.single().message)
        assertTrue(tokenizer.atEnd())
    }

    @ParameterizedTest(name = "\"{0}\" is the keyword \"{1}\"")
    @CsvSource(
        delimiter = '|', textBlock = """
        IF     | if
        insert | INSERT"""
    )
    fun `case-insensitive keywords do not depend on the default locale`(input: String, keyword: String) {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val tokenizer = tokenizer(input)
            tokenizer.addKeyword(keyword)

            assertTrue(tokenizer.consume().isKeyword(keyword))
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @ParameterizedTest(name = "candidates [{0}]: {1}")
    @CsvSource(
        delimiter = '|', textBlock = """
        foo     | true
        bar foo | true
        bar     | false"""
    )
    fun `identifiers read by the tokenizer can be checked by their name`(candidates: String, expected: Boolean) {
        val token = tokenizer("foo").current()

        assertEquals(expected, token.isIdentifier(*candidates.split(" ").toTypedArray()))
    }

    @Test
    fun `an escaped delimiter appears only once in the source`() {
        val token = tokenize(""""a\"b"""").single()

        assertEquals("a\"b", token.contents)
        assertEquals(""""a\"b"""", token.source)
    }

    @Test
    fun `an unsupported escaped character is reported at its position and dropped from the content`() {
        val tokenizer = tokenizer(""""a\xb"""")
        val token = tokenizer.consume()

        assertEquals("ab", token.contents)
        assertEquals(""""a\xb"""", token.source)
        assertEquals("  1: 4: Cannot use 'x' as escaped character", tokenizer.problemCollector.single().message)
        assertTrue(tokenizer.atEnd())
    }

    @Test
    fun `an escape character at the end of the input only reports the unterminated string`() {
        val tokenizer = tokenizer("\"a\\")
        val token = tokenizer.consume()

        assertEquals("a", token.contents)
        assertEquals("\"a\\", token.source)
        assertEquals("  1: 3: Premature end of string constant", tokenizer.problemCollector.single().message)
    }

    @Test
    fun `a leading decimal separator yields a DECIMAL token`() {
        val token = tokenize(".5").single()

        assertTrue(token.isDecimal())
        assertEquals(".5", token.contents)
        assertEquals(".5", token.source)
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        ,5  | .5
        -,5 | -.5"""
    )
    fun `a leading localized decimal separator starts a number`(input: String, expectedContents: String) {
        val tokenizer = tokenizer(input)
        tokenizer.decimalSeparator = ','

        val token = tokenizer.consume()
        assertTrue(token.isDecimal())
        assertEquals(expectedContents, token.contents)
        assertEquals(input, token.source)
        assertTrue(tokenizer.atEnd())
    }

    @Test
    fun `a leading period does not start a number if the decimal separator is localized`() {
        val tokenizer = tokenizer(".5")
        tokenizer.decimalSeparator = ','

        assertTrue(tokenizer.consume().isSymbol("."))
        assertTrue(tokenizer.consume().isInteger())
        assertTrue(tokenizer.atEnd())
    }

    @Test
    fun `non-ASCII characters can be used as string delimiters`() {
        val tokenizer = tokenizer("«a b« ‹c›‹d‹")
        tokenizer.addUnescapedStringDelimiter('«')
        tokenizer.addStringDelimiter('‹', '›')

        val unescaped = tokenizer.consume()
        assertTrue(unescaped.isString())
        assertEquals("a b", unescaped.contents)

        val escaped = tokenizer.consume()
        assertTrue(escaped.isString())
        assertEquals("c‹d", escaped.contents)
        assertTrue(tokenizer.problemCollector.isEmpty())
    }

    @Test
    fun `the source keeps the exponent separator as written`() {
        val token = tokenize("3E-5").single()

        assertEquals("3e-5", token.contents)
        assertEquals("3E-5", token.source)
    }

    /**
     * Creates a tokenizer with default settings for the given input.
     */
    private fun tokenizer(input: String) = Tokenizer(StringReader(input))

    /**
     * Tokenizes the given input with default settings and returns all tokens before the end of input.
     */
    private fun tokenize(input: String) = drain(tokenizer(input))

    /**
     * Consumes all remaining tokens of the given tokenizer, excluding the final end of input token.
     */
    private fun drain(tokenizer: Tokenizer): List<Token> {
        val result = mutableListOf<Token>()
        while (tokenizer.more()) {
            result.add(tokenizer.consume())
        }
        return result
    }

    /**
     * A reader which fails on every read, to simulate I/O errors of the underlying input.
     */
    private class FailingReader : Reader() {
        override fun read(buffer: CharArray, offset: Int, length: Int): Int = throw java.io.IOException("Boom")

        override fun close() {
            // Nothing to close
        }
    }
}
