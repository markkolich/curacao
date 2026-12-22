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

package curacao.context;

import com.google.common.util.concurrent.ListeningExecutorService;
import curacao.components.ComponentTable;
import curacao.context.lifecycle.ContextLifecycle;
import curacao.core.CuracaoCoreObjectMap;
import curacao.core.servlet.AsyncContext;
import curacao.core.servlet.HttpRequest;
import curacao.core.servlet.HttpResponse;
import curacao.core.servlet.ServletContext;
import curacao.exceptions.async.AsyncException;
import curacao.mappers.MapperTable;
import curacao.mappers.request.RouteTable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A request context's async context, request and response, and the streams and writers they give out, pass calls
 * through to the container's until the request is completed, and refuse them after. Completing the request waits for
 * a call under way.
 */
public final class CuracaoRequestContextTest {

    private static final String DESCRIPTION = "[GET http://localhost/app/files?q=1]";

    private AsyncContext asyncContext_;
    private HttpRequest request_;
    private HttpResponse response_;
    private ByteArrayOutputStream body_;
    private StringWriter text_;

    private ContextLifecycle lifecycle_;
    private CuracaoRequestContext context_;

    @BeforeEach
    public void setUp() throws Exception {
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        Mockito.when(servletContext.getContextPath()).thenReturn("/app");
        final CuracaoCoreObjectMap coreObjectMap = new CuracaoCoreObjectMap(servletContext,
                Mockito.mock(ListeningExecutorService.class), Mockito.mock(ComponentTable.class),
                Mockito.mock(RouteTable.class), Mockito.mock(MapperTable.class));

        asyncContext_ = Mockito.mock(AsyncContext.class);
        request_ = Mockito.mock(HttpRequest.class);
        response_ = Mockito.mock(HttpResponse.class);
        body_ = new ByteArrayOutputStream();
        text_ = new StringWriter();

        Mockito.when(asyncContext_.getRequest()).thenReturn(request_);
        Mockito.when(asyncContext_.getResponse()).thenReturn(response_);
        Mockito.when(request_.getMethod()).thenReturn("GET");
        Mockito.when(request_.getRequestURI()).thenReturn("/app/files");
        Mockito.when(request_.getRequestURL()).thenAnswer(invocation -> new StringBuffer("http://localhost/app/files"));
        Mockito.when(request_.getQueryString()).thenReturn("q=1");
        Mockito.when(request_.getHeader("X-Probe")).thenReturn("first");
        Mockito.when(request_.getRemoteAddr()).thenReturn("10.0.0.1");
        Mockito.when(request_.getParameterValues("tag")).thenReturn(List.of("a", "b"));
        Mockito.when(response_.isCommitted()).thenReturn(true);
        Mockito.when(request_.getInputStream())
                .thenReturn(new ByteArrayInputStream("payload".getBytes(StandardCharsets.UTF_8)));
        Mockito.when(response_.getOutputStream()).thenReturn(body_);
        Mockito.when(response_.getWriter()).thenReturn(text_);

        lifecycle_ = new ContextLifecycle(asyncContext_);
        context_ = new CuracaoRequestContext(coreObjectMap, lifecycle_);
    }

    @Test
    public void passesCallsThroughUntilCompletedTest() throws Exception {
        assertEquals("first", context_.getRequest().getHeader("X-Probe"));
        assertEquals("10.0.0.1", context_.getRequest().getRemoteAddr());
        assertEquals(List.of("a", "b"), context_.getRequest().getParameterValues("tag"));
        assertTrue(context_.getResponse().isCommitted());
        assertEquals('p', context_.getAsyncContext().getRequest().getInputStream().read());
        assertEquals("/files", CuracaoContext.Extensions.getPathWithinApplication(context_));

        context_.getResponse().setStatus(201);
        context_.getResponse().getOutputStream().write(new byte[]{'o', 'k'}, 0, 2);
        context_.getAsyncContext().getResponse().getWriter().write("text");

        Mockito.verify(response_).setStatus(201);
        assertEquals("ok", body_.toString(StandardCharsets.UTF_8));
        assertEquals("text", text_.toString());
        assertEquals(DESCRIPTION, context_.toString());
    }

