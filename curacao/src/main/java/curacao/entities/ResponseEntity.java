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
import java.util.Map;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.net.HttpHeaders.CONTENT_TYPE;
import static curacao.core.servlet.HttpStatus.SC_OK;

/**
 * A response as a controller returns it, much as in Spring or Jersey: a status, headers and a body, which is plain
 * data that knows nothing of HTTP or of how it's serialized. It isn't a {@link CuracaoEntity}: a response mapper
 * for {@code ResponseEntity} writes the body, typically as JSON through the one object mapper the application
 * configures, such as with {@code curacao.jackson.entities.JacksonEntity}.
 *
 * <pre>{@code
 * return ResponseEntity.ok(user);
 * return ResponseEntity.status(SC_CREATED).header(LOCATION, "/users/" + user.getId()).body(user);
 * return ResponseEntity.status(SC_NO_CONTENT).build();
 * }</pre>
 *
 * <p>A body is never null: {@link #ok} and {@link Builder#body} refuse one (unlike Spring's {@code ok(null)}), and
 * {@link Builder#build()} makes a response without a body. A controller that returns a {@code ResponseEntity} never
 * returns null either: Curacao renders nothing for a null, and the request is left open until it times out.</p>
 *
 * <p>With no mapper of the application's for it, a {@code ResponseEntity} without a body is sent as its status and
 * headers, and one with a body as a 500, since Curacao can't know how to write the body.</p>
 *
 * @param <T> the type of the body
 */
public final class ResponseEntity<T> {

    private final int status_;
    private final ImmutableListMultimap<String, String> headers_;
    private final T body_;

    private ResponseEntity(
            final int status,
            final ImmutableListMultimap<String, String> headers,
            @Nullable final T body) {
        status_ = status;
        headers_ = headers;
        body_ = body;
    }

    /**
     * A 200 with the given body.
     */
    public static <T> ResponseEntity<T> ok(
            @Nonnull final T body) {
        return status(SC_OK).body(body);
    }

    /**
     * A builder for a response with the given status, at least 200.
     */
    public static Builder status(
            final int status) {
        return new Builder(status);
    }

    public int getStatus() {
        return status_;
    }

    /**
     * The headers, by name; a name with several values is sent as several headers. Never null.
     */
    @Nonnull
    public Multimap<String, String> getHeaders() {
        return headers_;
    }

    /**
     * The value of its Content-Type header, if it has one (the first, matched without regard to case), else null.
     * A response mapper sends this rather than its own default.
     */
    @Nullable
    public String getContentType() {
        return headers_.entries().stream()
                .filter(header -> CONTENT_TYPE.equalsIgnoreCase(header.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    /**
     * The body, or null if the response has none.
     */
    @Nullable
    public T getBody() {
        return body_;
    }

    @Override
    public String toString() {
        return "ResponseEntity(" + status_ + ", " + headers_ + ", " + body_ + ")";
    }

    public static final class Builder {

        private final int status_;
        private final ImmutableListMultimap.Builder<String, String> headers_;

        private Builder(
                final int status) {
            checkArgument(status >= SC_OK, "HTTP response status cannot be < " + SC_OK + ": " + status);
            status_ = status;
            headers_ = ImmutableListMultimap.builder();
        }

        public Builder header(
                @Nonnull final String name,
                @Nonnull final String value) {
            checkNotNull(name, "Header name cannot be null.");
            checkNotNull(value, "Header value cannot be null.");
            headers_.put(name, value);
            return this;
        }

        /**
         * Adds every header given, skipping null values, as {@code renderEntity} does.
         */
        public Builder headers(
                @Nonnull final Multimap<String, String> headers) {
            checkNotNull(headers, "Headers cannot be null.");
            headers.entries().stream()
                    .filter(header -> header.getValue() != null)
                    .forEach(header -> header(header.getKey(), header.getValue()));
            return this;
        }

        /**
         * The response, with the given body.
         */
        public <T> ResponseEntity<T> body(
                @Nonnull final T body) {
            checkNotNull(body, "The body cannot be null: build() makes a response without one.");
            return new ResponseEntity<>(status_, headers_.build(), body);
        }

        /**
         * The response, without a body.
         */
        public <T> ResponseEntity<T> build() {
            return new ResponseEntity<>(status_, headers_.build(), null);
        }

    }

}
