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
import org.junit.jupiter.params.provider.ValueSource
import java.util.stream.Collectors
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame

/**
 * Tests the [Values] class.
 */
internal class ValuesTest {
    @Test
    fun at() {
        assertEquals("A", Values.of(arrayOf("A", "B", "C")).at(0).asString())
        assertFalse { Values.of(arrayOf("A", "B", "C")).at(10).isFilled }
    }

    @Test
    fun excelStyleColumns() {
        assertEquals("A", Values.of(arrayOf("A", "B", "C")).at("A").asString())
        assertEquals("C", Values.of(arrayOf("A", "B", "C")).at("C").asString())

        val test: MutableList<String?> = ArrayList()
        for (i in 1..99) {
            test.add(i.toString())
        }

        assertEquals("28", Values.of(test).at("AB").asString())
        assertEquals("34", Values.of(test).at("AH").asString())
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        1  | B
        -1 |
        2  |"""
    )
    fun `at returns an empty value for negative or too large indices of a list`(index: Int, expected: String?) {
        assertEquals(expected, Values.of(listOf("A", "B")).at(index).getString())
    }

    @ParameterizedTest
    @MethodSource("generator for length reports the number of elements")
    fun `length reports the number of elements`(values: Values, expected: Int) {
        assertEquals(expected, values.length())
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        A   | 0
        Z   | 25
        AA  | 26
        AZ  | 51
        BA  | 52
        ZZ  | 701
        AAA | 702"""
    )
    fun `convertExcelColumn maps letters to zero based indices`(column: String, expected: Int) {
        assertEquals(expected, Values.convertExcelColumn(column))
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        ab    | 27
        ' c ' | 2"""
    )
    fun `convertExcelColumn ignores case and surrounding whitespace`(column: String, expected: Int) {
        assertEquals(expected, Values.convertExcelColumn(column))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "A1", "Ä"])
    fun `convertExcelColumn rejects empty input and non letters`(column: String) {
        assertFailsWith<IllegalArgumentException> { Values.convertExcelColumn(column) }
    }

    @Test
    fun `at rejects column names which are not letters`() {
        assertFailsWith<IllegalArgumentException> { Values.of(arrayOf("A")).at("-") }
    }

    @Test
    fun `asList exposes the underlying data`() {
        val list = listOf("A", "B")
        assertSame(list, Values.of(list).asList())
        assertEquals(listOf("A", "B"), Values.of(arrayOf("A", "B")).asList())
    }

    @Test
    fun `stream wraps each element in a value`() {
        assertEquals(
            listOf("A", null),
            Values.of(arrayOf("A", null)).stream().map { it.string }.collect(Collectors.toList())
        )
        assertEquals(
            listOf(1, 2),
            Values.of(listOf(1, 2)).stream().map { it.asInt(0) }.collect(Collectors.toList())
        )
    }

    @Test
    fun `toString lists the elements`() {
        assertEquals("[A, B]", Values.of(arrayOf("A", "B")).toString())
        assertEquals("[A, B]", Values.of(listOf("A", "B")).toString())
    }

    companion object {
        @JvmStatic
        private fun `generator for length reports the number of elements`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(Named.of("array [A, B, C]", Values.of(arrayOf("A", "B", "C"))), 3),
                Arguments.of(Named.of("list [A, B]", Values.of(listOf("A", "B"))), 2),
                Arguments.of(Named.of("empty list", Values.of(emptyList<String>())), 0),
                Arguments.of(Named.of("empty array", Values.of(arrayOf<String>())), 0)
            )
        }
    }
}
