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

package curacao.jetty12.fixtures.app;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.Multimap;
import curacao.annotations.Controller;
import curacao.annotations.Route;
import curacao.core.servlet.HttpResponse;
import curacao.entities.CuracaoEntity;
import curacao.entities.empty.StatusCodeAndHeadersCuracaoEntity;
import curacao.servlet.jakarta.JakartaHttpCookie;
import curacao.util.http.CookieBaker;
import jakarta.servlet.http.Cookie;

import javax.annotation.Nonnull;
import java.io.OutputStream;

/**
 * Returns entities that carry response headers.
 */
@Controller
public final class HeadersController {

    public static final String SINGLE_HEADER = "X-Single";
    public static final String MANY_HEADER = "X-Many";
    public static final String KEPT_HEADER = "X-Kept";
    public static final String MIXED_HEADER = "X-Mixed";

    @Route("^/headers$")
    public CuracaoEntity headers() {
        return new StatusCodeAndHeadersCuracaoEntity(204, ImmutableListMultimap.of(
                SINGLE_HEADER, "one",
                MANY_HEADER, "a",
                MANY_HEADER, "b"));
    }

    /**
     * Sets a secure, strictly same-site cookie, whose {@code SameSite} attribute is set on the container's own cookie
     * by the factory {@link CookieBaker} creates it with.
     */
    @Route("^/headers/cookie$")
    public CuracaoEntity cookie(
            final HttpResponse response) {
        new CookieBaker.Builder((name, value) -> {
            final Cookie cookie = new Cookie(name, value);
            cookie.setAttribute("SameSite", "Strict");
            return new JakartaHttpCookie(cookie);
        })
                .setName("session")
                .setValue("abc")
                .setSecure(true)
                .build()
                .bake(response);

        return new StatusCodeAndHeadersCuracaoEntity(204, ImmutableListMultimap.of());
    }

    @Route("^/headers/body$")
    public CuracaoEntity body() {
        return new CachedTextEntity("cached");
    }

    /**
     * Sets {@link #KEPT_HEADER} on the response, then returns an entity whose null values for it and for
     * {@link #MIXED_HEADER} are skipped.
     */
    @Route("^/headers/nulls$")
    public CuracaoEntity nulls(
            final HttpResponse response) {
        response.setHeader(KEPT_HEADER, "controller");
        final Multimap<String, String> headers = ArrayListMultimap.create();
        headers.put(KEPT_HEADER, null);
        headers.put(MIXED_HEADER, null);
        headers.put(MIXED_HEADER, "value");

        return new CuracaoEntity() {
            @Nonnull
            @Override
            public Multimap<String, String> getHeaders() {
                return headers;
            }

            @Override
            public void write(
                    final OutputStream os) {
                // No body.
            }
        };
    }

    @Route(value = "^/headers/challenge$", filters = ChallengeFilter.class)
    public String challenge() {
        return "never";
    }

}
