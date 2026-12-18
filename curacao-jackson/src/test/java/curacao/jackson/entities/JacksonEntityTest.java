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

package curacao.jackson.entities;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.ImmutableMap;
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
 * A {@link JacksonEntity} writes plain data as JSON: a value as a 200, or the body of a {@link ResponseEntity} with
 * its status and headers.
 */
public final class JacksonEntityTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Plain data, with properties named like the parts of a response: none of them is reserved.
     */
    public static final class Ticket {

        @JsonProperty("status")
        public String getStatus() {
            return "open";
        }

        @JsonProperty("headers")
        public String getHeaders() {
            return "none";
        }

        @JsonProperty("body")
        public String getBody() {
            return "Hello";
        }

        @JsonProperty("mapper")
        public String getMapper() {
            return "me";
        }

    }

    /**
     * A value that can't be serialized.
     */
    public static final class Failing {

        @JsonProperty("value")
        public String getValue() {
            throw new IllegalStateException("No value.");
        }

    }

    @Test
    public void writesAValueAsA200Test() throws Exception {
        final JacksonEntity entity = JacksonEntity.of(MAPPER, ImmutableMap.of("greeting", "Hello"));

        assertEquals(200, entity.getStatus());
        assertEquals(ImmutableListMultimap.of(), entity.getHeaders());
        assertEquals(JSON_UTF_8.toString(), entity.getContentType());
        assertEquals("{\"greeting\":\"Hello\"}", write(entity));
    }

    @Test
    public void writesEveryPropertyOfTheDataTest() throws Exception {
        final JacksonEntity entity = JacksonEntity.of(MAPPER, new Ticket());

        assertEquals(MAPPER.readTree("{\"status\":\"open\",\"headers\":\"none\",\"body\":\"Hello\",\"mapper\":\"me\"}"),
                MAPPER.readTree(write(entity)));
    }

    @Test
    public void writesTheBodyOfAResponseEntityWithItsStatusAndHeadersTest() throws Exception {
        final JacksonEntity entity = JacksonEntity.of(MAPPER, ResponseEntity.status(201)
                .header(LOCATION, "/tickets/42")
                .body(new Ticket()));

        assertEquals(201, entity.getStatus());
        assertEquals(ImmutableListMultimap.of(LOCATION, "/tickets/42"), entity.getHeaders());
        assertEquals(JSON_UTF_8.toString(), entity.getContentType());
        // The body alone, not the response around it.
        assertEquals(MAPPER.readTree(MAPPER.writeValueAsString(new Ticket())), MAPPER.readTree(write(entity)));
    }

    @Test
    public void sendsTheContentTypeAResponseEntityGivesTest() throws Exception {
        final JacksonEntity entity = JacksonEntity.of(MAPPER, ResponseEntity.status(400)
                .header(CONTENT_TYPE, "application/problem+json")
                .body(ImmutableMap.of("title", "Bad")));

        assertEquals("application/problem+json", entity.getContentType());
        assertEquals("{\"title\":\"Bad\"}", write(entity));
    }

    @Test
    public void refusesAResponseEntityWithoutABodyTest() {
        final ResponseEntity<Object> response = ResponseEntity.status(204).build();

        assertThrows(IllegalArgumentException.class, () -> JacksonEntity.of(MAPPER, response));
        assertThrows(IllegalArgumentException.class, () -> JacksonEntity.of(MAPPER, (Object) response));
    }

    @Test
    public void serializesTheBodyWhenTheEntityIsWrittenTest() {
        final JacksonEntity entity = JacksonEntity.of(MAPPER, ResponseEntity.status(201).body(new Failing()));

        assertEquals(201, entity.getStatus());
        assertThrows(JsonMappingException.class, () -> write(entity));
    }

    @Test
    public void sendsAResponseEntityHeldAsAnObjectAsItsStatusAndBodyTest() throws Exception {
        final Object value = ResponseEntity.status(201).body(ImmutableMap.of("id", 42));
        final JacksonEntity entity = JacksonEntity.of(MAPPER, value);

        assertEquals(201, entity.getStatus());
        assertEquals("{\"id\":42}", write(entity));
    }

    @Test
    public void refusesANullMapperOrValueTest() {
        assertThrows(NullPointerException.class, () -> JacksonEntity.of(null, "hi"));
        assertThrows(NullPointerException.class, () -> JacksonEntity.of(MAPPER, (Object) null));
        assertThrows(NullPointerException.class, () -> JacksonEntity.of(MAPPER, (ResponseEntity<?>) null));
    }

    private static String write(
            final JacksonEntity entity) throws Exception {
        final ByteArrayOutputStream os = new ByteArrayOutputStream();
        entity.write(os);
        return os.toString(UTF_8);
    }

}
