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

package curacao.context;

import com.google.common.collect.Maps;
import curacao.annotations.Route.Method;
import curacao.context.lifecycle.ContextLifecycle;
import curacao.core.CuracaoCoreObjectMap;
import curacao.core.servlet.AsyncContext;
import curacao.core.servlet.HttpRequest;
import curacao.core.servlet.HttpResponse;
import curacao.core.servlet.ServletContext;
import curacao.exceptions.async.AsyncException;
import curacao.util.helpers.UrlPathHelper;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * An object that represents a mutable "request context" within a single thread. There is only one of these
 * context instances per Curacao processing thread.
 * <p>
 * This object is instantiated once when the underlying {@link AsyncContext} is created by the Servlet
 * container, and persists across the entire request and response lifecycle. This is much better than a
 * thread local, because if a large object is attached to the internal property map herein, and the
 * consumer forgets to "clean up" that object, it will organically fall off and eventually be garbage-collected
 * by the JVM. A thread local, on the other hand attaches objects directly to the thread itself which may
 * persist for the life of the thread (which could very well be for the life of the JVM) leading to awful
 * memory leaks. We use our own context object here so the consumer can attach whatever they want for the
 * lifetime of the request/response, and have some confidence that it will be GC'ed organically when Curacao
 * is done using it.
 * <p>
 * Its async context, request and response are lifecycle wrappers around the container's, from its
 * {@link ContextLifecycle}: once the request is completed, every call on them throws an
 * {@link AsyncException.WithCompletedRequest}.
 */
public final class CuracaoRequestContext implements CuracaoContext {

    private final ServletContext servletCtx_;

    private final ContextLifecycle lifecycle_;
    private final Method method_;

    /**
     * The method and URL of the request, kept for {@link #toString()}, since the request itself can no longer be
     * read once it's been completed.
     */
    private final String description_;

    /**
     * When this context was created, in milliseconds.
     */
    private final long creationTime_;

    /**
     * A set of mutable properties attached to this request context that
     * is passed from one controller method argument mapper to another.
     * This allows one argument mapper to attach properties that can then
     * be used/consumed by another argument mapper later in the processing
     * chain.
     */
    private final Map<String, Object> propertyMap_;

    /**
     * A context for a request, with the {@link ContextLifecycle} its servlet adapter built around the container's
     * async context. The adapter keeps the lifecycle, for its async listener; this context never hands it out.
     */
    public CuracaoRequestContext(
            @Nonnull final CuracaoCoreObjectMap coreObjectMap,
            @Nonnull final ContextLifecycle lifecycle) {
        checkNotNull(coreObjectMap, "Core object map cannot be null.");
        lifecycle_ = checkNotNull(lifecycle, "Context lifecycle cannot be null.");
        // The following extracted from the core object map are guaranteed to be non-null, by enforcement in the
        // core object map constructor itself.
        servletCtx_ = coreObjectMap.servletCtx_;
        method_ = Method.fromString(lifecycle_.getRequest().getMethod());
        description_ = describe(lifecycle_.getRequest());
        creationTime_ = System.currentTimeMillis();
        // Synchronized: the request is handled on Curacao's threads, but a timeout renders on the container's.
        propertyMap_ = Collections.synchronizedMap(Maps.newHashMap());

        Extensions.setComponentTable(this, coreObjectMap.componentTable_);
        Extensions.setRouteTable(this, coreObjectMap.routeTable_);
        Extensions.setMapperTable(this, coreObjectMap.mapperTable_);
        // Capture the path now, on the container's thread, while the request is still inside this dispatch.
        // Curacao handles the request asynchronously, and once the dispatch returns, a forwarded or error page
        // request reverts to its original URI.
        Extensions.setPathWithinApplication(this, UrlPathHelper.getPathWithinApplication(this));
    }

    @Override
    public boolean isCompleted() {
        return lifecycle_.isCompleted();
    }

    @Override
    public long getCreationTime() {
        return creationTime_;
    }

    @Nonnull
    @Override
    public ServletContext getServletContext() {
        return servletCtx_;
    }

    @Nonnull
    @Override
    public AsyncContext getAsyncContext() {
        return lifecycle_.getAsyncContext();
    }

    @Nullable
    @Override
    public Method getMethod() {
        return method_;
    }

    @Nonnull
    @Override
    public HttpRequest getRequest() {
        return lifecycle_.getRequest();
    }

    @Nonnull
    @Override
    public HttpResponse getResponse() {
        return lifecycle_.getResponse();
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T getProperty(
            final String key) {
        return (T) propertyMap_.get(key);
    }

    @Override
    public void setProperty(
            final String key,
            final Object value) {
        propertyMap_.put(key, value);
    }

    /**
     * Given a {@link HttpRequest} returns a String representing the HTTP request method, and full
     * request URI (including any query parameters... a.k.a., the "query string").
     */
    @Override
    public String toString() {
        return description_;
    }

    /**
     * Does nothing: the properties stay readable, since a controller still running after its request timed out may
     * read them, and they go when the context does.
     */
    @Override
    public void close() throws IOException {
        // Noop
    }

    private static String describe(
            final HttpRequest request) {
        final StringBuffer requestUrl = request.getRequestURL();
        final String queryString = request.getQueryString();
        if (queryString != null) {
            requestUrl.append("?").append(queryString);
        }

        // The container's own method, so one Curacao doesn't know is named too.
        return "[" + request.getMethod() + " " + requestUrl + "]";
    }

}
