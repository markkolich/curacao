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

import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.Multimap;
import curacao.entities.CuracaoEntity;

import javax.annotation.Nonnull;
import java.io.OutputStream;

import static com.google.common.net.HttpHeaders.CACHE_CONTROL;
import static com.google.common.net.HttpHeaders.CONTENT_TYPE;
import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * A text body sent with a "Cache-Control" header, and with a "Content-Type" among its headers that
 * {@link #getContentType()} wins over. Its status is the default, 200.
 */
public final class CachedTextEntity implements CuracaoEntity {

    public static final String MAX_AGE = "max-age=60";

    private final String text_;

    public CachedTextEntity(
            final String text) {
        text_ = text;
    }

    @Nonnull
    @Override
    public String getContentType() {
        return "text/plain; charset=utf-8";
    }

    @Nonnull
    @Override
    public Multimap<String, String> getHeaders() {
        return ImmutableListMultimap.of(
                CACHE_CONTROL, MAX_AGE,
                CONTENT_TYPE, "application/octet-stream");
    }

    @Override
    public void write(
            final OutputStream os) throws Exception {
        os.write(text_.getBytes(UTF_8));
    }

}
