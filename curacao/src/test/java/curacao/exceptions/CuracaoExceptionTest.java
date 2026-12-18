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

package curacao.exceptions;

import com.google.common.collect.ImmutableListMultimap;
import org.junit.jupiter.api.Test;

import static com.google.common.net.HttpHeaders.WWW_AUTHENTICATE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * A {@link CuracaoException.WithStatus} carries the status and headers it's sent with, and starts a response
 * entity holding both.
 */
public final class CuracaoExceptionTest {

    @Test
    public void carriesItsStatusAndHeadersTest() {
        final CuracaoException.WithStatus exception = new CuracaoException.WithStatus(401,
                ImmutableListMultimap.of(WWW_AUTHENTICATE, "Basic"), "Who are you?");

        assertEquals(401, exception.getStatus());
        assertEquals(ImmutableListMultimap.of(WWW_AUTHENTICATE, "Basic"), exception.getHeaders());
        assertEquals("Who are you?", exception.getMessage());
        assertNull(exception.getCause());
    }

    @Test
    public void hasNoHeadersUnlessGivenTest() {
        final CuracaoException.WithStatus exception = new CuracaoException.WithStatus(404, "Not here.");

        assertEquals(404, exception.getStatus());
        assertEquals(ImmutableListMultimap.of(), exception.getHeaders());
    }

    @Test
    public void startsAResponseEntityWithItsStatusAndHeadersTest() {
        final CuracaoException.WithStatus exception = new CuracaoException.WithStatus(401,
                ImmutableListMultimap.of(WWW_AUTHENTICATE, "Basic"), "Who are you?");

        assertEquals(401, exception.toResponseEntity().body("error").getStatus());
        assertEquals(ImmutableListMultimap.of(WWW_AUTHENTICATE, "Basic"),
                exception.toResponseEntity().build().getHeaders());
    }

}
