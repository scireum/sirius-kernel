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
import org.junit.jupiter.params.provider.ValueSource
import java.time.Duration
import java.util.stream.Stream
import kotlin.test.assertTrue

/**
 * Tests the [Wait] class.
 */
class WaitTest {

    @Test
    fun `millis waits at least the given time`() {
        assertTrue(measureMillis { Wait.millis(20) } >= 20)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -1000])
    fun `millis returns immediately for zero or negative values`(millis: Int) {
        assertTrue(measureMillis { Wait.millis(millis) } < LONG_WAIT_MILLIS)
    }

    @Test
    fun `seconds waits at least the given fraction of a second`() {
        assertTrue(measureMillis { Wait.seconds(0.02) } >= 20)
    }

    @Test
    fun `seconds returns immediately for negative values`() {
        assertTrue(measureMillis { Wait.seconds(-1.0) } < LONG_WAIT_MILLIS)
    }

    @Test
    fun `duration returns immediately for null`() {
        assertTrue(measureMillis { Wait.duration(null) } < LONG_WAIT_MILLIS)
    }

    @Test
    fun `an interrupt ends the wait early and keeps the interrupted flag`() {
        try {
            Thread.currentThread().interrupt()
            assertTrue(measureMillis { Wait.millis(10_000) } < LONG_WAIT_MILLIS)
            assertTrue(Thread.currentThread().isInterrupted)

            assertTrue(measureMillis { Wait.duration(Duration.ofSeconds(10)) } < LONG_WAIT_MILLIS)
            assertTrue(Thread.currentThread().isInterrupted)
        } finally {
            Thread.interrupted()
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for randomMillis waits at least the lower bound")
    fun `randomMillis waits at least the lower bound`(wait: () -> Unit) {
        assertTrue(measureMillis(wait) >= 10)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for randomMillis returns immediately for invalid bounds")
    fun `randomMillis returns immediately for invalid bounds`(wait: () -> Unit) {
        assertTrue(measureMillis(wait) < LONG_WAIT_MILLIS)
    }

    @Test
    fun `duration waits for durations below a second`() {
        assertTrue(measureMillis { Wait.duration(Duration.ofMillis(50)) } >= 50)
    }

    @Test
    fun `duration returns immediately for negative durations`() {
        assertTrue(measureMillis { Wait.duration(Duration.ofMillis(-1000)) } < LONG_WAIT_MILLIS)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for randomMillis and randomSeconds accept equal bounds")
    fun `randomMillis and randomSeconds accept equal bounds`(wait: () -> Unit) {
        assertTrue(measureMillis(wait) >= 20)
    }

    @Test
    fun `randomMillis accepts equal bounds of zero`() {
        assertTrue(measureMillis { Wait.randomMillis(0, 0) } < LONG_WAIT_MILLIS)
    }

    @ParameterizedTest(name = "randomMillis({0}, {1})")
    @CsvSource(
        delimiter = '|', textBlock = """
        -2147483648 | 0
        -2147483647 | 1"""
    )
    fun `randomMillis accepts bounds spanning the whole int range`(minimum: Int, maximum: Int) {
        // Both bound pairs wait at most a millisecond, but their range does not fit into an int...
        assertTrue(measureMillis { Wait.randomMillis(minimum, maximum) } < LONG_WAIT_MILLIS)
    }

    /**
     * Executes the given block and returns how many milliseconds it took.
     */
    private fun measureMillis(block: () -> Unit): Long {
        val start = System.nanoTime()
        block()
        return (System.nanoTime() - start) / 1_000_000
    }

    companion object {
        /**
         * The threshold below which a call is considered to have returned immediately.
         * <p>
         * This is generous to keep the tests stable on slow machines while still being far below the requested
         * wait times.
         */
        private const val LONG_WAIT_MILLIS = 1000L

        @JvmStatic
        private fun `generator for randomMillis waits at least the lower bound`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(named("randomMillis(10, 30)", { Wait.randomMillis(10, 30) })),
                Arguments.of(named("randomSeconds(0.01, 0.03)", { Wait.randomSeconds(0.01, 0.03) }))
            )
        }

        @JvmStatic
        private fun `generator for randomMillis returns immediately for invalid bounds`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(named("randomMillis(10000, 1000)", { Wait.randomMillis(10_000, 1_000) })),
                Arguments.of(named("randomMillis(-10000, -1)", { Wait.randomMillis(-10_000, -1) })),
                Arguments.of(named("randomSeconds(10.0, 1.0)", { Wait.randomSeconds(10.0, 1.0) }))
            )
        }

        @JvmStatic
        private fun `generator for randomMillis and randomSeconds accept equal bounds`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(named("randomMillis(20, 20)", { Wait.randomMillis(20, 20) })),
                Arguments.of(named("randomSeconds(0.02, 0.02)", { Wait.randomSeconds(0.02, 0.02) }))
            )
        }
    }
}
