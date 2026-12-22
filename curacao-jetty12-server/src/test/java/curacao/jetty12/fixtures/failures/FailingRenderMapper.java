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

package curacao.jetty12.fixtures.failures;

import curacao.annotations.Mapper;
import curacao.core.servlet.AsyncContext;
import curacao.core.servlet.HttpResponse;
import curacao.mappers.response.AbstractControllerReturnTypeMapper;

import javax.annotation.Nonnull;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Sets a header and, if asked, sends part of the response, then fails, as a serializer would partway through a body.
 */
@Mapper
public final class FailingRenderMapper extends AbstractControllerReturnTypeMapper<FailingRender> {

    @Override
    public void render(
            final AsyncContext context,
            final HttpResponse response,
            @Nonnull final FailingRender entity) throws Exception {
        response.setStatus(200);
        response.setContentType("text/plain; charset=utf-8");
        response.setHeader("X-Half", "secret-half");
        if (entity.isAfterCommit()) {
            final OutputStream out = response.getOutputStream();
            out.write("first;".getBytes(StandardCharsets.UTF_8));
            out.flush();
        }

        throw new IllegalStateException("The render failed.");
    }

}
