/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.commons

import org.junit.jupiter.api.Named
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import sirius.kernel.nls.NLS
import java.io.IOException
import java.math.BigDecimal
import java.sql.Time
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Optional
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [Value] class.
 */
class ValueTest {

    private val DEFAULT_BIG_DECIMAL: BigDecimal = BigDecimal.TEN

    @Test
    fun `Test isFilled`() {
        assertEquals(true, Value.of(1).isFilled())
        assertEquals(true, Value.of(" ").isFilled())
        assertEquals(true, Value.of("Test").isFilled())
        assertEquals(false, Value.of("").isFilled())
        assertEquals(false, Value.of(null).isFilled())

    }

    @Test
    fun `Test isNumeric`() {
        assertEquals(true, Value.of(1).isNumeric())
        assertEquals(true, Value.of("1").isNumeric())
        assertEquals(true, Value.of(-1).isNumeric())
        assertEquals(true, Value.of("-1").isNumeric())
        assertEquals(true, Value.of(0).isNumeric())
        assertEquals(true, Value.of("0").isNumeric())
        assertEquals(true, Value.of(1.1).isNumeric())
        assertEquals(true, Value.of("1.1").isNumeric())
        assertEquals(false, Value.of("1.1.1").isNumeric())
        assertEquals(false, Value.of("").isNumeric())
        assertEquals(false, Value.of(null).isNumeric())
        assertEquals(false, Value.of("Test").isNumeric())
    }

    @Test
    fun `Test afterLast`() {
        assertEquals("pdf", Value.of("test.x.pdf").afterLast("."))
    }

    @Test
    fun `Test beforeLast`() {
        assertEquals("test.x", Value.of("test.x.pdf").beforeLast("."))
    }

    @Test
    fun `Test afterFirst`() {
        assertEquals("x.pdf", Value.of("test.x.pdf").afterFirst("."))
    }

    @Test
    fun `Test beforeFirst`() {
        assertEquals("test", Value.of("test.x.pdf").beforeFirst("."))
    }

    @Test
    fun `Test left`() {
        assertEquals("testA", Value.of("testA.testB").left(5))
        assertEquals(".testB", Value.of("testA.testB").left(-5))
        assertEquals("test", Value.of("test").left(5))
        assertEquals("", Value.of(null).left(5))
    }

    @Test
    fun `Test right`() {
        assertEquals("testB", Value.of("testA.testB").right(5))
        assertEquals("testA.", Value.of("testA.testB").right(-5))
        assertEquals("test", Value.of("test").right(5))
        assertEquals("", Value.of(null).right(5))

    }

    @Test
    fun `Test getBigDecimal`() {
        assertEquals(null, Value.of("").getBigDecimal())
        assertEquals(null, Value.of("Not a Number").getBigDecimal())
        assertEquals(BigDecimal.valueOf(42), Value.of("42").getBigDecimal())
        assertEquals(BigDecimal.valueOf(42.0), Value.of("42.0").getBigDecimal())
        assertEquals(BigDecimal.valueOf(42.0), Value.of("42,0").getBigDecimal())
        assertEquals(BigDecimal.valueOf(42), Value.of(42).getBigDecimal())
        assertEquals(BigDecimal.valueOf(42.0), Value.of(42.0).getBigDecimal())
        assertEquals(BigDecimal.valueOf(42), Value.of(Integer.valueOf(42)).getBigDecimal())
    }

    @Test
    fun `Test getBigDecimal with default`() {
        assertEquals(DEFAULT_BIG_DECIMAL, Value.of("").getBigDecimal(DEFAULT_BIG_DECIMAL))
        assertEquals(DEFAULT_BIG_DECIMAL, Value.of("Not a Number").getBigDecimal(DEFAULT_BIG_DECIMAL))
        assertEquals(BigDecimal.valueOf(42), Value.of("42").getBigDecimal(DEFAULT_BIG_DECIMAL))
        assertEquals(BigDecimal.valueOf(42.0), Value.of("42.0").getBigDecimal(DEFAULT_BIG_DECIMAL))
        assertEquals(BigDecimal.valueOf(42.0), Value.of("42,0").getBigDecimal(DEFAULT_BIG_DECIMAL))
        assertEquals(BigDecimal.valueOf(42), Value.of(42).getBigDecimal(DEFAULT_BIG_DECIMAL))
        assertEquals(BigDecimal.valueOf(42.0), Value.of(42.0).getBigDecimal(DEFAULT_BIG_DECIMAL))
        assertEquals(BigDecimal.valueOf(42), Value.of(Integer.valueOf(42)).getBigDecimal(DEFAULT_BIG_DECIMAL))
    }

    @Test
    fun `Test asBoolean with default`() {
        assertEquals(false, Value.of("").asBoolean(false))
        assertEquals(false, Value.of(false).asBoolean(false))
        assertEquals(false, Value.of("false").asBoolean(false))
        assertEquals(false, Value.of(0).asBoolean(false))
        assertEquals(false, Value.of("0").asBoolean(false))
        assertEquals(false, Value.of(NLS.get("NLS.no")).asBoolean(false))
        assertEquals(true, Value.of(true).asBoolean(false))
        assertEquals(true, Value.of("true").asBoolean(false))
        assertEquals(true, Value.of(1).asBoolean(false))
        assertEquals(true, Value.of("1").asBoolean(false))
        assertEquals(true, Value.of(NLS.get("NLS.yes")).asBoolean(false))
    }

    @Test
    fun `Test asLocalDate with default`() {
        assertEquals(null, Value.of("").asLocalDate(null))
        assertEquals(LocalDate.of(1994, 5, 8), Value.of(LocalDate.of(1994, 5, 8)).asLocalDate(null))
        assertEquals(LocalDate.of(1994, 5, 8), Value.of(LocalDateTime.of(1994, 5, 8, 10, 30)).asLocalDate(null))

        // 1537539103268 is 2018-09-21T14:11:43Z, which is already the next day in e.g. Pacific/Kiritimati (UTC+14)...
        val originalZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
        try {
            assertEquals(LocalDate.of(2018, 9, 21), Value.of(1537539103268).asLocalDate(null))
        } finally {
            TimeZone.setDefault(originalZone)
        }
    }

    @Test
    fun `Test coerce boolean without default`() {
        assertEquals(false, Value.of("").coerce(Boolean::class.java, null))
        assertEquals(false, Value.of("false").coerce(Boolean::class.java, null))
        assertEquals(true, Value.of("true").coerce(Boolean::class.java, null))
        assertEquals(false, Value.of("0").coerce(Boolean::class.java, null))
        assertEquals(true, Value.of("1").coerce(Boolean::class.java, null))
        assertEquals(false, Value.of(false).coerce(Boolean::class.java, null))
        assertEquals(true, Value.of(true).coerce(Boolean::class.java, null))
    }

