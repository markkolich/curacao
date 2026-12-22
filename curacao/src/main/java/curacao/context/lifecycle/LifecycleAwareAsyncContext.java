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
import org.slf4j.Logger;

import static com.google.common.base.Preconditions.checkNotNull;
import static org.slf4j.LoggerFactory.getLogger;

/**
 * An {@link AsyncContext} that can't be used once its request is completed. Completing or dispatching it holds the
 * request's lock, and marks the request completed before the container sees it, so nothing can reach the container's
 * request and response after.
 */
/* package */ final class LifecycleAwareAsyncContext implements AsyncContext {

    private static final Logger LOG = getLogger(LifecycleAwareAsyncContext.class);

    private final AsyncContext delegate_;
    private final HttpRequest request_;
    private final HttpResponse response_;
    private final ContextLifecycle lifecycle_;

    /* package */ LifecycleAwareAsyncContext(
            final AsyncContext delegate,
            final HttpRequest request,
            final HttpResponse response,
            final ContextLifecycle lifecycle) {
        delegate_ = checkNotNull(delegate, "Async context delegate cannot be null.");
        request_ = checkNotNull(request, "Request cannot be null.");
        response_ = checkNotNull(response, "Response cannot be null.");
        lifecycle_ = checkNotNull(lifecycle, "Context lifecycle cannot be null.");
    }

    @Override
    public Object getDelegate() {
        return lifecycle_.call(delegate_::getDelegate);
    }

    @Override
    public HttpRequest getRequest() {
        lifecycle_.checkUsable();
        return request_;
    }

    @Override
    public HttpResponse getResponse() {
        lifecycle_.checkUsable();
        return response_;
    }

    @Override
    public void setTimeout(
            final long timeout) {
        lifecycle_.run(() -> delegate_.setTimeout(timeout));
    }

    @Override
    public long getTimeout() {
        return lifecycle_.call(delegate_::getTimeout);
    }

    @Override
    public void dispatch(
            final String path) {
        lifecycle_.end(() -> delegate_.dispatch(path));
    }

    @Override
    public void dispatch() {
        lifecycle_.end(delegate_::dispatch);
    }

    @Override
    public void complete() {
        lifecycle_.end(delegate_::complete);
    }

    /**
     * Completes the container's request though Curacao has already marked it completed, after its connection was cut.
     */
    /* package */ void completeWithoutLock() {
        try {
            delegate_.complete();
        } catch (final Exception e) {
            LOG.debug("Exception occurred while completing a request whose connection was cut.", e);
        }
    }

}
