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

import java.io.IOException;
import java.io.InputStream;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * An {@link InputStream} that can't be used once its request is completed. Reads don't hold the request's lock, so a
 * slow upload can't hold up the response to a timeout; what a read returns is thrown away if the request was
 * completed meanwhile. Bytes it took from the next request on the connection can't be put back, though.
 */
/* package */ final class LifecycleAwareInputStream extends InputStream {

    private final InputStream delegate_;
    private final ContextLifecycle lifecycle_;

    /* package */ LifecycleAwareInputStream(
            final InputStream delegate,
            final ContextLifecycle lifecycle) {
        delegate_ = checkNotNull(delegate, "Input stream delegate cannot be null.");
        lifecycle_ = checkNotNull(lifecycle, "Context lifecycle cannot be null.");
    }

    @Override
    public int read() throws IOException {
        return lifecycle_.read(delegate_::read);
    }

    @Override
    public int read(
            final byte[] b,
            final int off,
            final int len) throws IOException {
        return lifecycle_.read(() -> delegate_.read(b, off, len));
    }

    @Override
    public long skip(
            final long n) throws IOException {
        return lifecycle_.read(() -> delegate_.skip(n));
    }

    @Override
    public int available() throws IOException {
        return lifecycle_.read(delegate_::available);
    }

    @Override
    public void close() throws IOException {
        lifecycle_.checkUsable();
        delegate_.close();
    }

}
