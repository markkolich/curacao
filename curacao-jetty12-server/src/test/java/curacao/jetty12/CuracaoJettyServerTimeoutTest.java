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
import curacao.jetty12.fixtures.timeout.TimeoutProbe;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.resource.ResourceFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Boots the application in {@code curacao.jetty12.fixtures.timeout} with a one-second timeout, and checks that a
 * controller still running after its request timed out can't reach the next request on the same connection: the
 * container recycles the request and response objects for it, so Curacao must refuse the late controller's calls.
 */
public final class CuracaoJettyServerTimeoutTest {

    private static final String CONTEXT_PATH = "/timeout";

    @TempDir
    /* package */ static Path WEBAPP;

    private static Server SERVER;

    @BeforeAll
    public static void startServer() throws Exception {
        // Surefire runs each test class in a fresh JVM, so Curacao hasn't read its configuration yet.
        System.setProperty("curacao.boot-package", "curacao.jetty12.fixtures.timeout");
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

    @BeforeEach
    public void resetProbe() {
        TimeoutProbe.reset();
    }

    /**
     * The request times out while its controller still runs, so Curacao sends the timeout's response.
     */
    @Test
    public void lateControllerCantReachTheNextRequestTest() throws Exception {
        assertLateWorkCantReachTheNextRequest("/timeout/slow");
    }

    /**
     * The request times out while its response is being rendered, so the timeout can't send its own response and the
     * container completes the request itself.
     */
    @Test
    public void lateRenderCantReachTheNextRequestTest() throws Exception {
        assertLateWorkCantReachTheNextRequest("/timeout/render");
    }

    private static void assertLateWorkCantReachTheNextRequest(
            final String path) throws Exception {
        final int port = ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
        try (KeepAliveConnection connection = new KeepAliveConnection(port)) {
            connection.send(CONTEXT_PATH + path, "first-request");
            final KeepAliveConnection.Response timedOut = connection.read();
            assertEquals(500, timedOut.status());

            // The next request on the same connection, answered while the late work still runs.
            connection.send(CONTEXT_PATH + "/timeout/second", "second-request");
            final KeepAliveConnection.Response second = connection.read();

            assertTrue(TimeoutProbe.awaitSlowDone());
            // The late work read nothing of the next request, and changed nothing of its response.
            assertEquals("WithCompletedRequest", TimeoutProbe.getHeaderSeen());
            assertEquals("WithCompletedRequest", TimeoutProbe.getHeaderSet());

            assertEquals(200, second.status());
            assertEquals("second second-request", second.body());
            assertFalse(second.headers().containsKey("x-late"), second.headers().toString());
        }
    }

}
