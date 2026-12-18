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

package curacao.mappers.response.types;

import curacao.core.servlet.AsyncContext;
import curacao.core.servlet.HttpResponse;
import curacao.entities.ResponseEntity;
import curacao.entities.empty.StatusCodeAndHeadersCuracaoEntity;
import curacao.mappers.response.AbstractControllerReturnTypeMapper;
import org.slf4j.Logger;

import javax.annotation.Nonnull;

import static curacao.core.servlet.HttpStatus.SC_INTERNAL_SERVER_ERROR;
import static org.slf4j.LoggerFactory.getLogger;

/**
 * Renders a {@link ResponseEntity} when the application has no mapper of its own for it: one without a body is sent
 * as its status and headers, and one with a body as a 500, since Curacao can't know how to write the body. It's
 * logged, rather than sent as the body's {@code toString()}, as {@link DefaultObjectReturnMapper} would.
 */
public final class ResponseEntityReturnMapper extends AbstractControllerReturnTypeMapper<ResponseEntity<?>> {

    private static final Logger LOG = getLogger(ResponseEntityReturnMapper.class);

    @Override
    public void render(
            final AsyncContext context,
            final HttpResponse response,
            @Nonnull final ResponseEntity<?> entity) throws Exception {
        final Object body = entity.getBody();
        if (body == null) {
            renderEntity(response, new StatusCodeAndHeadersCuracaoEntity(entity.getStatus(), entity.getHeaders()));
        } else {
            LOG.error("No response mapper writes the body of a ResponseEntity ({}): add a mapper for ResponseEntity",
                    body.getClass().getName());
            renderEntity(response, SC_INTERNAL_SERVER_ERROR);
        }
    }

}
