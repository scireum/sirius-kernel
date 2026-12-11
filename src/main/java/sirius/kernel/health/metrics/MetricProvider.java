/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.health.metrics;

import sirius.kernel.di.std.AutoRegister;

/**
 * Provides metrics to the metrics system.
 * <p>
 * Instances of this class can be registered using the {@link sirius.kernel.di.std.Register} annotation which then
 * can provide metrics for various areas of the system.
 */
@AutoRegister
public interface MetricProvider {

    /**
     * Invoked roughly every minute to collect all available metrics.
     * <p>
     * {@link Metrics} never invokes this concurrently, so implementations may keep state between two calls without
     * further synchronization.
     *
     * @param collector the interface used to provide metrics
     */
    void gather(MetricsCollector collector);
}
