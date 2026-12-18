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

/**
 * Adds a filter to its superclass's, and lists {@link BaseFilter} again, which runs once.
 */
@Controller(filters = {ControllerFilter.class, BaseFilter.class})
public final class GuardedController extends AbstractGuardedController {

    @Route("^/guarded$")
    public String guarded() {
        return "guarded";
    }

    /**
     * Lists {@link ControllerFilter} again, which runs once, where the controller lists it.
     */
    @Route(value = "^/guarded/route$", filters = {RouteFilter.class, ControllerFilter.class})
    public String route() {
        return "route";
    }

    /**
     * Replaces the overridden route, and with it that route's {@link RouteFilter}.
     */
    @Override
    @Route("^/guarded/overridden$")
    public String overridden() {
        return "overridden";
    }

}
