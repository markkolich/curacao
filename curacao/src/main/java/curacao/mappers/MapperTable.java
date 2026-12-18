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

package curacao.mappers;

import com.google.common.collect.*;
import curacao.annotations.Mapper;
import curacao.components.ComponentTable;
import curacao.exceptions.CuracaoException;
import curacao.exceptions.reflection.AbstractConfigurationException;
import curacao.exceptions.reflection.ComponentConfigurationException;
import curacao.mappers.request.AbstractAnnotatedArgumentMapper;
import curacao.mappers.request.AbstractControllerArgumentMapper;
import curacao.mappers.response.AbstractControllerReturnTypeMapper;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.annotation.Annotation;
import java.lang.reflect.*;
import java.util.*;

import static com.google.common.base.Preconditions.checkNotNull;
import static curacao.util.reflection.CuracaoReflectionUtils.getInjectableConstructorForClass;
import static curacao.util.reflection.CuracaoReflectionUtils.getMappersInBootPackage;
import static curacao.util.reflection.CuracaoReflectionUtils.getNoArgConstructorForClass;
import static org.slf4j.LoggerFactory.getLogger;

public final class MapperTable {

    private static final Logger LOG = getLogger(MapperTable.class);

    private static final String MAPPER_ANNOTATION_SN = Mapper.class.getSimpleName();

    /**
     * The argument mapper table's column for mappers chosen by parameter type alone. {@link Annotation} itself is
     * never the type of an annotation, so it can't clash with an {@link AbstractAnnotatedArgumentMapper}'s column.
     */
    private static final Class<Annotation> BY_TYPE_ALONE = Annotation.class;

    /**
     * The argument mappers, by the parameter type each resolves and the annotation it resolves: an
     * {@link AbstractAnnotatedArgumentMapper}'s annotation type, or {@link #BY_TYPE_ALONE} for every other mapper.
     * Each list is in the order its mappers are asked: the application's, in mapper class name order, then
     * Curacao's built-in ones.
     */
    private final Table<Class<?>, Class<? extends Annotation>, List<AbstractControllerArgumentMapper<?>>>
            argMapperTable_;

    /**
     * The application's return type mappers, by the type each renders, in mapper class name order. Once a mapper
     * is found for a type, the association is cached in the mapper cache, for O(1) lookups on later requests.
     */
    private final Map<Class<?>, AbstractControllerReturnTypeMapper<?>> appReturnTypeMappers_;
    private final Map<Class<?>, AbstractControllerReturnTypeMapper<?>> returnTypeMapperCache_;

    /**
     * The context's core component mapping table.
     */
    private final ComponentTable componentTable_;

    public MapperTable(
            @Nonnull final ComponentTable componentTable) {
        // Scan the boot package and find all "mapper classes" that are
        // annotated with our mapper annotation. We do this reflection scan
        // of the boot package once at the front door for performance reasons.
        this(componentTable, getMappersInBootPackage());
    }

    /**
     * Builds a table from the given mapper classes, without scanning; for tests.
     */
    /* package */ MapperTable(
            final ComponentTable componentTable,
            final Set<Class<?>> mappers) {
        componentTable_ = checkNotNull(componentTable, "Component table cannot be null.");
        argMapperTable_ = buildArgumentMapperTable(buildArgumentMappers(mappers));
        // Build the return type mapper table and its cache.
        appReturnTypeMappers_ = buildReturnTypeMapperTable(mappers);
        returnTypeMapperCache_ = Maps.newConcurrentMap();
        LOG.info("Application argument mapper table: {}", argMapperTable_);
        LOG.info("Application return type mapper table: {}", appReturnTypeMappers_);
    }

    /**
     * The application's annotated argument mappers for a parameter of the given type that carries the given
     * annotation, in mapper class name order; empty if there are none. A parameter with such mappers is resolved
     * only by them (see {@link AbstractAnnotatedArgumentMapper}).
     */
    @Nonnull
    public List<AbstractControllerArgumentMapper<?>> getArgumentMappersForAnnotation(
            @Nonnull final Class<?> clazz,
            @Nonnull final Class<? extends Annotation> annotationType) {
        return getArgumentMappers(clazz, annotationType);
    }

    /**
     * Examines the internal argument mapper cache and mapper table
     * to find a suitable set of mappers that are capable of extracting the
     * arg type represented by the given class. Note that this method never
     * returns null. Even if no mappers exists for the given class type,
     * an empty collection is returned.
     */
    @Nonnull
    public List<AbstractControllerArgumentMapper<?>> getArgumentMappersForClass(
            final Class<?> clazz) {
        return getArgumentMappers(clazz, BY_TYPE_ALONE);
    }

