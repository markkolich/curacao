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

import curacao.jetty12.fixtures.app.RequestInfoController;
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

import static com.google.common.net.HttpHeaders.CONTENT_LENGTH;
import static com.google.common.net.HttpHeaders.TRANSFER_ENCODING;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Boots the application in {@code curacao.jetty12.fixtures.app} and checks what {@link RequestInfoController} reads
 * from the request (scheme, security, client address and repeated parameters) and that a body sent with a known
 * length gets a {@code Content-Length}.
 */
public final class CuracaoJettyServerRequestInfoTest {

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
    public void readsTheClientAndRepeatedParametersTest() throws Exception {
        final HttpResponse<String> response = get("/request-info?tag=a&tag=b");

        assertEquals(200, response.statusCode());
        assertEquals("scheme=http secure=false remote=127.0.0.1 tags=[a, b] missing=[]", response.body());
    }

    @Test
    public void sendsABodyWithAKnownLengthTest() throws Exception {
        final HttpResponse<String> response = get("/sized-body");

        assertEquals(200, response.statusCode());
        assertEquals("committed=false", response.body());
        assertEquals("15", response.headers().firstValue(CONTENT_LENGTH).orElse(null));
        assertFalse(response.headers().firstValue(TRANSFER_ENCODING).isPresent());
        // Set after the body was flushed, when the response was committed, so it never reaches the client.
        assertFalse(response.headers().firstValue("X-Too-Late").isPresent());
    }

    /**
     * Jetty reuses the parsed cookies of a connection while its Cookie header stays the same, so without a copy,
     * one request's change to a cookie would show in the next.
     */
    @Test
    public void changingACookieDoesntReachTheNextRequestTest() throws Exception {
        final int port = ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
        try (KeepAliveConnection connection = new KeepAliveConnection(port)) {
            connection.send(CONTEXT_PATH + "/cookie/change", "Cookie", "sid=original");
            assertEquals("original", connection.read().body());

            connection.send(CONTEXT_PATH + "/cookie/read", "Cookie", "sid=original");
            assertEquals("original", connection.read().body());
        }
    }

    private static HttpResponse<String> get(
            final String path) throws Exception {
        final int port = ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
        final HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + CONTEXT_PATH + path)).build();

        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

}
