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

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ListMultimap;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import curacao.annotations.Component;
import curacao.exceptions.reflection.ComponentConfigurationException;
import curacao.util.helpers.WildcardMatchHelper;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * The components that other components replace ({@link Component#replaces()}) or suppress
 * ({@link Component#suppress()}), and why, for the {@link ComponentTable}: those are never created. Fails on a
 * replacement that isn't a component, a component that removes itself, and removals that form a cycle.
 */
/* package */ final class ComponentRemovals {

    // Logged as the component table, where these messages have always come from.
    private static final Logger LOG = getLogger(ComponentTable.class);

    private final List<Class<?>> all_;
    private final Set<Class<?>> known_;
    private final Map<Class<?>, String> removed_;

    /**
     * Who removes whom, to find cycles.
     */
    private final ListMultimap<Class<?>, Class<?>> removes_;

    private ComponentRemovals(
            final List<Class<?>> all) {
        all_ = all;
        known_ = ImmutableSet.copyOf(all);
        removed_ = Maps.newLinkedHashMap();
        removes_ = ArrayListMultimap.create();
    }

    /**
     * The components that the given components replace or suppress, with the reason each one isn't created.
     */
    /* package */ static Map<Class<?>, String> of(
            final List<Class<?>> all) {
        final ComponentRemovals removals = new ComponentRemovals(all);
        for (final Class<?> component : all) {
            final Component annotation = component.getAnnotation(Component.class);
            removals.addReplaced(component, annotation.replaces());
            removals.addSuppressed(component, annotation.suppress());
        }

        removals.failOnCycles();
        removals.removed_.forEach((component, reason) -> LOG.debug("Not creating component {}: {}",
                component.getName(), reason));

        return ImmutableMap.copyOf(removals.removed_);
    }

    private void addReplaced(
            final Class<?> component,
            final Class<?>... replaces) {
        for (final Class<?> replaced : replaces) {
            if (replaced.equals(component)) {
                throw new ComponentConfigurationException("Component " + component.getName()
                        + " can't replace itself.");
            } else if (!known_.contains(replaced)) {
                throw new ComponentConfigurationException("Component " + component.getName() + " replaces "
                        + replaced.getName() + ", which isn't a @Component in the boot package.");
            }

            removed_.putIfAbsent(replaced, "replaced by " + component.getName());
            removes_.put(component, replaced);
        }
    }

    private void addSuppressed(
            final Class<?> component,
            final String... patterns) {
        for (final String pattern : patterns) {
            if (StringUtils.isNotBlank(pattern)) {
                addSuppressed(component, pattern);
            }
        }
    }

    private void addSuppressed(
            final Class<?> component,
            final String pattern) {
        final List<Class<?>> matched = all_.stream()
                .filter(c -> WildcardMatchHelper.matchesAny(new String[]{pattern}, nameOf(c)))
                .collect(ImmutableList.toImmutableList());
        if (matched.isEmpty()) {
            LOG.warn("Component {} suppresses \"{}\", which matches no component.", component.getName(),
                    pattern);
        }

        for (final Class<?> suppressed : matched) {
            if (suppressed.equals(component)) {
                throw new ComponentConfigurationException("Component " + component.getName()
                        + " suppresses itself with \"" + pattern + "\".");
            }

            removed_.putIfAbsent(suppressed, "suppressed by " + component.getName() + " (\"" + pattern
                    + "\")");
            removes_.put(component, suppressed);
        }
    }

    private void failOnCycles() {
        final Set<Class<?>> done = Sets.newHashSet();
        for (final Class<?> component : all_) {
            findCycle(component, new ArrayDeque<>(), done);
        }
    }

    /**
     * Fails when components replace or suppress each other in a cycle (A replaces B, B replaces A), which
     * would leave none of them.
     */
    private void findCycle(
            final Class<?> component,
            final Deque<Class<?>> path,
            final Set<Class<?>> done) {
        if (done.contains(component)) {
            return;
        } else if (path.contains(component)) {
            final List<Class<?>> walked = ImmutableList.copyOf(path);
            throw new ComponentConfigurationException("Components replace each other in a cycle, which would "
                    + "leave none of them: " + ComponentTable.cycle(walked.subList(walked.indexOf(component),
                    walked.size()), component));
        }

        path.addLast(component);
        for (final Class<?> removed : removes_.get(component)) {
            findCycle(removed, path, done);
        }

        path.removeLast();
        done.add(component);
    }

    private static String nameOf(
            final Class<?> component) {
        final String canonical = component.getCanonicalName();

        return (canonical == null) ? component.getName() : canonical;
    }

}
