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

import com.typesafe.config.ConfigFactory;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.resource.ResourceFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Boots the application in {@code curacao.jetty12.fixtures.failures}, with a one-second async timeout, and checks
 * that a response that fails never reaches the client as a whole one: a failure before anything was sent becomes a
 * 500, and one after part of the response was sent cuts the connection.
 */
public final class CuracaoJettyServerFailuresTest {

    private static final String CONTEXT_PATH = "/failures";

    /**
     * How long the test waits for a response to end, well past the fixtures' own delays.
     */
    private static final int READ_TIMEOUT_MS = 8_000;

    private static final String LAST_CHUNK = "0\r\n\r\n";

    @TempDir
    /* package */ static Path WEBAPP;

    private static Server SERVER;
    private static HttpClient CLIENT;

    @BeforeAll
    public static void startServer() throws Exception {
        // Surefire runs each test class in a fresh JVM, so Curacao hasn't read its configuration yet.
        System.setProperty("curacao.boot-package", "curacao.jetty12.fixtures.failures");
        System.setProperty("curacao.async-context-timeout", "1s");
        ConfigFactory.invalidateCaches();

        SERVER = new CuracaoJettyServer.Builder(CONTEXT_PATH)
                .setPort(0)
                .setBaseResource(ResourceFactory.root().newResource(WEBAPP))
                .setStopAtShutdown(false)
                .setFailOnStartupError(true)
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
    public void renderFailingBeforeSendingGivesA500Test() throws Exception {
        final HttpResponse<String> response = get("/failing");

        assertEquals(500, response.statusCode());
        assertEquals("", response.body());
        // The response was cleared, so nothing the render had set reaches the client.
        assertTrue(response.headers().firstValue("X-Half").isEmpty(), response.headers().toString());
    }

    @Test
    public void renderFailingAfterSendingCutsTheConnectionTest() throws Exception {
        final String response = getRaw("/failing-after-commit");

        assertTrue(response.startsWith("HTTP/1.1 200"), response);
        assertTrue(response.contains("first;"), response);
        assertFalse(response.endsWith(LAST_CHUNK), response);
    }

    @Test
    public void timeoutDoesntAddToAResponseTheControllerSentTest() throws Exception {
        final String response = getRaw("/own-body");

        assertTrue(response.startsWith("HTTP/1.1 200"), response);
        assertTrue(response.contains("own-body;"), response);
        assertFalse(response.contains("timeout"), response);
        assertFalse(response.endsWith(LAST_CHUNK), response);
    }

    @Test
    public void timeoutDuringAnUnsentRenderDropsItsHeadersTest() throws Exception {
        final HttpResponse<String> response = get("/half");

        assertEquals(500, response.statusCode());
        assertTrue(response.headers().firstValue("X-Half").isEmpty(), response.headers().toString());
        assertTrue(response.headers().firstValue("Set-Cookie").isEmpty(), response.headers().toString());
    }

    private static HttpResponse<String> get(
            final String path) throws Exception {
        return CLIENT.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port() + CONTEXT_PATH + path))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Sends a GET on its own connection, and reads the response until its last chunk, or until the server closes
     * the connection. Fails if neither comes in time.
     */
    private static String getRaw(
            final String path) throws Exception {
        try (Socket socket = new Socket("127.0.0.1", port())) {
            socket.setSoTimeout(READ_TIMEOUT_MS);
            final OutputStream out = socket.getOutputStream();
            out.write(("GET " + CONTEXT_PATH + path + " HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            out.flush();

            final InputStream in = socket.getInputStream();
            final ByteArrayOutputStream response = new ByteArrayOutputStream();
            final byte[] buffer = new byte[1024];
            try {
                for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
                    response.write(buffer, 0, read);
                    if (response.toString(StandardCharsets.UTF_8).endsWith(LAST_CHUNK)) {
                        break;
                    }
                }
            } catch (final SocketTimeoutException e) {
                fail("The response never ended: " + response.toString(StandardCharsets.UTF_8));
            }

            return response.toString(StandardCharsets.UTF_8);
        }
    }

    private static int port() {
        return ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
    }

}
