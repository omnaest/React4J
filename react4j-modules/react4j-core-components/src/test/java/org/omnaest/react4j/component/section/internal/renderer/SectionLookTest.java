package org.omnaest.react4j.component.section.internal.renderer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.section.internal.renderer.SectionRenderer.Look;

/**
 * Plan-372 K10b: the level-to-look mapping of the static renderer is ONE total function. Algorithmic, no collaborators. The matching table of the client is
 * pinned by {@code Section.test.tsx}, and the markup each look produces by {@code SectionRenderingTest} in {@code react4j-core}.
 */
public class SectionLookTest
{
    @Test
    public void testEveryLevelHasALookAndTheLevelsOneToThreeAreTheThreeLooks()
    {
        assertEquals(Look.CARD, Look.of(1));
        assertEquals(Look.PANEL, Look.of(2));
        assertEquals(Look.DETAIL_GROUP, Look.of(3));
    }

    @Test
    public void testTheMappingIsTotalAndClampsAboveThreeAndBelowOne()
    {
        for (int level = -2; level <= 12; level++)
        {
            assertNotNull(Look.of(level), "level " + level);
        }
        assertEquals(Look.DETAIL_GROUP, Look.of(4));
        assertEquals(Look.DETAIL_GROUP, Look.of(12));
        assertEquals(Look.DETAIL_GROUP, Look.of(Integer.MAX_VALUE));
        assertEquals(Look.CARD, Look.of(0));
        assertEquals(Look.CARD, Look.of(-1));
        assertEquals(Look.CARD, Look.of(Integer.MIN_VALUE));
    }

    @Test
    public void testThereAreExactlyThreeLooksSoANewOneHasToBeMappedOnPurpose()
    {
        assertEquals(3, Look.values().length);
    }
}
