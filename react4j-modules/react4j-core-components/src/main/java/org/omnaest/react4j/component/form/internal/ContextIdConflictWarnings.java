package org.omnaest.react4j.component.form.internal;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.omnaest.react4j.component.form.lint.ContextIdConflict;
import org.omnaest.react4j.component.form.lint.ContextIdConflictLint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * The log side of {@link ContextIdConflictLint} (plan-372 e71534a5, O4): writes one WARN line per conflicting context id, once per JVM.
 * <p>
 * A screen is rendered again on every request, so the memory holds the ids already logged and is bounded ({@value #MAX_REMEMBERED}, the least recently used id
 * is forgotten first); a forgotten id is merely logged once more. It is advisory only: it never changes what is rendered and never throws.
 */
public final class ContextIdConflictWarnings
{
    /**
     * The most context ids remembered.
     */
    public static final int           MAX_REMEMBERED = 1024;

    private static final Logger       LOG            = LoggerFactory.getLogger(ContextIdConflictWarnings.class);

    private static final ObjectMapper MAPPER         = new ObjectMapper().findAndRegisterModules();

    private static final Set<String>  REMEMBERED     = Collections.newSetFromMap(Collections.synchronizedMap(new LinkedHashMap<String, Boolean>(64, 0.75f, true) {
                                                         private static final long serialVersionUID = 1L;

                                                         @Override
                                                         protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest)
                                                         {
                                                             return this.size() > MAX_REMEMBERED;
                                                         }
                                                     }));

    private ContextIdConflictWarnings()
    {
        // static helper, no instances
    }

    /**
     * Examines a rendered node hierarchy (the object {@code GET /ui} serialises) and logs each conflicting context id not logged before. Nothing here may
     * change or fail the render, so a hierarchy that cannot be examined is skipped.
     *
     * @param nodeHierarchy
     *            the root object of the response; null is ignored
     */
    public static void warnAboutHierarchy(Object nodeHierarchy)
    {
        try
        {
            if (nodeHierarchy != null)
            {
                warnAbout(MAPPER.valueToTree(nodeHierarchy));
            }
        }
        catch (RuntimeException e)
        {
            LOG.debug("The context id conflict lint was skipped: {}", e.toString());
        }
    }

    /**
     * Examines a rendered screen and logs each conflicting context id not logged before.
     *
     * @param renderedScreen
     *            the node tree of {@code GET /ui}; null is ignored
     */
    public static void warnAbout(JsonNode renderedScreen)
    {
        try
        {
            if (renderedScreen != null)
            {
                warnAbout(ContextIdConflictLint.findingsIn(renderedScreen));
            }
        }
        catch (RuntimeException e)
        {
            LOG.debug("The context id conflict lint was skipped: {}", e.toString());
        }
    }

    /**
     * Logs the findings, one line per context id that was not logged before.
     *
     * @param findings
     * @return the number of lines written now
     */
    public static int warnAbout(List<ContextIdConflict> findings)
    {
        int written = 0;
        Map<String, List<ContextIdConflict>> byId = findings.stream()
                                                            .collect(Collectors.groupingBy(ContextIdConflict::contextId, LinkedHashMap::new, Collectors.toList()));
        for (Map.Entry<String, List<ContextIdConflict>> entry : byId.entrySet())
        {
            if (REMEMBERED.add(entry.getKey()))
            {
                written++;
                LOG.warn("Shared UI context id '{}': nodes hold different values for the key(s) {}; the browser keeps the first node's value. Remedy: {}", entry.getKey(),
                         entry.getValue()
                              .stream()
                              .map(conflict -> conflict.key() + " at " + conflict.nodePaths())
                              .collect(Collectors.joining(", ")),
                         entry.getValue()
                              .get(0)
                              .remedy());
            }
        }
        return written;
    }

    /**
     * Forgets everything logged so far, so that a test starts from a JVM that has logged nothing.
     */
    public static void forgetAll()
    {
        REMEMBERED.clear();
    }
}
