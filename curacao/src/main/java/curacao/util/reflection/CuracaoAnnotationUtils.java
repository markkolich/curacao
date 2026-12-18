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

package curacao.util.reflection;

import com.google.common.collect.ImmutableSet;

import javax.annotation.Nullable;
import java.lang.annotation.Annotation;
import java.util.Set;

public final class CuracaoAnnotationUtils {

    /**
     * Simple names of annotations that say whether a parameter may be null, not where its value comes from.
     * Matched by simple name, so every flavor counts (JSR-305, Jakarta, Spring, Checker Framework, Bean
     * Validation) without depending on any of them.
     */
    private static final Set<String> NULLNESS_ANNOTATIONS =
            ImmutableSet.of("Nullable", "Nonnull", "NonNull", "CheckForNull", "NotNull");

    // Cannot instantiate.
    private CuracaoAnnotationUtils() {
    }

    /**
     * The annotation that tells an argument mapper what to resolve: the first of the given parameter
     * annotations that isn't a nullness annotation such as {@code @Nullable}, or null if there's none. So
     * {@code @Nullable @Query("q") String q} is resolved by its {@code @Query}.
     */
    @Nullable
    public static Annotation getMapperAnnotation(
            final Annotation... list) {
        for (final Annotation annotation : list) {
            if (!isNullnessAnnotation(annotation)) {
                return annotation;
            }
        }

        return null;
    }

    /**
     * Whether the annotation only says whether its target may be null, like {@code @Nullable} or
     * {@code @Nonnull}.
     */
    public static boolean isNullnessAnnotation(
            final Annotation annotation) {
        return NULLNESS_ANNOTATIONS.contains(annotation.annotationType().getSimpleName());
    }

    @Nullable
    public static Annotation getAnnotationSafely(
            final Annotation[] list,
            final int index) {
        return (list.length > 0 && index < list.length) ? list[index] : null;
    }

    public static boolean hasAnnotation(
            final Annotation[] list,
            final Class<? extends Annotation> has) {
        // Quick check; if the annotation array is null or its empty don't even bother walking the for loop below.
        if (list == null || list.length <= 0) {
            return false;
        }

        boolean hasAnnotation = false;
        // Walk each annotation in the list and see if it "compares"; or rather, "is assignable from".
        for (final Annotation annotation : list) {
            if (has.isAssignableFrom(annotation.annotationType())) {
                hasAnnotation = true;
                break;
            }
        }

        return hasAnnotation;
    }

}
