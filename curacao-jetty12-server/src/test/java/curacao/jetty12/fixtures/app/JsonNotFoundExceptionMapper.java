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

import com.google.common.collect.ImmutableMap;
import curacao.annotations.Injectable;
import curacao.annotations.Mapper;
import curacao.jackson.mappers.AbstractJacksonExceptionMapper;

import javax.annotation.Nonnull;

/**
 * Sends a {@link JsonNotFoundException} with its status and headers, and a JSON error as the body.
 */
@Mapper
public final class JsonNotFoundExceptionMapper extends AbstractJacksonExceptionMapper<JsonNotFoundException> {

    @Injectable
    public JsonNotFoundExceptionMapper(
            final JsonComponent json) {
        super(json.getObjectMapper());
    }

    @Nonnull
    @Override
    protected Object toError(
            @Nonnull final JsonNotFoundException exception) {
        return ImmutableMap.of("error", exception.getMessage());
    }

}
