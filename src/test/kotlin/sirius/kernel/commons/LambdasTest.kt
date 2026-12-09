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
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Collectors
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

/**
 * Tests the [Lambdas] class.
 */
class LambdasTest {

    @Test
    fun `touch invokes the consumer and returns the same object`() {
        val list = mutableListOf<String>()
        val result = Lambdas.touch<MutableList<String>> { it.add("touched") }.apply(list)
        assertSame(list, result)
        assertEquals(listOf("touched"), list)
    }

    @Test
    fun `touch can be used within a stream`() {
        val seen = mutableListOf<String>()
        val result = Stream.of("a", "b").map(Lambdas.touch { seen.add(it) }).collect(Collectors.toList())
        assertEquals(listOf("a", "b"), result)
        assertEquals(listOf("a", "b"), seen)
    }

    @ParameterizedTest(name = "{0} is counted as {1}")
    @MethodSource("generator for groupAndCount counts the occurrences of each element")
    fun `groupAndCount counts the occurrences of each element`(input: List<String>, expected: Map<String, Int>) {
        assertEquals(expected, input.stream().collect(Lambdas.groupAndCount()))
    }

    @Test
    fun `groupAndCount does not support combining partial results`() {
        val combiner = Lambdas.groupAndCount<String>().combiner()
        assertFailsWith<UnsupportedOperationException> {
            combiner.apply(HashMap(), HashMap())
        }
    }

    @Test
    fun `unsupportedBiOperation always throws`() {
        assertFailsWith<UnsupportedOperationException> { Lambdas.unsupportedBiOperation("a", "b") }
    }

    companion object {
        @JvmStatic
        private fun `generator for groupAndCount counts the occurrences of each element`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(listOf("a", "b", "a", "c", "a"), mapOf("a" to 3, "b" to 1, "c" to 1)),
                Arguments.of(emptyList<String>(), emptyMap<String, Int>())
            )
        }
    }
}