    @Test
    fun `Test coerce boolean with default true`() {
        assertEquals(true, Value.of("").coerce(Boolean::class.java, true))
        assertEquals(false, Value.of("false").coerce(Boolean::class.java, true))
        assertEquals(true, Value.of("true").coerce(Boolean::class.java, true))
        assertEquals(false, Value.of("0").coerce(Boolean::class.java, true))
        assertEquals(true, Value.of("1").coerce(Boolean::class.java, true))
        assertEquals(false, Value.of(false).coerce(Boolean::class.java, true))
        assertEquals(true, Value.of(true).coerce(Boolean::class.java, true))
    }

    @Test
    fun `Test coerce boolean with default false`() {
        assertEquals(false, Value.of("").coerce(Boolean::class.java, false))
        assertEquals(false, Value.of("false").coerce(Boolean::class.java, false))
        assertEquals(true, Value.of("true").coerce(Boolean::class.java, false))
        assertEquals(false, Value.of("0").coerce(Boolean::class.java, false))
        assertEquals(true, Value.of("1").coerce(Boolean::class.java, false))
        assertEquals(false, Value.of(false).coerce(Boolean::class.java, false))
        assertEquals(true, Value.of(true).coerce(Boolean::class.java, false))
    }

    @Test
    fun `Boxing and retrieving an amount works`() {
        assertEquals(Amount.of(0.00001), Value.of(Amount.of(0.00001)).getAmount())
    }

    @Test
    fun `Casting to integers works`() {
        assertEquals(99999, Value.of(99999).asInt(1234))
        assertEquals(99999, Value.of(99999L).asInt(1234))
        assertEquals(99999, Value.of(99999.0).asInt(1234))
        assertEquals(99999, Value.of((99999).toDouble()).asInt(1234))
        assertEquals(99999, Value.of(Amount.of((99999).toInt())).asInt(1234))
        assertEquals(1234, Value.of(Amount.NOTHING).asInt(1234))
        assertEquals(99999, Value.of("99999").asInt(1234))
        assertEquals(1234, Value.of("Keine Zahl").asInt(1234))
        assertEquals(1234, Value.of(null).asInt(1234))
    }

    @Test
    fun `Casting to integer instances works`() {
        val boxedInt: Int? = 99999
        assertEquals(boxedInt, Value.of(99999).getInteger())
        assertEquals(boxedInt, Value.of(99999L).getInteger())
        assertEquals(boxedInt, Value.of(99999.0).getInteger())
        assertEquals(boxedInt, Value.of((99999).toDouble()).getInteger())
        assertEquals(boxedInt, Value.of(Amount.of((99999).toInt())).getInteger())
        assertEquals(null, Value.of(Amount.NOTHING).getInteger())
        assertEquals(boxedInt, Value.of("99999").getInteger())
        assertEquals(null, Value.of("Keine Zahl").getInteger())
        assertEquals(null, Value.of(null).getInteger())
    }

    @Test
    fun `Casting to longs works`() {
        assertEquals(99999L, Value.of(99999).asLong(1234))
        assertEquals(99999L, Value.of(99999L).asLong(1234))
        assertEquals(99999L, Value.of(99999.0).asLong(1234))
        assertEquals(99999L, Value.of((99999).toDouble()).asLong(1234))
        assertEquals(99999L, Value.of(Amount.of((99999).toInt())).asLong(1234))
        assertEquals(1234L, Value.of(Amount.NOTHING).asLong(1234))
        assertEquals(99999L, Value.of("99999").asLong(1234))
        assertEquals(1234L, Value.of("Keine Zahl").asLong(1234))
        assertEquals(1234L, Value.of(null).asLong(1234))
    }

    @Test
    fun `Casting to long instances works`() {
        val boxedLong: Long? = 99999
        assertEquals(boxedLong, Value.of(99999).getLong())
        assertEquals(boxedLong, Value.of(99999L).getLong())
        assertEquals(boxedLong, Value.of(99999.0).getLong())
        assertEquals(boxedLong, Value.of((99999).toDouble()).getLong())
        assertEquals(boxedLong, Value.of(Amount.of((99999).toInt())).getLong())
        assertEquals(null, Value.of(Amount.NOTHING).getLong())
        assertEquals(boxedLong, Value.of("99999").getLong())
        assertEquals(null, Value.of("Keine Zahl").getLong())
        assertEquals(null, Value.of(null).getLong())
    }

    @Test
    fun `map() does not call the mapper on an empty Value`() {
        var count = 0
        val mapper: (value: Any) -> String = { _ ->
            count++
            ""
        }
        Value.EMPTY.map(mapper)
        assertEquals(0, count)
    }

    @Test
    fun `flatMap() does not call the mapper on an empty Value`() {
        var count = 0
        val mapper: (value: Any) -> Optional<Value> = { _ ->
            count++
            Optional.empty()
        }
        Value.EMPTY.flatMap(mapper)
        assertEquals(0, count)
    }

    @Test
    fun `asOptionalInt must not throw NPE on floats`() {
        val value = Value.of(1.1f)
        value.asOptionalInt()
    }

    @Test
    fun `asOptionalBoolean accepts true, false, 1 and 0 only`() {
        assertEquals(Optional.of(true), Value.of(true).asOptionalBoolean())
        assertEquals(Optional.of(true), Value.of(" TRUE ").asOptionalBoolean())
        assertEquals(Optional.of(true), Value.of("1").asOptionalBoolean())
        assertEquals(Optional.of(false), Value.of("false").asOptionalBoolean())
        assertEquals(Optional.of(false), Value.of(0).asOptionalBoolean())
        assertEquals(Optional.empty(), Value.EMPTY.asOptionalBoolean())
        assertEquals(Optional.empty(), Value.of(" ").asOptionalBoolean())
        assertEquals(Optional.empty(), Value.of("yes").asOptionalBoolean())
    }

    @Test
    fun `append properly handles empty and null`() {
        assertEquals("x", Value.EMPTY.append(" ", "x").toString())
        assertEquals("x", Value.of("x").append(" ", null).asString())
        assertEquals("x y", Value.of("x").append(" ", "y").asString())
    }

    @Test
    fun `tryAppend only emits an output if the value is filled`() {
        assertTrue { Value.EMPTY.tryAppend(" ", "x").isEmptyString() }
        assertEquals("x", Value.of("x").tryAppend(" ", null).asString())
        assertEquals("x y", Value.of("x").tryAppend(" ", "y").asString())
    }