    @Nonnull
    private List<AbstractControllerArgumentMapper<?>> getArgumentMappers(
            final Class<?> clazz,
            final Class<? extends Annotation> column) {
        checkNotNull(clazz, "Class instance type cannot be null.");

        final List<AbstractControllerArgumentMapper<?>> mappers = argMapperTable_.get(clazz, column);

        return (mappers == null) ? ImmutableList.of() : mappers;
    }

    /**
     * Finds the mapper that renders an object of the given class. The application's mappers come first: if any of
     * them renders a type the class is assignable to, the one for the most specific such type wins, so a mapper
     * for {@code ResourceNotFoundException} beats one for {@code Exception}. Otherwise the most specific of
     * Curacao's built-in mappers renders it. Note that this method never returns null in practice: the built-in
     * mapper for {@link Object} renders anything else, with {@link Object#toString()}.
     */
    @Nullable
    public AbstractControllerReturnTypeMapper<?> getReturnTypeMapperForClass(
            @Nonnull final Class<?> clazz) {
        checkNotNull(clazz, "Class instance type cannot be null.");

        final AbstractControllerReturnTypeMapper<?> cached = returnTypeMapperCache_.get(clazz);
        if (cached != null) {
            return cached;
        }

        final AbstractControllerReturnTypeMapper<?> app = mostSpecific(appReturnTypeMappers_, clazz);
        final AbstractControllerReturnTypeMapper<?> handler = (app != null)
                ? app : mostSpecific(DefaultMappers.RETURN_TYPE_MAPPERS, clazz);
        if (handler != null) {
            returnTypeMapperCache_.put(clazz, handler);
        }

        return handler;
    }

    /**
     * Whether one of the application's own mappers renders an object of the given class (one for the class, or for
     * a type it's assignable to), rather than only a built-in one.
     */
    public boolean hasApplicationReturnTypeMapperFor(
            @Nonnull final Class<?> clazz) {
        checkNotNull(clazz, "Class instance type cannot be null.");

        return mostSpecific(appReturnTypeMappers_, clazz) != null;
    }

    /**
     * The mapper for the most specific of the mapped types the class is assignable to: one that isn't a supertype
     * of another such type. When neither of two types is more specific (an interface and a class, say), the one
     * first in the map's order wins, so the choice is the same on every run.
     */
    @Nullable
    private static AbstractControllerReturnTypeMapper<?> mostSpecific(
            final Map<Class<?>, AbstractControllerReturnTypeMapper<?>> mappers,
            final Class<?> clazz) {
        Class<?> best = null;
        for (final Class<?> type : mappers.keySet()) {
            if (type.isAssignableFrom(clazz) && (best == null || best.isAssignableFrom(type))) {
                best = type;
            }
        }

        return (best == null) ? null : mappers.get(best);
    }

    /**
     * The argument mapper table: the application's mappers, then Curacao's built-in ones, each filed under its
     * parameter type and its annotation type ({@link #BY_TYPE_ALONE} if it isn't an annotated mapper). Insertion
     * order matters: the mappers in a cell are asked in order, and the first to resolve the argument wins. The
     * application's are in mapper class name order, so that order is the same on every run.
     */
    private static ImmutableTable<Class<?>, Class<? extends Annotation>, List<AbstractControllerArgumentMapper<?>>>
            buildArgumentMapperTable(
            final List<Pair<Class<?>, AbstractControllerArgumentMapper<?>>> appMappers) {
        final Table<Class<?>, Class<? extends Annotation>, ImmutableList.Builder<AbstractControllerArgumentMapper<?>>>
                builders = HashBasedTable.create();
        final Iterable<Map.Entry<Class<?>, AbstractControllerArgumentMapper<?>>> allMappers =
                Iterables.concat(appMappers, DefaultMappers.ARGUMENT_MAPPERS.entries());
        for (final Map.Entry<Class<?>, AbstractControllerArgumentMapper<?>> entry : allMappers) {
            final AbstractControllerArgumentMapper<?> mapper = entry.getValue();
            final Class<? extends Annotation> column = (mapper instanceof AbstractAnnotatedArgumentMapper)
                    ? ((AbstractAnnotatedArgumentMapper<?, ?>) mapper).getAnnotationType()
                    : BY_TYPE_ALONE;
            builders.row(entry.getKey()).computeIfAbsent(column, key -> ImmutableList.builder()).add(mapper);
        }

        return ImmutableTable.copyOf(Tables.transformValues(builders, ImmutableList.Builder::build));
    }

