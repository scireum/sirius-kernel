/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.health.metrics

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import sirius.kernel.SiriusExtension
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests how [Metrics] schedules its collections.
 */
@ExtendWith(SiriusExtension::class)
class MetricsTest {

    @Test
    fun `a collection started while another one is running is skipped`() {
        val metrics = Metrics()
        val blocking = BlockingProvider()
        val counting = CountingProvider()

        val running = CompletableFuture.runAsync { metrics.collectMetrics(listOf(blocking)) }
        try {
            blocking.awaitEntered()

            // Returns at once instead of waiting for the running collection...
            metrics.collectMetrics(listOf(counting))
            assertEquals(0, counting.calls.get())
        } finally {
            blocking.release()
            // Rethrows whatever went wrong in the collection and fails if it never finishes...
            running.get(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
        }

        // The skipped collection must neither query its providers nor replace the collected metrics...
        assertEquals(listOf(BlockingProvider.CODE), metrics.metrics.map { it.code })
        metrics.collectMetrics(listOf(counting))
        assertEquals(1, counting.calls.get())
        assertEquals(listOf(CountingProvider.CODE), metrics.metrics.map { it.code })
    }

    @Test
    fun `the timer submits no collection while one is running`() {
        val metrics = SubmissionCountingMetrics()
        val blocking = BlockingProvider()

        val running = CompletableFuture.runAsync { metrics.collectMetrics(listOf(blocking)) }
        try {
            blocking.awaitEntered()

            repeat(3) { metrics.runTimer() }
            assertEquals(0, metrics.submissions.get())
        } finally {
            blocking.release()
            // Rethrows whatever went wrong in the collection and fails if it never finishes...
            running.get(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
        }

        metrics.runTimer()
        assertEquals(1, metrics.submissions.get())
    }

    @Test
    fun `a collection which fails unexpectedly does not prevent further collections`() {
        val metrics = SubmissionCountingMetrics()
        val counting = CountingProvider()

        // Whether the error propagates doesn't matter here, only that it leaves the collection unblocked...
        runCatching { metrics.collectMetrics(listOf(MetricProvider { throw ProviderError() })) }

        metrics.collectMetrics(listOf(counting))
        assertEquals(1, counting.calls.get())
        metrics.runTimer()
        assertEquals(1, metrics.submissions.get())
    }

    @Test
    fun `an exception of a provider does not keep the other providers from being collected`() {
        val metrics = Metrics()
        val counting = CountingProvider()

        metrics.collectMetrics(listOf(MetricProvider { throw IllegalStateException("provider failed") }, counting))

        assertEquals(1, counting.calls.get())
        assertEquals(listOf(CountingProvider.CODE), metrics.metrics.map { it.code })
    }

    /**
     * Signals an unexpected failure of a provider which is not an [Exception] and thus not handled per provider.
     */
    private class ProviderError : Error("provider failed")

    /**
     * Counts the submitted collections instead of running them, so that tests can tell whether the timer submits one.
     */
    private class SubmissionCountingMetrics : Metrics() {
        val submissions = AtomicInteger()

        override fun submitCollection() {
            submissions.incrementAndGet()
        }
    }

    /**
     * Reports a single metric and counts how often it is queried.
     */
    private class CountingProvider : MetricProvider {
        val calls = AtomicInteger()

        override fun gather(collector: MetricsCollector) {
            calls.incrementAndGet()
            collector.metric(CODE, CODE, 1.0, null, MetricState.GREEN)
        }

        companion object {
            const val CODE = "counting"
        }
    }

    /**
     * Reports a single metric, but only once the test has released it, so that its collection stays running for as
     * long as the test needs.
     */
    private class BlockingProvider : MetricProvider {
        private val entered = CountDownLatch(1)
        private val released = CountDownLatch(1)

        override fun gather(collector: MetricsCollector) {
            entered.countDown()
            assertTrue(released.await(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS), "The provider was never released")
            collector.metric(CODE, CODE, 1.0, null, MetricState.GREEN)
        }

        fun awaitEntered() {
            assertTrue(entered.await(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS), "The collection never started")
        }

        fun release() {
            released.countDown()
        }

        companion object {
            const val CODE = "blocking"
        }
    }

    companion object {
        /**
         * Bounds every wait, so that a regression fails the test instead of hanging the build.
         */
        private const val TIMEOUT_MILLIS = 5_000L
    }
}
