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

package curacao.jetty12.fixtures.app;

import curacao.annotations.Controller;
import curacao.annotations.Route;
import curacao.core.servlet.AsyncContext;
import curacao.core.servlet.HttpResponse;

import java.io.Writer;

import static curacao.core.servlet.HttpStatus.SC_OK;

@Controller
public final class OwnResponseController {

    @Route("^/own-response$")
    public void ownResponse(
            final AsyncContext context,
            final HttpResponse response) throws Exception {
        try {
            response.setStatus(SC_OK);
            response.setContentType("text/plain; charset=utf-8");
            try (Writer w = response.getWriter()) {
                w.write("Handled by the controller");
            }
        } finally {
            context.complete();
        }
    }

}
