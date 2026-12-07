/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.commons

import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Tests the [UncloseableOutputStream] class.
 */
class UncloseableOutputStreamTest {

    @Test
    fun `all write variants are forwarded to the delegate`() {
        val delegate = ByteArrayOutputStream()
        val stream = UncloseableOutputStream(delegate)
        stream.write(1)
        stream.write(byteArrayOf(2, 3))
        stream.write(byteArrayOf(4, 5, 6, 7), 1, 2)
        assertContentEquals(byteArrayOf(1, 2, 3, 5, 6), delegate.toByteArray())
    }

    @Test
    fun `flush is forwarded to the delegate`() {
        val delegate = RecordingOutputStream()
        UncloseableOutputStream(delegate).flush()
        assertEquals(1, delegate.flushes)
    }

    @Test
    fun `close only flushes and keeps the delegate open`() {
        val delegate = RecordingOutputStream()
        val stream = UncloseableOutputStream(delegate)
        stream.close()
        assertEquals(1, delegate.flushes)
        assertFalse(delegate.closed)

        stream.write(42)
        assertContentEquals(byteArrayOf(42), delegate.toByteArray())
    }

    @Test
    fun `use blocks do not close the delegate`() {
        val delegate = RecordingOutputStream()
        UncloseableOutputStream(delegate).use { it.write(byteArrayOf(1, 2)) }
        assertFalse(delegate.closed)
        assertContentEquals(byteArrayOf(1, 2), delegate.toByteArray())
    }

    /**
     * Records calls to flush and close so that the tests can verify which calls reach the delegate.
     */
    class RecordingOutputStream : OutputStream() {
        private val buffer = ByteArrayOutputStream()
        var flushes = 0
        var closed = false

        override fun write(b: Int) {
            buffer.write(b)
        }

        override fun flush() {
            flushes++
        }

        override fun close() {
            closed = true
        }

        fun toByteArray(): ByteArray = buffer.toByteArray()
    }
}
