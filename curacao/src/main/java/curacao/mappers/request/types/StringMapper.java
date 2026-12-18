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

package curacao.mappers.request.types;

import com.google.common.collect.ImmutableMap;
import curacao.annotations.parameters.*;
import curacao.annotations.parameters.convenience.*;
import curacao.context.CuracaoContext;
import curacao.core.servlet.HttpCookie;
import curacao.core.servlet.HttpRequest;
import curacao.exceptions.requests.MissingRequiredParameterException;
import curacao.mappers.request.AbstractControllerArgumentMapper;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.annotation.Annotation;
import java.util.List;
import java.util.Map;

import static com.google.common.net.HttpHeaders.ACCEPT;
import static com.google.common.net.HttpHeaders.ACCEPT_CHARSET;
import static com.google.common.net.HttpHeaders.ACCEPT_ENCODING;
import static com.google.common.net.HttpHeaders.ACCEPT_LANGUAGE;
import static com.google.common.net.HttpHeaders.AUTHORIZATION;
import static com.google.common.net.HttpHeaders.CONNECTION;
import static com.google.common.net.HttpHeaders.CONTENT_TYPE;
import static com.google.common.net.HttpHeaders.COOKIE;
import static com.google.common.net.HttpHeaders.DATE;
import static com.google.common.net.HttpHeaders.HOST;
import static com.google.common.net.HttpHeaders.IF_MATCH;
import static com.google.common.net.HttpHeaders.IF_MODIFIED_SINCE;
import static com.google.common.net.HttpHeaders.USER_AGENT;
import static com.google.common.net.HttpHeaders.VIA;

public final class StringMapper extends AbstractControllerArgumentMapper<String> {

    /**
     * The annotations that resolve to a request header, by annotation type, with the header each one reads.
     */
    private static final Map<Class<? extends Annotation>, String> HEADER_ANNOTATIONS =
            ImmutableMap.<Class<? extends Annotation>, String>builder()
            .put(Accept.class, ACCEPT)
            .put(AcceptCharset.class, ACCEPT_CHARSET)
            .put(AcceptEncoding.class, ACCEPT_ENCODING)
            .put(AcceptLanguage.class, ACCEPT_LANGUAGE)
            .put(Authorization.class, AUTHORIZATION)
            .put(Connection.class, CONNECTION)
            .put(ContentType.class, CONTENT_TYPE)
            .put(Date.class, DATE)
            .put(Host.class, HOST)
            .put(IfMatch.class, IF_MATCH)
            .put(IfModifiedSince.class, IF_MODIFIED_SINCE)
            .put(UserAgent.class, USER_AGENT)
            .put(Via.class, VIA)
            .build();

    @Nullable
    @Override
    public String resolve(
            @Nullable final Annotation annotation,
            @Nonnull final CuracaoContext ctx) throws Exception {
        if (annotation == null) {
            return null;
        }

        final HttpRequest request = ctx.getRequest();
        final String headerName = HEADER_ANNOTATIONS.get(annotation.annotationType());
        if (headerName != null) {
            return request.getHeader(headerName);
        } else if (annotation instanceof Cookie) {
            return resolveCookie((Cookie) annotation, request);
        } else if (annotation instanceof Query) {
            return resolveQuery((Query) annotation, request);
        } else if (annotation instanceof Path) {
            // NOTE: At this point, path variables is guaranteed to be non-null.
            // The invoked controller that got us here is required to return
            // a non-null Map to indicate "yes, I will handle the request".
            return CuracaoContext.Extensions.getPathVariables(ctx).get(((Path) annotation).value());
        } else if (annotation instanceof Header) {
            final String header = ((Header) annotation).value();
            return ("".equals(header)) ? request.getMethod() : request.getHeader(header);
        } else if (annotation instanceof RequestUri) {
            return resolveRequestUri((RequestUri) annotation, ctx);
        } else if (annotation instanceof Extension) {
            return resolveExtension(ctx);
        }

        return null;
    }

    @Nullable
    private static String resolveCookie(
            final Cookie annotation,
            final HttpRequest request) {
        final String cookieName = annotation.value();
        return ("".equals(cookieName))
                // No "value" (name) was provided with this Cookie annotation.
                // Return the raw Cookie request header.
                ? request.getHeader(COOKIE)
                // A cookie name was provided, look it up in the incoming Cookie
                // HTTP request header or return null if the cookie by name
                // was not found.
                : getCookieByName(request.getCookies(), cookieName);
    }

    @Nullable
    private static String resolveQuery(
            final Query query,
            final HttpRequest request) {
        final String result = request.getParameter(query.value());
        if (result == null && query.required()) {
            throw new MissingRequiredParameterException("Request missing required query parameter: "
                    + query.value());
        }

        return result;
    }

    private static String resolveRequestUri(
            final RequestUri annotation,
            final CuracaoContext ctx) {
        return (annotation.includeContext())
                // The full request URI, straight from the request.
                ? ctx.getRequest().getRequestURI()
                // The URI sans the Servlet context path. For example, if the
                // request is GET:/foobar/dog/cat and the Servlet context is
                // "foobar" then the path within application would be
                // GET:/dog/cat as extracted.
                : CuracaoContext.Extensions.getPathWithinApplication(ctx);
    }

    /**
     * The extension of the last path segment only: "/files/report.pdf" has "pdf", "/v1.2/report" has none. The
     * path within the application already has any ";" parameters (a jsessionid) removed.
     */
    @Nullable
    private static String resolveExtension(
            final CuracaoContext ctx) {
        final String captured = CuracaoContext.Extensions.getPathWithinApplication(ctx);
        final String path = (captured != null) ? captured : ctx.getRequest().getRequestURI();
        final String lastSegment = path.substring(path.lastIndexOf('/') + 1);
        final int dotIndex = lastSegment.lastIndexOf('.');

        return (dotIndex < 0) ? null : lastSegment.substring(dotIndex + 1);
    }

    private static String getCookieByName(
            final List<HttpCookie> cookies,
            final String name) {
        String result = null;
        if (cookies != null) {
            for (final HttpCookie cookie : cookies) {
                if (cookie.getName().equals(name)) {
                    result = cookie.getValue();
                    break;
                }
            }
        }

        return result;
    }

}
