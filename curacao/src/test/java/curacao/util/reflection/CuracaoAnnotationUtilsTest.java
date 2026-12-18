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

import curacao.annotations.parameters.Query;
import org.junit.jupiter.api.Test;

import javax.annotation.CheckForNull;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;

import static curacao.util.reflection.CuracaoAnnotationUtils.getMapperAnnotation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public final class CuracaoAnnotationUtilsTest {

    @Test
    public void skipsNullnessAnnotationsTest() throws Exception {
        assertEquals(Query.class, mapperAnnotationType("nullableFirst"));
        assertEquals(Query.class, mapperAnnotationType("nonnullFirst"));
        assertEquals(Query.class, mapperAnnotationType("checkForNullFirst"));
    }

    @Test
    public void keepsTheFirstOtherAnnotationTest() throws Exception {
        assertEquals(Query.class, mapperAnnotationType("queryOnly"));
        assertEquals(Query.class, mapperAnnotationType("queryFirst"));
    }

    @Test
    public void noneWithoutAnOtherAnnotationTest() throws Exception {
        assertNull(getMapperAnnotation(annotations("nullableOnly")));
        assertNull(getMapperAnnotation(annotations("unannotated")));
    }

    private static Class<? extends Annotation> mapperAnnotationType(
            final String method) throws Exception {
        return getMapperAnnotation(annotations(method)).annotationType();
    }

    private static Annotation[] annotations(
            final String name) throws Exception {
        final Method method = Fixture.class.getMethod(name, String.class);
        return method.getParameterAnnotations()[0];
    }

    /**
     * Only the annotations on its methods' parameters are used.
     */
    public static final class Fixture {

        public void nullableFirst(
                @Nullable @Query("q") final String value) {
            // Only its annotations are used.
        }

        public void nonnullFirst(
                @Nonnull @Query("q") final String value) {
            // Only its annotations are used.
        }

        public void checkForNullFirst(
                @CheckForNull @Query("q") final String value) {
            // Only its annotations are used.
        }

        public void queryOnly(
                @Query("q") final String value) {
            // Only its annotations are used.
        }

        public void queryFirst(
                @Query("q") @Nullable final String value) {
            // Only its annotations are used.
        }

        public void nullableOnly(
                @Nullable final String value) {
            // Only its annotations are used.
        }

        public void unannotated(
                final String value) {
            // Only its annotations are used.
        }

    }

}
