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

package curacao.matchers.regex;

import com.google.common.base.Strings;
import curacao.context.CuracaoContext;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

public final class CuracaoRegexPathMatcherTest {

    private static final String JSON_ROUTE = "^/foo/(?<a>.+)-(?<b>.+)-(?<c>.+)\\.json$";

    private final CuracaoRegexPathMatcher matcher_ = new CuracaoRegexPathMatcher();

    private final CuracaoContext context_ = Mockito.mock(CuracaoContext.class);

    @Test
    public void matchesNamedGroupsTest() throws Exception {
        assertEquals(Map.of("a", "x", "b", "y", "c", "z"), matcher_.match(context_, JSON_ROUTE, "/foo/x-y-z.json"));
        assertEquals(Map.of(), matcher_.match(context_, "^/bar$", "/bar"));
        assertNull(matcher_.match(context_, JSON_ROUTE, "/foo/x-y.txt"));
    }

    @Test
    public void pathCraftedToBacktrackFailsFastTest() {
        // Took seconds to fail to match before the regex ran over a MaxAttemptsCharSequence.
        final String path = "/foo/" + Strings.repeat("-", 2_000);

        assertTimeoutPreemptively(Duration.ofSeconds(2), () ->
                assertThrows(IllegalStateException.class, () -> matcher_.match(context_, JSON_ROUTE, path)));
    }

    @Test
    public void pathThatOverflowsTheStackFailsTest() {
        final String path = "/" + Strings.repeat("ab", 500_000);

        // The regex recurses once per character; whether the stack or the read limit gives out first depends on
        // the thread's stack size, and either way the match fails rather than kill the thread.
        assertThrows(IllegalStateException.class, () -> matcher_.match(context_, "^/(a|b)*$", path));
    }

}
