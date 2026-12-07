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
import java.util.stream.Collectors
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests the [Tuple] class.
 */
class TupleTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for create factories fill the given components and leave the rest null")
    fun `create factories fill the given components and leave the rest null`(
        tuple: Tuple<String, Int>,
        expectedFirst: String?,
        expectedSecond: Int?
    ) {
        assertEquals(expectedFirst, tuple.first)
        assertEquals(expectedSecond, tuple.second)
    }

    @Test
    fun `setters replace the components`() {
        val tuple = Tuple.create("A", 1)
        tuple.first = "B"
        tuple.second = 2
        assertEquals(Tuple.create("B", 2), tuple)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for equals compares both components and handles nulls")
    fun `equals compares both components and handles nulls`(
        tuple: Tuple<String, Int>,
        other: Any?,
        expected: Boolean
    ) {
        assertEquals(expected, tuple.equals(other))
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', nullValues = ["null"], textBlock = """
        A    | 1
        null | null"""
    )
    fun `equal tuples have equal hash codes`(first: String?, second: Int?) {
        assertEquals(Tuple.create(first, second).hashCode(), Tuple.create(first, second).hashCode())
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("generator for toString joins both components with a colon")
    fun `toString joins both components with a colon`(tuple: Tuple<String, Int>, expected: String) {
        assertEquals(expected, tuple.toString())
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for firsts and seconds extract the components in order")
    fun `firsts and seconds extract the components in order`(
        tuples: List<Tuple<String, Int>>,
        expectedFirsts: List<String?>,
        expectedSeconds: List<Int?>
    ) {
        assertEquals(expectedFirsts, Tuple.firsts(tuples))
        assertEquals(expectedSeconds, Tuple.seconds(tuples))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for fromMap creates one tuple per entry")
    fun `fromMap creates one tuple per entry`(map: Map<String, Int>, expected: List<Tuple<String, Int>>) {
        assertEquals(expected, Tuple.fromMap(map))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for toMap lets later tuples overwrite earlier ones with the same key")
    fun `toMap lets later tuples overwrite earlier ones with the same key`(
        tuples: List<Tuple<String, Int>>,
        expected: Map<String, Int>
    ) {
        assertEquals(expected, Tuple.toMap(tuples))
    }

    @Test
    fun `toMap collector uses the supplied map and keeps the later value`() {
        val map = Stream.of(Tuple.create("B", 1), Tuple.create("A", 2), Tuple.create("B", 3))
            .collect(Tuple.toMap<String, Int> { LinkedHashMap() })
        assertTrue(map is LinkedHashMap)
        assertEquals(listOf("B", "A"), map.keys.toList())
        assertEquals(mapOf("B" to 3, "A" to 2), map)
    }

    @Test
    fun `toMap collector combines partial results preferring the right one`() {
        val collector = Tuple.toMap<String, Int> { HashMap() }
        val left: MutableMap<String, Int> = hashMapOf("A" to 1, "B" to 2)
        val right: MutableMap<String, Int> = hashMapOf("B" to 3, "C" to 4)
        assertEquals(mapOf("A" to 1, "B" to 3, "C" to 4), collector.combiner().apply(left, right))
    }

    @Test
    fun `toMultiMap collector keeps all values per key`() {
        val multiMap = Stream.of(Tuple.create("A", 1), Tuple.create("B", 2), Tuple.create("A", 3))
            .collect(Tuple.toMultiMap<String, Int> { MultiMap.createOrdered() })
        assertEquals(listOf("A", "B"), multiMap.keySet().toList())
        assertEquals(listOf(1, 3), multiMap["A"].toList())
        assertEquals(listOf(2), multiMap["B"].toList())
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for flatten turns an entry with a collection into one tuple per value")
    fun `flatten turns an entry with a collection into one tuple per value`(
        entry: Map.Entry<String, Collection<Int>>,
        expected: List<Tuple<String, Int>>
    ) {
        assertEquals(expected, Tuple.flatten(entry).collect(Collectors.toList()))
    }

    @Test
    fun `valueOf converts a map entry`() {
        assertEquals(Tuple.create("A", 1), Tuple.valueOf(mapOf("A" to 1).entries.first()))
    }

    @Test
    fun `toMap collector applies the merger to key collisions in a sequential stream`() {
        val map = Stream.of(Tuple.create("A", 1), Tuple.create("B", 2), Tuple.create("A", 3))
            .collect(Tuple.toMap<String, Int>({ HashMap() }, Integer::sum))
        assertEquals(mapOf("A" to 4, "B" to 2), map)
    }

    @Test
    fun `toMap collector combiner applies the merger only to keys present in both maps`() {
        val collector = Tuple.toMap<String, Int>({ HashMap() }, Integer::sum)
        val left: MutableMap<String, Int> = hashMapOf("A" to 1, "B" to 2)
        val right: MutableMap<String, Int> = hashMapOf("B" to 3, "C" to 4)
        assertEquals(mapOf("A" to 1, "B" to 5, "C" to 4), collector.combiner().apply(left, right))
    }

    @Test
    fun `toMap collector keeps null values`() {
        val map = Stream.of(Tuple.create<String, Int>("A", null), Tuple.create<String, Int>("B", 1))
            .collect(Tuple.toMap<String, Int> { HashMap() })
        assertTrue(map.containsKey("A"))
        assertNull(map["A"])
        assertEquals(1, map["B"])
    }

    companion object {
        @JvmStatic
        private fun `generator for create factories fill the given components and leave the rest null`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(named("create()", Tuple.create<String, Int>()), null, null),
                Arguments.of(named("create(first)", Tuple.create<String, Int>("A")), "A", null),
                Arguments.of(named("create(first, second)", Tuple.create("A", 1)), "A", 1)
            )
        }

        @JvmStatic
        private fun `generator for equals compares both components and handles nulls`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(named("equal components", Tuple.create("A", 1)), Tuple.create("A", 1), true),
                Arguments.of(
                    named("both components null", Tuple.create<String, Int>(null, null)),
                    Tuple.create<String, Int>(null, null),
                    true
                ),
                Arguments.of(named("different second", Tuple.create("A", 1)), Tuple.create("A", 2), false),
                Arguments.of(named("different first", Tuple.create("A", 1)), Tuple.create("B", 1), false),
                Arguments.of(named("null second", Tuple.create<String, Int>("A", null)), Tuple.create("A", 1), false),
                Arguments.of(named("null", Tuple.create("A", 1)), null, false),
                Arguments.of(named("string representation", Tuple.create("A", 1)), "A: 1", false)
            )
        }

        @JvmStatic
        private fun `generator for toString joins both components with a colon`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(Tuple.create("A", 1), "A: 1"),
                Arguments.of(Tuple.create<String, Int>(), "null: null")
            )
        }

        @JvmStatic
        private fun `generator for firsts and seconds extract the components in order`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    listOf(Tuple.create("A", 1), Tuple.create("B", 2), Tuple.create<String, Int>(null, 3)),
                    listOf("A", "B", null),
                    listOf(1, 2, 3)
                ),
                Arguments.of(emptyList<Tuple<String, Int>>(), emptyList<String>(), emptyList<Int>())
            )
        }

        @JvmStatic
        private fun `generator for fromMap creates one tuple per entry`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(linkedMapOf("A" to 1, "B" to 2), listOf(Tuple.create("A", 1), Tuple.create("B", 2))),
                Arguments.of(emptyMap<String, Int>(), emptyList<Tuple<String, Int>>())
            )
        }

        @JvmStatic
        private fun `generator for toMap lets later tuples overwrite earlier ones with the same key`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    listOf(Tuple.create("A", 1), Tuple.create("B", 2), Tuple.create("A", 3)),
                    mapOf("A" to 3, "B" to 2)
                ),
                Arguments.of(emptyList<Tuple<String, Int>>(), emptyMap<String, Int>())
            )
        }

        @JvmStatic
        private fun `generator for flatten turns an entry with a collection into one tuple per value`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    mapOf("A" to listOf(1, 2)).entries.first(),
                    listOf(Tuple.create("A", 1), Tuple.create("A", 2))
                ),
                Arguments.of(mapOf("A" to emptyList<Int>()).entries.first(), emptyList<Tuple<String, Int>>())
            )
        }
    }
}
