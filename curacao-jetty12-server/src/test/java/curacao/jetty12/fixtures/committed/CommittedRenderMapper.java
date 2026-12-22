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

package curacao.jetty12.fixtures.committed;

import curacao.annotations.Mapper;
import curacao.core.servlet.AsyncContext;
import curacao.core.servlet.HttpResponse;
import curacao.mappers.response.AbstractControllerReturnTypeMapper;

import javax.annotation.Nonnull;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Sends part of a response, then outlasts the request's timeout before trying to send the rest, as a slow download
 * would.
 */
@Mapper
public final class CommittedRenderMapper extends AbstractControllerReturnTypeMapper<CommittedRender> {

    /**
     * Longer than the test's one-second async timeout.
     */
    private static final long LATE_MS = 2_500L;

    private static final CountDownLatch LATE_WRITE_DONE = new CountDownLatch(1);
    private static final AtomicReference<String> LATE_WRITE = new AtomicReference<>();

    @Override
    public void render(
            final AsyncContext context,
            final HttpResponse response,
            @Nonnull final CommittedRender entity) throws Exception {
        response.setStatus(200);
        response.setContentType("text/plain; charset=utf-8");
        final OutputStream out = response.getOutputStream();
        out.write("first;".getBytes(StandardCharsets.UTF_8));
        // Sends the status, headers and first chunk: the response is committed.
        out.flush();

        Thread.sleep(LATE_MS);
        try {
            out.write("late".getBytes(StandardCharsets.UTF_8));
            out.flush();
            LATE_WRITE.set("written");
        } catch (final Exception e) {
            LATE_WRITE.set(e.getClass().getSimpleName());
            throw e;
        } finally {
            LATE_WRITE_DONE.countDown();
        }
    }

    /**
     * Waits for the late write to have been tried, and says what became of it: "written", or the exception's name.
     */
    public static String awaitLateWrite() throws InterruptedException {
        return LATE_WRITE_DONE.await(10, TimeUnit.SECONDS) ? LATE_WRITE.get() : "never tried";
    }

}
