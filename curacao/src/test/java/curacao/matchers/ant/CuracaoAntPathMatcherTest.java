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

package curacao.matchers.ant;

import com.google.common.base.Strings;
import com.google.common.collect.ImmutableMap;
import curacao.context.CuracaoContext;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

public final class CuracaoAntPathMatcherTest {

    private static final CuracaoContext CONTEXT = Mockito.mock(CuracaoContext.class);

    private final CuracaoAntPathMatcher matcher_ = new CuracaoAntPathMatcher();

    @Test
    public void matchesLiteralSegmentsAsStringsTest() throws Exception {
        assertEquals(ImmutableMap.of(), matcher_.match(CONTEXT, "/foo/bar", "/foo/bar"));
        assertNull(matcher_.match(CONTEXT, "/foo/bar", "/foo/baz"));
        // Case-sensitive, and a literal segment isn't read as a regex.
        assertNull(matcher_.match(CONTEXT, "/foo/bar", "/foo/BAR"));
        assertNull(matcher_.match(CONTEXT, "/foo/a.c", "/foo/abc"));
    }

    @Test
    public void extractsVariablesTest() throws Exception {
        assertEquals(ImmutableMap.of("id", "42"), matcher_.match(CONTEXT, "/foo/{id}", "/foo/42"));
        assertEquals(ImmutableMap.of("a", "x", "b", "y"),
                matcher_.match(CONTEXT, "/foo/{a}-{b}.json", "/foo/x-y.json"));
        assertEquals(ImmutableMap.of("id", "42"), matcher_.match(CONTEXT, "/foo/{id:[0-9]+}", "/foo/42"));
        assertNull(matcher_.match(CONTEXT, "/foo/{id:[0-9]+}", "/foo/bar"));
    }

    @Test
    public void matchesWildcardsTest() throws Exception {
        assertEquals(ImmutableMap.of(), matcher_.match(CONTEXT, "/foo/*.json", "/foo/bar.json"));
        assertEquals(ImmutableMap.of(), matcher_.match(CONTEXT, "/foo/b?r", "/foo/bar"));
        assertEquals(ImmutableMap.of(), matcher_.match(CONTEXT, "/foo/**/baz", "/foo/bar/qux/baz"));
        assertNull(matcher_.match(CONTEXT, "/foo/*.json", "/foo/bar.xml"));
    }

    @Test
    public void variablesMatchLineTerminatorsTest() throws Exception {
        assertEquals(ImmutableMap.of("id", "a\nb"), matcher_.match(CONTEXT, "/foo/{id}", "/foo/a\nb"));
    }

    @Test
    public void givesUpOnBacktrackingPathsTest() {
        // Three variables in one segment backtrack cubically on a segment that can't match: unguarded, this takes
        // about 30 seconds.
        final String path = "/foo/" + Strings.repeat("-", 4000) + "!";
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            assertThrows(IllegalStateException.class, () -> matcher_.match(CONTEXT, "/foo/{a}-{b}-{c}.json", path));
        });
    }

}
