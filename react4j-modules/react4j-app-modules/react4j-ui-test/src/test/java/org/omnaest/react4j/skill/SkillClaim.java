package org.omnaest.react4j.skill;

import java.util.List;

/**
 * One checkable statement extracted from the skill text.
 * <p>
 * The context lists are what a claim without its own subject needs to find it: a bare constant is owned by the nearest enum named before it, a bare method by
 * the type named earlier on its line, a bare {@code CLAUDE.md} by the directory path named before it. Both type lists are ordered nearest first.
 *
 * @param kind
 *            what is claimed
 * @param text
 *            the token as the skill wrote it
 * @param line
 *            the 1-based line of the skill
 * @param owner
 *            the type path ({@code Page.Width}), the receiver identifier of a call, or the path token of a heading claim; null where there is none
 * @param member
 *            the method, field or constant name, or the heading text; null where there is none
 * @param details
 *            kind-specific extras: the members an annotation is written with
 * @param sameLineTypes
 *            types named earlier on the same line
 * @param precedingTypes
 *            types named earlier in the document
 * @param precedingPaths
 *            path tokens named earlier in the document
 * @param inCodeBlock
 *            whether the claim comes from the fenced Java block rather than from inline code
 */
record SkillClaim(ClaimKind kind, String text, int line, String owner, String member, List<String> details, List<String> sameLineTypes,
        List<String> precedingTypes, List<String> precedingPaths, boolean inCodeBlock) {
    String describe()
    {
        return "SKILL.md line " + this.line + " [" + this.kind + "] `" + this.text + "`";
    }
}
