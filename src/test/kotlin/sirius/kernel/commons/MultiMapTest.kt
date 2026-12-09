/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.commons

import org.junit.jupiter.api.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.stream.Collectors
import java.util.stream.Stream
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [MultiMap] class.
 */
class MultiMapTest {

    @Test
    fun test() {
        val underTest = MultiMap.create<String, String>()
        underTest.put("A", "A")
        underTest.put("A", "B")
        assertContentEquals(listOf("A", "B"), underTest["A"])
        underTest.put("A", "B")
        assertContentEquals(listOf("A", "B", "B"), underTest["A"])
        underTest.remove("A", "B")
        assertContentEquals(listOf("A"), underTest["A"])
        underTest.put("B", "A")
        underTest.put("B", "C")
        assertContentEquals(listOf("A", "B"), underTest.keySet())
        assertContentEquals(listOf("A", "A", "C"), underTest.values())
        underTest.underlyingMap.clear()
        assertContentEquals(listOf(), underTest["A"])
        underTest.put("B", "C")
        assertContentEquals(listOf("C"), underTest["B"])
        underTest.clear()
        assertContentEquals(listOf(), underTest["B"])
    }

    @Test
    fun `set replaces all previous values of a key`() {
        val underTest = MultiMap.create<String, String>()
        underTest.set("A", "A")
        assertContentEquals(listOf("A"), underTest["A"])
        underTest.put("A", "B")
        underTest.set("A", "C")
        assertContentEquals(listOf("C"), underTest["A"])
    }

    @Test
    fun `null values are kept and removed like any other value`() {
        val underTest = MultiMap.create<String, String?>()
        underTest.put("A", null)
        underTest.put("A", "B")
        underTest.put("A", null)
        assertContentEquals(listOf(null, "B", null), underTest["A"])
        underTest.remove("A", null)
        assertContentEquals(listOf("B"), underTest["A"])
    }

    @Test
    fun `remove ignores unknown keys and values`() {
        val underTest = MultiMap.create<String, String>()
        underTest.remove("A", "A")
        underTest.put("A", "A")
        underTest.remove("A", "B")
        assertContentEquals(listOf("A"), underTest["A"])
        underTest.remove("A", "A")
        assertTrue(underTest["A"].isEmpty())
        assertContentEquals(listOf("A"), underTest.keySet())
    }

    @Test
    fun `get and unmodifiableKeySet return read-only views`() {
        val underTest = MultiMap.create<String, String>()
        underTest.put("A", "A")
        assertFailsWith<UnsupportedOperationException> {
            (underTest["A"] as MutableCollection<String>).add("B")
        }
        assertFailsWith<UnsupportedOperationException> {
            (underTest.unmodifiableKeySet() as MutableSet<String>).add("B")
        }
        underTest.put("B", "B")
        assertContentEquals(listOf("A", "B"), underTest.unmodifiableKeySet().sorted())
    }

    @Test
    fun `createOrdered keeps the insertion order of keys`() {
        val underTest = MultiMap.createOrdered<String, Int>()
        underTest.put("C", 1)
        underTest.put("A", 2)
        underTest.put("B", 3)
        underTest.put("C", 4)
        assertContentEquals(listOf("C", "A", "B"), underTest.keySet())
        assertContentEquals(listOf(1, 4, 2, 3), underTest.values())
        assertEquals("{C=[1, 4], A=[2], B=[3]}", underTest.toString())
    }

    @Test
    fun `createSynchronized stores values in copy-on-write lists`() {
        val underTest = MultiMap.createSynchronized<String, Int>()
        underTest.put("A", 1)
        underTest.put("A", 2)
        underTest.set("B", 3)
        assertContentEquals(listOf(1, 2), underTest["A"])
        assertContentEquals(listOf(3), underTest["B"])
        assertTrue(underTest.underlyingMap["A"] is CopyOnWriteArrayList)
    }

    @Test
    fun `createSynchronized supports concurrent puts`() {
        val underTest = MultiMap.createSynchronized<String, Int>()
        val threads = (1..4).map { thread ->
            Thread { repeat(250) { underTest.put("key" + (it % 3), thread) } }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        assertEquals(1000, underTest.values().size)
    }

    @Test
    fun `merge adds all values of the other map`() {
        val underTest = MultiMap.createOrdered<String, Int>()
        underTest.put("A", 1)
        val other = MultiMap.createOrdered<String, Int>()
        other.put("A", 2)
        other.put("B", 3)
        assertSame(underTest, underTest.merge(other))
        assertContentEquals(listOf(1, 2), underTest["A"])
        assertContentEquals(listOf(3), underTest["B"])
        assertSame(underTest, underTest.merge(null))
        assertContentEquals(listOf(1, 2, 3), underTest.values())
    }

    @Test
    fun `groupingBy collects values by their classifier`() {
        val underTest = Stream.of("apple", "avocado", "banana")
            .collect(MultiMap.groupingBy({ MultiMap.createOrdered() }) { it.substring(0, 1) })
        assertContentEquals(listOf("a", "b"), underTest.keySet())
        assertContentEquals(listOf("apple", "avocado"), underTest["a"])
        assertContentEquals(listOf("banana"), underTest["b"])
    }

    @Test
    fun `groupingByMultiple puts a value under each of its keys`() {
        val underTest = Stream.of("ab", "b", "")
            .collect(MultiMap.groupingByMultiple({ MultiMap.createOrdered() }) { value ->
                value.map { it.toString() }
            })
        assertContentEquals(listOf("a", "b"), underTest.keySet())
        assertContentEquals(listOf("ab"), underTest["a"])
        assertContentEquals(listOf("ab", "b"), underTest["b"])
    }

    @Test
    fun `stream provides all entries of the underlying map`() {
        val underTest = MultiMap.createOrdered<String, Int>()
        underTest.put("A", 1)
        underTest.put("A", 2)
        underTest.put("B", 3)
        val entries = underTest.stream().map { it.key + "=" + it.value.size }.collect(Collectors.toList())
        assertEquals(listOf("A=2", "B=1"), entries)
    }
}
