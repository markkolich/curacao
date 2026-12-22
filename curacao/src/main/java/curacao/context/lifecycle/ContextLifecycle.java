/*
 * Copyright (c) 2027 Mark S. Kolich
 * https://mark.koli.ch
 *
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 */

package curacao.context.lifecycle;

import curacao.core.servlet.AsyncContext;
import curacao.core.servlet.HttpRequest;
import curacao.core.servlet.HttpResponse;
import curacao.exceptions.async.AsyncException;
import org.slf4j.Logger;

import javax.annotation.Nonnull;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

import static com.google.common.base.Preconditions.checkNotNull;
import static org.slf4j.LoggerFactory.getLogger;

/**
 * The lifecycle of one request context: lifecycle wrappers around the container's async context, request and
 * response, and whether the request has been completed. Once it has, every call on the wrappers, and on the streams
 * and writers they give out, throws an {@link AsyncException.WithCompletedRequest}. The container recycles its request
 * and response objects for the next request on the connection, so without this, a controller still running after a
 * timeout could read or write another user's request.
 * <p>
 * Each call on the response holds a lock that completing the request also takes, so no write is under way when the
 * request completes. Calls on the request don't take the lock, so a slow upload can't hold up the response to a
 * timeout: they check before and after, and throw away anything read once the request was completed.
 * <p>
 * Curacao's servlet adapters build one per request, and give it to the request's context and to its async listener,
 * which alone calls {@link #markCompleted()} and {@link #completeAfterFailure()}. Applications don't build one.
 */
public final class ContextLifecycle {

    private static final Logger LOG = getLogger(ContextLifecycle.class);

    /**
     * How long a call waits for the lock at a time before checking again whether the request has been completed.
     */
    private static final long LOCK_WAIT_MS = 500L;

    /**
     * How long to wait for a blocked write to give up the lock once the connection was cut. Jetty 11 fails the write
     * at once; Jetty 12 only once the request completes, after this, so the wait is kept short.
     */
    private static final long ABORTED_LOCK_WAIT_MS = 100L;

    private final LifecycleAwareAsyncContext asyncCtx_;
    private final LifecycleAwareHttpRequest request_;
    private final LifecycleAwareHttpResponse response_;

    /**
     * Held by every call on the async context and response, and by completing the request.
     */
    private final ReentrantLock lock_ = new ReentrantLock();

    /**
     * Whether the request has been completed, after which its async context, request and response are unusable.
     */
    private final AtomicBoolean completed_ = new AtomicBoolean();

    /**
     * Whether the connection was cut, after which a blocked write fails, but on Jetty 12 only once the request
     * completes: so waiting for the lock then would wait for that write forever.
     */
    private final AtomicBoolean aborted_ = new AtomicBoolean();

    public ContextLifecycle(
            @Nonnull final AsyncContext asyncCtx) {
        checkNotNull(asyncCtx, "Async context cannot be null.");
        request_ = new LifecycleAwareHttpRequest(asyncCtx.getRequest(), this);
        response_ = new LifecycleAwareHttpResponse(asyncCtx.getResponse(), this);
        asyncCtx_ = new LifecycleAwareAsyncContext(asyncCtx, request_, response_, this);
    }

    @Nonnull
    public AsyncContext getAsyncContext() {
        return asyncCtx_;
    }

    @Nonnull
    public HttpRequest getRequest() {
        return request_;
    }

    @Nonnull
    public HttpResponse getResponse() {
        return response_;
    }

    /**
     * Whether the request has been completed, after which its async context, request and response can't be used.
     */
    public boolean isCompleted() {
        return completed_.get();
    }

    /**
     * Marks the request completed, for when the container has completed it: every call after throws. It waits a
     * little for a call on the response that is under way to finish, so it usually returns before the container can
     * recycle the request, but not for a write on a connection that was cut. Calling it again does nothing.
     */
    public void markCompleted() {
        completed_.set(true);
        // Wait a little for a call already under way to finish before the container can recycle the request. Not
        // once the connection was cut: a write blocked on it fails only after this returns.
        if (!aborted_.get() && tryLock(LOCK_WAIT_MS)) {
            lock_.unlock();
        }
    }

