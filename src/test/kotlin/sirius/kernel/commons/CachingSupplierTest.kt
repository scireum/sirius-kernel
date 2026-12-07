/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.commons

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * Tests the [CachingSupplier] class.
 */
class CachingSupplierTest {

    @Test
    fun `the delegate is only invoked lazily and once`() {
        var calls = 0
        val supplier = CachingSupplier {
            calls++
            "value"
        }
        assertEquals(0, calls)
        assertEquals("value", supplier.get())
        assertEquals("value", supplier.get())
        assertEquals(1, calls)
    }

    @Test
    fun `a null result is cached as well`() {
        var calls = 0
        val supplier = CachingSupplier<String?> {
            calls++
            null
        }
        assertNull(supplier.get())
        assertNull(supplier.get())
        assertEquals(1, calls)
    }

    @Test
    fun `a failing delegate is retried on the next call`() {
        var calls = 0
        val supplier = CachingSupplier {
            calls++
            if (calls == 1) {
                throw IllegalStateException("First call fails")
            }
            "value"
        }
        assertFailsWith<IllegalStateException> { supplier.get() }
        assertEquals("value", supplier.get())
        assertEquals("value", supplier.get())
        assertEquals(2, calls)
    }
}
