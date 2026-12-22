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

package curacao.matchers;

import javax.annotation.Nonnull;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * A {@link CharSequence} that gives up after a fixed number of character reads. A regex reads the text it matches
 * through {@link #charAt(int)}, so running one over this caps the work a backtracking match can do: past
 * {@link #MAX_ATTEMPTS} reads, it throws an {@link IllegalStateException} rather than run for minutes on a path
 * crafted for it. Sequences made by {@link #subSequence(int, int)} share their parent's count. Both of Curacao's
 * matchers use it, and a custom matcher that runs a regex over the path can too.
 */
public final class MaxAttemptsCharSequence implements CharSequence {

    /**
     * Character reads allowed for one match: a few milliseconds of work, far more than any real path segment needs.
     */
    public static final int MAX_ATTEMPTS = 1_000_000;

    private final String text_;

    private final Counter counter_;

    public MaxAttemptsCharSequence(
            @Nonnull final String text) {
        this(checkNotNull(text, "Text cannot be null."), new Counter());
    }

    private MaxAttemptsCharSequence(
            final String text,
            final Counter counter) {
        text_ = text;
        counter_ = counter;
    }

    @Override
    public int length() {
        return text_.length();
    }

    @Override
    public char charAt(
            final int index) {
        if (counter_.value_++ >= MAX_ATTEMPTS) {
            throw new IllegalStateException("Too many character access attempts encountered during pattern "
                    + "matching.");
        }

        return text_.charAt(index);
    }

    @Nonnull
    @Override
    public CharSequence subSequence(
            final int start,
            final int end) {
        return new MaxAttemptsCharSequence(text_.substring(start, end), counter_);
    }

    @Nonnull
    @Override
    public String toString() {
        return text_;
    }

    /**
     * The reads made so far, shared by a sequence and its subsequences.
     */
    private static final class Counter {

        private int value_;

    }

}