    @Test
    public void refusesEveryCallOnceCompletedTest() throws Exception {
        // Held from before the request was completed, as a controller still running after a timeout would hold them.
        final AsyncContext asyncContext = context_.getAsyncContext();
        final HttpRequest request = context_.getRequest();
        final HttpResponse response = context_.getResponse();
        final InputStream in = request.getInputStream();
        final OutputStream out = response.getOutputStream();
        final Writer writer = response.getWriter();

        asyncContext.complete();
        Mockito.verify(asyncContext_).complete();

        assertThrows(AsyncException.WithCompletedRequest.class, () -> request.getHeader("X-Probe"));
        assertThrows(AsyncException.WithCompletedRequest.class, request::getDelegate);
        assertThrows(AsyncException.WithCompletedRequest.class, request::getRemoteAddr);
        assertThrows(AsyncException.WithCompletedRequest.class, response::isCommitted);
        assertThrows(AsyncException.WithCompletedRequest.class, () -> response.setContentLengthLong(1L));
        assertThrows(AsyncException.WithCompletedRequest.class, in::read);
        assertThrows(AsyncException.WithCompletedRequest.class, () -> response.setStatus(200));
        assertThrows(AsyncException.WithCompletedRequest.class, () -> response.setHeader("X-Late", "late"));
        assertThrows(AsyncException.WithCompletedRequest.class, () -> out.write('x'));
        assertThrows(AsyncException.WithCompletedRequest.class, () -> writer.write("late"));
        assertThrows(AsyncException.WithCompletedRequest.class, asyncContext::getRequest);
        assertThrows(AsyncException.WithCompletedRequest.class, asyncContext::getDelegate);
        assertThrows(AsyncException.WithCompletedRequest.class, asyncContext::complete);

        // Nothing reached the container's objects after the request was completed.
        Mockito.verify(request_, Mockito.never()).getHeader("X-Probe");
        Mockito.verify(response_, Mockito.never()).setStatus(200);
        Mockito.verify(asyncContext_, Mockito.times(1)).complete();
        assertEquals("", body_.toString(StandardCharsets.UTF_8));
        assertEquals("", text_.toString());
        // Logging the context still works.
        assertEquals(DESCRIPTION, context_.toString());
    }

    @Test
    public void completingWaitsForAWriteUnderWayTest() throws Exception {
        final CountDownLatch writing = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final OutputStream slow = Mockito.mock(OutputStream.class);
        Mockito.doAnswer(invocation -> {
            writing.countDown();
            release.await();
            return null;
        }).when(slow).write('x');
        Mockito.when(response_.getOutputStream()).thenReturn(slow);

        final OutputStream out = context_.getResponse().getOutputStream();
        final CompletableFuture<Void> write = CompletableFuture.runAsync(() -> {
            try {
                out.write('x');
            } catch (final Exception e) {
                throw new IllegalStateException(e);
            }
        });
        assertTrue(writing.await(5, TimeUnit.SECONDS));

        final CompletableFuture<Void> complete = CompletableFuture.runAsync(context_.getAsyncContext()::complete);
        // The write holds the lock, so the request can't complete under it.
        assertThrows(TimeoutException.class, () -> complete.get(300, TimeUnit.MILLISECONDS));
        Mockito.verify(asyncContext_, Mockito.never()).complete();

        release.countDown();
        write.get(5, TimeUnit.SECONDS);
        complete.get(5, TimeUnit.SECONDS);

        final InOrder order = Mockito.inOrder(slow, asyncContext_);
        order.verify(slow).write('x');
        order.verify(asyncContext_).complete();
        assertThrows(AsyncException.WithCompletedRequest.class, () -> out.write('y'));
    }

