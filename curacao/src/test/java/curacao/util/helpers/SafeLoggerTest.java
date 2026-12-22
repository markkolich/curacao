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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

public final class SafeLoggerTest {

    @Test
    public void escapesLineBreaksAndControlCharactersTest() {
        assertEquals("evil\\r\\n12:00:00 INFO forged", SafeLogger.of("evil\r\n12:00:00 INFO forged"));
        assertEquals("a\\tb\\u0000c\\u001bd", SafeLogger.of("a\tb" + (char) 0 + "c" + (char) 0x1b + "d"));
        // NEL and the Unicode line and paragraph separators end a line for some log viewers.
        assertEquals("\\u0085\\u2028\\u2029", SafeLogger.of("" + (char) 0x85 + (char) 0x2028 + (char) 0x2029));
    }

    @Test
    public void leavesOtherTextAsItIsTest() {
        final String text = "Claude Desktop 1.0 caf" + (char) 0xe9;
        assertSame(text, SafeLogger.of(text));
        assertEquals("42", SafeLogger.of(42));
        assertNull(SafeLogger.of(null));
    }

}
