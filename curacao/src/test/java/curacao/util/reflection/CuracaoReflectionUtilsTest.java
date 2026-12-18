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

import com.google.common.collect.ImmutableList;
import curacao.exceptions.reflection.ComponentConfigurationException;
import curacao.util.reflection.fixtures.bridge.BridgedController;
import curacao.util.reflection.fixtures.unloadable.Broken;
import curacao.util.reflection.fixtures.visibility.VisibleController;
import io.github.classgraph.ClassGraph;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Scans fixture packages directly, without the boot package from the configuration.
 */
public final class CuracaoReflectionUtilsTest {

    private static final String FIXTURES = "curacao.util.reflection.fixtures.";

    @TempDir
    /* package */ Path classes_;

    @Test
    public void leavesOutTheBridgeMethodOfAnAnnotatedOverrideTest() {
        final CuracaoReflectionUtils scan = new CuracaoReflectionUtils(new ClassGraph(), FIXTURES + "bridge");

        // javac copies @Route onto the bridge method handle(Object); only handle(String) is a route.
        final Collection<Method> routes = scan.getRouteMethods().get(BridgedController.class);
        assertEquals(1, routes.size(), routes.toString());
        final Method route = routes.iterator().next();
        assertEquals(ImmutableList.of(String.class), ImmutableList.copyOf(route.getParameterTypes()));
        assertFalse(route.isBridge());
    }

    @Test
    public void keepsTheBridgeMethodOfARouteInheritedFromAPackagePrivateClassTest() {
        final CuracaoReflectionUtils scan = new CuracaoReflectionUtils(new ClassGraph(), FIXTURES + "visibility");

        // javac gives VisibleController a public bridge for each route it inherits, the copies that can be invoked
        // from outside the package. Its own overloaded(Integer) doesn't stand for the bridge overloaded(String).
        final List<String> routes = scan.getRouteMethods().get(VisibleController.class).stream()
                .map(CuracaoReflectionUtilsTest::describe)
                .sorted()
                .collect(ImmutableList.toImmutableList());
        assertEquals(ImmutableList.of("inherited[] bridge", "overloaded[class java.lang.Integer]",
                "overloaded[class java.lang.String] bridge"), routes);
    }

    @Test
    public void failsOnAClassThatCantBeLoadedTest() throws Exception {
        // Only Broken, not its superclass AbstractMissing, is where the class loader looks.
        final String path = Broken.class.getName().replace('.', '/') + ".class";
        final Path copy = classes_.resolve(path);
        Files.createDirectories(copy.getParent());
        try (InputStream bytes = Broken.class.getClassLoader().getResourceAsStream(path)) {
            Files.copy(bytes, copy);
        }

        try (URLClassLoader loader = new URLClassLoader(new URL[] {classes_.toUri().toURL()},
                ClassLoader.getPlatformClassLoader())) {
            final ClassGraph classGraph = new ClassGraph().overrideClassLoaders(loader).ignoreParentClassLoaders();
            final ComponentConfigurationException e = assertThrows(ComponentConfigurationException.class,
                    () -> new CuracaoReflectionUtils(classGraph, FIXTURES + "unloadable"));

            assertTrue(e.getMessage().startsWith(Broken.class.getName()
                    + " was found scanning the boot package but can't be loaded: "), e.getMessage());
            // Names the type that's missing, and suggests why.
            assertTrue(e.getMessage().contains("AbstractMissing"), e.getMessage());
            assertTrue(e.getMessage().endsWith("missing from the classpath?"), e.getMessage());
        }
    }

    private static String describe(
            final Method method) {
        final String bridge = method.isBridge() ? " bridge" : "";
        return method.getName() + ImmutableList.copyOf(method.getParameterTypes()) + bridge;
    }

}
