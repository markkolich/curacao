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

package curacao.jetty11.fixtures.app;

import curacao.annotations.Controller;
import curacao.annotations.Route;
import curacao.annotations.parameters.Header;
import curacao.annotations.parameters.Query;
import curacao.annotations.parameters.RequestBody;

import static curacao.annotations.Route.Method.POST;

/**
 * Reads every part of a request Curacao asks the container for: a header, a query parameter and the body.
 */
@Controller
public final class EchoController {

    /**
     * The largest body {@link #echo(String, String, String)} accepts.
     */
    public static final long MAX_BODY_SIZE = 16L;

    public static final String GREETING_HEADER = "X-Greeting";

    @Route(value = "^/echo$", methods = POST)
    public String echo(
            @Header(GREETING_HEADER) final String greeting,
            @Query("name") final String name,
            @RequestBody(maxSizeInBytes = MAX_BODY_SIZE) final String body) {
        return greeting + ", " + name + ": " + body;
    }

}
