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

package curacao.freemarker.transformers.html;

import com.google.common.collect.ImmutableList;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

public final class HtmlMinifierTest {

    private static final HtmlMinifier MINIFIER = new HtmlMinifier();

    /**
     * The regular expressions the minifier used before, as a reference for what it does: they took time in
     * proportion to the square of a long run of spaces.
     */
    private static final List<Pattern> REFERENCE = ImmutableList.of(
            Pattern.compile("^[\\x20\\t]+"),
            Pattern.compile("[\\x20\\t]+$"),
            Pattern.compile("\\s*(\\r\\n|\\n)+\\s*"),
            Pattern.compile("^[\\r\\n]+"));

    private static final String CHARACTERS = " \t\n\r\f\u000B\u0085\u2028\u2029a<";

    @Test
    public void minifyTest() {
        assertEquals("<html><body><p>hi</p></body></html>",
                MINIFIER.apply("  <html>\n\t<body>\r\n    <p>hi</p>\n  </body>\n</html>  "));
        assertEquals("", MINIFIER.apply(""));
    }

    @Test
    public void minifiesAsTheRegularExpressionsDidTest() {
        final Random random = new Random(42L);
        for (int i = 0; i < 50_000; i++) {
            final StringBuilder html = new StringBuilder();
            final int length = random.nextInt(24);
            for (int j = 0; j < length; j++) {
                html.append(CHARACTERS.charAt(random.nextInt(CHARACTERS.length())));
            }

            assertEquals(reference(html.toString()), MINIFIER.apply(html.toString()), "Input: " + html);
        }
    }

    @Test
    public void longRunsOfWhitespaceStayFastTest() {
        final String spaces = "<p>" + " ".repeat(400_000) + "x" + " \r".repeat(200_000) + "</p>";
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> MINIFIER.apply(spaces));
    }

    private static String reference(
            final String html) {
        String stripped = html;
        for (final Pattern pattern : REFERENCE) {
            stripped = pattern.matcher(stripped).replaceAll("");
        }

        return stripped;
    }

}
