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
import org.junit.jupiter.params.provider.ValueSource
import java.time.Duration
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests the [Timeout] class.
 */
class TimeoutTest {

    @ParameterizedTest(name = "{0} ms")
    @ValueSource(longs = [0, -1000])
    fun `a zero or negative timeout is reached immediately`(millis: Long) {
        val timeout = Timeout(Duration.ofMillis(millis))
        assertTrue(timeout.isReached)
        assertFalse(timeout.notReached())
    }

    @Test
    fun `a long timeout is not reached yet`() {
        val timeout = Timeout(Duration.ofHours(1))
        assertFalse(timeout.isReached)
        assertTrue(timeout.notReached())
    }

    @Test
    fun `a short timeout is reached once its duration has passed`() {
        val timeout = Timeout(Duration.ofMillis(20))
        Wait.millis(30)
        assertTrue(timeout.isReached)
        assertFalse(timeout.notReached())
    }
}
