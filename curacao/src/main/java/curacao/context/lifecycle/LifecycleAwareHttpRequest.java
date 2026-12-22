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
import curacao.core.servlet.HttpRequest;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * An {@link HttpRequest} that can't be used once its request is completed, nor can its input stream.
 */
/* package */ final class LifecycleAwareHttpRequest implements HttpRequest {

    private final HttpRequest delegate_;
    private final ContextLifecycle lifecycle_;

    /* package */ LifecycleAwareHttpRequest(
            final HttpRequest delegate,
            final ContextLifecycle lifecycle) {
        delegate_ = checkNotNull(delegate, "Request delegate cannot be null.");
        lifecycle_ = checkNotNull(lifecycle, "Context lifecycle cannot be null.");
    }

    @Override
    public Object getDelegate() {
        return lifecycle_.read(delegate_::getDelegate);
    }

    @Override
    public Object getAttribute(
            final String name) {
        return lifecycle_.read(() -> delegate_.getAttribute(name));
    }

    @Override
    public String getMethod() {
        return lifecycle_.read(delegate_::getMethod);
    }

    @Override
    public List<String> getHeaderNames() {
        return lifecycle_.read(delegate_::getHeaderNames);
    }

    @Override
    public List<String> getHeaders(
            final String name) {
        return lifecycle_.read(() -> delegate_.getHeaders(name));
    }

    @Override
    public String getHeader(
            final String name) {
        return lifecycle_.read(() -> delegate_.getHeader(name));
    }

    @Override
    public StringBuffer getRequestURL() {
        return lifecycle_.read(delegate_::getRequestURL);
    }

    @Override
    public String getRequestURI() {
        return lifecycle_.read(delegate_::getRequestURI);
    }

    @Override
    public String getQueryString() {
        return lifecycle_.read(delegate_::getQueryString);
    }

    @Override
    public String getScheme() {
        return lifecycle_.read(delegate_::getScheme);
    }

    @Override
    public boolean isSecure() {
        return lifecycle_.read(delegate_::isSecure);
    }

    @Override
    public String getRemoteAddr() {
        return lifecycle_.read(delegate_::getRemoteAddr);
    }

    @Override
    public String getParameter(
            final String name) {
        return lifecycle_.read(() -> delegate_.getParameter(name));
    }

    @Override
    public List<String> getParameterValues(
            final String name) {
        return lifecycle_.read(() -> delegate_.getParameterValues(name));
    }

    @Override
    public String getPathInfo() {
        return lifecycle_.read(delegate_::getPathInfo);
    }

    @Override
    public List<HttpCookie> getCookies() {
        return lifecycle_.read(delegate_::getCookies);
    }

    @Override
    public int getContentLength() {
        return lifecycle_.read(delegate_::getContentLength);
    }

    @Override
    public long getContentLengthLong() {
        return lifecycle_.read(delegate_::getContentLengthLong);
    }

    @Override
    public String getCharacterEncoding() {
        return lifecycle_.read(delegate_::getCharacterEncoding);
    }

    @Override
    public InputStream getInputStream() throws IOException {
        return new LifecycleAwareInputStream(lifecycle_.read(delegate_::getInputStream), lifecycle_);
    }

}
