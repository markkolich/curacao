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

package curacao.matchers.ant;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import curacao.context.CuracaoContext;
import curacao.matchers.CuracaoPathMatcher;
import curacao.matchers.MaxAttemptsCharSequence;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.google.common.base.Preconditions.checkArgument;

/**
 * PathMatcher implementation for Ant-style path patterns.
 * Examples are provided below.
 *
 * <p>Part of this mapping code has been kindly borrowed from
 * <a href="http://ant.apache.org">Apache Ant</a>.
 *
 * <p>The mapping matches URLs using the following rules:<br> <ul>
 * <li>? matches one character</li> <li>* matches zero
 * or more characters</li> <li>** matches zero or more 'directories' in a
 * path</li> </ul>
 *
 * <p>Some examples:<br> <ul> <li>{@code com/t?st.jsp} - matches {@code com/test.jsp} but also
 * {@code com/tast.jsp} or {@code com/txst.jsp}</li> <li>{@code com/*.jsp} - matches all
 * {@code .jsp} files in the {@code com} directory</li> <li>{@code com/&#42;&#42;/test.jsp} - matches all
 * {@code test.jsp} files underneath the {@code com} path</li> <li>{@code org/springframework/&#42;&#42;/*.jsp}
 * - matches all {@code .jsp} files underneath the {@code org/springframework} path</li>
 * <li>{@code org/&#42;&#42;/servlet/bla.jsp} - matches {@code org/springframework/servlet/bla.jsp} but also
 * {@code org/springframework/testing/servlet/bla.jsp} and {@code org/servlet/bla.jsp}</li> </ul>
 *
 * @author Alef Arendsen
 * @author Juergen Hoeller
 * @author Rob Harrop
 * @author Arjen Poutsma
 * @author Rossen Stoyanchev
 * @since 16.07.2003
 */
public final class CuracaoAntPathMatcher implements CuracaoPathMatcher {

    private static final String DEFAULT_PATH_SEPARATOR = "/";

    @Nullable
    @Override
    public Map<String, String> match(
            @Nonnull final CuracaoContext context,
            @Nonnull final String key,
            @Nonnull final String path) throws Exception {
        final Map<String, String> variables = Maps.newLinkedHashMap();
        return doMatch(key, path, variables)
                // Extracted path variables are returned to the caller bound
                // within an immutable map instance.
                ? ImmutableMap.copyOf(variables)
                : null;
    }

    /**
     * Actually match the given {@code path} against the given {@code pattern}, in full: {@code true} if it
     * matched, and if so, {@code uriTemplateVariables} holds the variables it extracted.
     */
    private static boolean doMatch(
            final String pattern,
            final String path,
            final Map<String, String> uriTemplateVariables) {
        if (path.startsWith(DEFAULT_PATH_SEPARATOR) != pattern.startsWith(DEFAULT_PATH_SEPARATOR)) {
            return false;
        }

        final String[] pattDirs = tokenizeToStringArray(pattern, DEFAULT_PATH_SEPARATOR, true);
        final String[] pathDirs = tokenizeToStringArray(path, DEFAULT_PATH_SEPARATOR, true);
        final DirectoryMatch match = new DirectoryMatch(pattDirs, pathDirs, uriTemplateVariables);

        return match.matches(pattern.endsWith(DEFAULT_PATH_SEPARATOR) == path.endsWith(DEFAULT_PATH_SEPARATOR),
                path.endsWith(DEFAULT_PATH_SEPARATOR));
    }

    /**
     * Tests whether or not a string matches against a pattern. The pattern
     * may contain two special characters:
     * <br>'*' means zero or more characters
     * <br>'?' means one and only one character
     *
     * @param pattern pattern to match against. Must not be {@code null}.
     * @param str     string which must be matched against the pattern. Must not
     *                be {@code null}.
     * @return {@code true} if the string matches against the pattern,
     *     or {@code false} otherwise.
     */
    private static boolean matchStrings(
            final String pattern,
            final String str,
            final Map<String, String> uriTemplateVariables) {
        return new AntPathStringMatcher(pattern).matchStrings(str,
                uriTemplateVariables);
    }

    /**
     * Tokenize the given String into a String array via a StringTokenizer.
     * <p>The given delimiters string is supposed to consist of any number of
     * delimiter characters. Each of those characters can be used to separate
     * tokens. A delimiter is always a single character; for multi-character
     * delimiters, consider using {@code delimitedListToStringArray}
     *
     * @param str               the String to tokenize
     * @param delimiters        the delimiter characters, assembled as String
     *                          (each of those characters is individually considered as delimiter)
     * @param ignoreEmptyTokens omit empty tokens from the result array
     *                          (only applies to tokens that are empty after trimming; StringTokenizer
     *                          will not consider subsequent delimiters as token in the first place).
     * @return an array of the tokens ({@code null} if the input String
     *     was {@code null})
     * @see java.util.StringTokenizer
     * @see String#trim()
     */
    private static String[] tokenizeToStringArray(
            final String str,
            final String delimiters,
            final boolean ignoreEmptyTokens) {
        if (str == null) {
            return null;
        }

        final StringTokenizer st = new StringTokenizer(str, delimiters);
        final List<String> tokens = Lists.newLinkedList();
        while (st.hasMoreTokens()) {
            final String token = st.nextToken().trim();
            if (!ignoreEmptyTokens || token.length() > 0) {
                tokens.add(token);
            }
        }

        return Iterables.toArray(tokens, String.class);
    }

