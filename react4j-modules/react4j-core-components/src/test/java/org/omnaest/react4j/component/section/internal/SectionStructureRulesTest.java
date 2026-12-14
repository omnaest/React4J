package org.omnaest.react4j.component.section.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.component.section.internal.renderer.node.SectionNode;
import org.omnaest.react4j.service.internal.nodes.CardNode;
import org.omnaest.react4j.service.internal.nodes.TextNode;

/**
 * Plan-372 K10d, AC1: each of the three predicates fires for its case and not for the near misses beside it. Algorithmic: no collaborators, no mocks.
 */
public class SectionStructureRulesTest
{
    // ---- CARD_IN_SECTION

    @Test
    public void testACardNodeInTheContentOfASectionIsFlaggedAndTheCardTypeIsTheOneOfTheRealCardNode()
    {
        assertTrue(SectionStructureRules.isCardInSection(new CardNode().getType()), "the rule must recognise the type string the real CardNode writes");
        assertEquals("CARD", SectionStructureRules.CARD_NODE_TYPE);
    }

    @Test
    public void testNeitherATextNorANestedSectionNorNothingIsACardInASection()
    {
        assertFalse(SectionStructureRules.isCardInSection(new TextNode().getType()), "a Text child is the normal block");
        assertFalse(SectionStructureRules.isCardInSection(new SectionNode().getType()), "a nested Section is the remedy, not the problem");
        assertFalse(SectionStructureRules.isCardInSection(null));
        assertFalse(SectionStructureRules.isCardInSection(""));
        assertFalse(SectionStructureRules.isCardInSection("card"), "node types are upper case; a near miss in case is another type");
        assertFalse(SectionStructureRules.isCardInSection("CARDS"));
    }

    // ---- SUMMARY_NOT_FIRST

    @Test
    public void testASummaryAfterAnotherBlockIsFlaggedAtEveryIndexAboveZero()
    {
        for (int index : new int[] {1, 2, 17})
        {
            assertTrue(SectionStructureRules.isSummaryNotFirst(Section.Role.SUMMARY.name(), index), "index " + index);
        }
    }

    @Test
    public void testASummaryAtIndexZeroOrWithoutAPositionIsNotFlagged()
    {
        assertFalse(SectionStructureRules.isSummaryNotFirst(Section.Role.SUMMARY.name(), 0), "first block: the allowed place");
        assertFalse(SectionStructureRules.isSummaryNotFirst(Section.Role.SUMMARY.name(), SectionStructureRules.NO_CONTENT_INDEX),
                    "a section in an actions list, in a card or at the root has no first block to come after");
    }

    @Test
    public void testEveryOtherRoleAndNoRoleIsNeverFlaggedWhateverTheIndex()
    {
        for (Section.Role role : Section.Role.values())
        {
            if (role != Section.Role.SUMMARY)
            {
                assertFalse(SectionStructureRules.isSummaryNotFirst(role.name(), 5), role.name());
            }
        }
        assertFalse(SectionStructureRules.isSummaryNotFirst(null, 5), "no role is the role GROUP");
        assertFalse(SectionStructureRules.isSummaryNotFirst("summary", 5), "role names are the enum names");
    }

    // ---- DEEPER_THAN_LEVEL_3

    @Test
    public void testLevelFourAndDeeperAreFlagged()
    {
        for (int level : new int[] {4, 5, 12, Integer.MAX_VALUE})
        {
            assertTrue(SectionStructureRules.isDeeperThanLevel3(level), "level " + level);
        }
    }

    @Test
    public void testLevelThreeAndShallowerAreNotFlagged()
    {
        for (int level : new int[] {Integer.MIN_VALUE, -1, 0, 1, 2, 3})
        {
            assertFalse(SectionStructureRules.isDeeperThanLevel3(level), "level " + level);
        }
    }
}
