package org.omnaest.react4j.component.section.internal.renderer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.section.Section.Role;
import org.omnaest.react4j.component.section.internal.renderer.SectionRenderer.Look;

/**
 * Plan-372 K10b and K10c: the (level, role) to look mapping of the static renderer is ONE total function. Algorithmic, no collaborators. The matching table
 * of the client is pinned by {@code Section.test.tsx}, and the markup each look produces by {@code SectionRenderingTest} in {@code react4j-core}.
 */
public class SectionLookTest
{
    @Test
    public void testTheLevelsOneToThreeOfTheRoleGroupAreThreeDifferentLooks()
    {
        Set<Look> looks = new HashSet<>();
        for (int level = 1; level <= 3; level++)
        {
            looks.add(Look.of(level, Role.GROUP));
        }

        assertEquals(3, looks.size());
        assertEquals("h2", Look.of(1, Role.GROUP).headingElement);
        assertEquals("h3", Look.of(2, Role.GROUP).headingElement);
        assertEquals("h4", Look.of(3, Role.GROUP).headingElement);
    }

    @Test
    public void testTheMappingIsTotalOverEveryRoleAndEveryLevelAndNullIsTheRoleGroup()
    {
        for (Role role : Role.values())
        {
            for (int level = -2; level <= 12; level++)
            {
                Look look = Look.of(level, role);
                assertNotNull(look, role + " at level " + level);
                assertNotNull(look.element, role + " at level " + level);
                assertNotNull(look.rootClasses, role + " at level " + level);
                assertNotNull(look.bodyClasses, role + " at level " + level);
                assertNotNull(look.headingElement, role + " at level " + level);
                assertNotNull(look.headingClasses, role + " at level " + level);
                assertNotNull(look.contentClasses, role + " at level " + level);
                assertNotNull(look.itemClasses, role + " at level " + level);
            }
        }
        for (int level = -2; level <= 12; level++)
        {
            assertSame(Look.of(level, Role.GROUP), Look.of(level, null), "null is GROUP at level " + level);
        }
        assertNotNull(Look.of(Integer.MAX_VALUE, Role.WARNING));
        assertNotNull(Look.of(Integer.MIN_VALUE, Role.SUMMARY));
    }

    @Test
    public void testEveryRoleClampsDeeperThanThreeToTheLevelThreeLookAndBelowOneToTheLevelOneLook()
    {
        for (Role role : Role.values())
        {
            for (int level : new int[] {4, 5, 12, Integer.MAX_VALUE})
            {
                assertSame(Look.of(3, role), Look.of(level, role), role + " at level " + level);
            }
            for (int level : new int[] {0, -1, Integer.MIN_VALUE})
            {
                assertSame(Look.of(1, role), Look.of(level, role), role + " at level " + level);
            }
        }
    }

    @Test
    public void testTheRoleModifiesTheLevelLookAndNeverTheElementTheRootStandsOn()
    {
        for (Role role : Role.values())
        {
            for (int level = 1; level <= 3; level++)
            {
                Look base = Look.of(level, Role.GROUP);
                Look look = Look.of(level, role);
                assertEquals(base.element, look.element, role + " at level " + level);
                assertEquals(base.group, look.group, role + " at level " + level);
                assertEquals(base.headerSpacing, look.headerSpacing, role + " at level " + level);
            }
        }
    }

    @Test
    public void testEveryRoleButGroupMarksTheRootWithItsLowerCaseNameAndGroupDoesNot()
    {
        for (Role role : Role.values())
        {
            String expected = role == Role.GROUP ? null
                    : role.name()
                          .toLowerCase();
            for (int level = 1; level <= 3; level++)
            {
                assertEquals(expected, Look.of(level, role).dataRole, role + " at level " + level);
            }
        }
        assertNull(Look.of(1, null).dataRole);
    }

    @Test
    public void testSummaryFlowsTheContentAsTilesAndAtLevelOneHasNoSurfaceAndNoBodyPadding()
    {
        for (int level = 1; level <= 3; level++)
        {
            Look look = Look.of(level, Role.SUMMARY);
            assertEquals("react4j-section-content row row-cols-2 row-cols-md-4 g-3", look.contentClasses);
            assertEquals("col react4j-section-item", look.itemClasses);
        }
        Look one = Look.of(1, Role.SUMMARY);
        assertEquals("react4j-section", one.rootClasses);
        assertEquals("react4j-section-body", one.bodyClasses);
        assertEquals(Look.of(2, Role.GROUP).rootClasses, Look.of(2, Role.SUMMARY).rootClasses, "level 2 keeps its boundary");
        assertEquals(Look.of(3, Role.GROUP).rootClasses, Look.of(3, Role.SUMMARY).rootClasses, "level 3 keeps its boundary");
        assertEquals(Look.of(2, Role.GROUP).bodyClasses, Look.of(2, Role.SUMMARY).bodyClasses);
    }

    @Test
    public void testDetailIsTheLevelLookAndAsideMutesAndShrinksTheContent()
    {
        for (int level = 1; level <= 3; level++)
        {
            Look group = Look.of(level, Role.GROUP);
            Look detail = Look.of(level, Role.DETAIL);
            assertEquals(group.rootClasses, detail.rootClasses);
            assertEquals(group.bodyClasses, detail.bodyClasses);
            assertEquals(group.contentClasses, detail.contentClasses);
            assertEquals(group.headingClasses, detail.headingClasses);
            assertEquals(group.contentClasses + " text-body-secondary small", Look.of(level, Role.ASIDE).contentClasses);
            assertEquals(group.rootClasses, Look.of(level, Role.ASIDE).rootClasses);
            assertEquals(group.headingClasses, Look.of(level, Role.ASIDE).headingClasses, "the heading of an aside stays the heading of its level");
        }
    }

    @Test
    public void testWarningAndNoteReplaceTheBoundaryByAnAlertAndTheTitleByOneBoldLeadSentenceThatIsNoHeading()
    {
        for (int level = 1; level <= 3; level++)
        {
            Look warning = Look.of(level, Role.WARNING);
            Look note = Look.of(level, Role.NOTE);
            assertEquals("react4j-section alert alert-warning mb-0", warning.rootClasses);
            assertEquals("react4j-section alert alert-info mb-0", note.rootClasses);
            for (Look look : new Look[] {warning, note})
            {
                assertEquals("react4j-section-body", look.bodyClasses, "the alert supplies the padding");
                assertEquals("p", look.headingElement);
                assertEquals("react4j-section-lead fw-bold m-0", look.headingClasses);
                assertFalse(look.headingClasses.contains("react4j-section-title"), "the Tabler hook of a heading must not size the lead");
                assertEquals(Look.of(level, Role.GROUP).contentClasses, look.contentClasses, "the gap of the level stays");
                assertFalse(look.rootClasses.contains("card"));
                assertFalse(look.rootClasses.contains("border-start"));
                assertTrue(look.rootClasses.contains("mb-0"));
            }
        }
    }
}
