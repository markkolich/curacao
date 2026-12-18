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

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.typesafe.config.ConfigFactory;
import curacao.servlet.AbstractCuracaoContextListener;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.resource.ResourceFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Boots the application in {@code curacao.jetty12.fixtures.unmapped}, whose routes return a {@code ResponseEntity}
 * that no mapper of its own renders: startup warns, naming the routes, and one with a body is sent as a 500.
 */
public final class CuracaoJettyServerUnmappedResponseEntityTest {

    private static final String CONTEXT_PATH = "/unmapped";

    @TempDir
    /* package */ static Path WEBAPP;

    private static final ListAppender<ILoggingEvent> APPENDER = new ListAppender<>();

    private static Server SERVER;
    private static HttpClient CLIENT;

    @BeforeAll
    public static void startServer() throws Exception {
        // Surefire runs each test class in a fresh JVM, so Curacao hasn't read its configuration yet.
        System.setProperty("curacao.boot-package", "curacao.jetty12.fixtures.unmapped");
        ConfigFactory.invalidateCaches();

        final Logger logger = (Logger) LoggerFactory.getLogger(AbstractCuracaoContextListener.class);
        logger.setLevel(Level.WARN);
        APPENDER.start();
        logger.addAppender(APPENDER);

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
    public void warnsOfTheRoutesAtStartupTest() {
        final List<String> warnings = APPENDER.list.stream()
                .filter(event -> event.getLevel() == Level.WARN)
                .map(ILoggingEvent::getFormattedMessage)
                .toList();

        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains("UnmappedController.body()"), warnings.get(0));
        assertTrue(warnings.get(0).contains("UnmappedController.empty()"), warnings.get(0));
    }

    @Test
    public void sendsOneWithABodyAsA500Test() throws Exception {
        final HttpResponse<String> response = get("/unmapped/body");

        assertEquals(500, response.statusCode());
        assertEquals("", response.body());
    }

    @Test
    public void sendsOneWithoutABodyAsItsStatusAndHeadersTest() throws Exception {
        final HttpResponse<String> response = get("/unmapped/empty");

        assertEquals(201, response.statusCode());
        assertEquals(List.of("yes"), response.headers().allValues("X-Kept"));
    }

    private static HttpResponse<String> get(
            final String path) throws Exception {
        final int port = ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
        final HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + CONTEXT_PATH + path)).build();

        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

}
