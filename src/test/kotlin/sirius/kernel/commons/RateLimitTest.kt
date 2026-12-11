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
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import java.util.concurrent.TimeUnit
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests the [RateLimit] class.
 */
class RateLimitTest {

    @Test
    fun `everyNthCall permits every n-th call`() {
        val limit = RateLimit.everyNthCall(3)
        assertEquals(listOf(false, false, true, false, false, true), List(6) { limit.check() })
    }

    @ParameterizedTest
    @ValueSource(longs = [1, 0])
    fun `everyNthCall with one or less permits every call`(n: Long) {
        val limit = RateLimit.everyNthCall(n)
        assertEquals(listOf(true, true, true), List(3) { limit.check() })
    }

    @Test
    fun `toString of a call based limit reports the remaining calls`() {
        val limit = RateLimit.everyNthCall(3)
        assertEquals("Every 3 calls: 3 to go...", limit.toString())
        limit.check()
        assertEquals("Every 3 calls: 2 to go...", limit.toString())
    }

    @Test
    fun `timeInterval permits a single call per elapsed interval`() {
        // The interval leaves a generous margin, so that a slow CI runner does not see it elapse again...
        val limit = RateLimit.timeInterval(200, TimeUnit.MILLISECONDS)
        Wait.millis(250)
        assertTrue(limit.check())
        assertFalse(limit.check())
        assertFalse(limit.check())
    }

    @Test
    fun `nTimesPerInterval permits the given number of calls per elapsed interval`() {
        val limit = RateLimit.nTimesPerInterval(200, TimeUnit.MILLISECONDS, 3)
        Wait.millis(250)
        assertEquals(listOf(true, true, true, false, false), List(5) { limit.check() })
    }

    @Test
    fun `timeInterval converts the given unit to milliseconds`() {
        assertTrue(RateLimit.timeInterval(2, TimeUnit.SECONDS).toString().startsWith("Every 2000 ms: "))
    }

    @Test
    fun `toString of a time based limit reports the remaining time`() {
        val limit = RateLimit.timeInterval(1, TimeUnit.HOURS)
        assertTrue(limit.toString().matches(Regex("Every 3600000 ms: \\d+ ms to go\\.\\.\\.")))
        assertEquals("Every 0 ms: Ready to go...", RateLimit.timeInterval(0, TimeUnit.SECONDS).toString())
    }

    @ParameterizedTest(name = "{0}, checked {1} times")
    @MethodSource("generator for a new time based limit permits no call before the first interval has elapsed")
    fun `a new time based limit permits no call before the first interval has elapsed`(
        limit: RateLimit,
        checks: Int
    ) {
        assertEquals(List(checks) { false }, List(checks) { limit.check() })
    }

    companion object {
        @JvmStatic
        private fun `generator for a new time based limit permits no call before the first interval has elapsed`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(named("timeInterval(1, HOURS)", RateLimit.timeInterval(1, TimeUnit.HOURS)), 1),
                Arguments.of(
                    named("nTimesPerInterval(1, HOURS, 3)", RateLimit.nTimesPerInterval(1, TimeUnit.HOURS, 3)),
                    4
                )
            )
        }
    }
}
