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

package curacao.jetty12.fixtures.app;

import com.google.common.base.Ascii;
import com.google.common.collect.ImmutableListMultimap;
import curacao.context.CuracaoContext;
import curacao.exceptions.CuracaoException;
import curacao.filters.CuracaoRequestFilter;

import javax.annotation.Nonnull;

import static com.google.common.net.HttpHeaders.WWW_AUTHENTICATE;

/**
 * Refuses every request with a 401 and its challenge, carried by the thrown exception's entity. Sets a stale
 * challenge on the response first, under a lowercase name, which the entity's replaces all the same, and another
 * header, which it leaves be.
 */
public final class ChallengeFilter implements CuracaoRequestFilter {

    public static final String CHALLENGE = "Bearer realm=\"test\"";
    public static final String STALE_CHALLENGE = "Basic realm=\"stale\"";
    public static final String OTHER_HEADER = "X-Other";

    @Override
    public void filter(
            @Nonnull final CuracaoContext context) throws Exception {
        context.getResponse().setHeader(Ascii.toLowerCase(WWW_AUTHENTICATE), STALE_CHALLENGE);
        context.getResponse().setHeader(OTHER_HEADER, "kept");

        throw new CuracaoException.WithStatus(401, ImmutableListMultimap.of(WWW_AUTHENTICATE, CHALLENGE), null, null);
    }

}
