package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Plan-372 J-lite harness: the two pure rules of {@link JLiteScreenshotIT}, the reading of the class list and the name the screenshots carry
 */
public class JLiteScreenshotNamingTest
{
    @Test
    public void testTheListIsCommaSeparatedTrimmedAndWithoutEmptyEntries()
    {
        assertEquals(List.of("a.b.C", "d.e.F"), JLiteScreenshotIT.screenClassNames(" a.b.C , d.e.F ,, "));
        assertEquals(List.of(), JLiteScreenshotIT.screenClassNames(null));
        assertEquals(List.of(), JLiteScreenshotIT.screenClassNames("  "));
    }

    @Test
    public void testTheScreenshotsCarryTheLastSegmentOfThePackage()
    {
        assertEquals("jkq", JLiteScreenshotIT.screenshotBaseName("org.omnaest.react4j.jlite.jkq.SetupScreen"));
        assertEquals("jkq", JLiteScreenshotIT.screenshotBaseName("org.omnaest.react4j.jlite.jkq.SetupScreen$Inner"));
        assertEquals("b", JLiteScreenshotIT.screenshotBaseName("a.b.C"));
    }

    @Test
    public void testAClassWithoutAPackageHasNoName()
    {
        assertThrows(IllegalArgumentException.class, () -> JLiteScreenshotIT.screenshotBaseName("SetupScreen"));
    }
}