    /**
     * Ends the request after a timeout or an error, on the container's thread, unless it's already completed, as when
     * Curacao's own response to the failure was sent. Otherwise a response was being rendered when it came. If none of
     * that response has been sent, it's cleared, and the container answers with its error page. If part of it has,
     * the container can't, so this cuts the connection, so the client can tell the response is incomplete, and
     * completes the request itself. Either way, every call after throws.
     * <p>
     * It waits a little for a call on the response that is under way. If that call doesn't finish in time, such as a
     * write blocked on a client that isn't reading, it cuts the connection, which ends that call, rather than hold the
     * container's thread until the client gives up.
     */
    public void completeAfterFailure() {
        if (!tryLock(LOCK_WAIT_MS)) {
            completed_.set(true);
            markAborted();
            response_.abortWithoutLock();
            // Jetty 11 fails the blocked write at once, and Jetty 12 has completed the request already, so this
            // completes it either way.
            final boolean locked = tryLock(ABORTED_LOCK_WAIT_MS);
            try {
                asyncCtx_.completeWithoutLock();
            } finally {
                if (locked) {
                    lock_.unlock();
                }
            }

            return;
        }

        try {
            if (!completed_.get()) {
                // The lock is reentrant, so the wrappers' own calls below can take it too.
                if (response_.isCommitted()) {
                    endCommitted();
                } else {
                    // Clear what the render had set, such as its headers, so the error page doesn't carry them.
                    resetQuietly();
                    completed_.set(true);
                }
            }
        } finally {
            lock_.unlock();
        }
    }

    /**
     * Runs a call on the container's request or response, holding the lock, unless the request has been completed.
     *
     * @throws AsyncException.WithCompletedRequest if the request has been completed
     */
    /* package */ <T, E extends Exception> T call(
            final LifecycleAwareCall<T, E> call) throws E {
        lock();
        try {
            return call.call();
        } finally {
            lock_.unlock();
        }
    }

    /**
     * Runs an action on the container's request or response, holding the lock, unless the request has been completed.
     *
     * @throws AsyncException.WithCompletedRequest if the request has been completed
     */
    /* package */ <E extends Exception> void run(
            final LifecycleAwareAction<E> action) throws E {
        lock();
        try {
            action.run();
        } finally {
            lock_.unlock();
        }
    }

    /**
     * Runs a call on the container's request without the lock, so it can block, as reading the body does. Its result
     * is thrown away if the request was completed by the time it returns, since it may then come from the next request
     * on the connection.
     *
     * @throws AsyncException.WithCompletedRequest if the request has been completed
     */
    /* package */ <T, E extends Exception> T read(
            final LifecycleAwareCall<T, E> call) throws E {
        checkUsable();
        final T result = call.call();
        checkUsable();
        return result;
    }

    /**
     * Throws if the request has been completed, without taking the lock.
     *
     * @throws AsyncException.WithCompletedRequest if the request has been completed
     */
    /* package */ void checkUsable() {
        if (completed_.get()) {
            throw notUsable();
        }
    }

    /**
     * Ends the request with {@code end}, such as completing or dispatching it, holding the lock so no call on it is
     * under way. The request is marked completed first, and is ended only once.
     *
     * @throws AsyncException.WithCompletedRequest if the request was already completed
     */
    /* package */ void end(
            final LifecycleAwareAction<RuntimeException> end) {
        lock_.lock();
        try {
            if (!completed_.compareAndSet(false, true)) {
                throw notUsable();
            }

            end.run();
        } finally {
            lock_.unlock();
        }
    }

    /**
     * Cuts the connection of a committed response, then completes the request. Completing still runs if the cut
     * fails, as on a container that can't, and may itself fail after a cut: either way the request is completed.
     */
    private void endCommitted() {
        markAborted();
        try {
            response_.abort();
        } catch (final Exception e) {
            LOG.debug("Couldn't cut the connection of a failed response.", e);
        }

        try {
            asyncCtx_.complete();
        } catch (final Exception e) {
            LOG.debug("Exception occurred while completing a failed response.", e);
        }
    }

    private void resetQuietly() {
        try {
            response_.reset();
        } catch (final Exception e) {
            LOG.debug("Couldn't clear a failed response.", e);
        }
    }

    /**
     * Records that the connection was cut, or is about to be.
     */
    /* package */ void markAborted() {
        aborted_.set(true);
    }

    /**
     * Takes the lock if it's free within {@code waitMs}, a short wait, which is all the container's thread can spare.
     */
    private boolean tryLock(
            final long waitMs) {
        try {
            return lock_.tryLock(waitMs, TimeUnit.MILLISECONDS);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * Takes the lock unless the request is, or becomes, completed. It waits a little at a time, and checks between
     * waits, so a thread never waits forever for a request another thread is completing.
     */
    private void lock() {
        while (!completed_.get()) {
            try {
                if (lock_.tryLock(LOCK_WAIT_MS, TimeUnit.MILLISECONDS)) {
                    if (!completed_.get()) {
                        return;
                    }

                    lock_.unlock();
                }
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AsyncException("Interrupted while waiting to use the request.", null, e);
            }
        }

        throw notUsable();
    }

    private static AsyncException.WithCompletedRequest notUsable() {
        return new AsyncException.WithCompletedRequest("The request was already completed: its request and response "
                + "can no longer be used.");
    }

}
