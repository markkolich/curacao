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

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.ListMultimap;
import org.junit.jupiter.api.Test;

import static com.google.common.net.HttpHeaders.CONTENT_TYPE;
import static com.google.common.net.HttpHeaders.LOCATION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

public final class ResponseEntityTest {

    @Test
    public void okIsA200WithTheBodyAndNoHeadersTest() {
        final ResponseEntity<String> response = ResponseEntity.ok("hi");

        assertEquals(200, response.getStatus());
        assertEquals(ImmutableListMultimap.of(), response.getHeaders());
        assertEquals("hi", response.getBody());
    }

    @Test
    public void keepsTheStatusHeadersAndBodyGivenTest() {
        final ResponseEntity<String> response = ResponseEntity.status(201)
                .header(LOCATION, "/users/42")
                .header("X-Tag", "a")
                .header("X-Tag", "b")
                .body("42");

        assertEquals(201, response.getStatus());
        assertEquals(ImmutableListMultimap.of(LOCATION, "/users/42", "X-Tag", "a", "X-Tag", "b"),
                response.getHeaders());
        assertEquals("42", response.getBody());
    }

    @Test
    public void buildsAResponseWithoutABodyTest() {
        final ResponseEntity<Object> response = ResponseEntity.status(204).build();

        assertEquals(204, response.getStatus());
        assertNull(response.getBody());
    }

    @Test
    public void skipsHeadersWithoutAValueAndKeepsItsOwnCopyTest() {
        final ListMultimap<String, String> headers = ArrayListMultimap.create();
        headers.put("X-Kept", "yes");
        headers.put("X-Skipped", null);

        final ResponseEntity<String> response = ResponseEntity.status(200).headers(headers).body("hi");
        headers.put("X-Later", "no");

        assertEquals(ImmutableListMultimap.of("X-Kept", "yes"), response.getHeaders());
    }

    @Test
    public void givesTheContentTypeAmongItsHeadersTest() {
        assertEquals("application/problem+json", ResponseEntity.status(400)
                .header("content-type", "application/problem+json")
                .header(CONTENT_TYPE, "text/plain")
                .body("bad").getContentType());
        assertNull(ResponseEntity.ok("hi").getContentType());
    }

    @Test
    public void refusesAStatusBelow200Test() {
        assertThrows(IllegalArgumentException.class, () -> ResponseEntity.status(100));
    }

    @Test
    public void refusesANullBodyOrHeaderTest() {
        assertThrows(NullPointerException.class, () -> ResponseEntity.ok(null));
        assertThrows(NullPointerException.class, () -> ResponseEntity.status(200).body(null));
        assertThrows(NullPointerException.class, () -> ResponseEntity.status(200).header("X-Tag", null));
        assertThrows(NullPointerException.class, () -> ResponseEntity.status(200).header(null, "a"));
    }

}
