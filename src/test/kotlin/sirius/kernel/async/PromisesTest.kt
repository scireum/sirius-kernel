/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.async

import org.junit.jupiter.api.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [Promises] class.
 */
class PromisesTest {

    @Test
    fun `processChain completes immediately for no items`() {
        val future = Promises.processChain(emptyList<String>(), { Promise<String>() }) { _, _ -> }
        assertTrue(future.isSuccessful)
    }

    @Test
    fun `processChain handles one item after the other`() {
        val pending = mutableMapOf<String, Promise<Int>>()
        val results = mutableListOf<String>()
        val future = Promises.processChain(listOf("a", "bb", "ccc"), { item ->
            Promise<Int>().also { pending[item] = it }
        }) { item, length -> results.add("$item=$length") }

        assertEquals(setOf("a"), pending.keys)
        pending.getValue("a").success(1)
        assertEquals(setOf("a", "bb"), pending.keys)
        assertFalse(future.isCompleted)

        pending.getValue("bb").success(2)
        pending.getValue("ccc").success(3)
        assertTrue(future.isSuccessful)
        assertEquals(listOf("a=1", "bb=2", "ccc=3"), results)
    }

    @Test
    fun `processChain stops at the first failure`() {
        val failure = IllegalStateException("Failed on purpose")
        val requested = mutableListOf<String>()
        val results = mutableListOf<String>()
        val future = Promises.processChain(listOf("a", "b", "c"), { item ->
            requested.add(item)
            if (item == "b") Promise<String>().also { it.fail(failure) } else Promise(item.uppercase())
        }) { _, result -> results.add(result) }

        assertTrue(future.isFailed)
        assertSame(failure, future.failure)
        assertEquals(listOf("a", "b"), requested)
        assertEquals(listOf("A"), results)
    }

    @Test
    fun `sequence collects all results in input order`() {
        val result = Promises.sequence(listOf(3, 1, 2)) { Promise("#$it") }
        assertTrue(result.isSuccessful)
        assertEquals(listOf("#3", "#1", "#2"), result.get())
    }

    @Test
    fun `sequence yields an empty list for no input`() {
        val result = Promises.sequence(emptyList<Int>()) { Promise("#$it") }
        assertTrue(result.isSuccessful)
        assertTrue(result.get().isEmpty())
    }

    @Test
    fun `sequence fails if one of the promises fails`() {
        val failure = IllegalStateException("Failed on purpose")
        val result = Promises.sequence(listOf(1, 2)) { item ->
            if (item == 2) Promise<String>().also { it.fail(failure) } else Promise("#$item")
        }
        assertTrue(result.isFailed)
        assertSame(failure, result.failure)
    }

    @Test
    fun `parallel yields an empty list for no promises`() {
        val result = Promises.parallel(emptyList<Promise<String>>())
        assertTrue(result.isSuccessful)
        assertTrue(result.get().isEmpty())
    }

    @Test
    fun `parallel wraps the result of a single promise`() {
        val promise = Promise<String>()
        val result = Promises.parallel(listOf(promise))
        assertFalse(result.isCompleted)
        promise.success("a")
        assertEquals(listOf("a"), result.get())
    }

    @Test
    fun `parallel keeps the input order regardless of the completion order`() {
        val promises = List(3) { Promise<String>() }
        val result = Promises.parallel(promises)

        promises[2].success("c")
        promises[0].success("a")
        assertFalse(result.isCompleted)

        promises[1].success(null)
        assertTrue(result.isSuccessful)
        assertEquals(listOf("a", null, "c"), result.get())
    }

    @Test
    fun `parallel fails as soon as one promise fails`() {
        val failure = IllegalStateException("Failed on purpose")
        val promises = List(3) { Promise<String>() }
        val result = Promises.parallel(promises)

        promises[0].success("a")
        promises[1].fail(failure)
        assertTrue(result.isFailed)
        assertSame(failure, result.failure)

        promises[2].success("c")
        assertFalse(result.isSuccessful)
        assertSame(failure, result.failure)
    }

    @Test
    fun `parallel collects results completed by different threads`() {
        val promises = List(20) { Promise<Int>() }
        val result = Promises.parallel(promises)

        val threads = promises.mapIndexed { index, promise -> Thread { promise.success(index) } }
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        assertTrue(result.await(Duration.ofSeconds(5)))
        assertEquals((0 until 20).toList(), result.get())
    }
}
