package org.omnaest.react4j.component.section.internal.renderer;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.omnaest.react4j.component.section.lint.SectionLintRule;
import org.omnaest.react4j.domain.Location;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The log side of the section structure lint (plan-372 K10d): writes one WARN line per finding and per location, once per JVM.
 * <p>
 * A screen is rendered again on every request, so without a memory the same finding would be logged on every render. The memory holds the pairs (rule,
 * location) already logged and is bounded ({@value #MAX_REMEMBERED}, the least recently used pair is forgotten first), so a long-running application that
 * renders ever-changing locations cannot grow it without limit; a forgotten pair is merely logged once more. It is advisory only: the lint must never change
 * what is rendered, so nothing here throws.
 */
public final class SectionStructureWarnings
{
    /**
     * The most (rule, location) pairs remembered.
     */
    public static final int           MAX_REMEMBERED = 1024;

    private static final Logger       LOG            = LoggerFactory.getLogger(SectionStructureWarnings.class);

    private static final Set<String>  REMEMBERED     = Collections.newSetFromMap(Collections.synchronizedMap(new LinkedHashMap<String, Boolean>(64, 0.75f, true) {
                                                         private static final long serialVersionUID = 1L;

                                                         @Override
                                                         protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest)
                                                         {
                                                             return this.size() > MAX_REMEMBERED;
                                                         }
                                                     }));

    private SectionStructureWarnings()
    {
        // static helper, no instances
    }

    /**
     * Logs a finding at WARN unless the same rule has already been logged for the same location.
     *
     * @param rule
     * @param location
     *            the location of the offending node
     * @return true when the line was written now, false when this pair had been logged before and was still remembered
     */
    public static boolean warnOnce(SectionLintRule rule, Location location)
    {
        String where = Optional.ofNullable(location)
                               .map(Location::get)
                               .map(segments -> String.join("/", segments))
                               .orElse("(unknown location)");
        boolean first = REMEMBERED.add(rule.name() + "@" + where);
        if (first)
        {
            LOG.warn("Section structure {} at {}: {}", rule.name(), where, rule.remedy());
        }
        return first;
    }

    /**
     * Forgets everything logged so far, so that a test starts from a JVM that has logged nothing.
     */
    public static void forgetAll()
    {
        REMEMBERED.clear();
    }

    /**
     * How many pairs are remembered now.
     *
     * @return
     */
    public static int rememberedCount()
    {
        return REMEMBERED.size();
    }
}
