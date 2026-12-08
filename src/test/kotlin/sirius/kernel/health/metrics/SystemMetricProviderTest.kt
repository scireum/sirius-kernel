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
import sirius.kernel.di.Injector
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests the [SystemMetricProvider] class.
 */
@ExtendWith(SiriusExtension::class)
class SystemMetricProviderTest {

    @Test
    fun `gather can be called repeatedly in quick succession`() {
        val provider = Injector.context().wire(SystemMetricProvider())

        // Many calls in a row are bound to hit the same millisecond more than once...
        repeat(1000) {
            provider.gather(RecordingCollector())
        }
    }

    @Test
    fun `the first measurement only records the GC time`() {
        val collector = RecordingCollector()

        SystemMetricProvider().reportGCUtilization(collector, 100, 10_000)

        assertTrue(collector.metrics.isEmpty())
        assertTrue(collector.differentialMetrics.isEmpty())
    }

    @Test
    fun `no GC utilization is reported if no time has passed since the last measurement`() {
        val provider = SystemMetricProvider()
        provider.reportGCUtilization(RecordingCollector(), 100, 10_000)

        val sameMillisecond = RecordingCollector()
        provider.reportGCUtilization(sameMillisecond, 150, 10_000)
        assertFalse(sameMillisecond.metrics.containsKey(GC_UTILIZATION))

        // The skipped call must not move the last measurement: 100 ms of GC within 1000 ms are 10%...
        val oneSecondLater = RecordingCollector()
        provider.reportGCUtilization(oneSecondLater, 200, 11_000)
        assertEquals(10.0, oneSecondLater.metrics[GC_UTILIZATION])
    }

    @Test
    fun `measurements may be taken at negative times of the monotonic clock`() {
        val provider = SystemMetricProvider()
        provider.reportGCUtilization(RecordingCollector(), 100, -2_000)

        val oneSecondLater = RecordingCollector()
        provider.reportGCUtilization(oneSecondLater, 200, -1_000)
        assertEquals(10.0, oneSecondLater.metrics[GC_UTILIZATION])
    }

    @Test
    fun `the GC utilization is reported as share of each interval rather than as its change`() {
        val provider = SystemMetricProvider()
        provider.reportGCUtilization(RecordingCollector(), 100, 10_000)

        val firstInterval = RecordingCollector()
        provider.reportGCUtilization(firstInterval, 200, 11_000)
        assertEquals(10.0, firstInterval.metrics[GC_UTILIZATION])

        // A constant utilization must keep being reported as such instead of dropping to zero...
        val secondInterval = RecordingCollector()
        provider.reportGCUtilization(secondInterval, 300, 12_000)
        assertEquals(10.0, secondInterval.metrics[GC_UTILIZATION])
        assertFalse(secondInterval.differentialMetrics.containsKey(GC_UTILIZATION))
    }

    /**
     * Records every reported metric, and every differential metric separately, by its code.
     */
    private class RecordingCollector : MetricsCollector {
        val metrics = mutableMapOf<String, Double>()
        val differentialMetrics = mutableMapOf<String, Double>()

        override fun metric(code: String, limitType: String, label: String, value: Double, unit: String?) {
            metrics[code] = value
        }

        override fun metric(code: String, label: String?, value: Double, unit: String?, state: MetricState?) {
            metrics[code] = value
        }

        override fun differentialMetric(
            code: String?,
            limitType: String,
            label: String?,
            currentValue: Double,
            unit: String?
        ) {
            differentialMetrics[code!!] = currentValue
        }
    }

    companion object {
        private const val GC_UTILIZATION = "jvm_gc_utilization"
    }
}
