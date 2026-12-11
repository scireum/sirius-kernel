/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.health.metrics;

import sirius.kernel.Sirius;
import sirius.kernel.async.Tasks;
import sirius.kernel.commons.DataCollector;
import sirius.kernel.commons.Explain;
import sirius.kernel.di.std.Part;
import sirius.kernel.di.std.Parts;
import sirius.kernel.di.std.Register;
import sirius.kernel.health.Exceptions;
import sirius.kernel.health.Log;
import sirius.kernel.timer.EveryMinute;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Collects and stores metrics for various parts of the system.
 * <p>
 * To provide custom metrics, implement {@link MetricProvider} and register it in the component model using the
 * {@link Register} annotation.
 * <p>
 * The collected metrics are updated once every minute.
 */
@Register(classes = {Metrics.class, EveryMinute.class})
public class Metrics implements EveryMinute {

    private static final String HEALTH_LIMITS_PREFIX = "health.limits.";
    private static final String LIMIT_TYPE_GRAY = ".gray";
    private static final String LIMIT_TYPE_WARNING = ".warning";
    private static final String LIMIT_TYPE_ERROR = ".error";

    @Parts(MetricProvider.class)
    private Collection<MetricProvider> providers;

    /**
     * Contains all limits as defined in the system config
     */
    private final Map<String, Limit> limits = new HashMap<>();

    /**
     * Contains the last value of each metric in order to compute differential metrics
     */
    private final Map<String, Double> differentials = new HashMap<>();

    /**
     * Signals that a collection is running, as {@link #runTimer()} only starts them in the background.
     */
    private final AtomicBoolean collecting = new AtomicBoolean();

    @Part
    private Tasks tasks;

    /**
     * Contains all collected metrics
     */
    @SuppressWarnings("java:S3077")
    @Explain("Each collection replaces the list as a whole and never modifies it afterwards, and readers only get an "
             + "unmodifiable view, so a volatile reference is sufficient.")
    private volatile List<Metric> metricsList = new ArrayList<>();

    /**
     * Internal structure to combine the three limits available for each metric: gray, warning (yellow), error (red).
     */
    private static class Limit {
        double gray = 0;
        double yellow = 0;
        double red = 0;

        @Override
        public String toString() {
            return "(" + gray + " / " + yellow + " / " + red + ")";
        }
    }

    /**
     * Provides an adapter from DataCollector to MetricsCollector.
     */
    private class MetricCollectorAdapter implements MetricsCollector {

        private final DataCollector<Metric> collector;

        private MetricCollectorAdapter(DataCollector<Metric> collector) {
            this.collector = collector;
        }

        @Override
        public void metric(String code, String label, double value, String unit, MetricState state) {
            collector.add(new Metric(code, label, value, state, unit));
        }

        @Override
        public void metric(String code, String limitType, String label, double value, String unit) {
            collector.add(new Metric(code, label, value, computeState(limitType, value), unit));
        }

        @Override
        public void differentialMetric(String code, String limitType, String label, double currentValue, String unit) {
            Double lastValue = differentials.get(code);
            if (lastValue != null) {
                metric(code, limitType, label, currentValue - lastValue, unit);
            }
            differentials.put(code, currentValue);
        }

        /*
         * Computes the state of the metric based in the limits given in the config
         */
        private MetricState computeState(String limitType, double value) {
            Limit limit = limits.computeIfAbsent(limitType, this::loadLimit);

            if (value <= limit.gray) {
                return MetricState.GRAY;
            }
            if (limit.red > 0 && value >= limit.red) {
                return MetricState.RED;
            }
            if (limit.yellow > 0 && value >= limit.yellow) {
                return MetricState.YELLOW;
            }
            return MetricState.GREEN;
        }

        private Limit loadLimit(String limitType) {
            Limit limit = new Limit();
            String configPrefix = HEALTH_LIMITS_PREFIX + limitType;
            if (Sirius.getSettings().getConfig().hasPath(configPrefix + LIMIT_TYPE_GRAY)) {
                limit.gray = Sirius.getSettings().getConfig().getDouble(configPrefix + LIMIT_TYPE_GRAY);
            }
            if (Sirius.getSettings().getConfig().hasPath(configPrefix + LIMIT_TYPE_WARNING)) {
                limit.yellow = Sirius.getSettings().getConfig().getDouble(configPrefix + LIMIT_TYPE_WARNING);
            }
            if (Sirius.getSettings().getConfig().hasPath(configPrefix + ".warn")) {
                Log.SYSTEM.WARN("Invalid metrics limit: '%s' - Use: '%s' instead",
                                configPrefix + ".warn",
                                configPrefix + LIMIT_TYPE_WARNING);
            }
            if (Sirius.getSettings().getConfig().hasPath(configPrefix + LIMIT_TYPE_ERROR)) {
                limit.red = Sirius.getSettings().getConfig().getDouble(configPrefix + LIMIT_TYPE_ERROR);
            }

            return limit;
        }
    }

    @Override
    public synchronized void runTimer() throws Exception {
        // Don't even submit a task while a collection is running. The flag is only claimed by the task itself, so
        // that a rejected or dropped task cannot leave it set and stop all further collections...
        if (!collecting.get()) {
            submitCollection();
        }
    }

    /**
     * Starts a collection of all registered providers in the background.
     * <p>
     * This is only separated from {@link #runTimer()} so that tests can observe whether a collection is submitted.
     */
    void submitCollection() {
        tasks.defaultExecutor().start(() -> collectMetrics(providers));
    }

    /**
     * Collects the metrics of the given providers and makes them available via {@link #getMetrics()}.
     * <p>
     * Runs at most one collection at a time: the differential values and the limits are kept in plain maps, and the
     * providers keep state between two calls, e.g. the last GC measurement of the SystemMetricProvider. A collection
     * which is started while another one is still running is skipped rather than queued, so that slow providers
     * cannot pile up waiting collections on the shared executor.
     *
     * @param providersToCollect the providers to collect the metrics from
     */
    void collectMetrics(Collection<MetricProvider> providersToCollect) {
        if (!collecting.compareAndSet(false, true)) {
            return;
        }

        try {
            final DataCollector<Metric> collector = DataCollector.create();
            for (MetricProvider provider : providersToCollect) {
                collectMetrics(collector, provider);
            }
            List<Metric> newMetricsList = collector.getData();
            Collections.sort(newMetricsList);
            metricsList = newMetricsList;
        } finally {
            collecting.set(false);
        }
    }

    private void collectMetrics(DataCollector<Metric> collector, MetricProvider provider) {
        try {
            provider.gather(new MetricCollectorAdapter(collector));
        } catch (Exception exception) {
            Exceptions.handle(exception);
        }
    }

    /**
     * Returns a list of all collected metrics so far.
     *
     * @return a list of all metrics
     */
    public List<Metric> getMetrics() {
        return Collections.unmodifiableList(metricsList);
    }
}
