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

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Lists;
import curacao.annotations.Component;
import curacao.annotations.Injectable;
import curacao.core.servlet.ServletContext;
import curacao.exceptions.reflection.ArgumentRequiredException;
import curacao.exceptions.reflection.ComponentConfigurationException;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class ComponentReplacementTest {

    private static final List<String> EVENTS = Lists.newCopyOnWriteArrayList();

    private final ServletContext context_;

    public ComponentReplacementTest() {
        context_ = Mockito.mock(ServletContext.class);
    }

    @Test
    public void replacedComponentsAreNeverCreatedTest() {
        final ComponentTable table = table(Exploding.class, ReplacesExploding.class, ShapeConsumer.class);

        assertInstanceOf(ReplacesExploding.class, ((ShapeConsumer) table.getComponentForType(ShapeConsumer.class))
                .shape_);
        assertNull(table.getComponentForType(Exploding.class));
    }

    @Test
    public void askingForAReplacedComponentFailsTest() {
        final ArgumentRequiredException e = assertThrows(ArgumentRequiredException.class,
                () -> table(Exploding.class, ReplacesExploding.class, ExplodingConsumer.class));

        assertTrue(e.getMessage().contains("replaced by " + ReplacesExploding.class.getName()), e.getMessage());
    }

    @Test
    public void invalidReplacementsFailTest() {
        assertThrows(ComponentConfigurationException.class, () -> table(ReplacesItself.class));
        // Square isn't in the boot package here.
        assertThrows(ComponentConfigurationException.class, () -> table(ReplacesSquare.class));

        final ComponentConfigurationException cycle = assertThrows(ComponentConfigurationException.class,
                () -> table(CycleA.class, CycleB.class));
        assertTrue(cycle.getMessage().contains("cycle"), cycle.getMessage());
    }

    @Test
    public void replacementsChainTest() {
        // Newer replaces Older, which replaces Exploding: only Newer is left.
        final ComponentTable table = table(Exploding.class, Older.class, Newer.class, ShapeConsumer.class);

        assertInstanceOf(Newer.class, ((ShapeConsumer) table.getComponentForType(ShapeConsumer.class)).shape_);
    }

    @Test
    public void suppressesByPatternTest() {
        final ComponentTable table = table(Exploding.class, SuppressesByPattern.class, ShapeConsumer.class);

        assertInstanceOf(SuppressesByPattern.class, ((ShapeConsumer) table.getComponentForType(
                ShapeConsumer.class)).shape_);
        // A pattern that matches nothing only warns.
        table(SuppressesNothing.class);
    }

    private ComponentTable table(
            final Class<?>... components) {
        final Set<Class<?>> scanned = ImmutableSet.copyOf(components);

        return new ComponentTable(context_, scanned);
    }

    // Fixtures.

    public interface Shape {
    }

    @Component
    public static final class Square implements Shape {
    }

    @Component
    public static final class Exploding implements Shape {

        public Exploding() {
            throw new IllegalStateException("A replaced component must never be created.");
        }
    }

    @Component(replaces = Exploding.class)
    public static final class ReplacesExploding implements Shape {
    }

    @Component(replaces = Exploding.class)
    public static final class Older implements Shape {
    }

    @Component(replaces = Older.class)
    public static final class Newer implements Shape {
    }

    @Component(suppress = "curacao.components.ComponentReplacementTest.Explod*")
    public static final class SuppressesByPattern implements Shape {
    }

    @Component(suppress = "com.example.missing.*")
    public static final class SuppressesNothing {
    }

    @Component(replaces = ReplacesItself.class)
    public static final class ReplacesItself {
    }

    @Component(replaces = Square.class)
    public static final class ReplacesSquare {
    }

    @Component(replaces = CycleB.class)
    public static final class CycleA {
    }

    @Component(replaces = CycleA.class)
    public static final class CycleB {
    }

    @Component
    public static final class ShapeConsumer {

        private final Shape shape_;

        @Injectable
        public ShapeConsumer(
                final Shape shape) {
            shape_ = shape;
        }
    }

    @Component
    public static final class ExplodingConsumer {

        @Injectable
        public ExplodingConsumer(
                final Exploding exploding) {
            EVENTS.add("created with " + exploding);
        }
    }

}
