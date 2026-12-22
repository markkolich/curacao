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

package curacao.core;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.Lists;
import com.google.common.collect.Multimap;
import curacao.annotations.Route.Method;
import curacao.context.CuracaoContext;
import curacao.core.CuracaoInvokable.InvokableClassWithInstance;
import curacao.core.servlet.AsyncContext;
import curacao.exceptions.CuracaoException;
import curacao.exceptions.async.AsyncException;
import curacao.exceptions.routing.MethodNotImplementedException;
import curacao.exceptions.routing.MethodNotSupportedException;
import curacao.exceptions.routing.PathNotFoundException;
import curacao.filters.CuracaoRequestFilter;
import curacao.mappers.MapperTable;
import curacao.mappers.request.AbstractControllerArgumentMapper;
import curacao.mappers.request.RouteTable;
import curacao.matchers.CuracaoPathMatcher;
import curacao.util.helpers.UrlPathHelper;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;

import javax.annotation.Nonnull;
import java.lang.annotation.Annotation;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.net.HttpHeaders.ALLOW;
import static curacao.util.reflection.CuracaoAnnotationUtils.getMapperAnnotation;
import static org.slf4j.LoggerFactory.getLogger;

public final class CuracaoControllerInvoker implements Callable<Object> {

    private static final Logger LOG = getLogger(CuracaoControllerInvoker.class);

    private final CuracaoContext ctx_;

    public CuracaoControllerInvoker(
            @Nonnull final CuracaoContext ctx) {
        ctx_ = checkNotNull(ctx, "Curacao context cannot be null.");
    }

    @Override
    public Object call() throws Exception {
        // A request that waited for a thread past its timeout has been answered already: don't run it.
        checkNotCompleted();
        // The path within the application represents the part of the URI
        // without the Servlet context, if any. For example, if the Servlet
        // content is "/foobar" and the incoming request was GET:/foobar/baz,
        // then this method will return just "/baz".
        // Captured by the request context during the container's dispatch, when a context implementation does.
        final String captured = CuracaoContext.Extensions.getPathWithinApplication(ctx_);
        final String pathWithinApplication = (captured != null)
                ? captured : UrlPathHelper.getPathWithinApplication(ctx_);
        LOG.debug("Computed path within application context (requestUri={}, computedPath={})",
                ctx_, pathWithinApplication);
        // Attach the path within the application to the mutable context.
        CuracaoContext.Extensions.setPathWithinApplication(ctx_, pathWithinApplication);
        final Method method = ctx_.getMethod();
        if (method == null) {
            throw new MethodNotImplementedException("Unknown HTTP method for request: " + ctx_);
        }

        // Every route for the request's method that matches the path; the most specific of them handles it.
        final RouteTable routeTable = CuracaoContext.Extensions.getRouteTable(ctx_);
        final List<Pair<CuracaoInvokable, Map<String, String>>> matches =
                getMatches(routeTable.getRoutesByHttpMethod(method), pathWithinApplication);
        if (matches.isEmpty()) {
            throw notFound(routeTable, method, pathWithinApplication);
        }

        final Pair<CuracaoInvokable, Map<String, String>> invokablePair =
                mostSpecific(matches, pathWithinApplication);
        // Attach the discovered invokable to the mutable context.
        final CuracaoInvokable invokable = invokablePair.getLeft();
        CuracaoContext.Extensions.setInvokable(ctx_, invokable);
        // Attach extracted path variables from the matcher to the mutable context.
        final Map<String, String> pathVars = invokablePair.getRight();
        CuracaoContext.Extensions.setPathVariables(ctx_, pathVars);
        // Invoke each of the request filters attached to the controller method invokable, in order. Any filter
        // may throw an exception, which is totally fair and will be handled by the upper-layer.
        for (final InvokableClassWithInstance<? extends CuracaoRequestFilter> filter : invokable.filters_) {
            filter.instance_.filter(ctx_);
        }
        checkNotCompleted();

        // Build the parameter list to be passed into the controller method via reflection.
        final Object[] parameters = buildParameterList(invokable);

        // Reflection invoke the discovered "controller" method.
        return invokable.method_.invoke(
                // The controller class.
                invokable.controller_.instance_,
                // Method arguments/parameters.
                parameters);
    }

    /**
     * The routes among {@code candidates} that match the path, each with its path variables.
     */
    private List<Pair<CuracaoInvokable, Map<String, String>>> getMatches(
            final List<CuracaoInvokable> candidates,
            final String path) throws Exception {
        final List<Pair<CuracaoInvokable, Map<String, String>>> matches = Lists.newArrayList();
        for (final CuracaoInvokable i : candidates) { // O(n)
            LOG.debug("Checking invokable method candidate: {}", i);
            final CuracaoPathMatcher matcher = i.matcher_.instance_;
            // The matcher will return 'null' if the provided pattern did not match the path within application.
            final Map<String, String> pathVars = matcher.match(ctx_, i.pattern_, path);
            if (pathVars != null) {
                LOG.debug("Extracted path variables: {}", pathVars);
                matches.add(ImmutablePair.of(i, pathVars));
            }
        }

        return matches;
    }

