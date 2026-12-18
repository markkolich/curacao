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
import curacao.exceptions.reflection.AbstractConfigurationException;
import curacao.exceptions.reflection.ArgumentRequiredException;
import curacao.exceptions.reflection.ComponentConfigurationException;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class ComponentTableTest {

    private static final List<String> EVENTS = Lists.newCopyOnWriteArrayList();

    private final ServletContext context_;

    public ComponentTableTest() {
        context_ = Mockito.mock(ServletContext.class);
    }

    @Test
    public void injectsTheOneImplementationOfAnInterfaceTest() {
        final ComponentTable table = table(Circle.class, ShapeConsumer.class);

        final ShapeConsumer consumer = (ShapeConsumer) table.getComponentForType(ShapeConsumer.class);
        assertInstanceOf(Circle.class, consumer.shape_);
        // Every consumer gets the same instance.
        assertSame(table.getComponentForType(Circle.class), consumer.shape_);
        assertSame(consumer.shape_, table.getComponentForType(Shape.class));
    }

    @Test
    public void failsOnAnAmbiguousInjectionTest() {
        final ComponentConfigurationException e = assertThrows(ComponentConfigurationException.class,
                () -> table(Circle.class, Square.class, ShapeConsumer.class));

        assertTrue(e.getMessage().contains(ShapeConsumer.class.getName()), e.getMessage());
        assertTrue(e.getMessage().contains(Circle.class.getName()), e.getMessage());
        assertTrue(e.getMessage().contains(Square.class.getName()), e.getMessage());
        // Two implementations are fine on their own; only an ambiguous injection fails.
        final ComponentTable table = table(Circle.class, Square.class);
        assertInstanceOf(Circle.class, table.getComponentForType(Circle.class));
        assertInstanceOf(Square.class, table.getComponentForType(Square.class));
    }

    @Test
    public void primaryWinsTest() {
        final ComponentTable table = table(Circle.class, PrimaryTriangle.class, ShapeConsumer.class);

        final ShapeConsumer consumer = (ShapeConsumer) table.getComponentForType(ShapeConsumer.class);
        assertInstanceOf(PrimaryTriangle.class, consumer.shape_);
        assertInstanceOf(PrimaryTriangle.class, table.getComponentForType(Shape.class));
    }

    @Test
    public void failsOnTwoPrimariesTest() {
        final ComponentConfigurationException e = assertThrows(ComponentConfigurationException.class,
                () -> table(PrimaryTriangle.class, PrimaryHexagon.class, ShapeConsumer.class));

        assertTrue(e.getMessage().contains("more than one matching component is primary"), e.getMessage());
    }

    @Test
    public void injectsListsOfEveryImplementationTest() {
        final ComponentTable table = table(Square.class, Circle.class, ShapeList.class, WildcardShapeList.class,
                EmptyList.class);

        final ShapeList shapes = (ShapeList) table.getComponentForType(ShapeList.class);
        // Sorted by class name, whatever order they were found in.
        assertEquals(ImmutableList.of(Circle.class, Square.class), classes(shapes.shapes_));
        assertSame(table.getComponentForType(Circle.class), shapes.shapes_.get(0));

        final WildcardShapeList wildcard = (WildcardShapeList) table.getComponentForType(WildcardShapeList.class);
        assertEquals(ImmutableList.of(Circle.class, Square.class), classes(wildcard.shapes_));

        assertTrue(((EmptyList) table.getComponentForType(EmptyList.class)).colors_.isEmpty());
    }

    @Test
    public void failsOnAMissingDependencyTest() {
        final ArgumentRequiredException e = assertThrows(ArgumentRequiredException.class,
                () -> table(ShapeConsumer.class));

        assertTrue(e.getMessage().contains("no @Component in the boot package is assignable"), e.getMessage());
        assertInstanceOf(AbstractConfigurationException.class, e);
    }

    @Test
    public void failsWithoutAnInjectableOrNoArgumentConstructorTest() {
        // A constructor that takes components but isn't @Injectable used to be called with nulls.
        final ComponentConfigurationException e = assertThrows(ComponentConfigurationException.class,
                () -> table(Circle.class, NotInjectable.class));
        assertTrue(e.getMessage().contains(NotInjectable.class.getName()), e.getMessage());
        assertTrue(e.getMessage().contains("@Injectable"), e.getMessage());
    }

    @Test
    public void failsOnARawListTest() {
        assertThrows(ArgumentRequiredException.class, () -> table(Circle.class, RawList.class));
    }

    @Test
    public void exactClassAndSuperclassesTest() {
        final ComponentTable table = table(Base.class, Derived.class, BaseConsumer.class,
                AbstractConsumer.class, Pentagon.class);

        // Asking for a component class by its own type gets that component, even with a subclass around.
        final BaseConsumer baseConsumer = (BaseConsumer) table.getComponentForType(BaseConsumer.class);
        assertInstanceOf(Base.class, baseConsumer.base_);
        assertEquals(Base.class, baseConsumer.base_.getClass());
        // An abstract superclass is an injection type too.
        assertInstanceOf(Pentagon.class, ((AbstractConsumer) table.getComponentForType(AbstractConsumer.class))
                .abstractShape_);
    }

    @Test
    public void failsOnACircularDependencyTest() {
        final ComponentConfigurationException e = assertThrows(ComponentConfigurationException.class,
                () -> table(NeedsChicken.class, NeedsEgg.class));

        assertTrue(e.getMessage().contains("Circular dependency"), e.getMessage());
    }

    @Test
    public void resolvesArgumentsForControllersTest() throws Exception {
        final ComponentTable table = table(Circle.class, Square.class);

        final Object[] arguments = table.resolveArguments(
                ShapeController.class.getConstructor(List.class, ServletContext.class), ShapeController.class);
        assertEquals(ImmutableList.of(Circle.class, Square.class), classes((List<?>) arguments[0]));
        assertSame(context_, arguments[1]);

        assertThrows(ComponentConfigurationException.class, () -> table.resolveArguments(
                ShapeConsumer.class.getConstructor(Shape.class), ShapeConsumer.class));
    }

    @Test
    public void getComponentForTypeTest() {
        final ComponentTable table = table(Circle.class, Square.class);

        assertSame(context_, table.getComponentForType(ServletContext.class));
        assertNull(table.getComponentForType(String.class));
        assertInstanceOf(Circle.class, table.getComponentForType(Circle.class));
        assertThrows(ComponentConfigurationException.class, () -> table.getComponentForType(Shape.class));
    }

    private ComponentTable table(
            final Class<?>... components) {
        final Set<Class<?>> scanned = ImmutableSet.copyOf(components);

        return new ComponentTable(context_, scanned);
    }

    private static List<Class<?>> classes(
            final List<?> instances) {
        final List<Class<?>> classes = Lists.newArrayList();
        instances.forEach(instance -> classes.add(instance.getClass()));

        return classes;
    }

    // Fixtures.

    public interface Shape {
    }

    public interface Color {
    }

    @Component
    public static final class Circle implements Shape {
    }

    @Component
    public static final class Square implements Shape {
    }

    @Component(primary = true)
    public static final class PrimaryTriangle implements Shape {
    }

    @Component(primary = true)
    public static final class PrimaryHexagon implements Shape {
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
    public static final class ShapeList {

        private final List<Shape> shapes_;

        @Injectable
        public ShapeList(
                final List<Shape> shapes) {
            shapes_ = shapes;
        }
    }

    @Component
    public static final class WildcardShapeList {

        private final List<? extends Shape> shapes_;

        @Injectable
        public WildcardShapeList(
                final List<? extends Shape> shapes) {
            shapes_ = shapes;
        }
    }

    @Component
    public static final class EmptyList {

        private final List<Color> colors_;

        @Injectable
        public EmptyList(
                final List<Color> colors) {
            colors_ = colors;
        }
    }

    @Component
    @SuppressWarnings("rawtypes")
    public static final class RawList {

        @Injectable
        public RawList(
                final List shapes) {
            EVENTS.add("created with " + shapes);
        }
    }

    /**
     * Not final, for its subclass: package-private, since only public classes must be final.
     */
    @Component
    /* package */ static class Base {

        public Base() {
        }
    }

    @Component
    public static final class Derived extends Base {
    }

    @Component
    public static final class BaseConsumer {

        private final Base base_;

        @Injectable
        public BaseConsumer(
                final Base base) {
            base_ = base;
        }
    }

    public abstract static class AbstractShape implements Shape {
    }

    @Component
    public static final class Pentagon extends AbstractShape {
    }

    @Component
    public static final class AbstractConsumer {

        private final AbstractShape abstractShape_;

        @Injectable
        public AbstractConsumer(
                final AbstractShape abstractShape) {
            abstractShape_ = abstractShape;
        }
    }

    @Component
    public static final class NeedsChicken {

        @Injectable
        public NeedsChicken(
                final NeedsEgg egg) {
            EVENTS.add("created with " + egg);
        }
    }

    @Component
    public static final class NeedsEgg {

        @Injectable
        public NeedsEgg(
                final NeedsChicken chicken) {
            EVENTS.add("created with " + chicken);
        }
    }

    @Component
    public static final class NotInjectable {

        public NotInjectable(
                final Shape shape) {
            EVENTS.add("created with " + shape);
        }
    }

    public static final class ShapeController {

        @Injectable
        public ShapeController(
                final List<Shape> shapes,
                final ServletContext context) {
            EVENTS.add("created with " + shapes + " " + context);
        }
    }

}