    /**
     * Creates the application's argument mappers, in mapper class name order, each with the parameter type it
     * resolves.
     */
    @SuppressWarnings("unchecked")
    private <T extends AbstractControllerArgumentMapper<?>> List<Pair<Class<?>, AbstractControllerArgumentMapper<?>>>
            buildArgumentMappers(
            final Set<Class<?>> mapperSet) {
        final List<Pair<Class<?>, AbstractControllerArgumentMapper<?>>> mappers = Lists.newArrayList();
        // Filter the incoming mapper set to only argument mappers.
        final List<Class<T>> filtered = Lists.newArrayList();
        for (final Class<?> mapper : mapperSet) {
            if (AbstractControllerArgumentMapper.class.isAssignableFrom(mapper)) {
                filtered.add((Class<T>) mapper);
            }
        }

        filtered.sort(Comparator.comparing(Class::getName));
        LOG.debug("Found {} argument mappers annotated with @{}", filtered.size(), MAPPER_ANNOTATION_SN);
        // For each discovered mapper class...
        for (final Class<T> mapper : filtered) {
            LOG.debug("Found @{}: argument mapper {}", MAPPER_ANNOTATION_SN, mapper.getCanonicalName());
            try {
                AbstractControllerArgumentMapper<?> instance = null;
                // The mapper class is only "injectable" if it is annotated with the correct mapper
                // annotation at the class level.
                final boolean isInjectable = (null != mapper.getAnnotation(Mapper.class));
                // Locate a single constructor worthy of injecting with components, if any. May be null.
                final Constructor<?> injectableCtor =
                        (isInjectable) ? getInjectableConstructorForClass(mapper) : null;
                if (injectableCtor == null) {
                    // No @Injectable constructor: the public no-argument one, or a startup failure.
                    instance = (AbstractControllerArgumentMapper<?>) getNoArgConstructorForClass(mapper).newInstance();
                } else {
                    instance = (AbstractControllerArgumentMapper<?>) injectableCtor.newInstance(
                            componentTable_.resolveArguments(injectableCtor, mapper));
                }

                final List<Class<?>> genericsClasses =
                        getTypeArguments(AbstractControllerArgumentMapper.class, mapper);
                if (!genericsClasses.isEmpty()) {
                    final Class<?> mapperGenericType = Iterables.getFirst(genericsClasses, null);
                    if (mapperGenericType == null) {
                        throw new CuracaoException("Could not resolve mapper generic type arguments on controller "
                                + "argument mapper: " + mapper.getCanonicalName());
                    }

                    // The parameterized generic type hanging off the mapper is the parameter type it resolves.
                    mappers.add(Pair.of(mapperGenericType, instance));
                } else {
                    throw new CuracaoException("Failed to identify the generic type arguments on controller "
                            + "argument mapper: " + mapper.getCanonicalName());
                }
            } catch (final Exception e) {
                // A configuration error, not a failure we can work around: rather than silently drop
                // the mapper, fail startup so the misconfiguration can't go unnoticed.
                AbstractConfigurationException.rethrowIfPresent(e);
                LOG.error("Failed to instantiate mapper instance: {}", mapper.getCanonicalName(), e);
            }
        }

        return mappers;
    }

