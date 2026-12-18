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

package curacao.entities.empty;

import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.Multimap;

import javax.annotation.Nonnull;

/**
 * A status code and headers, with no body: a 401 with its "WWW-Authenticate" challenge, say, as Curacao sends a
 * {@link curacao.exceptions.CuracaoException.WithStatus}.
 */
public final class StatusCodeAndHeadersCuracaoEntity extends AbstractNoResponseBodyCuracaoEntity {

    private final int statusCode_;
    private final ImmutableListMultimap<String, String> headers_;

    public StatusCodeAndHeadersCuracaoEntity(
            final int statusCode,
            final Multimap<String, String> headers) {
        statusCode_ = statusCode;
        headers_ = ImmutableListMultimap.copyOf(headers);
    }

    @Override
    public int getStatus() {
        return statusCode_;
    }

    @Nonnull
    @Override
    public Multimap<String, String> getHeaders() {
        return headers_;
    }

}
