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

package curacao.mappers.response.types;

import curacao.core.servlet.HttpResponse;
import curacao.entities.ResponseEntity;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;

import static com.google.common.net.HttpHeaders.LOCATION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * With no mapper of the application's for it, a {@link ResponseEntity} without a body is sent as its status and
 * headers, and one with a body as a 500: never as the body's {@code toString()}.
 */
public final class ResponseEntityReturnMapperTest {

    @Test
    public void sendsTheStatusAndHeadersOfAResponseWithoutABodyTest() throws Exception {
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        final HttpResponse response = newResponse(body);

        new ResponseEntityReturnMapper().render(null, response,
                ResponseEntity.status(303).header(LOCATION, "/elsewhere").build());

        verify(response).setStatus(303);
        verify(response).setHeader(LOCATION, "/elsewhere");
        verify(response, never()).setContentType(anyString());
        assertEquals(0, body.size());
    }

    @Test
    public void sendsA500ForABodyItCantWriteTest() throws Exception {
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        final HttpResponse response = newResponse(body);

        new ResponseEntityReturnMapper().render(null, response,
                ResponseEntity.status(201).header(LOCATION, "/users/42").body("secret"));

        verify(response).setStatus(500);
        verify(response, never()).setHeader(anyString(), anyString());
        assertEquals(0, body.size());
    }

    private static HttpResponse newResponse(
            final ByteArrayOutputStream body) throws Exception {
        final HttpResponse response = mock(HttpResponse.class);
        when(response.getOutputStream()).thenReturn(body);
        return response;
    }

}