    @SuppressWarnings("unchecked")
    private <T extends AbstractControllerReturnTypeMapper<?>> Map<Class<?>,
            AbstractControllerReturnTypeMapper<?>> buildReturnTypeMapperTable(
            final Set<Class<?>> mapperSet) {
        // A LinkedHashMap, in mapper class name order, so that the table is the same on every run.
        final Map<Class<?>, AbstractControllerReturnTypeMapper<?>> mappers = Maps.newLinkedHashMap();
        // Filter the incoming mapper set to only return type mappers.
        final List<Class<T>> filtered = Lists.newArrayList();
        for (final Class<?> mapper : mapperSet) {
            if (AbstractControllerReturnTypeMapper.class.isAssignableFrom(mapper)) {
                filtered.add((Class<T>) mapper);
            }
        }

        filtered.sort(Comparator.comparing(Class::getName));

        LOG.debug("Found {} return type mappers annotated with @{}", filtered.size(), MAPPER_ANNOTATION_SN);
        // For each discovered mapper class...
        for (final Class<T> mapper : filtered) {
            LOG.debug("Found @{}: return type mapper {}", MAPPER_ANNOTATION_SN, mapper.getCanonicalName());
            try {
                AbstractControllerReturnTypeMapper<?> instance = null;
                // The mapper class is only "injectable" if it is annotated with the correct mapper
                // annotation at the class level.
                final boolean isInjectable = (null != mapper.getAnnotation(Mapper.class));
                // Locate a single constructor worthy of injecting with components, if any. May be null.
                final Constructor<?> injectableCtor =
                        (isInjectable) ? getInjectableConstructorForClass(mapper) : null;
                if (injectableCtor == null) {
                    // No @Injectable constructor: the public no-argument one, or a startup failure.
                    instance = (AbstractControllerReturnTypeMapper<?>)
                            getNoArgConstructorForClass(mapper).newInstance();
                } else {
                    instance = (AbstractControllerReturnTypeMapper<?>) injectableCtor.newInstance(
                            componentTable_.resolveArguments(injectableCtor, mapper));
                }

                final List<Class<?>> genericsClasses =
                        getTypeArguments(AbstractControllerReturnTypeMapper.class, mapper);
                if (!genericsClasses.isEmpty()) {
                    final Class<?> mapperGenericType = Iterables.getFirst(genericsClasses, null);
                    if (mapperGenericType == null) {
                        throw new CuracaoException("Could not resolve mapper generic type arguments on return "
                                + "type mapper: " + mapper.getCanonicalName());
                    }

                    final AbstractControllerReturnTypeMapper<?> existing = mappers.get(mapperGenericType);
                    if (existing != null) {
                        throw new ComponentConfigurationException("Return type mappers "
                                + existing.getClass().getName() + " and " + mapper.getName() + " both render "
                                + mapperGenericType.getName() + "; keep one.");
                    }

                    // Note the key in the map is the parameterized generic type hanging off the mapper.
                    mappers.put(mapperGenericType, instance);
                } else {
                    throw new CuracaoException("Failed to identify the generic type arguments on return "
                            + "type mapper: " + mapper.getCanonicalName());
                }
            } catch (final Exception e) {
                // A configuration error, not a failure we can work around: rather than silently drop
                // the mapper, fail startup so the misconfiguration can't go unnoticed.
                AbstractConfigurationException.rethrowIfPresent(e);
                LOG.error("Failed to instantiate mapper instance: {}", mapper.getCanonicalName(), e);
            }
        }

        // https://github.com/markkolich/curacao/issues/9
        // Curacao's built-in mappers are kept apart, and consulted only when none of these renders a type, so an
        // application's mapper always wins over a built-in one.
        return ImmutableMap.copyOf(mappers);
    }

    /**
     * Get the actual type arguments a child class has used to extend a generic
     * base class.
     *
     * @param baseClass  the base class
     * @param childClass the child class
     * @return a list of the raw classes for the actual type arguments.
     */
    private static <T> List<Class<?>> getTypeArguments(
            final Class<T> baseClass,
            final Class<? extends T> childClass) {
        final Map<Type, Type> resolvedTypes = Maps.newHashMap();

        Type type = childClass;
        // Start walking up the inheritance hierarchy until we hit baseClass
        while (!baseClass.equals(getClass(type))) {
            if (type instanceof Class) {
                // There is no useful information for us in raw types, so just keep going.
                type = ((Class<?>) type).getGenericSuperclass();
            } else {
                final ParameterizedType parameterizedType = (ParameterizedType) type;
                final Class<?> rawType = (Class<?>) parameterizedType.getRawType();

                final Type[] actualTypeArguments = parameterizedType.getActualTypeArguments();
                final TypeVariable<?>[] typeParameters = rawType.getTypeParameters();
                for (int i = 0, l = actualTypeArguments.length; i < l; i++) {
                    resolvedTypes.put(typeParameters[i], actualTypeArguments[i]);
                }

                if (!rawType.equals(baseClass)) {
                    type = rawType.getGenericSuperclass();
                }
            }
        }

        // Finally, for each actual type argument provided to baseClass, determine (if possible)
        // the raw class for that type argument.
        final Type[] actualTypeArguments;
        if (type instanceof Class) {
            actualTypeArguments = ((Class<?>) type).getTypeParameters();
        } else {
            actualTypeArguments = ((ParameterizedType) type).getActualTypeArguments();
        }

        final List<Class<?>> typeArgumentsAsClasses = Lists.newArrayList();
        // resolve types by chasing down type variables.
        for (final Type argumentType : actualTypeArguments) {
            Type baseType = argumentType;
            while (resolvedTypes.containsKey(baseType)) {
                baseType = resolvedTypes.get(baseType);
            }

            typeArgumentsAsClasses.add(getClass(baseType));
        }

        return typeArgumentsAsClasses;
    }

    /**
     * Get the underlying class for a type, or <code>null</code> if the type is a variable
     * type.
     *
     * @param type the type
     * @return the underlying class
     */
    private static Class<?> getClass(final Type type) {
        if (type instanceof Class) {
            return (Class<?>) type;
        } else if (type instanceof ParameterizedType) {
            return getClass(((ParameterizedType) type).getRawType());
        } else if (type instanceof GenericArrayType) {
            final Type componentType = ((GenericArrayType) type).getGenericComponentType();
            final Class<?> componentClass = getClass(componentType);
            if (componentClass != null) {
                return Array.newInstance(componentClass, 0).getClass();
            }
        }

        return null;
    }

}
