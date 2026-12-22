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
import curacao.core.servlet.HttpCookie;
import curacao.core.servlet.HttpRequest;
import curacao.core.servlet.HttpResponse;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Reports what the request says about its client and parameters, and sends a body with a known length.
 */
@Controller
public final class RequestInfoController {

    @Route("^/request-info$")
    public String requestInfo(
            final HttpRequest request) {
        return "scheme=" + request.getScheme()
                + " secure=" + request.isSecure()
                + " remote=" + request.getRemoteAddr()
                + " tags=" + request.getParameterValues("tag")
                + " missing=" + request.getParameterValues("missing");
    }

    /**
     * Changes the value of the request's {@code sid} cookie, and returns the value it had.
     */
    @Route("^/cookie/change$")
    public String changeCookie(
            final HttpRequest request) {
        final HttpCookie cookie = sidCookie(request);
        final String value = cookie.getValue();
        cookie.setValue("changed-by-an-earlier-request");
        return value;
    }

    /**
     * Returns the value of the request's {@code sid} cookie.
     */
    @Route("^/cookie/read$")
    public String readCookie(
            final HttpRequest request) {
        return sidCookie(request).getValue();
    }

    @Route("^/sized-body$")
    public void sizedBody(
            final AsyncContext context,
            final HttpResponse response) throws Exception {
        try {
            final boolean committedBefore = response.isCommitted();
            final byte[] body = ("committed=" + committedBefore).getBytes(StandardCharsets.UTF_8);
            response.setStatus(200);
            response.setContentType("text/plain; charset=utf-8");
            response.setContentLengthLong(body.length);
            final OutputStream out = response.getOutputStream();
            out.write(body);
            out.flush();
            response.setHeader("X-Too-Late", String.valueOf(response.isCommitted()));
        } finally {
            context.complete();
        }
    }

    private static HttpCookie sidCookie(
            final HttpRequest request) {
        return request.getCookies().stream()
                .filter(cookie -> "sid".equals(cookie.getName()))
                .findFirst()
                .orElseThrow();
    }

}
