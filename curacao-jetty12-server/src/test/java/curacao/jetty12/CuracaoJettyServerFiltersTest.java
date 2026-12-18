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

import curacao.jetty12.fixtures.app.AbstractRecordingFilter;
import curacao.jetty12.fixtures.app.GuardFilter;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Boots the application in {@code curacao.jetty12.fixtures.app} and checks which request filters each route
 * runs, and in what order: those of each {@code @Controller} up the controller's class hierarchy, from the
 * topmost superclass down, then the route's own, each once. Every filter adds its name to the response's
 * {@link AbstractRecordingFilter#FILTER_HEADER} headers.
 */
public final class CuracaoJettyServerFiltersTest {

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
    public void runsTheSuperclassFiltersThenTheControllersTest() throws Exception {
        final HttpResponse<String> response = get("/guarded", true);

        assertEquals(200, response.statusCode());
        assertEquals("guarded", response.body());
        // BaseFilter, listed by both controllers, runs once, where the superclass lists it.
        assertEquals(List.of("GuardFilter", "BaseFilter", "ControllerFilter"), filters(response));
    }

    @Test
    public void runsTheControllerFiltersBeforeTheRoutesTest() throws Exception {
        final HttpResponse<String> response = get("/guarded/route", true);

        assertEquals(200, response.statusCode());
        assertEquals("route", response.body());
        // ControllerFilter, listed by both the controller and the route, runs once, where the controller lists it.
        assertEquals(List.of("GuardFilter", "BaseFilter", "ControllerFilter", "RouteFilter"), filters(response));
    }

    @Test
    public void runsTheControllerFiltersOnAnInheritedRouteTest() throws Exception {
        // Declared by the abstract superclass, which is never instantiated, and served by its subclass.
        final HttpResponse<String> response = get("/guarded/inherited", true);

        assertEquals(200, response.statusCode());
        assertEquals("inherited", response.body());
        assertEquals(List.of("GuardFilter", "BaseFilter", "ControllerFilter"), filters(response));
    }

    @Test
    public void anOverridingRouteReplacesTheRouteFiltersButNotTheControllersTest() throws Exception {
        final HttpResponse<String> response = get("/guarded/overridden", true);

        assertEquals(200, response.statusCode());
        assertEquals("overridden", response.body());
        // The overridden route's RouteFilter is gone; the controllers' filters still run.
        assertEquals(List.of("GuardFilter", "BaseFilter", "ControllerFilter"), filters(response));
    }

    @Test
    public void refusesTheRequestInAControllerFilterTest() throws Exception {
        for (final String path : List.of("/guarded", "/guarded/route", "/guarded/inherited", "/guarded/overridden")) {
            final HttpResponse<String> response = get(path, false);

            assertEquals(403, response.statusCode(), path);
            // Refused by the first filter, so none of the others ran.
            assertEquals(List.of(), filters(response), path);
        }
    }

    @Test
    public void runsTheSuperclassFiltersOnAnUnannotatedSubclassTest() throws Exception {
        final HttpResponse<String> allowed = get("/filtered-api", true);

        assertEquals(200, allowed.statusCode());
        assertEquals("ok: api", allowed.body());
        assertEquals(List.of("GuardFilter"), filters(allowed));

        // The subclass isn't annotated, but its superclass's filter still guards it.
        assertEquals(403, get("/filtered-api", false).statusCode());
    }

    @Test
    public void runsNoFiltersOnAControllerWithoutAnyTest() throws Exception {
        final HttpResponse<String> response = get("/hello", false);

        assertEquals(200, response.statusCode());
        assertEquals(List.of(), filters(response));
    }

    private static List<String> filters(
            final HttpResponse<String> response) {
        return response.headers().allValues(AbstractRecordingFilter.FILTER_HEADER);
    }

    private static HttpResponse<String> get(
            final String path,
            final boolean allowed) throws Exception {
        final int port = ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
        final HttpRequest.Builder request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + CONTEXT_PATH + path));
        if (allowed) {
            request.header(GuardFilter.ALLOWED_HEADER, "true");
        }

        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

}
