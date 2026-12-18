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

package curacao.gson.entities;

import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.ImmutableMap;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.google.gson.annotations.SerializedName;
import curacao.entities.ResponseEntity;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;

import static com.google.common.net.HttpHeaders.CONTENT_TYPE;
import static com.google.common.net.HttpHeaders.LOCATION;
import static com.google.common.net.MediaType.JSON_UTF_8;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A {@link GsonEntity} writes plain data as JSON: a value as a 200, or the body of a {@link ResponseEntity} with its
 * status and headers.
 */
public final class GsonEntityTest {

    private static final Gson GSON = new Gson();

    /**
     * Plain data, with fields named like the parts of a response: none of them is reserved.
     */
    private static final class Ticket {

        @SerializedName("status")
        private final String status_ = "open";

        @SerializedName("headers")
        private final String headers_ = "none";

        @SerializedName("body")
        private final String body_ = "Hello";

    }

    @Test
    public void writesAValueAsA200Test() throws Exception {
        final GsonEntity entity = GsonEntity.of(GSON, ImmutableMap.of("greeting", "Hello"));

        assertEquals(200, entity.getStatus());
        assertEquals(ImmutableListMultimap.of(), entity.getHeaders());
        assertEquals(JSON_UTF_8.toString(), entity.getContentType());
        assertEquals("{\"greeting\":\"Hello\"}", write(entity));
    }

    @Test
    public void writesTheBodyOfAResponseEntityWithItsStatusAndHeadersTest() throws Exception {
        final GsonEntity entity = GsonEntity.of(GSON, ResponseEntity.status(201)
                .header(LOCATION, "/tickets/42")
                .body(new Ticket()));

        assertEquals(201, entity.getStatus());
        assertEquals(ImmutableListMultimap.of(LOCATION, "/tickets/42"), entity.getHeaders());
        // Every field of the body, and only the body.
        assertEquals(JsonParser.parseString("{\"status\":\"open\",\"headers\":\"none\",\"body\":\"Hello\"}"),
                JsonParser.parseString(write(entity)));
    }

    @Test
    public void sendsTheContentTypeAResponseEntityGivesTest() throws Exception {
        final GsonEntity entity = GsonEntity.of(GSON, ResponseEntity.status(400)
                .header(CONTENT_TYPE, "application/problem+json")
                .body(ImmutableMap.of("title", "Bad")));

        assertEquals("application/problem+json", entity.getContentType());
        assertEquals("{\"title\":\"Bad\"}", write(entity));
    }

    @Test
    public void refusesAResponseEntityWithoutABodyTest() {
        final ResponseEntity<Object> response = ResponseEntity.status(204).build();

        assertThrows(IllegalArgumentException.class, () -> GsonEntity.of(GSON, response));
        assertThrows(IllegalArgumentException.class, () -> GsonEntity.of(GSON, (Object) response));
    }

    @Test
    public void sendsAResponseEntityHeldAsAnObjectAsItsStatusAndBodyTest() throws Exception {
        final Object value = ResponseEntity.status(201).body(ImmutableMap.of("id", 42));
        final GsonEntity entity = GsonEntity.of(GSON, value);

        assertEquals(201, entity.getStatus());
        assertEquals("{\"id\":42}", write(entity));
    }

    @Test
    public void refusesANullGsonOrValueTest() {
        assertThrows(NullPointerException.class, () -> GsonEntity.of(null, "hi"));
        assertThrows(NullPointerException.class, () -> GsonEntity.of(GSON, (Object) null));
        assertThrows(NullPointerException.class, () -> GsonEntity.of(GSON, (ResponseEntity<?>) null));
    }

    private static String write(
            final GsonEntity entity) throws Exception {
        final ByteArrayOutputStream os = new ByteArrayOutputStream();
        entity.write(os);
        return os.toString(UTF_8);
    }

}
