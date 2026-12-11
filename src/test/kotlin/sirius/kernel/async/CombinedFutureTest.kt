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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [CombinedFuture] class.
 */
class CombinedFutureTest {

    @Test
    fun emptyCombinedFutureDontBlock() {
        val combinedFuture = CombinedFuture()
        assertTrue { combinedFuture.asFuture().isCompleted }
    }

    @Test
    fun combinedFutureActuallyAwait() {
        val combinedFuture = CombinedFuture()
        val future = Future()
        combinedFuture.add(future)
        assertFalse { combinedFuture.asFuture().isCompleted }
        future.success()
        assertTrue { combinedFuture.asFuture().isCompleted }
    }

    @Test
    fun combinedFutureWorkWithCompletedFutures() {
        val combinedFuture = CombinedFuture()
        val future = Future().success()
        combinedFuture.add(future)
        assertTrue { combinedFuture.asFuture().isCompleted }
    }

    @Test
    fun combinedFutureWorkWithFailingFutures() {
        val combinedFuture = CombinedFuture()
        val future = Future()
        combinedFuture.add(future)
        future.fail(IllegalStateException("ThisIsExpected"))
        assertTrue { combinedFuture.asFuture().isCompleted }
    }

    @Test
    fun `asFuture waits for all promises even if one of them has already failed`() {
        val combinedFuture = CombinedFuture()
        val failing = Future()
        val pending = Future()
        combinedFuture.add(failing)
        combinedFuture.add(pending)
        val failure = IllegalStateException("ThisIsExpected")

        failing.fail(failure)
        assertFalse { combinedFuture.asFuture().isCompleted }

        pending.success()
        assertTrue { combinedFuture.asFuture().isFailed }
        assertSame(failure, combinedFuture.asFuture().failure)
    }

    @Test
    fun `asFuture is completed even if the last promise completes simultaneously`() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val deadline = System.nanoTime() + Duration.ofMillis(500).toNanos()
            var iterations = 0
            while (System.nanoTime() < deadline) {
                val combinedFuture = CombinedFuture()
                val promise = Future()
                combinedFuture.add(promise)

                val ready = CountDownLatch(1)
                val start = AtomicBoolean()
                val completion = executor.submit {
                    ready.countDown()
                    while (!start.get()) {
                        Thread.onSpinWait()
                    }
                    promise.success()
                }
                ready.await()
                start.set(true)
                val future = combinedFuture.asFuture()
                completion.get()

                assertTrue(future.isCompleted, "The combined future was never completed in iteration $iterations")
                iterations++
            }
        } finally {
            executor.shutdownNow()
        }
    }
}