    @Test
    public void requestReadIsThrownAwayIfCompletedMeanwhileTest() {
        // The container completes and recycles the request while the read is under way, so it returns the next
        // request's header.
        Mockito.when(request_.getHeader("X-Race")).thenAnswer(invocation -> {
            lifecycle_.markCompleted();
            return "next-user";
        });

        assertThrows(AsyncException.WithCompletedRequest.class, () -> context_.getRequest().getHeader("X-Race"));
    }

    @Test
    public void markCompletedRefusesLaterCallsTest() {
        final HttpResponse response = context_.getResponse();

        lifecycle_.markCompleted();
        lifecycle_.markCompleted();

        assertThrows(AsyncException.WithCompletedRequest.class, () -> response.setStatus(200));
        assertThrows(AsyncException.WithCompletedRequest.class, () -> context_.getRequest().getHeader("X-Probe"));
        assertThrows(AsyncException.WithCompletedRequest.class, context_.getAsyncContext()::complete);
        Mockito.verify(response_, Mockito.never()).setStatus(200);
        // The container completed the request itself, so Curacao doesn't.
        Mockito.verify(asyncContext_, Mockito.never()).complete();
    }

    @Test
    public void dispatchEndsTheRequestTest() {
        final AsyncContext asyncContext = context_.getAsyncContext();

        asyncContext.dispatch("/next");

        Mockito.verify(asyncContext_).dispatch("/next");
        assertThrows(AsyncException.WithCompletedRequest.class, asyncContext::getRequest);
        assertThrows(AsyncException.WithCompletedRequest.class, asyncContext::complete);
    }

    @Test
    public void requestReadsDontWaitForAWriteUnderWayTest() throws Exception {
        final CountDownLatch writing = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final OutputStream slow = Mockito.mock(OutputStream.class);
        Mockito.doAnswer(invocation -> {
            writing.countDown();
            release.await();
            return null;
        }).when(slow).write('x');
        Mockito.when(response_.getOutputStream()).thenReturn(slow);

        final OutputStream out = context_.getResponse().getOutputStream();
        final CompletableFuture<Void> write = CompletableFuture.runAsync(() -> {
            try {
                out.write('x');
            } catch (final Exception e) {
                throw new IllegalStateException(e);
            }
        });
        try {
            assertTrue(writing.await(5, TimeUnit.SECONDS));
            // The write holds the lock, but reading the request doesn't need it.
            final CompletableFuture<String> read =
                    CompletableFuture.supplyAsync(() -> context_.getRequest().getHeader("X-Probe"));
            assertEquals("first", read.get(5, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            write.get(5, TimeUnit.SECONDS);
        }
    }

    @Test
    public void completeAfterFailureCutsAWriteBlockedOnTheClientTest() throws Exception {
        final CountDownLatch writing = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final OutputStream blocked = Mockito.mock(OutputStream.class);
        Mockito.doAnswer(invocation -> {
            writing.countDown();
            release.await();
            throw new IOException("connection cut");
        }).when(blocked).write('x');
        Mockito.when(response_.getOutputStream()).thenReturn(blocked);
        // Cutting the connection fails the blocked write, as the container does.
        Mockito.doAnswer(invocation -> {
            release.countDown();
            return null;
        }).when(response_).abort();

        final OutputStream out = context_.getResponse().getOutputStream();
        final CompletableFuture<Void> write = CompletableFuture.runAsync(() -> {
            try {
                out.write('x');
            } catch (final IOException e) {
                // Expected: the connection was cut.
            }
        });
        assertTrue(writing.await(5, TimeUnit.SECONDS));

        // The container's thread doesn't wait for the client: it cuts the connection and completes the request.
        CompletableFuture.runAsync(lifecycle_::completeAfterFailure).get(5, TimeUnit.SECONDS);
        write.get(5, TimeUnit.SECONDS);

        Mockito.verify(response_).abort();
        Mockito.verify(asyncContext_).complete();
        assertTrue(context_.isCompleted());
    }

}
