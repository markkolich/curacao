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

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSetMultimap;
import com.google.common.collect.Multimap;
import curacao.CuracaoConfig;
import curacao.annotations.Component;
import curacao.annotations.Controller;
import curacao.annotations.Injectable;
import curacao.annotations.Mapper;
import curacao.annotations.Route;
import curacao.exceptions.reflection.ComponentConfigurationException;
import curacao.exceptions.reflection.MultipleInjectableConstructorsException;
import io.github.classgraph.ClassGraph;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;
import org.slf4j.Logger;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * Finds the components, controllers, mappers and routes in the boot package and its subpackages, once per JVM, with
 * ClassGraph. Nothing outside the boot package is scanned, not even the rest of the classpath roots (directories or
 * JARs) that hold it: in a fat JAR, that's every library.
 */
public final class CuracaoReflectionUtils {

    private static final Logger LOG = getLogger(CuracaoReflectionUtils.class);

    private final Set<Class<?>> componentTypes_;
    private final Set<Class<?>> controllerTypes_;
    private final Set<Class<?>> mapperTypes_;

    private final Multimap<Class<?>, Method> routeMethods_;

    /**
     * The scan, done on first use. Not a static holder: a scan that fails (a class that can't be loaded, say) isn't
     * cached, so every caller, a second context or a restart included, gets the real failure rather than a
     * "Could not initialize class".
     */
    private static final Supplier<CuracaoReflectionUtils> INSTANCE =
            Suppliers.memoize(() -> new CuracaoReflectionUtils(new ClassGraph(), CuracaoConfig.getBootPackage()));

    /**
     * Scans the boot package with the given ClassGraph, so a test can point it at its own class loader.
     *
     * @throws ComponentConfigurationException if a class found in the boot package can't be loaded, e.g. because
     *     a library it extends or references isn't on the classpath
     */
    /* package */ CuracaoReflectionUtils(
            final ClassGraph classGraph,
            final String bootPackage) {
        // Package-private classes and methods count: the visibility filters are off.
        try (ScanResult scan = classGraph
                .enableClassInfo()
                .enableMethodInfo()
                .enableAnnotationInfo()
                .ignoreClassVisibility()
                .ignoreMethodVisibility()
                .acceptPackages(bootPackage)
                .scan()) {
            componentTypes_ = getTypesAnnotatedWith(scan, Component.class);
            controllerTypes_ = getTypesAnnotatedWith(scan, Controller.class);
            mapperTypes_ = getTypesAnnotatedWith(scan, Mapper.class);
            routeMethods_ = getMethodsAnnotatedWith(scan, Route.class);
        }

        LOG.debug("Scanned boot package {}: {} components, {} controllers, {} mappers, {} routes", bootPackage,
                componentTypes_.size(), controllerTypes_.size(), mapperTypes_.size(), routeMethods_.size());
    }

    /**
     * The types annotated with the annotation, and every subclass of those (or class implementing them, for an
     * interface), annotated or not: a subclass of a {@code @Controller} is a controller too.
     */
    private static Set<Class<?>> getTypesAnnotatedWith(
            final ScanResult scan,
            final Class<? extends Annotation> annotation) {
        final ImmutableSet.Builder<Class<?>> types = ImmutableSet.builder();
        for (final ClassInfo annotated : scan.getClassesWithAnnotation(annotation.getName())) {
            types.add(load(annotated));
            (annotated.isInterface()
                    ? annotated.getClassesImplementing().union(annotated.getSubinterfaces())
                    : annotated.getSubclasses()).forEach(subtype -> types.add(load(subtype)));
        }

        return types.build();
    }

    /**
     * The methods annotated with the annotation, by the class that declares them. A bridge method the compiler
     * generated for an annotated override (of a generic method, or with a covariant return type) carries a copy of
     * its annotations, but it's the same method, so it's left out ({@link #isCopyOfAnnotatedMethod}).
     */
    private static Multimap<Class<?>, Method> getMethodsAnnotatedWith(
            final ScanResult scan,
            final Class<? extends Annotation> annotation) {
        return scan.getClassesWithMethodAnnotation(annotation.getName()).stream()
                .flatMap(info -> Arrays.stream(getDeclaredMethods(info)))
                .filter(method -> method.isAnnotationPresent(annotation))
                .filter(method -> !isCopyOfAnnotatedMethod(method, annotation))
                .collect(ImmutableSetMultimap.toImmutableSetMultimap(Method::getDeclaringClass, method -> method));
    }

    /**
     * Whether the method is a bridge that the class declares beside the annotated method it stands for: one that
     * isn't a bridge, with the same name, whose parameter and return types are assignable to the bridge's (the
     * bridge has their erasures, or a covariant override's wider return type). The other kind of bridge stays: the
     * one javac gives a public class for a public method it inherits from a package-private class. It's the only
     * copy of that method that can be invoked from outside the package, and an overload the class declares beside
     * it doesn't stand for it.
     */
    private static boolean isCopyOfAnnotatedMethod(
            final Method method,
            final Class<? extends Annotation> annotation) {
        return method.isBridge() && Arrays.stream(method.getDeclaringClass().getDeclaredMethods())
                .anyMatch(other -> standsFor(method, other, annotation));
    }

