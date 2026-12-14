package org.omnaest.react4j.component.section.internal.renderer;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.section.internal.SectionStructureRules;
import org.omnaest.react4j.component.section.lint.SectionLintRule;
import org.omnaest.react4j.domain.Location;

/**
 * Plan-372 K10d, AC2 (the parts that need no log): the position a section reads from its own location, and the memory of {@link SectionStructureWarnings}
 * (once per rule and location, bounded). That one line is really written at WARN, once across two renders and not for a clean tree, is pinned through the
 * real pipeline by {@code SectionStructureLintRenderingTest} in {@code react4j-core}.
 */
public class SectionStructureWarningsTest
{
    @BeforeEach
    @AfterEach
    public void forget()
    {
        SectionStructureWarnings.forgetAll();
    }

    // ---- the position, read from the location

    private static Location at(String... segments)
    {
        Location location = null;
        for (String segment : segments)
        {
            location = Location.of(location, segment);
        }
        return location == null ? Location.empty() : location;
    }

    @Test
    public void testTheIndexOfABlockOfAPageOrASectionIsReadFromTheContentPairBeforeTheOwnSegment()
    {
        assertEquals(0, SectionRenderer.indexInParentContent(at("pageimpl", "content", "component0", SectionRenderer.SEGMENT)));
        assertEquals(3, SectionRenderer.indexInParentContent(at("pageimpl", "content", "component3", SectionRenderer.SEGMENT)));
        assertEquals(12, SectionRenderer.indexInParentContent(at("pageimpl", "content", "component12", "section", "content", "component12", "section")),
                     "the pair of the section's own parent decides, whatever lies above");
    }

    @Test
    public void testASectionOutsideTheContentListOfAPageOrASectionHasNoPosition()
    {
        int none = SectionStructureRules.NO_CONTENT_INDEX;
        assertEquals(none, SectionRenderer.indexInParentContent(at("pageimpl", "actions", "component1", "section")), "an actions list");
        assertEquals(none, SectionRenderer.indexInParentContent(at("section")), "a section alone");
        assertEquals(none, SectionRenderer.indexInParentContent(at("content", "component1")), "no own segment");
        assertEquals(none, SectionRenderer.indexInParentContent(at("pageimpl", "content", "componentX", "section")), "not an indexed child");
        assertEquals(none, SectionRenderer.indexInParentContent(at("pageimpl", "content", "component1", "compositeimpl", "component0", "section")),
                     "inside a composite: the pair before the own segment is the composite's, not the content list's");
        assertEquals(none, SectionRenderer.indexInParentContent(null));
        assertEquals(none, SectionRenderer.indexInParentContent(Location.empty()));
    }

    // ---- the memory

    @Test
    public void testAFindingIsRememberedOncePerRuleAndLocation()
    {
        Location location = at("pageimpl", "content", "component1", "section");

        SectionStructureWarnings.warnOnce(SectionLintRule.SUMMARY_NOT_FIRST, location);
        assertEquals(1, SectionStructureWarnings.rememberedCount());
        SectionStructureWarnings.warnOnce(SectionLintRule.SUMMARY_NOT_FIRST, location);
        SectionStructureWarnings.warnOnce(SectionLintRule.SUMMARY_NOT_FIRST, at("pageimpl", "content", "component1", "section"));
        assertEquals(1, SectionStructureWarnings.rememberedCount(), "the same rule at an equal location is not logged again");
    }

    @Test
    public void testAnotherRuleOrAnotherLocationIsAFindingOfItsOwn()
    {
        Location location = at("pageimpl", "content", "component1", "section");

        SectionStructureWarnings.warnOnce(SectionLintRule.SUMMARY_NOT_FIRST, location);
        SectionStructureWarnings.warnOnce(SectionLintRule.DEEPER_THAN_LEVEL_3, location);
        SectionStructureWarnings.warnOnce(SectionLintRule.SUMMARY_NOT_FIRST, at("pageimpl", "content", "component2", "section"));

        assertEquals(3, SectionStructureWarnings.rememberedCount());
    }

    @Test
    public void testTheMemoryIsBoundedAndForgetsTheLeastRecentlyUsedFirst()
    {
        for (int index = 0; index < SectionStructureWarnings.MAX_REMEMBERED + 500; index++)
        {
            SectionStructureWarnings.warnOnce(SectionLintRule.CARD_IN_SECTION, at("pageimpl", "content", "component" + index, "section"));
        }

        int newest = SectionStructureWarnings.MAX_REMEMBERED + 499;
        assertEquals(SectionStructureWarnings.MAX_REMEMBERED, SectionStructureWarnings.rememberedCount(), "bounded at the maximum");
        assertFalse(SectionStructureWarnings.warnOnce(SectionLintRule.CARD_IN_SECTION, at("pageimpl", "content", "component" + newest, "section")),
                    "the newest pair is still remembered");
        assertTrue(SectionStructureWarnings.warnOnce(SectionLintRule.CARD_IN_SECTION, at("pageimpl", "content", "component0", "section")),
                   "the oldest pair was forgotten, so it is logged again");
        assertEquals(SectionStructureWarnings.MAX_REMEMBERED, SectionStructureWarnings.rememberedCount());
    }

    @Test
    public void testWarnOnceAnswersWhetherItLoggedNow()
    {
        Location location = at("pageimpl", "content", "component1", "section");

        assertTrue(SectionStructureWarnings.warnOnce(SectionLintRule.SUMMARY_NOT_FIRST, location));
        assertFalse(SectionStructureWarnings.warnOnce(SectionLintRule.SUMMARY_NOT_FIRST, location));
    }

    @Test
    public void testAMissingLocationIsLoggedWithoutFailing()
    {
        assertDoesNotThrow(() -> SectionStructureWarnings.warnOnce(SectionLintRule.DEEPER_THAN_LEVEL_3, null));
        assertTrue(SectionStructureWarnings.rememberedCount() >= 1);
    }
}
