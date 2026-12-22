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

import curacao.annotations.Controller;
import curacao.annotations.Route;
import curacao.core.servlet.HttpResponse;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

@Controller
public final class FailuresController {

    /**
     * Longer than the test's one-second async timeout.
     */
    /* package */ static final long LATE_MS = 2_500L;

    @Route("^/failing$")
    public FailingRender failing() {
        return new FailingRender(false);
    }

    @Route("^/failing-after-commit$")
    public FailingRender failingAfterCommit() {
        return new FailingRender(true);
    }

    @Route("^/half$")
    public HalfRender half() {
        return new HalfRender();
    }

    /**
     * Sends part of a response itself, then outlasts the timeout, and ends without returning one.
     */
    @Route("^/own-body$")
    public void ownBody(
            final HttpResponse response) throws Exception {
        response.setStatus(200);
        response.setContentType("text/plain; charset=utf-8");
        final OutputStream out = response.getOutputStream();
        out.write("own-body;".getBytes(StandardCharsets.UTF_8));
        out.flush();

        Thread.sleep(LATE_MS);
    }

}
