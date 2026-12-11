/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import sirius.kernel.async.CallContext;
import sirius.kernel.commons.Explain;
import sirius.kernel.commons.TimeProvider;
import sirius.kernel.di.Injector;

import java.time.Clock;

/**
 * JUnit 5 extension to support the Sirius framework lifecycle. Annotated test classes will be provisioned with
 * a running framework and a cleared {@link CallContext} before each test.
 * <p>
 * After each test, the clocks of the {@link TimeProvider} are reset to the system clock, so that a test which
 * pins a fixed clock cannot leak it into the tests running after it.
 */
public class SiriusExtension implements BeforeAllCallback, BeforeEachCallback, AfterEachCallback {

    @Override
    public void beforeAll(ExtensionContext context) {
        // Allow setting restricted HTTP headers, like `Origin:` … Only very few tests actually need this, but it is
        // required to set the property before any HttpURLConnection is created, so we do it here globally unless
        // the JVM was already configured explicitly.
        if (System.getProperty("sun.net.http.allowRestrictedHeaders") == null) {
            System.setProperty("sun.net.http.allowRestrictedHeaders", "true");
        }

        TestHelper.setUp(SiriusExtension.class);
    }

    @Override
    public void beforeEach(ExtensionContext context) throws Exception {
        CallContext.initialize();
    }

    @Override
    @SuppressWarnings("java:S8692")
    @Explain("Resetting to the system clocks is the purpose: no test may leak a fixed clock into the next one.")
    public void afterEach(ExtensionContext context) {
        TimeProvider timeProvider = Injector.context().getPart(TimeProvider.class);
        if (timeProvider != null) {
            timeProvider.setClock(Clock.systemDefaultZone());
            timeProvider.setUTCClock(Clock.systemUTC());
        }
    }
}
