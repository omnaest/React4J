package org.omnaest.react4j.component.form.lint;

import java.util.List;
import java.util.Objects;

/**
 * One finding of {@link ContextIdConflictLint}: a UI context id that two or more nodes share, and one data key those nodes hold with different values. The
 * browser keeps ONE context per id and, for a key two nodes disagree on, the first node it renders wins, so the other node shows (and later submits) a value
 * it did not ask for.
 *
 * @param contextId
 *            the shared UI context id
 * @param key
 *            the data key whose initial values differ
 * @param nodePaths
 *            the paths of the nodes that hold the key, in document order, one entry per node (see {@link ContextIdConflictLint} for the path format)
 * @param values
 *            the values those nodes hold, in the same order as {@code nodePaths}, as JSON text
 */
public record ContextIdConflict(String contextId, String key, List<String> nodePaths, List<String> values) {
    public ContextIdConflict {
        Objects.requireNonNull(contextId, "contextId");
        Objects.requireNonNull(key, "key");
        nodePaths = List.copyOf(nodePaths);
        values = List.copyOf(values);
    }

    /**
     * A one-line remedy.
     *
     * @return
     */
    public String remedy()
    {
        return "give each form its own identity with Form.withContextKey(..), or use equal initial values";
    }
}
