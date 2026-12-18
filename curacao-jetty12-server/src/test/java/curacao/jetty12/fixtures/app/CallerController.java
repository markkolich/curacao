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
import curacao.annotations.parameters.Query;

import javax.annotation.Nullable;

/**
 * Parameters resolved by an annotated argument mapper, {@link CallerArgumentMapper}.
 */
@Controller
public final class CallerController {

    @Route("^/caller$")
    public String caller(
            // Its mapper finds it after @Nullable, and isn't asked for the other String parameter.
            @Nullable @Caller final String caller,
            @Query("q") final String query) {
        return caller + "," + query;
    }

    @Route("^/caller/claimed$")
    public String claimed(
            // Resolved only by the mapper for @Caller: without the header it's null, even with a q parameter.
            @Caller @Query("q") final String value) {
        return String.valueOf(value);
    }

}
