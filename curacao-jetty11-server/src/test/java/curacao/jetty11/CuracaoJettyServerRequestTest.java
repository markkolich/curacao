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

package curacao.jetty11;

import curacao.jetty11.fixtures.app.EchoController;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.resource.Resource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Boots the application in {@code curacao.jetty11.fixtures.app} and sends it requests with a header, a query
 * parameter and a body.
 *
 * <p>Curacao's request handling is tested end to end in curacao-jetty12-server. These tests are here because
 * curacao-servlet-jakarta is compiled against Servlet 6.1, while Jetty 11 implements Servlet 5: they read every
 * part of a request through Jetty 11's own classes, so a call to a method Servlet 5 lacks fails here rather than
 * in production. They also read a body on Curacao's thread pool after the request went async, chunked and not,
 * and refuse one that is too large while it is still being sent.
 */
public final class CuracaoJettyServerRequestTest {

    private static final String CONTEXT_PATH = "/test";

    @TempDir
    /* package */ static Path WEBAPP;

    private static Server SERVER;
    private static HttpClient CLIENT;

    @BeforeAll
    public static void startServer() throws Exception {
        SERVER = new CuracaoJettyServer.Builder(CONTEXT_PATH)
                .setPort(0)
                .setBaseResource(Resource.newResource(WEBAPP))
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
    public void readsAHeaderAQueryParameterAndAChunkedBodyTest() throws Exception {
        // A chunked body: no Content-Length.
        final HttpResponse<String> response = post("/echo?name=Curacao", "text/plain; charset=utf-8",
                chunked("fits"));

        assertEquals(200, response.statusCode());
        assertEquals("Hello, Curacao: fits", response.body());
    }

    @Test
    public void readsABodyWithAContentLengthTest() throws Exception {
        final HttpResponse<String> response = post("/echo?name=Curacao", "text/plain; charset=utf-8",
                HttpRequest.BodyPublishers.ofString("fits"));

        assertEquals(200, response.statusCode());
        assertEquals("Hello, Curacao: fits", response.body());
    }

    @Test
    public void rejectsAChunkedBodyOverTheLimitTest() throws Exception {
        final String body = "x".repeat((int) EchoController.MAX_BODY_SIZE + 1);
        final HttpResponse<String> response = post("/echo", "text/plain; charset=utf-8", chunked(body));

        // Refused, rather than cut short to the limit and handed to the controller.
        assertEquals(413, response.statusCode());
    }

    @Test
    public void rejectsABodyOverTheLimitByItsContentLengthTest() throws Exception {
        final String body = "x".repeat((int) EchoController.MAX_BODY_SIZE + 1);
        final HttpResponse<String> response = post("/echo", "text/plain; charset=utf-8",
                HttpRequest.BodyPublishers.ofString(body));

        assertEquals(413, response.statusCode());
    }

    @Test
    public void rejectsAnUnsupportedCharsetTest() throws Exception {
        // A charset no JVM knows, and a malformed charset name: the client's mistake, so a 415 rather than a 500.
        for (final String charset : new String[]{"not-a-charset", "@@@"}) {
            final HttpResponse<String> response = post("/echo", "text/plain; charset=" + charset,
                    HttpRequest.BodyPublishers.ofString("hello"));

            assertEquals(415, response.statusCode(), charset);
        }
    }

    private static HttpResponse<String> post(
            final String pathAndQuery,
            final String contentType,
            final HttpRequest.BodyPublisher body) throws Exception {
        final int port = ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
        final HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + CONTEXT_PATH + pathAndQuery))
                .version(HttpClient.Version.HTTP_1_1)
                .header("Content-Type", contentType)
                .header(EchoController.GREETING_HEADER, "Hello")
                .POST(body)
                .build();

        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * A body of unknown length, which the client sends chunked, without a Content-Length.
     */
    private static HttpRequest.BodyPublisher chunked(
            final String body) {
        return HttpRequest.BodyPublishers.ofInputStream(
                () -> new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
    }

}
