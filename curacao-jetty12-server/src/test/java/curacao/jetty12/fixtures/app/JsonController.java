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
import curacao.annotations.parameters.Path;
import curacao.entities.ResponseEntity;

import static com.google.common.net.HttpHeaders.LOCATION;
import static curacao.core.servlet.HttpStatus.SC_CREATED;
import static curacao.core.servlet.HttpStatus.SC_NO_CONTENT;

/**
 * Returns plain data, as is or in a {@link ResponseEntity}, which the application's mappers write as JSON, and
 * throws exceptions that {@link JsonNotFoundExceptionMapper} renders as JSON errors.
 */
@Controller
public final class JsonController {

    @Route("^/json/greetings/(?<name>[a-z]+)$")
    public GreetingResponse greeting(
            @Path("name") final String name) {
        if ("nobody".equals(name)) {
            throw new JsonNotFoundException("No greeting for " + name);
        }

        return new GreetingResponse("Hello, " + name + "!", "friendly");
    }

    @Route(value = "^/json/greetings$", methods = Route.Method.POST)
    public ResponseEntity<CreatedResponse> create() {
        return ResponseEntity.status(SC_CREATED)
                .header(LOCATION, "/json/greetings/42")
                .body(new CreatedResponse("42"));
    }

    @Route(value = "^/json/greetings/(?<name>[a-z]+)$", methods = Route.Method.DELETE)
    public ResponseEntity<Void> delete(
            @Path("name") final String name) {
        return ResponseEntity.status(SC_NO_CONTENT).build();
    }

}
