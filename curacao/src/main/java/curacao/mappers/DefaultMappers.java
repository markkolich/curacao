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

package curacao.mappers;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Maps;
import com.google.common.collect.Multimap;
import curacao.annotations.parameters.RequestBody;
import curacao.context.CuracaoContext;
import curacao.core.servlet.HttpRequest;
import curacao.core.servlet.HttpResponse;
import curacao.core.servlet.ServletContext;
import curacao.entities.CuracaoEntity;
import curacao.entities.ResponseEntity;
import curacao.exceptions.CuracaoException;
import curacao.mappers.request.AbstractControllerArgumentMapper;
import curacao.mappers.request.types.*;
import curacao.mappers.request.types.body.*;
import curacao.mappers.response.AbstractControllerReturnTypeMapper;
import curacao.mappers.response.types.CuracaoEntityReturnMapper;
import curacao.mappers.response.types.CuracaoExceptionWithStatusReturnMapper;
import curacao.mappers.response.types.DefaultObjectReturnMapper;
import curacao.mappers.response.types.DefaultThrowableReturnMapper;
import curacao.mappers.response.types.ResponseEntityReturnMapper;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.util.Map;

/**
 * Curacao's built-in argument and return type mappers, which the {@link MapperTable} asks after the
 * application's own.
 */
/* package */ final class DefaultMappers {

    /**
     * A static set of library provided {@link AbstractControllerArgumentMapper}'s that are always injected into the
     * argument mapper table *after* any user application provided mappers.
     */
    /* package */ static final Multimap<Class<?>, AbstractControllerArgumentMapper<?>> ARGUMENT_MAPPERS;

    static {
        ARGUMENT_MAPPERS = LinkedHashMultimap.create(); // Linked hash multimap to maintain order.
        ARGUMENT_MAPPERS.put(String.class, new StringMapper());
        ARGUMENT_MAPPERS.put(Integer.class, new IntegerArgumentMapper());
        ARGUMENT_MAPPERS.put(Long.class, new LongArgumentMapper());
        ARGUMENT_MAPPERS.put(Float.class, new FloatArgumentMapper());
        ARGUMENT_MAPPERS.put(Double.class, new DoubleArgumentMapper());
        ARGUMENT_MAPPERS.put(Boolean.class, new BooleanArgumentMapper());
        ARGUMENT_MAPPERS.put(Character.class, new CharacterArgumentMapper());
        ARGUMENT_MAPPERS.put(ServletContext.class, new ServletContextMapper());
        ARGUMENT_MAPPERS.put(InputStream.class, new InputStreamMapper());
        ARGUMENT_MAPPERS.put(OutputStream.class, new OutputStreamMapper());
        ARGUMENT_MAPPERS.put(HttpRequest.class, new HttpRequestMapper());
        ARGUMENT_MAPPERS.put(HttpResponse.class, new HttpResponseMapper());
        // Request body helpers; safely buffers the request body into memory.
        ARGUMENT_MAPPERS.put(byte[].class,
                new AbstractMemoryBufferingRequestBodyMapper<byte[]>() {
                    @Override
                    public byte[] resolveWithBody(
                            final RequestBody annotation,
                            final CuracaoContext context,
                            final byte[] body) throws Exception {
                        return body;
                    }
                });
        ARGUMENT_MAPPERS.put(ByteBuffer.class,
                new AbstractByteBufferRequestBodyMapper<ByteBuffer>() {
                    @Override
                    public ByteBuffer resolveWithBuffer(
                            final ByteBuffer buffer) throws Exception {
                        return buffer;
                    }
                });
        ARGUMENT_MAPPERS.put(ByteArrayInputStream.class,
                new AbstractByteArrayInputStreamRequestBodyMapper<InputStream>() {
                    @Override
                    public InputStream resolveWithInputStream(
                            final InputStream stream) throws Exception {
                        return stream;
                    }
                });
        ARGUMENT_MAPPERS.put(InputStreamReader.class,
                new AbstractInputStreamReaderRequestBodyMapper<Reader>() {
                    @Override
                    public Reader resolveWithReader(
                            final InputStreamReader reader) throws Exception {
                        return reader;
                    }
                });
        ARGUMENT_MAPPERS.put(String.class,
                new AbstractRequestBodyAsCharsetAwareStringMapper<String>() {
                    @Override
                    public String resolveWithStringAndEncoding(
                            final RequestBody annotation,
                            final String s,
                            final Charset encoding) throws Exception {
                        // If the request body annotation value is "" (empty string) then there's no body parameter
                        // to extract. We just return the entire body as a String.
                        return ("".equals(annotation.value())) ? s : null;
                    }
                });
        ARGUMENT_MAPPERS.put(String.class, new RequestBodyParameterMapper());
        // For "application/x-www-form-urlencoded" encoded bodies (usually attached to POST and PUT requests).
        ARGUMENT_MAPPERS.put(Multimap.class, new RequestBodyMultimapMapper());
        // Object must be last, acts as a "catch all".
        ARGUMENT_MAPPERS.put(Object.class, new ObjectMapper());
    }

    /**
     * A static set of library provided {@link AbstractControllerReturnTypeMapper}'s
     * that are always injected into the response handler mapping table after
     * any user application provided response handlers.
     */
    /* package */ static final Map<Class<?>, AbstractControllerReturnTypeMapper<?>> RETURN_TYPE_MAPPERS;

    static {
        RETURN_TYPE_MAPPERS = Maps.newLinkedHashMap(); // Linked hash map to maintain order.
        RETURN_TYPE_MAPPERS.put(CuracaoEntity.class, new CuracaoEntityReturnMapper());
        RETURN_TYPE_MAPPERS.put(CuracaoException.WithStatus.class,
                new CuracaoExceptionWithStatusReturnMapper());
        RETURN_TYPE_MAPPERS.put(ResponseEntity.class, new ResponseEntityReturnMapper());
        RETURN_TYPE_MAPPERS.put(Throwable.class, new DefaultThrowableReturnMapper());
        // Must be last since "Object" is the root of all types in Java.
        RETURN_TYPE_MAPPERS.put(Object.class, new DefaultObjectReturnMapper());
    }

    private DefaultMappers() {
        // Cannot instantiate
    }

}
