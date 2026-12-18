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

package curacao.entities;

import javax.annotation.Nullable;

import static com.google.common.base.Preconditions.checkArgument;
import static curacao.core.servlet.HttpStatus.SC_CONTINUE;

public abstract class AbstractCuracaoEntity implements CuracaoEntity {

    private final int statusCode_;
    private final String contentType_;

    public AbstractCuracaoEntity(
            final int statusCode,
            final String contentType) {
        checkArgument(statusCode >= SC_CONTINUE, "HTTP status code was "
                + statusCode + " but must be >= " + SC_CONTINUE);

        // Note, it is completely valid here for the content type to be "null". That just means
        // "no Content-Type" will be set in the outgoing HTTP response.
        statusCode_ = statusCode;
        contentType_ = contentType;
    }

    @Override
    public final int getStatus() {
        return statusCode_;
    }

    @Nullable
    @Override
    public final String getContentType() {
        return contentType_;
    }

}
