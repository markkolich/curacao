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

package curacao.gson.entities;

import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.Multimap;
import com.google.gson.Gson;
import curacao.entities.CuracaoEntity;
import curacao.entities.ResponseEntity;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;

import static com.google.common.base.MoreObjects.firstNonNull;
import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.net.MediaType.JSON_UTF_8;
import static curacao.core.servlet.HttpStatus.SC_OK;
import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Writes a value as UTF-8 JSON with a {@link Gson} instance, streaming it to the response, never holding it in
 * memory. It's what a response mapper renders, in the role of a Jersey {@code MessageBodyWriter} or a Spring
 * {@code HttpMessageConverter}: the value is plain data, and the {@code Gson} is the application's own, configured
 * once, typically in a component the response mapper is given. {@code AbstractGsonReturnTypeMapper} is that response
 * mapper, already written.
 *
 * <p>There's always a body. A {@link ResponseEntity} gives the status, the headers and the body, sent as JSON with the
 * Content-Type it gives, if any, such as {@code application/problem+json}; one without a body is refused, since there's
 * no JSON to write. Any other value is sent as a 200 with that value as the body. Only that outer
 * {@code ResponseEntity} is unwrapped: a body is written as plain data, even one that's a {@code ResponseEntity} or
 * a {@code CuracaoEntity} itself. Gson writes
 * fields, not getters, and writes an anonymous class as {@code null}, so a body is an instance of a named class (or a
 * record, or a map).</p>
 *
 * <p>The status and headers are sent before the body is serialized. So if it can't be, {@link #write} throws, and the
 * client gets that status with the JSON written up to the failure, truncated.</p>
 */
public final class GsonEntity implements CuracaoEntity {

    private final Gson gson_;
    private final int status_;
    private final Multimap<String, String> headers_;
    private final Object body_;
    private final String contentType_;

    private GsonEntity(
            @Nonnull final Gson gson,
            final int status,
            @Nonnull final Multimap<String, String> headers,
            @Nonnull final Object body,
            @Nullable final String contentType) {
        gson_ = checkNotNull(gson, "The Gson instance cannot be null.");
        status_ = status;
        headers_ = headers;
        body_ = body;
        contentType_ = firstNonNull(contentType, JSON_UTF_8.toString());
    }

    /**
     * An entity for a response with a body: its status, headers and body, sent with the response's own Content-Type
     * header, if it has one, else as JSON. A response without a body has nothing to write as JSON, so it's refused.
     *
     * @param gson the Gson instance that writes the body
     * @param entity the status, headers and body to send
     * @return the entity
     */
    public static GsonEntity of(
            @Nonnull final Gson gson,
            @Nonnull final ResponseEntity<?> entity) {
        checkNotNull(entity, "The response entity cannot be null.");
        checkArgument(entity.getBody() != null, "A response entity without a body can't be written as JSON.");
        return new GsonEntity(gson, entity.getStatus(), entity.getHeaders(), entity.getBody(),
                entity.getContentType());
    }

    /**
     * An entity for any value, sent as a 200 with it as the body. A {@link ResponseEntity} is the exception: one
     * held as an {@code Object} is sent as {@link #of(Gson, ResponseEntity)} sends it, never written as the
     * wrapper itself.
     *
     * @param gson the Gson instance that writes the body
     * @param value  the body, or a {@link ResponseEntity}
     * @return the entity
     */
    public static GsonEntity of(
            @Nonnull final Gson gson,
            @Nonnull final Object value) {
        checkNotNull(value, "The value cannot be null.");
        if (value instanceof ResponseEntity) {
            return of(gson, (ResponseEntity<?>) value);
        }
        return new GsonEntity(gson, SC_OK, ImmutableListMultimap.of(), value, null);
    }

    @Override
    public int getStatus() {
        return status_;
    }

    @Nonnull
    @Override
    public Multimap<String, String> getHeaders() {
        return headers_;
    }

    @Nonnull
    @Override
    public String getContentType() {
        return contentType_;
    }

    @Override
    public void write(
            final OutputStream os) throws Exception {
        try (Writer w = new OutputStreamWriter(os, UTF_8)) {
            gson_.toJson(body_, w);
        }
    }

}