    /**
     * One match of a path's directories against a pattern's, split out of Spring's single {@code doMatch} method
     * step by step: the bounds of what is left of each close in from both ends as directories match. First the
     * directories up to the pattern's first {@code **}, then those after its last, then whatever lies between.
     */
    private static final class DirectoryMatch {

        private static final String DOUBLE_STAR = "**";

        private final String[] pattDirs_;
        private final String[] pathDirs_;
        private final Map<String, String> variables_;

        private int pattIdxStart_;
        private int pattIdxEnd_;
        private int pathIdxStart_;
        private int pathIdxEnd_;

        private DirectoryMatch(
                final String[] pattDirs,
                final String[] pathDirs,
                final Map<String, String> variables) {
            pattDirs_ = pattDirs;
            pathDirs_ = pathDirs;
            variables_ = variables;
            pattIdxStart_ = 0;
            pattIdxEnd_ = pattDirs.length - 1;
            pathIdxStart_ = 0;
            pathIdxEnd_ = pathDirs.length - 1;
        }

        private boolean matches(
                final boolean sameTrailingSeparator,
                final boolean pathEndsWithSeparator) {
            if (!matchUpToFirstDoubleStar()) {
                return false;
            }

            if (pathIdxStart_ > pathIdxEnd_) {
                // Path is exhausted, only match if rest of pattern is * or **'s
                if (pattIdxStart_ > pattIdxEnd_) {
                    return sameTrailingSeparator;
                } else if (pattIdxStart_ == pattIdxEnd_ && "*".equals(pattDirs_[pattIdxStart_])
                        && pathEndsWithSeparator) {
                    return true;
                }

                return onlyDoubleStarsLeft();
            } else if (pattIdxStart_ > pattIdxEnd_) {
                // String not exhausted, but pattern is. Failure.
                return false;
            } else if (!matchAfterLastDoubleStar()) {
                return false;
            } else if (pathIdxStart_ > pathIdxEnd_) {
                // String is exhausted
                return onlyDoubleStarsLeft();
            }

            return matchBetweenDoubleStars() && onlyDoubleStarsLeft();
        }

        /**
         * Matches all elements up to the first {@code **}, from the start of each: {@code false} if one of them
         * doesn't match.
         */
        private boolean matchUpToFirstDoubleStar() {
            while (pattIdxStart_ <= pattIdxEnd_ && pathIdxStart_ <= pathIdxEnd_) {
                final String patDir = pattDirs_[pattIdxStart_];
                if (DOUBLE_STAR.equals(patDir)) {
                    return true;
                } else if (!matchStrings(patDir, pathDirs_[pathIdxStart_], variables_)) {
                    return false;
                }

                pattIdxStart_++;
                pathIdxStart_++;
            }

            return true;
        }

        /**
         * Matches all elements after the last {@code **}, from the end of each: {@code false} if one of them
         * doesn't match.
         */
        private boolean matchAfterLastDoubleStar() {
            while (pattIdxStart_ <= pattIdxEnd_ && pathIdxStart_ <= pathIdxEnd_) {
                final String patDir = pattDirs_[pattIdxEnd_];
                if (DOUBLE_STAR.equals(patDir)) {
                    return true;
                } else if (!matchStrings(patDir, pathDirs_[pathIdxEnd_], variables_)) {
                    return false;
                }

                pattIdxEnd_--;
                pathIdxEnd_--;
            }

            return true;
        }

        /**
         * Matches each run of pattern directories between two {@code **}s somewhere in what is left of the path:
         * {@code false} if one of them is found nowhere.
         */
        private boolean matchBetweenDoubleStars() {
            while (pattIdxStart_ != pattIdxEnd_ && pathIdxStart_ <= pathIdxEnd_) {
                final int patIdxTmp = nextDoubleStar();
                if (patIdxTmp == pattIdxStart_ + 1) {
                    // '**/**' situation, so skip one
                    pattIdxStart_++;
                    continue;
                }

                // Find the pattern between padIdxStart & padIdxTmp in str between
                // strIdxStart & strIdxEnd
                final int patLength = patIdxTmp - pattIdxStart_ - 1;
                final int foundIdx = findRun(patLength);
                if (foundIdx == -1) {
                    return false;
                }

                pattIdxStart_ = patIdxTmp;
                pathIdxStart_ = foundIdx + patLength;
            }

            return true;
        }

        /**
         * The index of the next {@code **} in the pattern after the current start, or {@code -1} if there's none.
         */
        private int nextDoubleStar() {
            for (int i = pattIdxStart_ + 1; i <= pattIdxEnd_; i++) {
                if (DOUBLE_STAR.equals(pattDirs_[i])) {
                    return i;
                }
            }

            return -1;
        }

