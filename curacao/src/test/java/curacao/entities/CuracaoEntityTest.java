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

package curacao.entities;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.Multimap;
import org.junit.jupiter.api.Test;

import javax.annotation.Nonnull;
import java.io.OutputStream;

import static com.google.common.net.HttpHeaders.CONTENT_TYPE;
import static com.google.common.net.HttpHeaders.LOCATION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The defaults of a {@link CuracaoEntity}, whose Content-Type is the one among its headers.
 */
public final class CuracaoEntityTest {

    @Test
    public void hasNoContentTypeWithoutHeadersTest() {
        final CuracaoEntity entity = withHeaders(ImmutableListMultimap.of());

        assertEquals(200, entity.getStatus());
        assertNull(entity.getContentType());
    }

    @Test
    public void takesItsContentTypeFromItsHeadersTest() {
        assertEquals("text/csv", withHeaders(ImmutableListMultimap.of(
                LOCATION, "/exports/42",
                CONTENT_TYPE, "text/csv")).getContentType());
        assertEquals("text/csv", withHeaders(ImmutableListMultimap.of("content-type", "text/csv")).getContentType());
        assertNull(withHeaders(ImmutableListMultimap.of(LOCATION, "/exports/42")).getContentType());
    }

    @Test
    public void skipsANullContentTypeAmongItsHeadersTest() {
        final Multimap<String, String> headers = ArrayListMultimap.create();
        headers.put(CONTENT_TYPE, null);
        assertNull(withHeaders(headers).getContentType());

        headers.put(CONTENT_TYPE, "text/csv");
        assertEquals("text/csv", withHeaders(headers).getContentType());
    }

    private static CuracaoEntity withHeaders(
            final Multimap<String, String> headers) {
        return new CuracaoEntity() {
            @Nonnull
            @Override
            public Multimap<String, String> getHeaders() {
                return headers;
            }

            @Override
            public void write(
                    final OutputStream os) {
                // No body.
            }
        };
    }

}
