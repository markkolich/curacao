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
import com.google.common.collect.Multimap;
import curacao.entities.ResponseEntity;

import javax.annotation.Nonnull;

import static com.google.common.base.Preconditions.checkNotNull;

public class CuracaoException extends RuntimeException {

    public CuracaoException(
            final String message,
            final Exception cause) {
        super(message, cause);
    }

    public CuracaoException(
            final String message) {
        super(message);
    }

    public CuracaoException(
            final Exception cause) {
        super(cause);
    }

    /**
     * A {@link CuracaoException} sent with an HTTP status and, optionally, headers: a 404, say, or a 401 with its
     * "WWW-Authenticate" challenge. It carries no body. Curacao sends it as its status and headers, with no body;
     * a response mapper of the application's for it can send a body as well, keeping the status and headers, much
     * as Spring's {@code ResponseStatusException} or Jersey's {@code WebApplicationException}:
     *
     * <pre>{@code
     * final ResponseEntity<ApiError> error = exception.toResponseEntity().body(new ApiError(exception.getMessage()));
     * renderEntity(response, JacksonEntity.of(mapper_, error));
     * }</pre>
     *
     * <p>{@code WithStatus(status, message)} and {@code WithStatus(status, cause)} both take two arguments, so a call
     * that passes a literal {@code null} as the second, {@code new WithStatus(404, null)} or
     * {@code super(status, null)}, is ambiguous and doesn't compile: pass a typed variable, or cast the null to
     * {@code String} or {@code Exception}.</p>
     */
    public static class WithStatus extends CuracaoException {

        private static final long serialVersionUID = 1L;

        private final int status_;
        private final ImmutableListMultimap<String, String> headers_;

        public WithStatus(
                final int status,
                final Multimap<String, String> headers,
                final String message,
                final Exception cause) {
            super(message, cause);
            status_ = status;
            headers_ = ImmutableListMultimap.copyOf(checkNotNull(headers, "Headers cannot be null."));
        }

        public WithStatus(
                final int status,
                final Multimap<String, String> headers,
                final String message) {
            this(status, headers, message, null);
        }

        public WithStatus(
                final int status,
                final String message,
                final Exception cause) {
            this(status, ImmutableListMultimap.of(), message, cause);
        }

        public WithStatus(
                final int status,
                final String message) {
            this(status, ImmutableListMultimap.of(), message, null);
        }

        public WithStatus(
                final int status,
                final Exception cause) {
            this(status, null, cause);
        }

        /**
         * The status the exception is sent with.
         */
        public final int getStatus() {
            return status_;
        }

        /**
         * The headers the exception is sent with, by name. Never null: none is an empty map. It's an immutable copy
         * of those given, equal to any multimap with the same entries.
         */
        @Nonnull
        public final Multimap<String, String> getHeaders() {
            return headers_;
        }

        /**
         * A builder for a response with the exception's status and headers, to give it a body:
         * {@code toResponseEntity().body(error)}, or {@code build()} for none.
         */
        public final ResponseEntity.Builder toResponseEntity() {
            return ResponseEntity.status(status_).headers(headers_);
        }

    }

}
