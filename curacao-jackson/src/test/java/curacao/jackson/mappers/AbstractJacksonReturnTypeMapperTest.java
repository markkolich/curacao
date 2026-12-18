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
import com.google.common.collect.ImmutableMap;
import curacao.core.servlet.HttpResponse;
import curacao.entities.ResponseEntity;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;

import static com.google.common.net.HttpHeaders.LOCATION;
import static com.google.common.net.MediaType.JSON_UTF_8;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * An {@link AbstractJacksonReturnTypeMapper} writes a body as JSON, and sends a {@link ResponseEntity} without
 * one as its status and headers alone.
 */
public final class AbstractJacksonReturnTypeMapperTest {

    private static final class JsonMapper extends AbstractJacksonReturnTypeMapper<Object> {

        private JsonMapper() {
            super(new ObjectMapper());
        }

    }

    @Test
    public void writesTheBodyOfAResponseEntityAsJsonTest() throws Exception {
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        final HttpResponse response = newResponse(body);

        new JsonMapper().render(null, response,
                ResponseEntity.status(201).header(LOCATION, "/users/42").body(ImmutableMap.of("id", 42)));

        verify(response).setStatus(201);
        verify(response).setHeader(LOCATION, "/users/42");
        verify(response).setContentType(JSON_UTF_8.toString());
        assertEquals("{\"id\":42}", body.toString(UTF_8));
    }

    @Test
    public void writesAnyOtherValueAsA200Test() throws Exception {
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        final HttpResponse response = newResponse(body);

        new JsonMapper().render(null, response, ImmutableMap.of("id", 42));

        verify(response).setStatus(200);
        verify(response).setContentType(JSON_UTF_8.toString());
        assertEquals("{\"id\":42}", body.toString(UTF_8));
    }

    @Test
    public void sendsAResponseEntityWithoutABodyAsItsStatusAndHeadersTest() throws Exception {
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        final HttpResponse response = newResponse(body);

        new JsonMapper().render(null, response,
                ResponseEntity.status(303).header(LOCATION, "/elsewhere").build());

        verify(response).setStatus(303);
        verify(response).setHeader(LOCATION, "/elsewhere");
        verify(response, never()).setContentType(anyString());
        assertEquals(0, body.size());
    }

    private static HttpResponse newResponse(
            final ByteArrayOutputStream body) throws Exception {
        final HttpResponse response = mock(HttpResponse.class);
        when(response.getOutputStream()).thenReturn(body);
        return response;
    }

}
