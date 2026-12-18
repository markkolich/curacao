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

package curacao.jetty12;

import com.google.common.net.MediaType;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.resource.ResourceFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static com.google.common.net.HttpHeaders.CONTENT_TYPE;
import static com.google.common.net.HttpHeaders.LOCATION;
import static com.google.common.net.MediaType.JSON_UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Boots the application in {@code curacao.jetty12.fixtures.app} and checks that the plain data its controllers
 * return, as is or in a {@code ResponseEntity}, is written as JSON by the application's mappers through its one
 * object mapper, and an exception they throw as a JSON error; and that a void route handles its own response.
 */
public final class CuracaoJettyServerJacksonTest {

    private static final String CONTEXT_PATH = "/test";

    @TempDir
    /* package */ static Path WEBAPP;

    private static Server SERVER;
    private static HttpClient CLIENT;

    @BeforeAll
    public static void startServer() throws Exception {
        SERVER = new CuracaoJettyServer.Builder(CONTEXT_PATH)
                .setPort(0)
                .setBaseResource(ResourceFactory.root().newResource(WEBAPP))
                .setStopAtShutdown(false)
                .build();
        SERVER.start();
        CLIENT = HttpClient.newHttpClient();
    }

    @AfterAll
    public static void stopServer() throws Exception {
        if (SERVER != null) {
            SERVER.stop();
        }
    }

    @Test
    public void writesReturnedDataAsJsonTest() throws Exception {
        final HttpResponse<String> response = send("GET", "/json/greetings/curacao");

        assertEquals(200, response.statusCode());
        assertEquals(JSON_UTF_8, MediaType.parse(response.headers().firstValue(CONTENT_TYPE).orElseThrow()));
        // Every property of the data, a "status" among them.
        assertEquals("{\"greeting\":\"Hello, curacao!\",\"status\":\"friendly\"}", response.body());
    }

    @Test
    public void sendsTheStatusAndHeadersOfAResponseEntityWithItsBodyTest() throws Exception {
        final HttpResponse<String> response = send("POST", "/json/greetings");

        assertEquals(201, response.statusCode());
        assertEquals(List.of("/json/greetings/42"), response.headers().allValues(LOCATION));
        assertEquals("{\"id\":\"42\"}", response.body());
    }

    @Test
    public void sendsAResponseEntityWithoutABodyAsItsStatusAloneTest() throws Exception {
        final HttpResponse<String> response = send("DELETE", "/json/greetings/curacao");

        assertEquals(204, response.statusCode());
        assertTrue(response.headers().firstValue(CONTENT_TYPE).isEmpty());
        assertEquals("", response.body());
    }

    @Test
    public void rendersAThrownExceptionAsAJsonErrorTest() throws Exception {
        final HttpResponse<String> response = send("GET", "/json/greetings/nobody");

        assertEquals(404, response.statusCode());
        assertEquals(JSON_UTF_8, MediaType.parse(response.headers().firstValue(CONTENT_TYPE).orElseThrow()));
        assertEquals("{\"error\":\"No greeting for nobody\"}", response.body());
    }

    @Test
    public void leavesTheResponseToAVoidRouteTest() throws Exception {
        final HttpResponse<String> response = send("GET", "/own-response");

        assertEquals(200, response.statusCode());
        assertEquals("Handled by the controller", response.body());
    }

    private static HttpResponse<String> send(
            final String method,
            final String path) throws Exception {
        final int port = ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
        final HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + CONTEXT_PATH + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .timeout(Duration.ofSeconds(10))
                .build();

        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

}
