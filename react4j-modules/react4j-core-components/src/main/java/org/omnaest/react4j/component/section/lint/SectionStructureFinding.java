package org.omnaest.react4j.component.section.lint;

import java.util.Objects;

/**
 * One finding of {@link SectionStructureLint}: which rule, where, and what to do about it.
 *
 * @param rule
 *            the rule that fired
 * @param path
 *            the path of the node that has the problem within the JSON that was examined: {@code $} for the root, then the field names and list indexes
 *            separated by {@code /}, for example {@code $/root/body/elements/0/content/2}
 * @param remedy
 *            a one-line remedy, the one of {@link SectionLintRule#remedy()}
 */
public record SectionStructureFinding(SectionLintRule rule, String path, String remedy)
{
    public SectionStructureFinding
    {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(remedy, "remedy");
    }

    /**
     * A finding of the given rule at the given path, with the remedy of the rule.
     *
     * @param rule
     * @param path
     * @return
     */
    public static SectionStructureFinding of(SectionLintRule rule, String path)
    {
        return new SectionStructureFinding(rule, path, rule.remedy());
    }
}
