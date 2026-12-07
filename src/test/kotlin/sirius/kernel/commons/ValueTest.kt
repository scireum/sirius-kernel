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
import org.junit.jupiter.params.provider.MethodSource
import sirius.kernel.nls.NLS
import java.math.BigDecimal
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Calendar
import java.util.Date
import java.util.Optional
import kotlin.test.assertEquals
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
        assertEquals(LocalDate.of(2018, 9, 21), Value.of(1537539103268).asLocalDate(null))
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
            return legacyTemporalValues().filter { it !is Long }.toTypeNamedArguments()
        }

        @JvmStatic
        private fun `generator for asInstant converts legacy date types to the same point in time`(): List<Arguments> {
            return legacyTemporalValues().filter { it !is Long }.toTypeNamedArguments()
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
