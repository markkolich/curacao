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

package curacao.jetty12.fixtures.timeout;

import curacao.annotations.Mapper;
import curacao.core.servlet.AsyncContext;
import curacao.core.servlet.HttpRequest;
import curacao.core.servlet.HttpResponse;
import curacao.mappers.response.AbstractControllerReturnTypeMapper;

import javax.annotation.Nonnull;

/**
 * Renders a response so slowly that its request times out first: it waits until the next request on the connection
 * is being handled, then reads a header from its request, sets one on its response and tries to send a 200.
 */
@Mapper
public final class SlowRenderMapper extends AbstractControllerReturnTypeMapper<SlowRender> {

    @Override
    public void render(
            final AsyncContext context,
            final HttpResponse response,
            @Nonnull final SlowRender entity) throws Exception {
        final HttpRequest request = context.getRequest();
        if (!TimeoutProbe.awaitSecondStarted()) {
            TimeoutProbe.slowDone("no overlap", "no overlap");
            return;
        }

        final String headerSeen = TimeoutProbe.attempt(() -> request.getHeader("X-Probe"));
        final String headerSet = TimeoutProbe.attempt(() -> {
            response.setHeader("X-Late", "late");
            renderEntity(response, 200);
            return "set";
        });
        TimeoutProbe.slowDone(headerSeen, headerSet);
    }

}
