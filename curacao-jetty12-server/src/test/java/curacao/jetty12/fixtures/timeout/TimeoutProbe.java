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

package curacao.jetty12.fixtures.timeout;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * What the slow controller saw when it touched its request and response after its request timed out, and the latches
 * that order the two requests of the test.
 */
public final class TimeoutProbe {

    private static final long WAIT_SECONDS = 10L;

    private static final AtomicReference<CountDownLatch> SECOND_STARTED = new AtomicReference<>();
    private static final AtomicReference<CountDownLatch> SLOW_DONE = new AtomicReference<>();

    private static final AtomicReference<String> HEADER_SEEN = new AtomicReference<>();
    private static final AtomicReference<String> HEADER_SET = new AtomicReference<>();

    static {
        reset();
    }

    private TimeoutProbe() {
    }

    /**
     * Starts a new probe, for the next test.
     */
    public static void reset() {
        SECOND_STARTED.set(new CountDownLatch(1));
        SLOW_DONE.set(new CountDownLatch(1));
        HEADER_SEEN.set(null);
        HEADER_SET.set(null);
    }

    /* package */ static void secondStarted() {
        SECOND_STARTED.get().countDown();
    }

    /**
     * Waits for the next request to be handled, and says whether it was.
     */
    /* package */ static boolean awaitSecondStarted() throws InterruptedException {
        return SECOND_STARTED.get().await(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    /* package */ static void slowDone(
            final String headerSeen,
            final String headerSet) {
        HEADER_SEEN.set(headerSeen);
        HEADER_SET.set(headerSet);
        SLOW_DONE.get().countDown();
    }

    /**
     * Waits for the slow controller to have tried its request and response.
     */
    public static boolean awaitSlowDone() throws InterruptedException {
        return SLOW_DONE.get().await(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * The header the slow controller read, or the exception it got instead.
     */
    public static String getHeaderSeen() {
        return HEADER_SEEN.get();
    }

    /**
     * Whether the slow controller could set a header, or the exception it got instead.
     */
    public static String getHeaderSet() {
        return HEADER_SET.get();
    }

    /* package */ static String attempt(
            final Callable<String> call) {
        try {
            return call.call();
        } catch (final Exception e) {
            return e.getClass().getSimpleName();
        }
    }

}
