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

package curacao.mappers.request.types.body;

import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Maps;
import com.google.common.collect.Multimap;
import curacao.annotations.parameters.RequestBody;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.Charset;
import java.util.Map;

import static com.google.common.base.Preconditions.checkArgument;
import static java.net.URLDecoder.decode;

public abstract class AbstractEncodedRequestBodyMapper<T>
        extends AbstractRequestBodyAsCharsetAwareStringMapper<T> {

    private static final char DELIMITER = '&';
    private static final char KEY_VALUE_EQUALS = '=';
    private static final char VALUE_DOUBLE_QUOTE = '"';

    @Override
    public final T resolveWithStringAndEncoding(
            final RequestBody annotation,
            final String s,
            final Charset encoding) throws Exception {
        return resolveWithMultimap(annotation, parse(s, encoding));
    }

    public abstract T resolveWithMultimap(
            final RequestBody annotation,
            final Multimap<String, String> map) throws Exception;

    private static Multimap<String, String> parse(
            final String body,
            final Charset encodingCharset) throws Exception {
        final ImmutableMultimap.Builder<String, String> result = ImmutableListMultimap.builder();
        // https://github.com/markkolich/curacao/issues/12
        // Only bother parsing the POST body if there's actually something there to parse.
        if (StringUtils.isNotBlank(body)) {
            final StringBuffer buffer = new StringBuffer(body);
            final Cursor cursor = new Cursor(0, buffer.length());
            while (!cursor.atEnd()) {
                final Map.Entry<String, String> entry = getNextNameValuePair(buffer, cursor);
                // https://github.com/markkolich/curacao/issues/20
                // Only attempt to "decode" the key -> value pair in the form body if the key and value are non-null.
                if (entry.getKey() != null && entry.getValue() != null) {
                    final String key = decode(entry.getKey(), encodingCharset.name());
                    final String value = decode(entry.getValue(), encodingCharset.name());
                    result.put(key, value);
                }
            }
        }

        return result.build();
    }

    private static Map.Entry<String, String> getNextNameValuePair(
            final StringBuffer buffer,
            final Cursor cursor) {
        final int indexFrom = cursor.getPosition();
        final int indexTo = cursor.getUpperBound();

        // Find name
        final int nameEnd = endOfName(buffer, indexFrom, indexTo);
        final String name = buffer.substring(indexFrom, nameEnd).trim();
        if (nameEnd == indexTo) {
            cursor.updatePosition(indexTo);
            return Maps.immutableEntry(name, null);
        } else if (buffer.charAt(nameEnd) == DELIMITER) {
            // A name with no value: skip past the delimiter.
            cursor.updatePosition(nameEnd + 1);
            return Maps.immutableEntry(name, null);
        }

        // Find value, after the "="
        final int valueStart = nameEnd + 1;
        final int valueEnd = endOfValue(buffer, valueStart, indexTo);
        final String value = trimmedValue(buffer, valueStart, valueEnd);
        // Skip past the delimiter that ended the value, if one did.
        cursor.updatePosition((valueEnd < indexTo) ? valueEnd + 1 : valueEnd);

        return Maps.immutableEntry(name, value);
    }

    /**
     * The index of the {@code =} or the delimiter that ends the name starting at {@code from}, or {@code to} if
     * neither does.
     */
    private static int endOfName(
            final StringBuffer buffer,
            final int from,
            final int to) {
        for (int pos = from; pos < to; pos++) {
            final char ch = buffer.charAt(pos);
            if (ch == KEY_VALUE_EQUALS || ch == DELIMITER) {
                return pos;
            }
        }

        return to;
    }

    /**
     * The index of the delimiter that ends the value starting at {@code from}, or {@code to} if none does. A
     * delimiter inside double quotes doesn't count, and inside quotes a backslash escapes the next character.
     */
    private static int endOfValue(
            final StringBuffer buffer,
            final int from,
            final int to) {
        boolean quoted = false;
        boolean escaped = false;
        for (int pos = from; pos < to; pos++) {
            final char ch = buffer.charAt(pos);
            if (ch == VALUE_DOUBLE_QUOTE && !escaped) {
                quoted = !quoted;
            }

            if (!quoted && !escaped && ch == DELIMITER) {
                return pos;
            }

            if (escaped) {
                escaped = false;
            } else {
                escaped = quoted && ch == '\\';
            }
        }

        return to;
    }

    /**
     * The value between {@code from} and {@code to}, without leading or trailing white space, and without the
     * double quotes around it, if it has them.
     */
    private static String trimmedValue(
            final StringBuffer buffer,
            final int from,
            final int to) {
        int i1 = from;
        int i2 = to;
        // Trim leading white space
        while (i1 < i2 && Whitespace.isWhitespace(buffer.charAt(i1))) {
            i1++;
        }

        // Trim trailing white space
        while (i2 > i1 && Whitespace.isWhitespace(buffer.charAt(i2 - 1))) {
            i2--;
        }

        // Strip away quotes if necessary
        if (i2 - i1 >= 2 && buffer.charAt(i1) == '"' && buffer.charAt(i2 - 1) == '"') {
            i1++;
            i2--;
        }

        return buffer.substring(i1, i2);
    }

    private static final class Whitespace {

        private static final int CR = 13; // <US-ASCII CR, carriage return (13)>
        private static final int LF = 10; // <US-ASCII LF, linefeed (10)>
        private static final int SP = 32; // <US-ASCII SP, space (32)>
        private static final int HT = 9;  // <US-ASCII HT, horizontal-tab (9)>

        private static boolean isWhitespace(
                final char ch) {
            return ch == SP || ch == HT || ch == CR || ch == LF;
        }

    }

    private static final class Cursor {

        private final int lowerBound_;
        private final int upperBound_;
        private int position_;

        public Cursor(
                final int lowerBound,
                final int upperBound) {
            checkArgument(lowerBound >= 0, "Lower bound cannot be negative.");
            checkArgument(lowerBound < upperBound, "Lower bound cannot "
                    + "be greater than upper bound.");

            lowerBound_ = lowerBound;
            upperBound_ = upperBound;
            position_ = lowerBound;
        }

        @SuppressWarnings("unused")
        public int getLowerBound() {
            return lowerBound_;
        }

        public int getUpperBound() {
            return upperBound_;
        }

        public int getPosition() {
            return position_;
        }

        public void updatePosition(
                final int pos) {
            checkArgument(pos >= lowerBound_, "pos: " + pos
                    + " < lowerBound: " + lowerBound_);
            checkArgument(pos <= upperBound_, "pos: " + pos
                    + " > upperBound: " + upperBound_);

            position_ = pos;
        }

        public boolean atEnd() {
            return position_ >= upperBound_;
        }

    }

}
