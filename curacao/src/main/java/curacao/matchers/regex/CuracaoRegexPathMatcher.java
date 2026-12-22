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

package curacao.matchers.regex;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import curacao.context.CuracaoContext;
import curacao.matchers.CuracaoPathMatcher;
import curacao.matchers.MaxAttemptsCharSequence;
import org.slf4j.Logger;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.slf4j.LoggerFactory.getLogger;

public final class CuracaoRegexPathMatcher implements CuracaoPathMatcher {

    private static final Logger LOG = getLogger(CuracaoRegexPathMatcher.class);

    /**
     * A regex for finding/extracting named captured groups in another regex.
     */
    private static final Pattern NAMED_GROUPS_REGEX = Pattern.compile("\\(\\?<([a-zA-Z][a-zA-Z0-9]*)>");

    /**
     * Matches the path against the route's regex, run over a {@link MaxAttemptsCharSequence}, so a path crafted to
     * make it backtrack fails fast with an {@link IllegalStateException} (a 500) instead of tying up a thread. So
     * does a path that overflows the stack, as some regexes do on long input. A route whose regex doesn't compile
     * never matches; startup refuses one anyway.
     */
    @Nullable
    @Override
    public Map<String, String> match(
            @Nonnull final CuracaoContext context,
            @Nonnull final String key,
            @Nonnull final String path) throws Exception {
        final Pattern p;
        try {
            // Load the pre-compiled pattern associated with the routing key.
            p = PatternCache.getInstance().getPattern(key);
        } catch (final Exception e) {
            LOG.warn("Route regex failed to compile (key={}): {}", key, e.toString());
            return null;
        }

        final Matcher m = p.matcher(new MaxAttemptsCharSequence(path));
        final boolean matches;
        try {
            matches = m.matches(); // required to prep matcher
        } catch (final StackOverflowError e) {
            throw new IllegalStateException("Path too long to match against route regex: " + key, e);
        }

        return matches ? getNamedGroupsAndValues(p.toString(), m) : null; // Immutable
    }

    @Nonnull
    private static Map<String, String> getNamedGroupsAndValues(
            final String regex,
            final Matcher m) {
        final Set<String> groups = getNamedGroups(regex);
        // If the provided regex has no capture groups, there's no point in
        // actually trying to build a new map to hold the results
        if (groups.isEmpty()) {
            return ImmutableMap.of(); // Empty, immutable map
        } else {
            final ImmutableMap.Builder<String, String> builder = ImmutableMap.builder();
            // For each extract "capture group" in the regex...
            for (final String groupName : groups) {
                final String value = m.group(groupName);
                if (value != null) {
                    // Only non-null values are injected into the map.
                    builder.put(groupName, value);
                }
            }

            return builder.build(); // Immutable
        }
    }

    /**
     * Given a regex as a String, returns an {@link ImmutableSet} representing
     * the named capture groups in the regex. For example, <code>^(?&lt;foo&gt;\w+)</code>
     * would return an {@link ImmutableSet} with a single entry "foo"
     * corresponding to the named capture group "foo".
     */
    @Nonnull
    private static Set<String> getNamedGroups(
            final String regex) {
        final ImmutableSet.Builder<String> builder = ImmutableSet.builder();
        final Matcher m = NAMED_GROUPS_REGEX.matcher(regex);
        while (m.find()) {
            builder.add(m.group(1));
        }

        return builder.build(); // Immutable
    }

    /**
     * Acts as an internal cache that maps a routing key to a formal pre-compiled {@link Pattern}.
     * Routing keys are the String's used inside of routing annotations. For example, the routing key
     * associated with <tt>@Route("foo/bar/")</tt> is "foo/bar/".
     * <p>
     * A single instance of this cache is gracefully shared by all regex based path matchers.
     */
    @ThreadSafe
    private static final class PatternCache {

        private final Cache<String, Pattern> cache_;

        // This makes use of the "Initialization-on-demand holder idiom" which is discussed in detail here:
        // http://en.wikipedia.org/wiki/Initialization-on-demand_holder_idiom
        private static final class LazyHolder {

            private static final PatternCache INSTANCE = new PatternCache();
        }

        private PatternCache() {
            cache_ = CacheBuilder.newBuilder().build();
        }

        private static PatternCache getInstance() {
            return LazyHolder.INSTANCE;
        }

        public Pattern getPattern(
                final String key) throws Exception {
            return cache_.get(key, () -> {
                // No pattern has been compiled yet for the incoming key. This may fail miserably if the
                // regex attached to the routing annotation is malformed, in which case, we will bail here
                // guaranteeing that this routing key will ~not~ match the path we're tasked with checking.
                return Pattern.compile(key);
            });
        }

    }

}
