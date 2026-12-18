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

import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.Multimap;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.OutputStream;
import java.util.Map;
import java.util.Objects;

import static com.google.common.net.HttpHeaders.CONTENT_TYPE;
import static curacao.core.servlet.HttpStatus.SC_OK;

public interface CuracaoEntity {

    /**
     * The HTTP response status code that should be returned with this entity. Must be >= 100. Defaults to 200.
     */
    default int getStatus() {
        return SC_OK;
    }

    /**
     * The HTTP response MIME Content-Type that should be returned with this entity. The value returned from
     * calling this method is sent back to the client in the "Content-Type" header. Defaults to the "Content-Type"
     * among {@link #getHeaders()} (the first, matched without regard to case), or null if there's none, in which
     * case none is set on the response. An entity that writes a body should override this or give that header, or
     * the body is sent without a "Content-Type".
     */
    @Nullable
    default String getContentType() {
        return getHeaders().entries().stream()
                .filter(header -> CONTENT_TYPE.equalsIgnoreCase(header.getKey()))
                .map(Map.Entry::getValue)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    /**
     * The HTTP response headers that should be returned with this entity, by header name; a name with several
     * values is sent as several headers. Each header replaces any header of the same name already on the response
     * (set by a filter, say), so the entity has the last word on the headers it names, and leaves the others be.
     * A "Content-Type" here is what {@link #getContentType()} returns by default; an entity that overrides that to
     * return another type sends that one instead, since it's set after these.
     * Header names are matched without regard to case, as in HTTP: two keys that differ only in case are one
     * header, and the later replaces the earlier. A null value is skipped. Never null: none, the default, is an
     * empty map.
     */
    @Nonnull
    default Multimap<String, String> getHeaders() {
        return ImmutableListMultimap.of();
    }

    /**
     * Called when the entity should write itself out to the provided {@link OutputStream}. Note that this
     * {@link OutputStream} may be raw from the Servlet container, or may be a buffered stream as managed
     * by the Curacao toolkit.
     *
     * @param os The stream to write to.
     * @throws Exception If any errors or exceptions occur during the writing to the output stream.
     */
    void write(final OutputStream os) throws Exception;

}
