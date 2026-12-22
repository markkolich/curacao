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

import com.googlecode.htmlcompressor.compressor.YuiJavaScriptCompressor;
import curacao.freemarker.transformers.TextTransformer;

import javax.annotation.Nonnull;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

/**
 * Compresses HTML with htmlcompressor, stripping comments and other junk and compressing inline
 * scripts with yuicompressor; typically registered after {@link HtmlMinifier}. It keeps no state
 * between calls (each call uses a new htmlcompressor), so one instance can be shared across
 * requests.
 * <p>
 * htmlcompressor takes time in proportion to the square of the length of some HTML, such as many unclosed
 * {@code <pre>}, {@code <!--} or {@code <script} tags: 40 KB of them takes seconds. Don't run it over a page that
 * embeds a lot of text from a request, or give it a maximum length, past which HTML is passed through uncompressed.
 *
 * This is the only class in this module that uses htmlcompressor and yuicompressor, which are
 * optional dependencies: applications that use it declare both.
 */
public final class HtmlCompressor implements TextTransformer {

    /**
     * The longest HTML compressed, in characters; longer HTML is passed through unchanged.
     */
    private final int maxLength_;

    /**
     * Compresses HTML of any length.
     */
    public HtmlCompressor() {
        this(Integer.MAX_VALUE);
    }

    /**
     * Compresses HTML up to {@code maxLength} characters long, and passes longer HTML through unchanged.
     */
    public HtmlCompressor(
            final int maxLength) {
        checkArgument(maxLength >= 0, "Maximum length cannot be negative: %s", maxLength);
        maxLength_ = maxLength;
    }

    /**
     * Compresses the given {@code html}, and returns the compressed HTML, or the HTML unchanged if it's longer than
     * the maximum length.
     */
    @Nonnull
    @Override
    public String apply(
            @Nonnull final String html) {
        checkNotNull(html, "HTML cannot be null.");
        if (html.length() > maxLength_) {
            return html;
        }

        // A new compressor on every call, so this is safe to share across requests.
        // Fully qualified: this class shares htmlcompressor's class name.
        final com.googlecode.htmlcompressor.compressor.HtmlCompressor compressor =
                new com.googlecode.htmlcompressor.compressor.HtmlCompressor();
        compressor.setJavaScriptCompressor(new YuiJavaScriptCompressor());
        compressor.setCompressJavaScript(true);

        return compressor.compress(html);
    }

}
