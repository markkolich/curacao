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

import curacao.annotations.Controller;
import curacao.annotations.Route;
import curacao.core.servlet.HttpRequest;
import curacao.core.servlet.HttpResponse;

/**
 * Routes whose controller, or whose response, outlives its request's timeout, and one that answers the next request
 * on the connection while the first is still running.
 */
@Controller
public final class TimeoutController {

    /**
     * Waits until its request has timed out and the next request is being handled, then reads a header from its
     * request and sets one on its response, as a late controller would.
     */
    @Route("^/timeout/slow$")
    public String slow(
            final HttpRequest request,
            final HttpResponse response) throws Exception {
        if (!TimeoutProbe.awaitSecondStarted()) {
            TimeoutProbe.slowDone("no overlap", "no overlap");
            return "late";
        }

        final String headerSeen = TimeoutProbe.attempt(() -> request.getHeader("X-Probe"));
        final String headerSet = TimeoutProbe.attempt(() -> {
            response.setHeader("X-Late", "late");
            return "set";
        });
        TimeoutProbe.slowDone(headerSeen, headerSet);

        return "late";
    }

    /**
     * Returns at once, so the request times out while {@link SlowRenderMapper} renders the response.
     */
    @Route("^/timeout/render$")
    public SlowRender render() {
        return new SlowRender();
    }

    /**
     * Holds the next request open until the slow controller has tried its request and response.
     */
    @Route("^/timeout/second$")
    public String second(
            final HttpRequest request) throws Exception {
        TimeoutProbe.secondStarted();
        TimeoutProbe.awaitSlowDone();

        return "second " + request.getHeader("X-Probe");
    }

}