    /**
     * No route for the request's method matches the path: a 405 naming the methods whose routes do, in an
     * {@code Allow} header, or a 404 if none do.
     */
    private CuracaoException notFound(
            final RouteTable routeTable,
            final Method method,
            final String path) throws Exception {
        final List<String> allowed = Lists.newArrayList();
        for (final Method other : Method.values()) {
            if (other != method && !getMatches(routeTable.getRoutesByHttpMethod(other), path).isEmpty()) {
                allowed.add(other.name());
            }
        }

        if (allowed.isEmpty()) {
            return new PathNotFoundException("Found no invokable controller method worthy of servicing request: "
                    + ctx_);
        }

        final Multimap<String, String> headers = ImmutableListMultimap.of(ALLOW, String.join(", ", allowed));
        return new MethodNotSupportedException(headers, "HTTP method not supported by the routes for request: "
                + ctx_);
    }

    /**
     * The most specific of the routes that matched the path. Two matching routes that are equally specific
     * (neither has fewer variables and wildcards, nor more literal characters) are a configuration error: the
     * request fails rather than going to whichever was found first.
     */
    private Pair<CuracaoInvokable, Map<String, String>> mostSpecific(
            final List<Pair<CuracaoInvokable, Map<String, String>>> matches,
            final String path) {
        if (matches.size() == 1) {
            return matches.get(0);
        }

        final List<Pair<CuracaoInvokable, Map<String, String>>> sorted = matches.stream()
                .sorted(Comparator.comparing(match -> match.getLeft().specificity_))
                .collect(ImmutableList.toImmutableList());
        final CuracaoInvokable first = sorted.get(0).getLeft();
        final CuracaoInvokable second = sorted.get(1).getLeft();
        if (first.specificity_.compareTo(second.specificity_) == 0) {
            throw new CuracaoException("Ambiguous routes for " + ctx_.getMethod() + " " + path + ": " + first
                    + " (" + first.pattern_ + ") and " + second + " (" + second.pattern_ + ") are equally "
                    + "specific.");
        }

        return sorted.get(0);
    }

    /**
     * Given an invokable, builds an array of Objects that correspond to the list of arguments (parameters)
     * to be passed into the invokable.
     */
    private Object[] buildParameterList(
            final CuracaoInvokable invokable) throws Exception {
        // The actual method argument/parameter types, in order.
        final Class<?>[] methodParams = invokable.parameterTypes_;
        // Create a new array list with capacity to reduce unnecessary copies,
        // given we're converting this list to an array later.
        final Object[] params = new Object[methodParams.length];
        for (int i = 0, l = methodParams.length; i < l; i++) {
            Object toAdd = null;
            // Get the type/class associated with the method argument/parameter at the given index.
            final Class<?> o = methodParams[i];
            // Is this parameter a "raw object", literally a "java.lang.Object"? If so, skip the special cases below:
            // Object is assignable from each of them, and would otherwise be given the async context.
            final boolean isRawObject = Object.class.equals(o);
            if (!isRawObject && o.isAssignableFrom(AsyncContext.class)) {
                // Special cased here because we don't pass the AsyncContext into the controller
                // argument mappers.
                toAdd = ctx_.getAsyncContext();
            } else if (!isRawObject && o.isAssignableFrom(CuracaoContext.class)) {
                // Special cased here because we don't pass the mutable request context into the controller
                // argument mappers.
                toAdd = ctx_;
            } else if (!isRawObject && o.isAssignableFrom(CuracaoInvokable.class)) {
                toAdd = invokable;
            } else {
                toAdd = resolveArgument(o, invokable.parameterAnnotations_[i]);
            }

            params[i] = toAdd;
        }

        return params;
    }

    /**
     * Resolves a parameter with the argument mappers. If the parameter carries an annotation that the application
     * has annotated mappers for (given its type), only those resolve it, for each such annotation in order: a
     * parameter that carries {@code @Admin} is never handed to a mapper for its type alone. Otherwise the mappers
     * for its type are asked, with the parameter's first annotation that isn't a nullness annotation like
     * {@code @Nullable} (or null if it has none), which tells them what to resolve.
     */
    private Object resolveArgument(
            final Class<?> type,
            final Annotation... annotations) throws Exception {
        final MapperTable mapperTable = CuracaoContext.Extensions.getMapperTable(ctx_);
        boolean claimed = false;
        for (final Annotation annotation : annotations) {
            for (final AbstractControllerArgumentMapper<?> mapper
                    : mapperTable.getArgumentMappersForAnnotation(type, annotation.annotationType())) {
                claimed = true;
                final Object resolved = mapper.resolve(annotation, ctx_);
                if (resolved != null) {
                    return resolved;
                }
            }
        }

        if (claimed) {
            return null;
        }

        final Annotation mapperAnnotation = getMapperAnnotation(annotations);
        // Given a class type, find an argument mapper for it. Note that if no mappers exist for the given
        // type, the method below will ~not~ return null, but rather an empty collection.
        for (final AbstractControllerArgumentMapper<?> mapper : mapperTable.getArgumentMappersForClass(type)) {
            // Ask each mapper, in order, to resolve the argument. The first mapper to resolve (return
            // non-null) wins. User registered mappers are called first given that they are inserted into the
            // multi-map first before the "default" mappers, which allows consumers of this toolkit to register
            // and override default argument mappers for foundational classes like "String", etc. if they wish.
            final Object resolved = mapper.resolve(mapperAnnotation, ctx_);
            if (resolved != null) {
                return resolved;
            }
        }

        return null;
    }

    private void checkNotCompleted() {
        if (ctx_.isCompleted()) {
            throw new AsyncException.WithCompletedRequest("The request was completed before its controller ran: "
                    + ctx_);
        }
    }

}
