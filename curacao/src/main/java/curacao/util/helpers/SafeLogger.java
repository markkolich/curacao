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

package curacao.util.helpers;

import javax.annotation.Nullable;

/**
 * Makes a value that may come from a request safe to put in a log line: line breaks and other control characters
 * are written as escapes, so the value can't end the line and start a forged one.
 */
public final class SafeLogger {

    private static final char LINE_SEPARATOR = '\u2028';
    private static final char PARAGRAPH_SEPARATOR = '\u2029';

    private SafeLogger() {
    }

    /**
     * The value's string, with {@code \r}, {@code \n} and {@code \t} written as those escapes, and other control
     * characters, U+2028 and U+2029 as {@code \}{@code uXXXX}; or null for null.
     */
    @Nullable
    public static String of(
            @Nullable final Object value) {
        if (value == null) {
            return null;
        }

        final String text = value.toString();
        StringBuilder escaped = null;
        for (int i = 0; i < text.length(); i++) {
            final char c = text.charAt(i);
            final String escape = escape(c);
            if (escape != null && escaped == null) {
                escaped = new StringBuilder(text.length() + 16).append(text, 0, i);
            }

            if (escaped != null) {
                if (escape != null) {
                    escaped.append(escape);
                } else {
                    escaped.append(c);
                }
            }
        }

        return (escaped == null) ? text : escaped.toString();
    }

    @Nullable
    private static String escape(
            final char c) {
        switch (c) {
            case '\r':
                return "\\r";
            case '\n':
                return "\\n";
            case '\t':
                return "\\t";
            default:
                if (Character.isISOControl(c) || c == LINE_SEPARATOR || c == PARAGRAPH_SEPARATOR) {
                    return String.format("\\u%04x", (int) c);
                }

                return null;
        }
    }

}
