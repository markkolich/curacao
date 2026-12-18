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

package curacao.components;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Lists;
import curacao.annotations.Component;
import curacao.annotations.Injectable;
import curacao.core.servlet.ServletContext;
import curacao.exceptions.CuracaoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class ComponentLifecycleTest {

    private static final List<String> EVENTS = Lists.newCopyOnWriteArrayList();

    private final ServletContext context_;

    public ComponentLifecycleTest() {
        context_ = Mockito.mock(ServletContext.class);
    }

    @BeforeEach
    public void clearEvents() {
        EVENTS.clear();
    }

    @Test
    public void initializesAndDestroysEachComponentOnceInDependencyOrderTest() {
        final ComponentTable table = table(Car.class, Engine.class);

        table.initializeAll();
        table.initializeAll();
        table.destroyAll();
        table.destroyAll();

        // Engine is a dependency of Car: initialized first, destroyed last, and each exactly once, even though
        // Engine is also reachable through its Part interface.
        assertEquals(ImmutableList.of("init Engine", "init Car", "destroy Car", "destroy Engine"), EVENTS);
    }

    @Test
    public void failedInitializeDestroysTheComponentsAlreadyInitializedTest() {
        final ComponentTable table = table(Engine.class, FailsToInitialize.class);
        EVENTS.clear();

        final CuracaoException e = assertThrows(CuracaoException.class, table::initializeAll);
        assertTrue(e.getMessage().contains(FailsToInitialize.class.getCanonicalName()), e.getMessage());
        assertInstanceOf(IllegalStateException.class, e.getCause());

        // Engine was initialized, so it's destroyed; the component that failed never finished initializing, so
        // it isn't. A destroyAll() after the failure has nothing left to do.
        table.destroyAll();
        assertEquals(ImmutableList.of("init Engine", "destroy Engine"), EVENTS);
    }

    @Test
    public void destroyAllCarriesOnPastAFailureTest() {
        final ComponentTable table = table(Engine.class, FailsToDestroy.class).initializeAll();
        EVENTS.clear();

        final CuracaoException e = assertThrows(CuracaoException.class, table::destroyAll);
        assertTrue(e.getMessage().contains(FailsToDestroy.class.getCanonicalName()), e.getMessage());
        assertInstanceOf(IllegalStateException.class, e.getCause());

        // FailsToDestroy depends on Engine, so it's destroyed first; its failure doesn't stop Engine's destroy.
        assertEquals(ImmutableList.of("destroy Engine"), EVENTS);
    }

    private ComponentTable table(
            final Class<?>... components) {
        final Set<Class<?>> scanned = ImmutableSet.copyOf(components);

        return new ComponentTable(context_, scanned);
    }

    // Fixtures.

    public interface Part {
    }

    @Component
    public static final class Engine implements Part, CuracaoComponent {

        @Override
        public void initialize() {
            EVENTS.add("init Engine");
        }

        @Override
        public void destroy() {
            EVENTS.add("destroy Engine");
        }
    }

    @Component
    public static final class Car implements CuracaoComponent {

        @Injectable
        public Car(
                final Part engine) {
            EVENTS.add("created with " + engine.getClass().getSimpleName());
            EVENTS.clear();
        }

        @Override
        public void initialize() {
            EVENTS.add("init Car");
        }

        @Override
        public void destroy() {
            EVENTS.add("destroy Car");
        }
    }

    @Component
    public static final class FailsToInitialize implements CuracaoComponent {

        @Injectable
        public FailsToInitialize(
                final Part engine) {
            EVENTS.add("created with " + engine.getClass().getSimpleName());
        }

        @Override
        public void initialize() {
            throw new IllegalStateException("Can't start.");
        }

        @Override
        public void destroy() {
            EVENTS.add("destroy FailsToInitialize");
        }
    }

    @Component
    public static final class FailsToDestroy implements CuracaoComponent {

        @Injectable
        public FailsToDestroy(
                final Part engine) {
            EVENTS.add("created with " + engine.getClass().getSimpleName());
        }

        @Override
        public void initialize() {
            EVENTS.add("init FailsToDestroy");
        }

        @Override
        public void destroy() {
            throw new IllegalStateException("Can't stop.");
        }
    }

}
