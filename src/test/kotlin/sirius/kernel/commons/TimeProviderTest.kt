/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.commons

import org.junit.jupiter.api.Test
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals

/**
 * Tests the [TimeProvider] class.
 */
class TimeProviderTest {

    @Test
    fun `the UTC clock uses UTC as its time zone`() {
        assertEquals(ZoneOffset.UTC, TimeProvider().utcClock.zone)
    }

    @Test
    fun `the regular clock uses the system default time zone`() {
        assertEquals(ZoneId.systemDefault(), TimeProvider().clock.zone)
    }
}
