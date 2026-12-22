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

import curacao.core.servlet.HttpCookie;
import curacao.core.servlet.HttpResponse;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Writer;

import static com.google.common.base.Preconditions.checkNotNull;
import static org.slf4j.LoggerFactory.getLogger;

/**
 * An {@link HttpResponse} that can't be used once its request is completed, nor can its output stream or writer.
 */
/* package */ final class LifecycleAwareHttpResponse implements HttpResponse {

    private static final Logger LOG = getLogger(LifecycleAwareHttpResponse.class);

    private final HttpResponse delegate_;
    private final ContextLifecycle lifecycle_;

    /* package */ LifecycleAwareHttpResponse(
            final HttpResponse delegate,
            final ContextLifecycle lifecycle) {
        delegate_ = checkNotNull(delegate, "Response delegate cannot be null.");
        lifecycle_ = checkNotNull(lifecycle, "Context lifecycle cannot be null.");
    }

    @Override
    public Object getDelegate() {
        return lifecycle_.call(delegate_::getDelegate);
    }

    @Override
    public void setStatus(
            final int sc) {
        lifecycle_.run(() -> delegate_.setStatus(sc));
    }

    @Override
    public void setContentType(
            final String type) {
        lifecycle_.run(() -> delegate_.setContentType(type));
    }

    @Override
    public void setContentLengthLong(
            final long length) {
        lifecycle_.run(() -> delegate_.setContentLengthLong(length));
    }

    @Override
    public void setHeader(
            final String name,
            final String value) {
        lifecycle_.run(() -> delegate_.setHeader(name, value));
    }

    @Override
    public void addHeader(
            final String name,
            final String value) {
        lifecycle_.run(() -> delegate_.addHeader(name, value));
    }

    @Override
    public String getHeader(
            final String name) {
        return lifecycle_.call(() -> delegate_.getHeader(name));
    }

    @Override
    public void addCookie(
            final HttpCookie cookie) {
        lifecycle_.run(() -> delegate_.addCookie(cookie));
    }

    @Override
    public void sendRedirect(
            final String location) throws IOException {
        lifecycle_.run(() -> delegate_.sendRedirect(location));
    }

    @Override
    public boolean isCommitted() {
        return lifecycle_.call(delegate_::isCommitted);
    }

    @Override
    public void reset() {
        lifecycle_.run(delegate_::reset);
    }

    @Override
    public void abort() throws IOException {
        lifecycle_.run(() -> {
            lifecycle_.markAborted();
            delegate_.abort();
        });
    }

    /**
     * Cuts the connection without waiting for the lock, so a write blocked on the client fails and frees it.
     */
    /* package */ void abortWithoutLock() {
        try {
            delegate_.abort();
        } catch (final Exception e) {
            LOG.debug("Couldn't cut the connection of a blocked response.", e);
        }
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        return new LifecycleAwareOutputStream(lifecycle_.call(delegate_::getOutputStream), lifecycle_);
    }

    @Override
    public Writer getWriter() throws IOException {
        return new LifecycleAwareWriter(lifecycle_.call(delegate_::getWriter), lifecycle_);
    }

}
