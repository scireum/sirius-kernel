/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.commons

import org.junit.jupiter.api.Named.named
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream
import kotlin.math.sign
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Tests the [ComparableTuple] class.
 */
class ComparableTupleTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for create factories fill the given components and leave the rest null")
    fun `create factories fill the given components and leave the rest null`(
        tuple: ComparableTuple<String, Int>,
        expectedFirst: String?,
        expectedSecond: Int?
    ) {
        assertEquals(expectedFirst, tuple.first)
        assertEquals(expectedSecond, tuple.second)
    }

    @ParameterizedTest(name = "({0}, {1}) compared to ({2}, {3}) has sign {4}")
    @CsvSource(
        delimiter = '|', textBlock = """
        A | 2 | B | 1 | -1
        B | 1 | A | 2 |  1
        A | 1 | A | 2 |  0"""
    )
    fun `compareTo orders by the first component only`(
        first: String,
        second: Int,
        otherFirst: String,
        otherSecond: Int,
        expectedSign: Int
    ) {
        assertEquals(
            expectedSign,
            ComparableTuple.create(first, second).compareTo(ComparableTuple.create(otherFirst, otherSecond)).sign
        )
    }

    @ParameterizedTest(name = "({0}, {1}) compared to ({2}, {3}) has sign {4}")
    @CsvSource(
        delimiter = '|', nullValues = ["null"], textBlock = """
        null | 1 | A    | 1 | -1
        A    | 1 | null | 1 |  1
        null | 1 | null | 2 |  0"""
    )
    fun `compareTo sorts null first components before all others`(
        first: String?,
        second: Int,
        otherFirst: String?,
        otherSecond: Int,
        expectedSign: Int
    ) {
        assertEquals(
            expectedSign,
            ComparableTuple.create(first, second).compareTo(ComparableTuple.create(otherFirst, otherSecond)).sign
        )
    }

    @ParameterizedTest(name = "({0}, {1})")
    @CsvSource(
        delimiter = '|', nullValues = ["null"], textBlock = """
        A    | 1
        null | null"""
    )
    fun `compareTo sorts a null tuple before any tuple`(first: String?, second: Int?) {
        assertEquals(1, ComparableTuple.create(first, second).compareTo(null))
    }

    @Test
    fun `sorting a list orders by the first component`() {
        val sorted = listOf(
            ComparableTuple.create("C", 1),
            ComparableTuple.create<String, Int>(null, 2),
            ComparableTuple.create("A", 3)
        ).sorted()
        assertEquals(listOf(null, "A", "C"), Tuple.firsts(sorted))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for equals is consistent with compareTo and ignores the second component")
    fun `equals is consistent with compareTo and ignores the second component`(
        tuple: ComparableTuple<String, Int>,
        other: Any?,
        expected: Boolean
    ) {
        assertEquals(expected, tuple.equals(other))
    }

    @Test
    fun `hashCode depends on the first component only`() {
        assertEquals(ComparableTuple.create("A", 1).hashCode(), ComparableTuple.create("A", 2).hashCode())
        assertEquals(0, ComparableTuple.create<String, Int>(null, 1).hashCode())
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for fromComparableMap creates one tuple per entry")
    fun `fromComparableMap creates one tuple per entry`(
        map: Map<String, Int>,
        expectedFirsts: List<String>,
        expectedSeconds: List<Int>
    ) {
        val tuples = ComparableTuple.fromComparableMap(map)
        assertEquals(expectedFirsts, Tuple.firsts(tuples))
        assertEquals(expectedSeconds, Tuple.seconds(tuples))
    }

    @Test
    fun `equals between a Tuple and a ComparableTuple is symmetric`() {
        val tuple = Tuple.create("A", 1)
        val comparableTuple = ComparableTuple.create("A", 1)
        assertFalse(comparableTuple.equals(tuple))
        assertFalse(tuple.equals(comparableTuple))
    }

    companion object {
        @JvmStatic
        private fun `generator for create factories fill the given components and leave the rest null`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(named("createTuple()", ComparableTuple.createTuple<String, Int>()), null, null),
                Arguments.of(named("create(first)", ComparableTuple.create<String, Int>("A")), "A", null),
                Arguments.of(named("create(first, second)", ComparableTuple.create("A", 1)), "A", 1)
            )
        }

        @JvmStatic
        private fun `generator for equals is consistent with compareTo and ignores the second component`(): Stream<Arguments> {
            val tuple = ComparableTuple.create("A", 1)
            return Stream.of(
                Arguments.of(named("same instance", tuple), tuple, true),
                Arguments.of(named("different second", tuple), ComparableTuple.create("A", 2), true),
                Arguments.of(
                    named("null first and different second", ComparableTuple.create<String, Int>(null, 1)),
                    ComparableTuple.create<String, Int>(null, 2),
                    true
                ),
                Arguments.of(named("different first", tuple), ComparableTuple.create("B", 1), false),
                Arguments.of(named("null first", tuple), ComparableTuple.create<String, Int>(null, 1), false),
                Arguments.of(named("null", tuple), null, false),
                Arguments.of(named("string", tuple), "A", false)
            )
        }

        @JvmStatic
        private fun `generator for fromComparableMap creates one tuple per entry`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(linkedMapOf("B" to 1, "A" to 2), listOf("B", "A"), listOf(1, 2)),
                Arguments.of(emptyMap<String, Int>(), emptyList<String>(), emptyList<Int>())
            )
        }
    }
}
