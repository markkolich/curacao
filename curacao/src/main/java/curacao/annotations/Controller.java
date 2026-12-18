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

package curacao.annotations;

import curacao.filters.CuracaoRequestFilter;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class whose {@link Route} methods handle requests.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Controller {

    /**
     * Request filters for every route of this controller and of its subclasses, including the routes they
     * inherit. They run in the order given, before the filters each route lists in {@link Route#filters()}.
     *
     * <p>A subclass adds to its superclasses' filters and can't remove them: a route runs the filters of each
     * {@code @Controller} up its controller's class hierarchy, from the topmost superclass down, then its own. So
     * an abstract base class, such as one for every API controller, can carry filters for all of them, and its
     * subclasses (which Curacao finds as controllers whether or not they're annotated themselves) all run them.
     * A filter class listed more than once, in any of these places, runs once, where it's first listed.
     *
     * <p>{@code @Controller} can't be put on an interface: startup fails with a
     * {@link curacao.exceptions.reflection.ComponentConfigurationException}, since its filters wouldn't run on
     * the routes of the classes that implement it. Use an abstract base class.
     */
    Class<? extends CuracaoRequestFilter>[] filters() default {};

}
