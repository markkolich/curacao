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

import curacao.jetty12.fixtures.app.CachedTextEntity;
import curacao.jetty12.fixtures.app.ChallengeFilter;
import curacao.jetty12.fixtures.app.HeadersController;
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

import static com.google.common.net.HttpHeaders.CACHE_CONTROL;
import static com.google.common.net.HttpHeaders.CONTENT_TYPE;
import static com.google.common.net.HttpHeaders.WWW_AUTHENTICATE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Boots the application in {@code curacao.jetty12.fixtures.app} and checks that the headers an entity carries
 * ({@code CuracaoEntity.getHeaders()}) are sent, whether the entity is returned or thrown.
 */
public final class CuracaoJettyServerEntityHeadersTest {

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
    public void sendsTheHeadersOfAReturnedEntityTest() throws Exception {
        final HttpResponse<String> response = get("/headers");

        assertEquals(204, response.statusCode());
        assertEquals(List.of("one"), response.headers().allValues(HeadersController.SINGLE_HEADER));
        // A name with several values is sent as several headers, in order.
        assertEquals(List.of("a", "b"), response.headers().allValues(HeadersController.MANY_HEADER));
    }

    @Test
    public void sendsACookiesSameSiteAttributeTest() throws Exception {
        final HttpResponse<String> response = get("/headers/cookie");

        assertEquals(204, response.statusCode());
        final List<String> cookies = response.headers().allValues("Set-Cookie");
        assertEquals(1, cookies.size(), cookies.toString());
        final String cookie = cookies.get(0);
        assertTrue(cookie.startsWith("session=abc"), cookie);
        assertTrue(cookie.contains("SameSite=Strict"), cookie);
        assertTrue(cookie.contains("Secure"), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
    }

    @Test
    public void sendsTheHeadersOfAnEntityWithABodyTest() throws Exception {
        final HttpResponse<String> response = get("/headers/body");

        assertEquals(200, response.statusCode());
        assertEquals("cached", response.body());
        assertEquals(List.of(CachedTextEntity.MAX_AGE), response.headers().allValues(CACHE_CONTROL));
        // The entity's getContentType() wins over a Content-Type among its headers.
        assertEquals(List.of("text/plain;charset=utf-8"), response.headers().allValues(CONTENT_TYPE));
    }

    @Test
    public void sendsTheHeadersOfAThrownEntityReplacingThoseOfTheSameNameTest() throws Exception {
        final HttpResponse<String> response = get("/headers/challenge");

        assertEquals(401, response.statusCode());
        // The filter's stale challenge is replaced, not added to, though its name differs in case; its other header
        // is left be.
        assertEquals(List.of(ChallengeFilter.CHALLENGE), response.headers().allValues(WWW_AUTHENTICATE));
        assertEquals(List.of("kept"), response.headers().allValues(ChallengeFilter.OTHER_HEADER));
    }

    @Test
    public void skipsNullHeaderValuesTest() throws Exception {
        final HttpResponse<String> response = get("/headers/nulls");

        assertEquals(200, response.statusCode());
        // A null value neither replaces nor removes the header the controller set.
        assertEquals(List.of("controller"), response.headers().allValues(HeadersController.KEPT_HEADER));
        assertEquals(List.of("value"), response.headers().allValues(HeadersController.MIXED_HEADER));
    }

    private static HttpResponse<String> get(
            final String path) throws Exception {
        final int port = ((ServerConnector) SERVER.getConnectors()[0]).getLocalPort();
        final HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + CONTEXT_PATH + path)).build();

        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

}
