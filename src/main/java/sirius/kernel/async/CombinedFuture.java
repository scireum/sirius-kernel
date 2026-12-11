/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.async;

import sirius.kernel.commons.Explain;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Permits to await the completion of multiple {@link Promise promises} or {@link Future futures}.
 * <p>
 * A CombinedFuture shall only be used once and after a call to <tt>asFuture</tt>, no further promises should be added.
 * <p>
 * The general call pattern looks like that:
 * <pre>
 * {@code
 *      CombinedFuture b = new CombinedFuture();
 *      b.add(somePromise);
 *      b.add(anotherPromise);
 *
 *      b.asFuture().await(Duration.ofMinutes(1));
 * }
 * </pre>
 */
@ParametersAreNonnullByDefault
public class CombinedFuture {

    private final AtomicInteger promisesOpen = new AtomicInteger(0);
    @SuppressWarnings("java:S3077")
    @Explain("The error is only ever replaced as a whole and never modified, so a volatile reference is sufficient.")
    private volatile Throwable lastError;

    /**
     * Contains the future handed out by {@link #asFuture()}.
     * <p>
     * The last promise may complete in another thread while <tt>asFuture</tt> runs. As both access this reference
     * and the number of open promises atomically, either that thread sees the future, or <tt>asFuture</tt> sees that
     * no promise is open anymore, so the completion is never missed. Being set atomically also ensures that
     * concurrent calls of <tt>asFuture</tt> hand out the same future.
     */
    private final AtomicReference<Future> completionFuture = new AtomicReference<>();

    /**
     * Ensures that the future is completed only once, as <tt>asFuture</tt> and the handler of the last promise may
     * see each other and then both try to complete it.
     */
    private final AtomicBoolean completed = new AtomicBoolean();

    /**
     * Adds a promise to wait for.
     * <p>
     * Note that one must not call <tt>add</tt> after calling <tt>asFuture</tt>.
     *
     * @param promise the promise to wait for
     */
    @SuppressWarnings("unchecked")
    public void add(Promise<?> promise) {
        if (completionFuture.get() != null) {
            throw new IllegalStateException(
                    "Cannot add more promises to a CombinedFuture after await or asFuture has been called!");
        }

        promisesOpen.incrementAndGet();

        ((Promise<Object>) promise).onComplete(new CompletionHandler<Object>() {
            @Override
            public void onSuccess(@Nullable Object value) throws Exception {
                handleSuccessfulPromise();
            }

            @Override
            public void onFailure(Throwable throwable) throws Exception {
                handleFailedPromise(throwable);
            }
        });
    }

    private void handleSuccessfulPromise() {
        if (promisesOpen.decrementAndGet() > 0) {
            return;
        }
        Future future = completionFuture.get();
        if (future != null) {
            complete(future);
        }
    }

    private void handleFailedPromise(Throwable throwable) {
        lastError = throwable;
        handleSuccessfulPromise();
    }

    /**
     * Returns a {@link Future} which completes once all added promises have completed.
     * <p>
     * The future also waits for all promises if one of them fails early. It then fails with the error of one of the
     * failed promises, otherwise it completes successfully. Repeated calls return the same future.
     *
     * @return a future which can be used to add completion handlers for all added promises.
     */
    public Future asFuture() {
        Future future = completionFuture.get();
        if (future != null) {
            return future;
        }

        Future candidate = new Future();
        if (!completionFuture.compareAndSet(null, candidate)) {
            return completionFuture.get();
        }
        if (promisesOpen.get() == 0) {
            complete(candidate);
        }

        return candidate;
    }

    /**
     * Completes the given future unless this has already happened.
     *
     * @param future the future to complete, which is the one handed out by {@link #asFuture()}
     */
    private void complete(Future future) {
        if (!completed.compareAndSet(false, true)) {
            return;
        }

        Throwable error = lastError;
        if (error != null) {
            future.fail(error);
        } else {
            future.success();
        }
    }
}
