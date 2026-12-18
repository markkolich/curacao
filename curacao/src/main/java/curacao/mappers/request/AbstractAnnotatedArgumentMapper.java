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

package curacao.mappers.request;

import com.google.common.reflect.TypeToken;
import curacao.context.CuracaoContext;
import curacao.exceptions.reflection.ComponentConfigurationException;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.annotation.Annotation;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * An argument mapper for parameters of type {@code T} that carry the annotation {@code A}, wherever it sits
 * among the parameter's annotations. For example, a mapper for the signed-in user:
 *
 * <pre>{@code
 * @Mapper
 * public final class AdminArgumentMapper extends AbstractAnnotatedArgumentMapper<Admin, User> {
 *     @Override
 *     public User resolveWithAnnotation(
 *             @Nonnull final Admin annotation,
 *             @Nonnull final CuracaoContext context) {
 *         return context.getProperty(ADMIN_PROPERTY);
 *     }
 * }
 * }</pre>
 *
 * <p>It's asked only for {@code @Admin User admin}: never for a {@code User} parameter without {@code @Admin}.
 * And a parameter that carries {@code @Admin} is resolved only by the mappers for {@code @Admin} and its type:
 * if they all return null, the parameter is null, rather than falling back to a mapper for {@code User} alone.
 * Like every argument mapper, it's keyed by the parameter's exact type. Several mappers for one annotation and
 * type are asked in mapper class name order; the first to return non-null wins.</p>
 *
 * <p>{@code A} must be kept at runtime ({@code @Retention(RetentionPolicy.RUNTIME)}), or startup fails: Curacao
 * could never see it on a parameter.</p>
 *
 * @param <A> the annotation a parameter carries for this mapper to resolve it
 * @param <T> the type of the parameter
 */
public abstract class AbstractAnnotatedArgumentMapper<A extends Annotation, T>
        extends AbstractControllerArgumentMapper<T> {

    private final Class<A> annotationType_;

    @SuppressWarnings("unchecked")
    protected AbstractAnnotatedArgumentMapper() {
        // The annotation type argument, as the concrete mapper class declares it.
        final Class<?> type = TypeToken.of(getClass())
                .resolveType(AbstractAnnotatedArgumentMapper.class.getTypeParameters()[0])
                .getRawType();
        if (Annotation.class.equals(type)) {
            throw new ComponentConfigurationException("Argument mapper " + getClass().getName() + " must "
                    + "declare the annotation it resolves, e.g. extends AbstractAnnotatedArgumentMapper<MyAnnotation, "
                    + "MyType>.");
        }

        final Retention retention = type.getAnnotation(Retention.class);
        if (retention == null || retention.value() != RetentionPolicy.RUNTIME) {
            throw new ComponentConfigurationException("Argument mapper " + getClass().getName() + " resolves @"
                    + type.getName() + ", which isn't kept at runtime, so no parameter would ever be seen with "
                    + "it; annotate it with @Retention(RetentionPolicy.RUNTIME).");
        }

        annotationType_ = (Class<A>) type;
    }

    /**
     * The annotation a parameter carries for this mapper to resolve it.
     */
    @Nonnull
    public final Class<A> getAnnotationType() {
        return annotationType_;
    }

    @Nullable
    @Override
    public final T resolve(
            @Nullable final Annotation annotation,
            @Nonnull final CuracaoContext context) throws Exception {
        // Curacao only ever passes this mapper's own annotation; anything else isn't for it.
        return annotationType_.isInstance(annotation)
                ? resolveWithAnnotation(annotationType_.cast(annotation), context) : null;
    }

    /**
     * Resolves a parameter that carries this mapper's annotation.
     *
     * @param annotation the parameter's annotation, of this mapper's annotation type
     * @param context the request context
     * @return the argument, or null if it can't be resolved from the request
     * @throws Exception in the event of an error, which is rendered like one thrown by the controller
     */
    @Nullable
    public abstract T resolveWithAnnotation(
            @Nonnull final A annotation,
            @Nonnull final CuracaoContext context) throws Exception;

}
