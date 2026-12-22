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

package curacao.core.servlet;

import com.google.common.collect.ImmutableMultimap;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface HttpRequest {

    Object getDelegate();

    Object getAttribute(
            final String name);

    String getMethod();

    List<String> getHeaderNames();

    List<String> getHeaders(
            final String name);

    default Map<String, Collection<String>> getHeaders() {
        final ImmutableMultimap.Builder<String, String> headerBuilder = ImmutableMultimap.builder();

        final List<String> headerNames = getHeaderNames();
        for (final String headerName : headerNames) {
            final List<String> headers = getHeaders(headerName);
            headerBuilder.putAll(headerName, headers);
        }

        return headerBuilder.build().asMap();
    }

    String getHeader(
            final String name);

    StringBuffer getRequestURL();

    String getRequestURI();

    String getQueryString();

    /**
     * The scheme the request was made with, such as {@code http} or {@code https}. Behind a reverse proxy, the same
     * caveat applies as for {@link #getRemoteAddr()}.
     */
    String getScheme();

    /**
     * Whether the request was made over a secure channel, such as HTTPS. Behind a reverse proxy, the same caveat
     * applies as for {@link #getRemoteAddr()}.
     */
    boolean isSecure();

    /**
     * The IP address of the client that sent the request.
     *
     * <p>Behind a reverse proxy, this is the proxy's address, unless the container trusts the proxy's forwarding
     * headers (in Jetty, a {@code ForwardedRequestCustomizer}). Jetty trusts them from anyone who can connect, so
     * only do that when nothing but the proxy can reach the server, and the proxy replaces {@code X-Forwarded-For}
     * rather than adding to the client's.</p>
     */
    String getRemoteAddr();

    String getParameter(
            final String name);

    /**
     * Every value of the given query or form parameter, in order, such as both {@code a} and {@code b} for
     * {@code ?tag=a&tag=b}; empty if there are none. Values from a form body follow those of the query string.
     */
    List<String> getParameterValues(
            final String name);

    String getPathInfo();

    List<HttpCookie> getCookies();

    int getContentLength();

    long getContentLengthLong();

    String getCharacterEncoding();

    InputStream getInputStream() throws IOException;

}