        /**
         * The path index where the {@code patLength} pattern directories after the current start first all
         * match, or {@code -1} if they match nowhere in what is left of the path.
         */
        private int findRun(
                final int patLength) {
            final int strLength = pathIdxEnd_ - pathIdxStart_ + 1;
            for (int i = 0; i <= strLength - patLength; i++) {
                if (runMatchesAt(i, patLength)) {
                    return pathIdxStart_ + i;
                }
            }

            return -1;
        }

        private boolean runMatchesAt(
                final int offset,
                final int patLength) {
            for (int j = 0; j < patLength; j++) {
                final String subPat = pattDirs_[pattIdxStart_ + j + 1];
                final String subStr = pathDirs_[pathIdxStart_ + offset + j];
                if (!matchStrings(subPat, subStr, variables_)) {
                    return false;
                }
            }

            return true;
        }

        private boolean onlyDoubleStarsLeft() {
            for (int i = pattIdxStart_; i <= pattIdxEnd_; i++) {
                if (!DOUBLE_STAR.equals(pattDirs_[i])) {
                    return false;
                }
            }

            return true;
        }

    }

    /**
     * Tests whether or not a string matches against a pattern via a
     * {@link Pattern}. <p>The pattern may contain special characters: '*'
     * means zero or more characters; '?' means one and only one character;
     * '{' and '}' indicate a URI template pattern. For example
     * <tt>/users/{user}</tt>.
     * <p>
     * A segment with no wildcards or variables is compared as a string, without a regex; variables match line
     * terminators too; and the regex runs over a {@link MaxAttemptsCharSequence}, so a path crafted to make it
     * backtrack fails fast with an {@link IllegalStateException} instead of tying up a thread. Matching is always
     * case-sensitive, and the path separator is always {@code /}.
     */
    private static final class AntPathStringMatcher {

        private static final Pattern GLOB_PATTERN =
                Pattern.compile("\\?|\\*|\\{((?:\\{[^/]+?\\}|[^/{}]|\\\\[{}])+?)\\}");

        private static final String DEFAULT_VARIABLE_PATTERN = "((?s).*)";

        private final String rawPattern_;

        /**
         * The pattern's regex, or null if the pattern has no wildcards or variables and is compared as a string.
         */
        @Nullable
        private final Pattern pattern_;

        private final List<String> variableNames_ = Lists.newArrayList();

        public AntPathStringMatcher(
                final String pattern) {
            rawPattern_ = pattern;
            final StringBuilder patternBuilder = new StringBuilder();
            final Matcher matcher = GLOB_PATTERN.matcher(pattern);
            int end = 0;
            while (matcher.find()) {
                patternBuilder.append(quote(pattern, end, matcher.start()));
                final String match = matcher.group();
                if ("?".equals(match)) {
                    patternBuilder.append('.');
                } else if ("*".equals(match)) {
                    patternBuilder.append(".*");
                } else if (match.startsWith("{") && match.endsWith("}")) {
                    final int colonIdx = match.indexOf(':');
                    if (colonIdx == -1) {
                        patternBuilder.append(DEFAULT_VARIABLE_PATTERN);
                        variableNames_.add(matcher.group(1));
                    } else {
                        final String variablePattern = match.substring(colonIdx + 1, match.length() - 1);
                        patternBuilder.append('(');
                        patternBuilder.append(variablePattern);
                        patternBuilder.append(')');
                        final String variableName = match.substring(1, colonIdx);
                        variableNames_.add(variableName);
                    }
                }

                end = matcher.end();
            }

            if (end == 0) {
                // No wildcard or variable was found: this is an exact string match.
                pattern_ = null;
            } else {
                patternBuilder.append(quote(pattern, end, pattern.length()));
                pattern_ = Pattern.compile(patternBuilder.toString(), Pattern.DOTALL);
            }
        }

        private String quote(
                final String s,
                final int start,
                final int end) {
            if (start == end) {
                return "";
            }

            return Pattern.quote(s.substring(start, end));
        }

        /**
         * Main entry point.
         *
         * @return {@code true} if the string matches against the pattern,
         *     or {@code false} otherwise.
         */
        public boolean matchStrings(
                final String str,
                final Map<String, String> uriTemplateVariables) {
            if (pattern_ == null) {
                return rawPattern_.equals(str);
            }

            final Matcher matcher = pattern_.matcher(new MaxAttemptsCharSequence(str));
            if (!matcher.matches()) {
                return false;
            }

            if (uriTemplateVariables != null) {
                checkArgument(variableNames_.size() == matcher.groupCount(),
                        "The number of capturing groups in the pattern "
                        + "segment " + pattern_ + " does not match the "
                        + "number of URI template variables it defines, which "
                        + "can occur if capturing groups are used in a URI "
                        + "template regex. Use non-capturing groups instead.");
                for (int i = 1; i <= matcher.groupCount(); i++) {
                    final String name = variableNames_.get(i - 1);
                    checkArgument(!name.startsWith("*"), "Capturing patterns (%s) are not supported by the "
                            + "Ant path matcher.", name);
                    final String value = matcher.group(i);
                    uriTemplateVariables.put(name, value);
                }
            }

            return true;
        }

    }

}
