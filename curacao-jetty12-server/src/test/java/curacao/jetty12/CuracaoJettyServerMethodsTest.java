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

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Boots the application in {@code curacao.jetty12.fixtures.methods} and checks how HTTP methods are routed: PATCH
 * like any other, a known method the path has no route for with a 405 and an {@code Allow} header, and a method
 * Curacao doesn't know with a 501.
 */
public final class CuracaoJettyServerMethodsTest {

    private static final String CONTEXT_PATH = "/methods";

    @TempDir
    /* package */ static Path WEBAPP;

    private static Server SERVER;
    private static HttpClient CLIENT;

    @BeforeAll
    public static void startServer() throws Exception {
        // Surefire runs each test class in a fresh JVM, so Curacao hasn't read its configuration yet.
        System.setProperty("curacao.boot-package", "curacao.jetty12.fixtures.methods");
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
    public void patchIsRoutedTest() throws Exception {
        final HttpResponse<String> response = send("PATCH", "/thing");

        assertEquals(200, response.statusCode());
        assertEquals("patched", response.body());
    }

    @Test
    public void unroutedMethodGetsA405Test() throws Exception {
        final HttpResponse<String> response = send("DELETE", "/thing");

        assertEquals(405, response.statusCode());
        assertEquals("GET, PATCH", response.headers().firstValue("Allow").orElse(null));
    }

    @Test
    public void unknownMethodGetsA501Test() throws Exception {
        assertEquals(501, send("FOO", "/thing").statusCode());
    }

    @Test
    public void unroutedPathStillGetsA404Test() throws Exception {
        assertEquals(404, send("DELETE", "/nothing").statusCode());
    }

    private static HttpResponse<String> send(
            final String method,
            final String path) throws Exception {
        final int port = ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
        final URI uri = URI.create("http://127.0.0.1:" + port + CONTEXT_PATH + path);
        final HttpRequest request = HttpRequest.newBuilder(uri)
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();

        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

}
