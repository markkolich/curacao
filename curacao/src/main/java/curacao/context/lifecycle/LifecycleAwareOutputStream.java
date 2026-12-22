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
import java.io.OutputStream;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * An {@link OutputStream} that can't be used once its request is completed.
 */
/* package */ final class LifecycleAwareOutputStream extends OutputStream {

    private final OutputStream delegate_;
    private final ContextLifecycle lifecycle_;

    /* package */ LifecycleAwareOutputStream(
            final OutputStream delegate,
            final ContextLifecycle lifecycle) {
        delegate_ = checkNotNull(delegate, "Output stream delegate cannot be null.");
        lifecycle_ = checkNotNull(lifecycle, "Context lifecycle cannot be null.");
    }

    @Override
    public void write(
            final int b) throws IOException {
        lifecycle_.run(() -> delegate_.write(b));
    }

    @Override
    public void write(
            final byte[] b,
            final int off,
            final int len) throws IOException {
        lifecycle_.run(() -> delegate_.write(b, off, len));
    }

    @Override
    public void flush() throws IOException {
        lifecycle_.run(delegate_::flush);
    }

    @Override
    public void close() throws IOException {
        lifecycle_.run(delegate_::close);
    }

}
