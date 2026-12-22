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
import curacao.jetty12.fixtures.committed.CommittedRenderMapper;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Boots the application in {@code curacao.jetty12.fixtures.committed}, with a one-second async timeout, and checks
 * that a request whose response was partly sent when it timed out is cut off: the container can't answer a committed
 * response with its error page, so Curacao cuts the connection, so the client can tell the response is incomplete, and
 * the late render can't write more.
 */
public final class CuracaoJettyServerCommittedTimeoutTest {

    private static final String CONTEXT_PATH = "/committed";

    /**
     * How long the test waits for the response to end, well past the render's own delay.
     */
    private static final int READ_TIMEOUT_MS = 8_000;

    private static final String LAST_CHUNK = "0\r\n\r\n";

    @TempDir
    /* package */ static Path WEBAPP;

    private static Server SERVER;

    @BeforeAll
    public static void startServer() throws Exception {
        // Surefire runs each test class in a fresh JVM, so Curacao hasn't read its configuration yet.
        System.setProperty("curacao.boot-package", "curacao.jetty12.fixtures.committed");
        System.setProperty("curacao.async-context-timeout", "1s");
        ConfigFactory.invalidateCaches();

        SERVER = new CuracaoJettyServer.Builder(CONTEXT_PATH)
                .setPort(0)
                .setBaseResource(ResourceFactory.root().newResource(WEBAPP))
                .setStopAtShutdown(false)
                .setFailOnStartupError(true)
                .build();
        SERVER.start();
    }

    @AfterAll
    public static void stopServer() throws Exception {
        if (SERVER != null) {
            SERVER.stop();
        }
    }

    @Test
    public void committedResponseEndsAfterATimeoutTest() throws Exception {
        final int port = ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
        try (Socket socket = new Socket("127.0.0.1", port)) {
            socket.setSoTimeout(READ_TIMEOUT_MS);
            final OutputStream out = socket.getOutputStream();
            out.write(("GET " + CONTEXT_PATH + "/committed HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            out.flush();

            final String response = readUntilEnded(socket.getInputStream());

            assertTrue(response.startsWith("HTTP/1.1 200"), response);
            assertTrue(response.contains("first;"), response);
            assertFalse(response.contains("late"), response);
            // The connection was cut, without the last chunk that would make the response look whole.
            assertFalse(response.endsWith(LAST_CHUNK), response);
        }

        assertEquals("WithCompletedRequest", CommittedRenderMapper.awaitLateWrite());
    }

    /**
     * Reads the response until its last chunk, or until the server closes the connection, and fails if neither
     * comes in time: the request was never completed.
     */
    private static String readUntilEnded(
            final InputStream in) throws Exception {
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