    /**
     * Whether the bridge stands for the other method: an annotated method, not itself a bridge, of the same name
     * whose parameter and return types are assignable to the bridge's.
     */
    private static boolean standsFor(
            final Method bridge,
            final Method other,
            final Class<? extends Annotation> annotation) {
        if (other.isBridge() || !other.getName().equals(bridge.getName()) || !other.isAnnotationPresent(annotation)) {
            return false;
        }

        return bridge.getReturnType().isAssignableFrom(other.getReturnType())
                && hasParametersAssignableTo(other, bridge);
    }

    private static boolean hasParametersAssignableTo(
            final Method method,
            final Method target) {
        final Class<?>[] from = method.getParameterTypes();
        final Class<?>[] to = target.getParameterTypes();
        if (from.length != to.length) {
            return false;
        }

        for (int i = 0; i < from.length; i++) {
            if (!to[i].isAssignableFrom(from[i])) {
                return false;
            }
        }

        return true;
    }

    /**
     * Loads a class found scanning the boot package, without initializing it.
     */
    private static Class<?> load(
            final ClassInfo info) {
        try {
            return info.loadClass();
        } catch (final RuntimeException | LinkageError e) {
            throw unloadable(info, e);
        }
    }

    /**
     * A class's declared methods, which loads the types in their signatures.
     */
    private static Method[] getDeclaredMethods(
            final ClassInfo info) {
        final Class<?> clazz = load(info);
        try {
            return clazz.getDeclaredMethods();
        } catch (final RuntimeException | LinkageError e) {
            throw unloadable(info, e);
        }
    }

    private static ComponentConfigurationException unloadable(
            final ClassInfo info,
            final Throwable failure) {
        // ClassGraph wraps the loading error (e.g. a NoClassDefFoundError naming the missing type) in its own.
        final Throwable cause = (failure.getCause() == null) ? failure : failure.getCause();
        // The class may be outside the boot package: a superclass of one in it, say.
        final String hint = (cause instanceof NoClassDefFoundError || cause instanceof ClassNotFoundException)
                ? " Is a library it extends or references missing from the classpath?"
                : "";
        return new ComponentConfigurationException(info.getName() + " was found scanning the boot package but "
                + "can't be loaded: " + cause + "." + hint,
                (failure instanceof Exception) ? (Exception) failure : new IllegalStateException(failure));
    }

    public static CuracaoReflectionUtils getInstance() {
        return INSTANCE.get();
    }

    // Static helpers

    public static Set<Class<?>> getComponentsInBootPackage() {
        return getInstance().componentTypes_;
    }

    public static Set<Class<?>> getControllersInBootPackage() {
        return getInstance().controllerTypes_;
    }

    public static Set<Class<?>> getMappersInBootPackage() {
        return getInstance().mapperTypes_;
    }

    public static Multimap<Class<?>, Method> getRoutes() {
        return getInstance().getRouteMethods();
    }

    /**
     * This scan's {@link Route} methods, by the class that declares them.
     */
    /* package */ Multimap<Class<?>, Method> getRouteMethods() {
        return routeMethods_;
    }

    /**
     * Returns the constructor of the given class annotated with {@link Injectable}, or null if it has none.
     * <p>
     * As in JSR-330, at most one constructor per class may be annotated with {@link Injectable}. A class
     * with more than one is a configuration error: rather than guess which constructor was intended, this
     * method throws a {@link MultipleInjectableConstructorsException} naming the class and its annotated
     * constructors.
     */
    @Nullable
    public static Constructor<?> getInjectableConstructorForClass(
            final Class<?> clazz) throws Exception {
        // Find the one we're looking for on the exact class in question.
        final List<Constructor<?>> matchingCtors = Arrays.stream(clazz.getDeclaredConstructors())
                .filter(c -> c.isAnnotationPresent(Injectable.class))
                .collect(ImmutableList.toImmutableList());
        Constructor<?> result = null;
        if (matchingCtors.size() > 1) {
            // The user has (perhaps mistakenly) annotated multiple constructors with the @Injectable
            // annotation. There's no way to know which one they meant, so fail instead of guessing.
            throw new MultipleInjectableConstructorsException(String.format("Found %d constructors in class "
                    + "'%s' annotated with the @%s annotation, but at most one is allowed: %s",
                    matchingCtors.size(), clazz.getCanonicalName(), Injectable.class.getSimpleName(),
                    matchingCtors));
        } else if (matchingCtors.size() == 1) {
            // The controller has exactly one injectable annotated constructor.
            result = matchingCtors.iterator().next();
        }

        return result;
    }

    /**
     * The public no-argument constructor of a class that has no {@link Injectable} constructor. Curacao has
     * nothing to pass to any other constructor: a constructor whose parameters should be injected needs
     * {@link Injectable}, rather than being called with nulls.
     *
     * @throws ComponentConfigurationException if the class has no public no-argument constructor
     */
    @Nonnull
    public static Constructor<?> getNoArgConstructorForClass(
            final Class<?> clazz) {
        try {
            return clazz.getConstructor();
        } catch (final NoSuchMethodException e) {
            throw new ComponentConfigurationException(clazz.getName() + " has no @" + Injectable.class.getSimpleName()
                    + " constructor and no public no-argument constructor; annotate the constructor whose "
                    + "arguments Curacao should inject with @" + Injectable.class.getSimpleName() + ".");
        }
    }

}
