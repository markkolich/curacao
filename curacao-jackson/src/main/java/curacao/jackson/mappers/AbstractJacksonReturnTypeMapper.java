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
import curacao.entities.CuracaoEntity;
import curacao.entities.ResponseEntity;
import curacao.entities.empty.StatusCodeAndHeadersCuracaoEntity;
import curacao.jackson.entities.JacksonEntity;
import curacao.mappers.response.AbstractControllerReturnTypeMapper;

import javax.annotation.Nonnull;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * A response mapper that writes what it's given as JSON, with a {@link JacksonEntity}: a {@code ResponseEntity}
 * with its status, headers and body (or, without a body, its status and headers alone), and any other value as a
 * 200. The ObjectMapper is the application's own,
 * configured once and passed to the constructor. Curacao finds only the application's own mappers, so a subclass is the
 * application's, annotated {@code @Mapper}, and its constructor is all it needs:
 *
 * <pre>{@code
 * @Mapper
 * public final class ResponseEntityMapper extends AbstractJacksonReturnTypeMapper<ResponseEntity<?>> {
 *
 *     @Injectable
 *     public ResponseEntityMapper(
 *             final JsonComponent json) {
 *         super(json.getObjectMapper());
 *     }
 *
 * }
 * }</pre>
 *
 * <p>The same goes for a marker interface of the application's response types. For an exception that carries a
 * status, {@link AbstractJacksonExceptionMapper} sends it with an error of the application's as the body.</p>
 *
 * @param <T> the type the mapper renders
 */
public abstract class AbstractJacksonReturnTypeMapper<T> extends AbstractControllerReturnTypeMapper<T> {

    private final ObjectMapper objectMapper_;

    protected AbstractJacksonReturnTypeMapper(
            @Nonnull final ObjectMapper objectMapper) {
        objectMapper_ = checkNotNull(objectMapper, "The Jackson object mapper cannot be null.");
    }

    @Override
    public void render(
            final AsyncContext context,
            final HttpResponse response,
            @Nonnull final T entity) throws Exception {
        renderJson(response, entity);
    }

    /**
     * Writes the value as JSON: a {@code ResponseEntity} with its status, headers and body, and any other value as
     * a 200. A {@code ResponseEntity} without a body has nothing to write as JSON: it's sent as its status and headers.
     */
    protected final void renderJson(
            final HttpResponse response,
            @Nonnull final Object value) throws Exception {
        renderEntity(response, toCuracaoEntity(value));
    }

    private CuracaoEntity toCuracaoEntity(
            final Object value) {
        if (value instanceof ResponseEntity) {
            final ResponseEntity<?> entity = (ResponseEntity<?>) value;
            if (entity.getBody() == null) {
                return new StatusCodeAndHeadersCuracaoEntity(entity.getStatus(), entity.getHeaders());
            }
        }

        return JacksonEntity.of(objectMapper_, value);
    }

}