    @Test
    fun `Test ignore of objects`() {
        assertTrue(Value.of("A").ignore("A", "B").isEmptyString)
        assertTrue(Value.of("A").ignore("B", "C").isFilled)
        assertTrue(Value.of("0").ignore("0").isEmptyString)
        assertTrue(Value.of("0").ignore(BigDecimal.ZERO).isFilled)
        assertTrue(Value.of("1").ignore("0").isFilled)
        assertTrue(Value.of(BigDecimal.ONE).ignore("1").isFilled)
        assertTrue(Value.of(BigDecimal.ZERO).ignore(BigDecimal.ZERO).isEmptyString)
        assertTrue(Value.of(BigDecimal.ZERO).ignore("0").isFilled)
        assertTrue(Value.of(BigDecimal.valueOf(0)).ignore(BigDecimal.ZERO).isEmptyString)
        assertTrue(Value.of(BigDecimal.valueOf(1)).ignore(BigDecimal.ZERO).isFilled)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for asLocalDate converts instants and legacy date types using the system time zone")
    fun `asLocalDate converts instants and legacy date types using the system time zone`(value: Any) {
        assertEquals(INSTANT.atZone(ZoneId.systemDefault()).toLocalDate(), Value.of(value).asLocalDate(null))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for asLocalDateTime converts instants and legacy date types using the system time zone")
    fun `asLocalDateTime converts instants and legacy date types using the system time zone`(value: Any) {
        assertEquals(LocalDateTime.ofInstant(INSTANT, ZoneId.systemDefault()), Value.of(value).asLocalDateTime(null))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for asLocalTime converts instants and legacy date types using the system time zone")
    fun `asLocalTime converts instants and legacy date types using the system time zone`(value: Any) {
        assertEquals(LocalTime.ofInstant(INSTANT, ZoneId.systemDefault()), Value.of(value).asLocalTime(null))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for asZonedDateTime converts instants and legacy date types using the system time zone")
    fun `asZonedDateTime converts instants and legacy date types using the system time zone`(value: Any) {
        assertEquals(INSTANT.atZone(ZoneId.systemDefault()), Value.of(value).asZonedDateTime(null))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for asInstant converts legacy date types to the same point in time")
    fun `asInstant converts legacy date types to the same point in time`(value: Any) {
        assertEquals(INSTANT, Value.of(value).asInstant(null))
    }

    @Test
    fun `local and zoned date times convert into each other using the system time zone`() {
        val zoned = INSTANT.atZone(ZoneId.systemDefault())
        val local = zoned.toLocalDateTime()

        assertEquals(zoned, Value.of(local).asZonedDateTime(null))
        assertEquals(local, Value.of(zoned).asLocalDateTime(null))
        assertEquals(local.toLocalDate(), Value.of(zoned).asLocalDate(null))
        assertEquals(local.toLocalTime(), Value.of(zoned).asLocalTime(null))
        assertEquals(INSTANT, Value.of(local).asInstant(null))
    }

    @ParameterizedTest
    @MethodSource("generator for asDouble converts numbers and numeric strings and falls back to the default otherwise")
    fun `asDouble converts numbers and numeric strings and falls back to the default otherwise`(
        data: Any?,
        defaultValue: Double,
        expected: Double
    ) {
        assertEquals(expected, Value.of(data).asDouble(defaultValue))
    }

    @ParameterizedTest
    @MethodSource("generator for asInt truncates decimals and rejects strings which are not integral")
    fun `asInt truncates decimals and rejects strings which are not integral`(data: Any, expected: Int) {
        assertEquals(expected, Value.of(data).asInt(0))
    }

    @Test
    fun `long conversions accept integral strings beyond the int range and reject decimal strings`() {
        assertEquals(3000000000L, Value.of("3000000000").asLong(0))
        assertNull(Value.of("2.5").getLong())
    }

    @Test
    fun `getBigDecimal keeps big decimals as they are`() {
        val bigDecimal = BigDecimal("1.50")
        assertSame(bigDecimal, Value.of(bigDecimal).getBigDecimal())
    }

    @ParameterizedTest
    @MethodSource("generator for getBigDecimal converts amounts and longs and parses strings with unlimited precision")
    fun `getBigDecimal converts amounts and longs and parses strings with unlimited precision`(
        data: Any?,
        expected: BigDecimal?
    ) {
        assertEquals(expected, Value.of(data).getBigDecimal())
    }

    @Test
    fun `getAmount enforces the default scale while getRoundedAmount keeps the scale of the input`() {
        assertEquals(BigDecimal("12.50000"), Value.of("12.5").getAmount().amount)
        assertEquals(BigDecimal("12.5"), Value.of("12.5").getRoundedAmount().amount)
        val amount = Amount.of(3)
        assertSame(amount, Value.of(amount).getAmount())
        assertSame(amount, Value.of(amount).getRoundedAmount())
        assertTrue(Value.of("abc").getAmount().isEmpty)
        assertTrue(Value.EMPTY.getRoundedAmount().isEmpty)
    }

    @ParameterizedTest
    @MethodSource("generator for isNumeric accepts amounts and trims strings but rejects signs other than minus")
    fun `isNumeric accepts amounts and trims strings but rejects signs other than minus`(data: Any, expected: Boolean) {
        assertEquals(expected, Value.of(data).isNumeric)
    }

    @Test
    fun `asBoolean treats empty values as the default and parses true and false case insensitively`() {
        assertTrue(Value.of(" TRUE ").asBoolean())
        assertFalse(Value.of("False").asBoolean(true))
        assertTrue(Value.of(Amount.NOTHING).asBoolean(true))
        assertTrue(Value.EMPTY.asBoolean(true))
        assertFalse(Value.EMPTY.asBoolean())
    }

    @ParameterizedTest
    @MethodSource("generator for coerce converts into numeric types and rounds doubles for integral targets")
    fun `coerce converts into numeric types and rounds doubles for integral targets`(
        data: Any,
        type: Class<Any>,
        defaultValue: Any?,
        expected: Any
    ) {
        assertEquals(expected, Value.of(data).coerce(type, defaultValue))
    }

    @Test
    fun `coerce converts into amounts with the default scale`() {
        assertEquals(BigDecimal("2.00000"), Value.of(2).coerce(Amount::class.java, null)!!.amount)
    }

    @ParameterizedTest
    @MethodSource("generator for coerce returns the default for empty values and assignable data as it is")
    fun `coerce returns the default for empty values and assignable data as it is`(
        data: Any?,
        type: Class<Any>,
        defaultValue: Any?,
        expected: Any
    ) {
        assertEquals(expected, Value.of(data).coerce(type, defaultValue))
    }

    @Test
    fun `coerce returns assignable collections as the same instance`() {
        val list = listOf(1)
        assertSame(list, Value.of(list).coerce(List::class.java, null))
    }

    @ParameterizedTest
    @MethodSource("generator for coerce converts temporal values and parses machine formatted dates")
    fun `coerce converts temporal values and parses machine formatted dates`(
        data: Any,
        type: Class<Any>,
        expected: Any
    ) {
        assertEquals(expected, Value.of(data).coerce(type, null))
    }

    @ParameterizedTest
    @MethodSource("generator for coerce resolves enum constants by name and falls back to the upper-cased name")
    fun `coerce resolves enum constants by name and falls back to the upper-cased name`(
        data: Any,
        defaultValue: TimeUnit?,
        expected: TimeUnit
    ) {
        assertEquals(expected, Value.of(data).coerce(TimeUnit::class.java, defaultValue))
    }

    @Test
    fun `coerce falls back to the default for unparseable strings and rejects other unknown conversions`() {
        assertEquals(LocalDate.MIN, Value.of("not a date").coerce(LocalDate::class.java, LocalDate.MIN))
        assertEquals(Locale.GERMAN, Value.of("de").coerce(Locale::class.java, Locale.GERMAN))
        assertFailsWith<IllegalArgumentException> { Value.of(42).coerce(Locale::class.java, null) }
    }

    @Test
    fun `string accessors trim strings unless the raw string is requested`() {
        assertEquals("x", Value.of(" x ").getString())
        assertEquals("x", Value.of(" x ").asString())
        assertEquals("x", Value.of(" x ").toString())
        assertEquals(" x ", Value.of(" x ").getRawString())
        assertEquals("42", Value.of(42).getRawString())
        assertNull(Value.EMPTY.getString())
        assertNull(Value.EMPTY.getRawString())
        assertNull(Value.of(Amount.NOTHING).getString())
        assertEquals("default", Value.of(Amount.NOTHING).asString("default"))
        assertEquals("default", Value.EMPTY.asString("default"))
        assertEquals("", Value.EMPTY.asString())
    }

    @ParameterizedTest
    @MethodSource("generator for asStringList converts collections element-wise and wraps everything else")
    fun `asStringList converts collections element-wise and wraps everything else`(data: Any?, expected: List<String>) {
        assertEquals(expected, Value.of(data).asStringList())
    }

    @ParameterizedTest
    @MethodSource("generator for asSmartRoundedString drops the fraction of integral doubles and big decimals")
    fun `asSmartRoundedString drops the fraction of integral doubles and big decimals`(data: Any?, expected: String) {
        assertEquals(expected, Value.of(data).asSmartRoundedString())
    }

    @Test
    fun `replaceEmptyWithNull only replaces empty strings while replaceWhitespaceWithNull also replaces blank ones`() {
        assertSame(Value.EMPTY, Value.of("").replaceEmptyWithNull())
        val blank = Value.of("  ")
        assertSame(blank, blank.replaceEmptyWithNull())
        assertSame(Value.EMPTY, blank.replaceWhitespaceWithNull())
        val padded = Value.of(" x ")
        assertSame(padded, padded.replaceWhitespaceWithNull())
        assertEquals(" x ", padded.replaceWhitespaceWithNull().getRawString())
    }

    @Test
    fun `append and prepend treat a null separator as empty`() {
        assertEquals("ab", Value.of("a").append(null, "b").asString())
        assertEquals("ab", Value.of("a").tryAppend(null, "b").asString())
        assertEquals("ab", Value.of("b").prepend(null, "a").asString())
    }

    @Test
    fun `prepend properly handles empty and null`() {
        assertEquals("a-b", Value.of("b").prepend("-", "a").asString())
        assertEquals("a", Value.EMPTY.prepend("-", "a").asString())
        val value = Value.of("b")
        assertSame(value, value.prepend("-", ""))
        assertSame(value, value.prepend("-", null))
    }

    @Test
    fun `eat consumes the value chunk by chunk`() {
        val value = Value.of("abcdefg")
        assertEquals("abc", value.eat(3))
        assertEquals("def", value.eat(3))
        assertEquals("g", value.eat(3))
        assertTrue(value.isEmptyString)
        assertEquals("", value.eat(3))
    }

    @Test
    fun `eat leaves an empty value behind when exactly the remaining characters are consumed`() {
        val value = Value.of("abc")
        assertEquals("abc", value.eat(3))
        assertTrue(value.isEmptyString)
    }

    @Test
    fun `trim and trimmed strip surrounding whitespace`() {
        assertEquals("x", Value.of(" x ").trim())
        assertEquals("", Value.EMPTY.trim())
        assertEquals("x", Value.of(" x ").trimmed().getRawString())
        assertSame(Value.EMPTY, Value.EMPTY.trimmed())
    }

    @ParameterizedTest
    @MethodSource("generator for left handles lengths beyond the string and empty values")
    fun `left handles lengths beyond the string and empty values`(data: Any, length: Int, expected: String) {
        assertEquals(expected, Value.of(data).left(length))
    }

    @ParameterizedTest
    @MethodSource("generator for right handles lengths beyond the string and empty values")
    fun `right handles lengths beyond the string and empty values`(data: Any, length: Int, expected: String) {
        assertEquals(expected, Value.of(data).right(length))
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        afterLast   | abc
        beforeLast  | abc
        afterFirst  | abc
        beforeFirst | abc
        afterLast   |
        beforeFirst |
        afterLast   | abc.
        beforeFirst | .abc"""
    )
    fun `separator based extraction yields an empty string if the separator or the value is missing`(
        method: String,
        input: String?
    ) {
        val value = Value.of(input)
        val extracted = when (method) {
            "afterLast" -> value.afterLast(".")
            "beforeLast" -> value.beforeLast(".")
            "afterFirst" -> value.afterFirst(".")
            "beforeFirst" -> value.beforeFirst(".")
            else -> throw IllegalArgumentException(method)
        }
        assertEquals("", extracted)
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        abcdef | 1  | 3   | bc
        abcdef | 2  | 100 | cdef
        abcdef | 6  | 8   | ''
        abcdef | 10 | 12  | ''
               | 0  | 1   | ''"""
    )
    fun `substring clamps the end index and yields an empty string for a start beyond the end`(
        input: String?,
        start: Int,
        end: Int,
        expected: String
    ) {
        assertEquals(expected, Value.of(input).substring(start, end))
    }

    @ParameterizedTest
    @MethodSource("generator for length counts the characters of the trimmed string representation")
    fun `length counts the characters of the trimmed string representation`(data: Any?, expected: Int) {
        assertEquals(expected, Value.of(data).length())
    }

    @Test
    fun `case conversions work on the string representation and keep empty values empty`() {
        assertEquals("ABC", Value.of("aBc").toUpperCase())
        assertEquals("abc", Value.of("aBc").toLowerCase())
        assertEquals("ABC", Value.of("aBc").upperCase().asString())
        assertEquals("abc", Value.of("aBc").lowerCase().asString())
        assertEquals("", Value.EMPTY.toUpperCase())
        assertEquals("", Value.EMPTY.toLowerCase())
        assertSame(Value.EMPTY, Value.EMPTY.upperCase())
        assertSame(Value.EMPTY, Value.EMPTY.lowerCase())
    }

    @Test
    fun `replace returns a new value and leaves the original untouched`() {
        val original = Value.of("a.b.c")
        assertEquals("a-b-c", original.replace(".", "-").asString())
        assertEquals("a.b.c", original.asString())
        assertEquals(" b ", Value.of(" a ").replace("a", "b").getRawString())
        assertSame(Value.EMPTY, Value.EMPTY.replace("a", "b"))
    }

    @Test
    fun `regExReplace replaces all matches of the pattern`() {
        assertEquals("a#b#", Value.of("a1b22").regExReplace("\\d+", "#").asString())
        assertEquals("x-1", Value.of("1-x").regExReplace("(\\d)-(\\w)", "$2-$1").asString())
        assertTrue(Value.EMPTY.regExReplace("a", "b").isNull)
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        startsWith | ' abc ' | ab | true
        endsWith   | ' abc ' | bc | true
        contains   | ' abc ' | b  | true
        contains   | abc     | x  | false
        startsWith |         | a  | false
        endsWith   |         | a  | false
        contains   |         | a  | false"""
    )
    fun `startsWith, endsWith and contains check the trimmed string representation`(
        method: String,
        input: String?,
        argument: String,
        expected: Boolean
    ) {
        val value = Value.of(input)
        val matches = when (method) {
            "startsWith" -> value.startsWith(argument)
            "endsWith" -> value.endsWith(argument)
            "contains" -> value.contains(argument)
            else -> throw IllegalArgumentException(method)
        }
        assertEquals(expected, matches)
    }

    @Test
    fun `of returns EMPTY for null and does not wrap values twice`() {
        assertSame(Value.EMPTY, Value.of(null))
        val value = Value.of("x")
        assertSame(value, Value.of(value))
    }

    @ParameterizedTest
    @MethodSource("generator for indexOf picks elements of lists and other collections and is empty outside the bounds")
    fun `indexOf picks elements of lists and other collections and is empty outside the bounds`(
        index: Int,
        collection: Collection<*>?,
        expected: String?
    ) {
        assertEquals(expected, Value.indexOf(index, collection).get())
    }

    @ParameterizedTest
    @MethodSource("generator for indexOf picks elements of arrays and is empty outside the bounds")
    fun `indexOf picks elements of arrays and is empty outside the bounds`(
        index: Int,
        array: Array<Any>?,
        expected: String?
    ) {
        assertEquals(expected, Value.indexOf(index, array).get())
    }

    @ParameterizedTest
    @MethodSource("generator for isNull treats an empty amount as null but not an empty string")
    fun `isNull treats an empty amount as null but not an empty string`(data: Any?, expected: Boolean) {
        assertEquals(expected, Value.of(data).isNull)
    }

    @Test
    fun `get returns the wrapped data or the default`() {
        assertEquals(1, Value.of(1).get())
        assertNull(Value.EMPTY.get())
        assertEquals(1, Value.of(1).get("default"))
        assertEquals("default", Value.EMPTY.get("default"))
        assertEquals("x", Value.of("x").get(String::class.java, "default"))
        assertEquals("default", Value.of(1).get(String::class.java, "default"))
        assertEquals("default", Value.EMPTY.get(String::class.java, "default"))
    }

    @Test
    fun `first unwraps the first element of a collection and returns other values as they are`() {
        assertEquals("a", Value.of(listOf("a", "b")).first().asString())
        assertSame(Value.EMPTY, Value.of(emptyList<String>()).first())
        val value = Value.of("x")
        assertSame(value, value.first())
    }

    @Test
    fun `ifFilled and ifPresent only invoke their consumer for filled values`() {
        val seen = mutableListOf<String>()
        val filled = Value.of("x")
        assertSame(filled, filled.ifFilled { seen.add("consumer " + it.asString()) })
        assertSame(filled, filled.ifPresent { seen.add("callback " + it.asString()) })
        assertSame(Value.EMPTY, Value.EMPTY.ifFilled { seen.add("consumer empty") })
        assertSame(Value.EMPTY, Value.EMPTY.ifPresent { seen.add("callback empty") })

        assertEquals(listOf("consumer x", "callback x"), seen)
    }

    @Test
    fun `ifFilled and ifPresent with an extractor hand the extracted value to the consumer`() {
        val seen = mutableListOf<Int>()
        Value.of("42").ifFilled({ it.asInt(0) }, { seen.add(it) })
        Value.of("43").ifPresent({ it.asInt(0) }, { seen.add(it) })
        Value.EMPTY.ifFilled({ it.asInt(0) }, { seen.add(it) })
        Value.EMPTY.ifPresent({ it.asInt(0) }, { seen.add(it) })

        assertEquals(listOf(42, 43), seen)
    }

    @Test
    fun `ifPresent passes exceptions of the callback on to the caller`() {
        assertFailsWith<IOException> { Value.of("x").ifPresent { throw IOException("expected") } }
    }

    @Test
    fun `replaceEmptyWith and replaceIfEmpty only replace empty values`() {
        val filled = Value.of("x")
        assertSame(filled, filled.replaceEmptyWith("y"))
        assertEquals("y", Value.EMPTY.replaceEmptyWith("y").asString())
        assertEquals("y", Value.of("").replaceEmptyWith("y").asString())
        assertSame(filled, filled.replaceIfEmpty { throw IllegalStateException("Must not be called") })
        assertEquals("y", Value.EMPTY.replaceIfEmpty { "y" }.asString())
    }

    @Test
    fun `map and flatMap apply the mapper to filled values`() {
        assertEquals(Optional.of(3), Value.of("abc").map { it.length() })
        assertFalse(Value.of("abc").map<String?> { null }.isPresent)
        assertEquals(Optional.of("ABC"), Value.of("abc").flatMap { Optional.of(it.toUpperCase()) })
    }

    @ParameterizedTest
    @MethodSource("generator for asOptional is empty for empty or mismatching values")
    fun `asOptional is empty for empty or mismatching values`(data: Any?, expected: Optional<String>) {
        assertEquals(expected, Value.of(data).asOptional(String::class.java))
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        12 | 12
        x  |"""
    )
    fun `asOptionalInt is empty for values which are not integral`(input: String, expected: Int?) {
        assertEquals(Optional.ofNullable(expected), Value.of(input).asOptionalInt())
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        ' x ' | x
        ''    |
              |"""
    )
    fun `asOptionalString trims strings and is empty for empty values`(input: String?, expected: String?) {
        assertEquals(Optional.ofNullable(expected), Value.of(input).asOptionalString())
    }

    @ParameterizedTest
    @MethodSource("generator for asEnum resolves constants by their exact trimmed name")
    fun `asEnum resolves constants by their exact trimmed name`(data: Any?, expected: TimeUnit?) {
        assertEquals(expected, Value.of(data).asEnum(TimeUnit::class.java))
    }

    @Test
    fun `getEnum wraps the constant resolved by its exact name into an optional`() {
        assertEquals(Optional.of(TimeUnit.DAYS), Value.of("DAYS").getEnum(TimeUnit::class.java))
        assertEquals(Optional.empty(), Value.of("unknown").getEnum(TimeUnit::class.java))
    }

    @Test
    fun `is checks whether the wrapped data is assignable to one of the given classes`() {
        assertTrue(Value.of("x").`is`(Number::class.java, CharSequence::class.java))
        assertFalse(Value.of(1).`is`(String::class.java))
        assertFalse(Value.EMPTY.`is`(Any::class.java))
    }

    @Test
    fun `equals compares the wrapped data and unwraps other values`() {
        assertEquals(Value.of("a"), Value.of("a"))
        assertTrue(Value.of("a").equals("a"))
        assertTrue(Value.EMPTY.equals(null))
        assertFalse(Value.EMPTY.equals("a"))
        assertNotEquals(Value.of("a"), Value.of("b"))
        assertNotEquals(Value.of("a"), Value.EMPTY)
        assertEquals("a".hashCode(), Value.of("a").hashCode())
        assertEquals(0, Value.EMPTY.hashCode())
    }

    @Test
    fun `in and notIn check the wrapped data against the given candidates`() {
        assertTrue(Value.of("a").`in`("b", "a"))
        assertFalse(Value.of("a").`in`("b", null))
        assertTrue(Value.EMPTY.`in`("b", null))
        assertFalse(Value.EMPTY.`in`("b"))
        assertTrue(Value.of("a").notIn("b", "c"))
        assertFalse(Value.of("a").notIn("a"))
    }

    @ParameterizedTest
    @MethodSource("generator for equalsIgnoreCase compares the trimmed string representations ignoring case")
    fun `equalsIgnoreCase compares the trimmed string representations ignoring case`(
        data: Any?,
        other: Any?,
        expected: Boolean
    ) {
        assertEquals(expected, Value.of(data).equalsIgnoreCase(other))
    }

    @ParameterizedTest
    @MethodSource("generator for asInstantOfEpochSeconds interprets numbers and numeric strings as seconds and rejects negative input")
    fun `asInstantOfEpochSeconds interprets numbers and numeric strings as seconds and rejects negative input`(
        data: Any,
        defaultValue: Instant?,
        expected: Instant
    ) {
        assertEquals(expected, Value.of(data).asInstantOfEpochSeconds(defaultValue))
    }

    @ParameterizedTest
    @MethodSource("generator for asInstantOfEpochMillis interprets numbers as milliseconds and rejects invalid or empty input")
    fun `asInstantOfEpochMillis interprets numbers as milliseconds and rejects invalid or empty input`(
        data: Any?,
        defaultValue: Instant?,
        expected: Instant
    ) {
        assertEquals(expected, Value.of(data).asInstantOfEpochMillis(defaultValue))
    }

    @Test
    fun `epoch conversions to local date times use the system time zone`() {
        val fallback = LocalDateTime.MIN

        assertEquals(
            LocalDateTime.ofInstant(INSTANT, ZoneId.systemDefault()),
            Value.of(INSTANT.toEpochMilli()).asLocalDateTimeOfEpochMillis(null)
        )
        assertEquals(
            LocalDateTime.ofInstant(Instant.ofEpochSecond(INSTANT.epochSecond), ZoneId.systemDefault()),
            Value.of(INSTANT.epochSecond).asLocalDateTimeOfEpochSeconds(null)
        )
        assertEquals(fallback, Value.of("x").asLocalDateTimeOfEpochMillis(fallback))
        assertEquals(fallback, Value.of(-5).asLocalDateTimeOfEpochSeconds(fallback))
    }

    @Test
    fun `tryParseLocalDate parses strings with the given formatter and otherwise returns the value itself`() {
        val formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

        assertEquals(LocalDate.of(2024, 3, 15), Value.of("15.03.2024").tryParseLocalDate(formatter).get())
        val localDate = LocalDate.of(2024, 3, 15)
        assertEquals(localDate, Value.of(localDate.atStartOfDay()).tryParseLocalDate(formatter).get())

        val invalid = Value.of("2024-03-15")
        assertSame(invalid, invalid.tryParseLocalDate(formatter))
        assertSame(invalid, invalid.tryParseLocalDate(null as DateTimeFormatter?))
        assertSame(invalid, invalid.tryParseLocalDate(""))
        assertSame(Value.EMPTY, Value.EMPTY.tryParseLocalDate(formatter))
    }

    @Test
    fun `date conversions use the default time zone rather than UTC`() {
        val originalZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
        try {
            // 10:15:30.123 UTC is 15:45:30.123 in India (UTC+05:30)...
            assertEquals(LocalTime.of(15, 45, 30, 123_000_000), Value.of(INSTANT).asLocalTime(null))
            assertEquals(
                LocalDateTime.of(2024, 3, 15, 15, 45, 30, 123_000_000),
                Value.of(Date.from(INSTANT)).asLocalDateTime(null)
            )
            assertEquals(
                LocalDateTime.of(2024, 3, 15, 15, 45, 30, 123_000_000),
                Value.of(INSTANT.toEpochMilli()).asLocalDateTime(null)
            )
            assertEquals(ZoneId.of("Asia/Kolkata"), Value.of(INSTANT).asZonedDateTime(null)?.zone)
            assertEquals(
                LocalDateTime.of(2024, 3, 15, 15, 45, 30, 123_000_000),
                Value.of(INSTANT).asZonedDateTime(null)?.toLocalDateTime()
            )
        } finally {
            TimeZone.setDefault(originalZone)
        }
    }

    @ParameterizedTest(name = "\"{0}\" as {1} with default {2}")
    @MethodSource("generator for coerce returns the default for numeric targets if the value cannot be converted")
    fun `coerce returns the default for numeric targets if the value cannot be converted`(
        data: String,
        type: Class<Any>,
        defaultValue: Any?
    ) {
        assertSame(defaultValue, Value.of(data).coerce(type, defaultValue))
    }

    @ParameterizedTest(name = "\"{0}\" with default {1} is {2}")
    @CsvSource(
        delimiter = '|', nullValues = ["null"], textBlock = """
        nope  | DAYS | DAYS
        nope  | null | null
        hours | DAYS | HOURS"""
    )
    fun `coerce returns the default for unknown enum constants`(
        data: String,
        defaultValue: TimeUnit?,
        expected: TimeUnit?
    ) {
        assertEquals(expected, Value.of(data).coerce(TimeUnit::class.java, defaultValue))
    }

    @Test
    fun `coerce upper-cases enum names independently of the default locale`() {
        val originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
        try {
            assertEquals(TimeUnit.MINUTES, Value.of("minutes").coerce(TimeUnit::class.java, null))
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @ParameterizedTest(name = "right({0}) of \"abc\" is \"{1}\"")
    @CsvSource(
        delimiter = '|', textBlock = """
        -5 | ''
        -3 | ''
        -2 | a"""
    )
    fun `right with a negative length yields an empty string if the value is too short`(length: Int, expected: String) {
        assertEquals(expected, Value.of("abc").right(length))
    }

    @Test
    fun `left and right omit everything for the smallest possible negative length`() {
        assertEquals("", Value.of("abc").left(Int.MIN_VALUE))
        assertEquals("", Value.of("abc").right(Int.MIN_VALUE))
    }

    @Test
    fun `regExReplace returns a new value and leaves the original untouched`() {
        val original = Value.of("a1b22")
        val replaced = original.regExReplace("\\d+", "#")
        assertEquals("a#b#", replaced.asString())
        assertEquals("a1b22", original.asString())
        assertSame(Value.EMPTY, Value.EMPTY.regExReplace("a", "b"))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for date conversions keep the sub-millisecond precision of timestamps")
    fun `date conversions keep the sub-millisecond precision of timestamps`(
        conversion: (Value) -> Any?,
        expected: Any
    ) {
        val timestamp = Timestamp.from(INSTANT)
        timestamp.nanos = 123_456_789

        assertEquals(expected, conversion(Value.of(timestamp)))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for date conversions accept sql times")
    fun `date conversions accept sql times`(conversion: (Value) -> Any?, expected: Any) {
        assertEquals(expected, conversion(Value.of(Time(INSTANT.toEpochMilli()))))
    }

    /**
     * Holds the fixed point in time which the date conversion tests revolve around, and the argument sources of the
     * parameterized tests.
     */
    companion object {
        /**
         * A fixed point in time with a millisecond fraction, so that lost precision would be detected.
         */
        private val INSTANT: Instant = Instant.parse("2024-03-15T10:15:30.123Z")

        @JvmStatic
        private fun `generator for asLocalDate converts instants and legacy date types using the system time zone`(): List<Arguments> {
            return legacyTemporalValues().toTypeNamedArguments()
        }

        @JvmStatic
        private fun `generator for asLocalDateTime converts instants and legacy date types using the system time zone`(): List<Arguments> {
            return legacyTemporalValues().toTypeNamedArguments()
        }

        @JvmStatic
        private fun `generator for asLocalTime converts instants and legacy date types using the system time zone`(): List<Arguments> {
            return legacyTemporalValues().toTypeNamedArguments()
        }

        @JvmStatic
        private fun `generator for asZonedDateTime converts instants and legacy date types using the system time zone`(): List<Arguments> {
            return legacyTemporalValues().toTypeNamedArguments()
        }

        @JvmStatic
        private fun `generator for asInstant converts legacy date types to the same point in time`(): List<Arguments> {
            return legacyTemporalValues().toTypeNamedArguments()
        }

        @JvmStatic
        private fun `generator for asDouble converts numbers and numeric strings and falls back to the default otherwise`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(1.5, 0.0, 1.5),
                Arguments.of(2, 0.0, 2.0),
                Arguments.of(Amount.of(4.5), 0.0, 4.5),
                Arguments.of(" 3.25 ", 0.0, 3.25),
                Arguments.of("abc", 7.0, 7.0),
                Arguments.of(null, 7.0, 7.0),
                Arguments.of(Named.of("Amount.NOTHING", Amount.NOTHING), 7.0, 7.0)
            )
        }

        @JvmStatic
        private fun `generator for asInt truncates decimals and rejects strings which are not integral`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(2.9, 2),
                Arguments.of(-2.9, -2),
                Arguments.of(" 42 ", 42),
                Arguments.of("2.5", 0),
                Arguments.of("3000000000", 0)
            )
        }

        @JvmStatic
        private fun `generator for getBigDecimal converts amounts and longs and parses strings with unlimited precision`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(Amount.of(2.5), BigDecimal("2.50000")),
                Arguments.of(5L, BigDecimal.valueOf(5L)),
                Arguments.of(" 1,5 ", BigDecimal("1.5")),
                Arguments.of("0.1234567890123456789", BigDecimal("0.1234567890123456789")),
                Arguments.of(Named.of("Amount.NOTHING", Amount.NOTHING), null),
                Arguments.of(null, null)
            )
        }

        @JvmStatic
        private fun `generator for isNumeric accepts amounts and trims strings but rejects signs other than minus`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(Amount.of(1), true),
                Arguments.of(" 12 ", true),
                Arguments.of("+12", false),
                Arguments.of("1e3", false)
            )
        }

        @JvmStatic
        private fun `generator for coerce converts into numeric types and rounds doubles for integral targets`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(2.6, Int::class.java, 0, 3),
                Arguments.of(2.6, Int::class.javaObjectType, 0, 3),
                Arguments.of(2.6, Long::class.java, 0L, 3L),
                Arguments.of("42", Int::class.java, 0, 42),
                Arguments.of(42, Long::class.javaObjectType, 0L, 42L),
                Arguments.of("1,5", BigDecimal::class.java, null, BigDecimal("1.5")),
                Arguments.of("1.5", Double::class.java, 0.0, 1.5)
            )
        }

        @JvmStatic
        private fun `generator for coerce returns the default for empty values and assignable data as it is`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(null, Int::class.java, 5, 5),
                Arguments.of(null, String::class.java, "fallback", "fallback"),
                Arguments.of(" padded ", String::class.java, null, " padded "),
                Arguments.of(42, String::class.java, null, "42")
            )
        }

        @JvmStatic
        private fun `generator for coerce converts temporal values and parses machine formatted dates`(): Stream<Arguments> {
            val localDateTime = LocalDateTime.of(2024, 3, 15, 10, 15, 30)
            return Stream.of(
                Arguments.of(localDateTime, LocalDate::class.java, localDateTime.toLocalDate()),
                Arguments.of(localDateTime, LocalTime::class.java, localDateTime.toLocalTime()),
                Arguments.of(
                    INSTANT,
                    LocalDateTime::class.java,
                    LocalDateTime.ofInstant(INSTANT, ZoneId.systemDefault())
                ),
                Arguments.of(INSTANT, ZonedDateTime::class.java, INSTANT.atZone(ZoneId.systemDefault())),
                Arguments.of("2024-03-15", LocalDate::class.java, LocalDate.of(2024, 3, 15))
            )
        }

        @JvmStatic
        private fun `generator for coerce resolves enum constants by name and falls back to the upper-cased name`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("SECONDS", null, TimeUnit.SECONDS),
                Arguments.of("seconds", null, TimeUnit.SECONDS),
                Arguments.of(TimeUnit.SECONDS, null, TimeUnit.SECONDS),
                Arguments.of("", TimeUnit.DAYS, TimeUnit.DAYS)
            )
        }

        @JvmStatic
        private fun `generator for asStringList converts collections element-wise and wraps everything else`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(listOf(1, 2), listOf("1", "2")),
                Arguments.of(" x ", listOf("x")),
                Arguments.of(null, emptyList<String>()),
                Arguments.of(Named.of("Amount.NOTHING", Amount.NOTHING), emptyList<String>())
            )
        }

        @JvmStatic
        private fun `generator for asSmartRoundedString drops the fraction of integral doubles and big decimals`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(12.0, "12"),
                Arguments.of(BigDecimal("3.000"), "3"),
                Arguments.of(" x ", "x"),
                Arguments.of(null, "")
            )
        }

        @JvmStatic
        private fun `generator for left handles lengths beyond the string and empty values`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("abc", -5, ""),
                Arguments.of("abc", 3, "abc"),
                Arguments.of(Named.of("Amount.NOTHING", Amount.NOTHING), 2, "")
            )
        }

        @JvmStatic
        private fun `generator for right handles lengths beyond the string and empty values`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("abc", 3, "abc"),
                Arguments.of(Named.of("Amount.NOTHING", Amount.NOTHING), 2, "")
            )
        }

        @JvmStatic
        private fun `generator for length counts the characters of the trimmed string representation`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("abc", 3),
                Arguments.of(" abc ", 3),
                Arguments.of(42, 2),
                Arguments.of(null, 0)
            )
        }

        @JvmStatic
        private fun `generator for indexOf picks elements of lists and other collections and is empty outside the bounds`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(1, listOf("a", "b"), "b"),
                Arguments.of(1, Named.of("LinkedHashSet [a, b]", linkedSetOf("a", "b")), "b"),
                Arguments.of(2, listOf("a", "b"), null),
                Arguments.of(-1, listOf("a", "b"), null),
                Arguments.of(0, null, null)
            )
        }

        @JvmStatic
        private fun `generator for indexOf picks elements of arrays and is empty outside the bounds`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(1, arrayOf("a", "b"), "b"),
                Arguments.of(2, arrayOf("a", "b"), null),
                Arguments.of(-1, arrayOf("a", "b"), null),
                Arguments.of(0, null, null)
            )
        }

        @JvmStatic
        private fun `generator for isNull treats an empty amount as null but not an empty string`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(null, true),
                Arguments.of(Named.of("Amount.NOTHING", Amount.NOTHING), true),
                Arguments.of("", false),
                Arguments.of(0, false)
            )
        }

        @JvmStatic
        private fun `generator for asOptional is empty for empty or mismatching values`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("x", Optional.of("x")),
                Arguments.of(1, Optional.empty<String>()),
                Arguments.of(null, Optional.empty<String>())
            )
        }

        @JvmStatic
        private fun `generator for asEnum resolves constants by their exact trimmed name`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("SECONDS", TimeUnit.SECONDS),
                Arguments.of(" SECONDS ", TimeUnit.SECONDS),
                Arguments.of(TimeUnit.SECONDS, TimeUnit.SECONDS),
                Arguments.of("seconds", null),
                Arguments.of(null, null)
            )
        }

        @JvmStatic
        private fun `generator for equalsIgnoreCase compares the trimmed string representations ignoring case`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("Abc", "aBC", true),
                Arguments.of(" x ", "X", true),
                Arguments.of(42, 42, true),
                Arguments.of("x", "y", false),
                Arguments.of(null, "", true),
                Arguments.of(null, null, true),
                Arguments.of("x", null, false)
            )
        }

        @JvmStatic
        private fun `generator for asInstantOfEpochSeconds interprets numbers and numeric strings as seconds and rejects negative input`(): Stream<Arguments> {
            val seconds = INSTANT.epochSecond
            return Stream.of(
                Arguments.of(seconds, null, Instant.ofEpochSecond(seconds)),
                Arguments.of(seconds.toString(), null, Instant.ofEpochSecond(seconds)),
                Arguments.of(-1, Instant.EPOCH, Instant.EPOCH)
            )
        }

        @JvmStatic
        private fun `generator for asInstantOfEpochMillis interprets numbers as milliseconds and rejects invalid or empty input`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(INSTANT.toEpochMilli(), null, INSTANT),
                Arguments.of("x", Instant.EPOCH, Instant.EPOCH),
                Arguments.of(null, Instant.EPOCH, Instant.EPOCH)
            )
        }

        @JvmStatic
        private fun `generator for coerce returns the default for numeric targets if the value cannot be converted`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("abc", Int::class.javaObjectType, 5),
                Arguments.of("abc", Int::class.java, 5),
                Arguments.of("abc", Long::class.javaObjectType, 7L),
                Arguments.of("abc", Long::class.java, 7L),
                Arguments.of("abc", BigDecimal::class.java, BigDecimal.ONE),
                Arguments.of("abc", Amount::class.java, Amount.ONE),
                Arguments.of("", Int::class.javaObjectType, 5),
                Arguments.of("abc", Int::class.javaObjectType, null),
                Arguments.of("abc", Amount::class.java, null)
            )
        }

        @JvmStatic
        private fun `generator for date conversions keep the sub-millisecond precision of timestamps`(): Stream<Arguments> {
            val expected = INSTANT.plusNanos(456_789)
            val zone = ZoneId.systemDefault()
            return Stream.of(
                Arguments.of(Named.of("asInstant", { value: Value -> value.asInstant(null) }), expected),
                Arguments.of(
                    Named.of("asZonedDateTime", { value: Value -> value.asZonedDateTime(null) }),
                    expected.atZone(zone)
                ),
                Arguments.of(
                    Named.of("asLocalDateTime", { value: Value -> value.asLocalDateTime(null) }),
                    LocalDateTime.ofInstant(expected, zone)
                ),
                Arguments.of(
                    Named.of("asLocalTime", { value: Value -> value.asLocalTime(null) }),
                    LocalTime.ofInstant(expected, zone)
                ),
                Arguments.of(
                    Named.of(
                        "coerce to LocalDateTime",
                        { value: Value -> value.coerce(LocalDateTime::class.java, null) }),
                    LocalDateTime.ofInstant(expected, zone)
                )
            )
        }

        @JvmStatic
        private fun `generator for date conversions accept sql times`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    Named.of("asLocalTime", { value: Value -> value.asLocalTime(null) }),
                    LocalTime.ofInstant(INSTANT, ZoneId.systemDefault())
                ),
                Arguments.of(Named.of("asInstant", { value: Value -> value.asInstant(null) }), INSTANT)
            )
        }

        /**
         * Provides the same point in time ([INSTANT]) in all non-java.time representations which the date
         * conversions of [Value] accept.
         */
        private fun legacyTemporalValues(): List<Any> {
            val calendar = Calendar.getInstance()
            calendar.timeInMillis = INSTANT.toEpochMilli()
            return listOf(
                INSTANT,
                Date.from(INSTANT),
                calendar,
                java.sql.Date(INSTANT.toEpochMilli()),
                Timestamp.from(INSTANT),
                INSTANT.toEpochMilli()
            )
        }

        /**
         * Wraps each value into test arguments which are named after the fully qualified name of its type, so that
         * types sharing a simple name (like java.util.Date and java.sql.Date) remain distinguishable.
         */
        private fun List<Any>.toTypeNamedArguments(): List<Arguments> {
            return map { Arguments.of(Named.of(it.javaClass.name, it)) }
        }
    }
}
