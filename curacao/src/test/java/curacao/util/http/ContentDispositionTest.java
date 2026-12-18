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

package curacao.util.http;

import curacao.util.http.ContentDisposition.Builder;
import curacao.util.http.ContentDisposition.DispositionType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public final class ContentDispositionTest {

    @Test
    public void typeAloneTest() {
        assertEquals("inline", new Builder().setType(DispositionType.INLINE).build().getHeader());
        assertEquals("attachment", new Builder().setType(DispositionType.ATTACHMENT).build().toString());
    }

    @Test
    public void fileNameWithExtensionTest() {
        assertEquals("attachment; filename=\"foobar.csv\"; filename*=UTF-8''foobar.csv",
                Builder.csv().setFileName("foobar").build().getHeader());
        assertEquals("inline; filename=\"foobar.pdf\"; filename*=UTF-8''foobar.pdf",
                Builder.pdf().setFileName("foobar").build().getHeader());
        // With or without the leading dot.
        final Builder dotted = new Builder().setType(DispositionType.ATTACHMENT).setFileName("foobar");
        assertEquals("attachment; filename=\"foobar.txt\"; filename*=UTF-8''foobar.txt",
                dotted.setFileExtension(".txt").build().getHeader());
        // Or none at all.
        assertEquals("attachment; filename=\"foobar\"; filename*=UTF-8''foobar",
                new Builder().setType(DispositionType.ATTACHMENT).setFileName("foobar").build().getHeader());
    }

    @Test
    public void plainFileNameIsSanitizedAndTheExactOneEncodedTest() {
        assertEquals("attachment; filename=\"Q3_report_v2.xlsx\"; filename*=UTF-8''Q3%20report.v2.xlsx",
                Builder.xlsx().setFileName("Q3 report.v2").build().getHeader());
        assertEquals("attachment; filename=\"foo_example_com.zip\"; filename*=UTF-8''foo%40example.com.zip",
                Builder.zip().setFileName("foo@example.com").build().getHeader());
        // Non-ASCII survives in filename*, as UTF-8.
        assertEquals("attachment; filename=\"r_sum_.pdf\"; filename*=UTF-8''r%C3%A9sum%C3%A9.pdf",
                Builder.pdf(DispositionType.ATTACHMENT).setFileName("résumé").build().getHeader());
    }

    @Test
    public void quotedValuesCannotBreakOutTest() {
        assertEquals("form-data; name=\"a\\\"b\\\\c\"",
                new Builder().setType(DispositionType.FORM_DATA).setName("a\"b\\c").build().getHeader());
        assertEquals("form-data; name=\"foobar\"",
                new Builder().setType(DispositionType.FORM_DATA).setName("foo\r\nbar").build().getHeader());
        final Builder quoted = new Builder().setType(DispositionType.ATTACHMENT).setFileName("foobar");
        assertEquals("attachment; filename=\"foobar._x_\\\"\"; filename*=UTF-8''foobar._x_%22",
                quoted.setFileExtension("_x_\"").build().getHeader());
    }

    @Test
    public void formDataWithNameAndFileTest() {
        assertEquals("form-data; name=\"upload\"; filename=\"foobar.csv\"; filename*=UTF-8''foobar.csv",
                Builder.csv(DispositionType.FORM_DATA).setName("upload").setFileName("foobar").build().getHeader());
    }

    @Test
    public void blankValuesAreLeftOutTest() {
        assertEquals("attachment",
                new Builder().setType(DispositionType.ATTACHMENT).setName(" ").setFileName("").build().getHeader());
        assertEquals("attachment",
                new Builder().setType(DispositionType.ATTACHMENT).setFileNameSupplier(() -> null).build().getHeader());
    }

    @Test
    public void suppliersAreAskedWhenTheHeaderIsBuiltTest() {
        final String[] name = {"before"};
        final ContentDisposition disposition = new Builder()
                .setType(DispositionType.ATTACHMENT)
                .setFileNameSupplier(() -> name[0])
                .build();
        name[0] = "after";
        assertEquals("attachment; filename=\"after\"; filename*=UTF-8''after", disposition.getHeader());
    }

    @Test
    public void typeIsRequiredTest() {
        assertThrows(NullPointerException.class, () -> new Builder().build());
        assertThrows(NullPointerException.class, () -> Builder.pdf(null));
    }

}
