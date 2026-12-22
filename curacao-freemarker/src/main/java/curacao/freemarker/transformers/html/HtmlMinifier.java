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

import curacao.freemarker.transformers.TextTransformer;

import javax.annotation.Nonnull;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * Minifies HTML by stripping whitespace and line breaks between tags. Note that this removes
 * every newline, including those inside {@code <pre>} blocks. It keeps no state, so one instance
 * can be shared across requests.
 * <p>
 * It takes time in proportion to the length of the HTML, whatever it holds, so a page that embeds a long run of
 * spaces from a request can't make it slow.
 */
public final class HtmlMinifier implements TextTransformer {

    /**
     * The characters that end a line, for a regex's {@code $}.
     */
    private static final String LINE_TERMINATORS = "\n\r\u0085\u2028\u2029";

    /**
     * Whitespace as a regex's {@code \s} matches it: a space, tab, line feed, vertical tab, form feed or carriage
     * return.
     */
    private static final String WHITESPACE = " \t\n\u000B\f\r";

    /**
     * Strips whitespace and other non-printable HTML characters between tags from the given
     * {@code html}, and returns the minified result: spaces and tabs at its start and end, every run of whitespace
     * that holds a line break, and any line breaks left at its start.
     */
    @Nonnull
    @Override
    public String apply(
            @Nonnull final String html) {
        checkNotNull(html, "HTML cannot be null.");

        return stripLeadingLineBreaks(removeLineBreakRuns(trimSpacesAndTabs(html)));
    }

    private static String trimSpacesAndTabs(
            final String html) {
        int start = 0;
        while (start < html.length() && isSpaceOrTab(html.charAt(start))) {
            start++;
        }

        // Spaces and tabs are trimmed before a line terminator that ends the HTML too, as a regex's $ matched there.
        final int terminator = html.length() - finalLineTerminatorLength(html, start);
        int end = terminator;
        while (end > start && isSpaceOrTab(html.charAt(end - 1))) {
            end--;
        }

        return html.substring(start, end) + html.substring(terminator);
    }

    /**
     * The length of the line terminator that ends the HTML, after {@code start}, or 0 if it doesn't end in one.
     */
    private static int finalLineTerminatorLength(
            final String html,
            final int start) {
        final int length = html.length();
        if (length - start >= 2 && html.charAt(length - 2) == '\r' && html.charAt(length - 1) == '\n') {
            return 2;
        } else if (length > start && LINE_TERMINATORS.indexOf(html.charAt(length - 1)) >= 0) {
            return 1;
        }

        return 0;
    }

    /**
     * Removes every run of whitespace that holds a line break, and keeps the others.
     */
    private static String removeLineBreakRuns(
            final String html) {
        final StringBuilder result = new StringBuilder(html.length());
        int index = 0;
        while (index < html.length()) {
            if (!isWhitespace(html.charAt(index))) {
                result.append(html.charAt(index));
                index++;
                continue;
            }

            final int start = index;
            boolean hasLineBreak = false;
            while (index < html.length() && isWhitespace(html.charAt(index))) {
                hasLineBreak |= html.charAt(index) == '\n';
                index++;
            }

            if (!hasLineBreak) {
                result.append(html, start, index);
            }
        }

        return result.toString();
    }

    private static String stripLeadingLineBreaks(
            final String html) {
        int start = 0;
        while (start < html.length() && (html.charAt(start) == '\r' || html.charAt(start) == '\n')) {
            start++;
        }

        return html.substring(start);
    }

    private static boolean isSpaceOrTab(
            final char character) {
        return character == ' ' || character == '\t';
    }

    private static boolean isWhitespace(
            final char character) {
        return WHITESPACE.indexOf(character) >= 0;
    }

}
