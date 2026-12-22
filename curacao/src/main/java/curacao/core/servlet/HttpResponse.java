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

import java.io.IOException;
import java.io.OutputStream;
import java.io.Writer;

public interface HttpResponse {

    Object getDelegate();

    void setStatus(
            final int sc);

    void setContentType(
            final String type);

    /**
     * Sets the length of the response body, in bytes, so the container can send a {@code Content-Length} rather than
     * a chunked body.
     */
    void setContentLengthLong(
            final long length);

    void setHeader(
            final String name,
            final String value);

    void addHeader(
            final String name,
            final String value);

    String getHeader(
            final String name);

    void addCookie(
            final HttpCookie cookie);

    void sendRedirect(
            final String location) throws IOException;

    /**
     * Whether the status and headers have already been sent, after which they can't be changed.
     */
    boolean isCommitted();

    /**
     * Clears the status, the headers and any body not yet sent.
     *
     * @throws IllegalStateException if the response is already committed
     */
    void reset();

    /**
     * Cuts the connection without finishing the response, so the client can tell it's incomplete rather than take
     * what it got as the whole response: for a response that fails after part of it was sent. Jetty supports this;
     * on a container that doesn't, it throws an {@link IllegalStateException}.
     */
    void abort() throws IOException;

    OutputStream getOutputStream() throws IOException;

    Writer getWriter() throws IOException;

}
