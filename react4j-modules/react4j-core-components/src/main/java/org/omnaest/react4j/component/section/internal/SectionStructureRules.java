package org.omnaest.react4j.component.section.internal;

import org.omnaest.react4j.component.section.Section;

/**
 * The three rules of the section structure lint (plan-372 K10d), each a predicate over primitives, written ONCE and shared by both walkers: the render-time
 * warning of {@code SectionRenderer}, which reads the values from the component tree it renders, and the test helper
 * {@code SectionStructureLint}, which reads the same values from the node JSON of {@code GET /ui}. Because the predicates take a level, a role name, a node
 * type string and an index and nothing else, neither walker can disagree with the other about what a finding is.
 * <p>
 * The rules are advisory: nothing here throws, and nothing changes what is rendered.
 */
public final class SectionStructureRules
{
    /**
     * The deepest level that has a look of its own; a section nested deeper renders that level's look (the clamp).
     */
    public static final int    DEEPEST_LEVEL      = 3;

    /**
     * The index a walker passes for a section that is not a block of the {@code content} list of a page or a section (it sits in an {@code actions} list,
     * in a card, or at the root): such a section has no "first block" to be after.
     */
    public static final int    NO_CONTENT_INDEX   = -1;

    /**
     * The {@code type} of a card node. Pinned against the real node class by {@code SectionStructureRulesTest}, so a rename cannot go unnoticed here.
     */
    public static final String CARD_NODE_TYPE     = "CARD";

    private SectionStructureRules()
    {
        // predicates only, no instances
    }

    /**
     * CARD_IN_SECTION: a card placed directly in the content of a section draws a second boundary inside the section's own.
     *
     * @param contentChildNodeType
     *            the {@code type} of a node of the section's {@code content} list
     * @return
     */
    public static boolean isCardInSection(String contentChildNodeType)
    {
        return CARD_NODE_TYPE.equals(contentChildNodeType);
    }

    /**
     * SUMMARY_NOT_FIRST: a section with the role SUMMARY that is not the first block of the {@code content} of its parent page or section.
     *
     * @param roleName
     *            the name of the {@link Section.Role} of the section, {@code null} for none
     * @param indexInParentContent
     *            the position of the section in the {@code content} list of its parent page or section, or {@link #NO_CONTENT_INDEX}
     * @return
     */
    public static boolean isSummaryNotFirst(String roleName, int indexInParentContent)
    {
        return Section.Role.SUMMARY.name()
                                   .equals(roleName)
                && indexInParentContent > 0;
    }

    /**
     * DEEPER_THAN_LEVEL_3: a section at level 4 or more, which renders the level 3 look, so its extra nesting is invisible.
     *
     * @param level
     *            the level of the section (1 plus the number of enclosing sections)
     * @return
     */
    public static boolean isDeeperThanLevel3(int level)
    {
        return level > DEEPEST_LEVEL;
    }
}
