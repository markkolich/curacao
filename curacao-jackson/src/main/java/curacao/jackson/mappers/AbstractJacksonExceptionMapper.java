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

package curacao.jackson.mappers;

import com.fasterxml.jackson.databind.ObjectMapper;
import curacao.core.servlet.AsyncContext;
import curacao.core.servlet.HttpResponse;
import curacao.entities.ResponseEntity;
import curacao.exceptions.CuracaoException;
import org.slf4j.Logger;

import javax.annotation.Nonnull;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * A response mapper that sends an exception with its own status and headers, and an error of the application's as
 * the JSON body. A subclass is the application's, annotated {@code @Mapper}, and gives only the error:
 *
 * <pre>{@code
 * @Mapper
 * public final class ApiExceptionMapper extends AbstractJacksonExceptionMapper<ApiException> {
 *
 *     @Injectable
 *     public ApiExceptionMapper(
 *             final JsonComponent json) {
 *         super(json.getObjectMapper());
 *     }
 *
 *     @Nonnull
 *     @Override
 *     protected Object toError(
 *             @Nonnull final ApiException exception) {
 *         return new ApiError(Strings.nullToEmpty(exception.getMessage()));
 *     }
 *
 * }
 * }</pre>
 *
 * <p>For an exception that isn't a {@link CuracaoException.WithStatus}, and so has no status of its own, extend
 * {@link AbstractJacksonReturnTypeMapper} instead, and override its {@code render}.</p>
 *
 * @param <T> the type of exception the mapper renders
 */
public abstract class AbstractJacksonExceptionMapper<T extends CuracaoException.WithStatus>
        extends AbstractJacksonReturnTypeMapper<T> {

    private static final Logger LOG = getLogger(AbstractJacksonExceptionMapper.class);

    protected AbstractJacksonExceptionMapper(
            @Nonnull final ObjectMapper objectMapper) {
        super(objectMapper);
    }

    /**
     * The error to send as the body: plain data, written as JSON. If this throws or returns null, that's logged as an
     * error, and the exception is sent as its status and headers, without a body.
     */
    @Nonnull
    protected abstract Object toError(
            @Nonnull final T exception);

    @Override
    public final void render(
            final AsyncContext context,
            final HttpResponse response,
            @Nonnull final T exception) throws Exception {
        renderJson(response, toResponseEntity(exception));
    }

    private ResponseEntity<?> toResponseEntity(
            final T exception) {
        final ResponseEntity.Builder builder = exception.toResponseEntity();
        try {
            return builder.body(toError(exception));
        } catch (final Exception e) {
            // Thrown from here, it would leave the client an empty 200, even for a 401 or a 403.
            LOG.error("Failed to build the error for a {}, sending its status ({}) without a body.",
                    exception.getClass().getName(), exception.getStatus(), e);
            return builder.build();
        }
    }

}
