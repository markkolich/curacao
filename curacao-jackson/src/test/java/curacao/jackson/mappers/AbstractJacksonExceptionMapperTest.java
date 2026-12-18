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

package curacao.jackson.mappers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.ImmutableMap;
import curacao.core.servlet.HttpResponse;
import curacao.exceptions.CuracaoException;
import org.junit.jupiter.api.Test;

import javax.annotation.Nonnull;
import java.io.ByteArrayOutputStream;

import static com.google.common.net.HttpHeaders.WWW_AUTHENTICATE;
import static com.google.common.net.MediaType.JSON_UTF_8;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * An {@link AbstractJacksonExceptionMapper} sends an exception's own status and headers, with the error as JSON.
 */
public final class AbstractJacksonExceptionMapperTest {

    private static final class ErrorMapper extends AbstractJacksonExceptionMapper<CuracaoException.WithStatus> {

        private ErrorMapper() {
            super(new ObjectMapper());
        }

        @Nonnull
        @Override
        protected Object toError(
                @Nonnull final CuracaoException.WithStatus exception) {
            return ImmutableMap.of("error", exception.getMessage());
        }

    }

    @Test
    public void sendsTheStatusAndHeadersOfTheExceptionWithTheErrorTest() throws Exception {
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        final HttpResponse response = mock(HttpResponse.class);
        when(response.getOutputStream()).thenReturn(body);

        new ErrorMapper().render(null, response, new CuracaoException.WithStatus(401,
                ImmutableListMultimap.of(WWW_AUTHENTICATE, "Basic"), "Who are you?"));

        verify(response).setStatus(401);
        verify(response).setHeader(WWW_AUTHENTICATE, "Basic");
        verify(response).setContentType(JSON_UTF_8.toString());
        assertEquals("{\"error\":\"Who are you?\"}", body.toString(UTF_8));
    }

    @Test
    public void sendsTheStatusAndHeadersAloneWhenTheErrorThrowsTest() throws Exception {
        assertSendsTheStatusAndHeadersAlone(new AbstractJacksonExceptionMapper<>(new ObjectMapper()) {
            @Nonnull
            @Override
            protected Object toError(
                    @Nonnull final CuracaoException.WithStatus exception) {
                throw new IllegalStateException("No error for you.");
            }
        });
    }

    @Test
    public void sendsTheStatusAndHeadersAloneWhenTheErrorIsNullTest() throws Exception {
        assertSendsTheStatusAndHeadersAlone(new AbstractJacksonExceptionMapper<>(new ObjectMapper()) {
            @Override
            protected Object toError(
                    @Nonnull final CuracaoException.WithStatus exception) {
                return null;
            }
        });
    }

    private static void assertSendsTheStatusAndHeadersAlone(
            final AbstractJacksonExceptionMapper<CuracaoException.WithStatus> mapper) throws Exception {
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        final HttpResponse response = mock(HttpResponse.class);
        when(response.getOutputStream()).thenReturn(body);

        mapper.render(null, response, new CuracaoException.WithStatus(401,
                ImmutableListMultimap.of(WWW_AUTHENTICATE, "Basic"), "Who are you?"));

        verify(response).setStatus(401);
        verify(response).setHeader(WWW_AUTHENTICATE, "Basic");
        verify(response, never()).setContentType(anyString());
        assertEquals(0, body.size());
    }

}
