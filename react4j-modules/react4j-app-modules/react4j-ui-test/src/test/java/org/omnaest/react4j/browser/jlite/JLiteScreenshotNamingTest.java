package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Plan-372 J-lite harness: the pure rules of {@link JLiteScreenshotIT}, the reading of the class list, the name the screenshots carry and (K9-H) the folder
 * they are written to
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

    /**
     * Plan-372 K9-H: without the output property the captures still go to {@code docs/jlite} of the React4J repository, the baseline of the first trial, and
     * that path is resolved here and not written to
     */
    @Test
    public void testWithoutAnOutputFolderTheCapturesStillGoToDocsJlite()
    {
        for (String notGiven : new String[] {null, "", "   "})
        {
            Path directory = JLiteScreenshotIT.outputDirectory(notGiven)
                                              .toAbsolutePath()
                                              .normalize();

            assertEquals("jlite", directory.getFileName()
                                           .toString());
            assertEquals("docs", directory.getParent()
                                          .getFileName()
                                          .toString());
            assertTrue(Files.isDirectory(directory.getParent()
                                                  .getParent()
                                                  .resolve("react4j-modules")),
                       "docs is not a sibling of react4j-modules in the React4J repository: " + directory);
        }
    }

    @Test
    public void testAFolderNameMovesTheCapturesToThatFolderBelowDocsAndNothingElseChanges()
    {
        Path k9 = JLiteScreenshotIT.outputDirectory(" k9 ");

        assertEquals(JLiteScreenshotIT.outputDirectory(null)
                                      .getParent()
                                      .resolve("k9"),
                     k9);
        assertEquals("k9-selftest", JLiteScreenshotIT.outputDirectory("k9-selftest")
                                                     .getFileName()
                                                     .toString());
    }

    @Test
    public void testAFolderNameThatIsAPathCannotLeaveDocs()
    {
        for (String escaping : new String[] {"..", ".", "../k9", "k9/../..", "k9o/../x", "k9o/./x", "a//b", "a/", "a\\b", "C:\\temp", "/abs", "-flag", "bad name", "k9/.hidden"})
        {
            assertThrows(IllegalArgumentException.class, () -> JLiteScreenshotIT.outputDirectory(escaping), escaping);
        }
    }

    /**
     * Plan-372 K9-O: the calibration and the K9 captures go to {@code docs/k9o/calibration} and {@code docs/k9o/k9}, so a name may have several segments, each
     * a plain folder name
     */
    @Test
    public void testAFolderNameMayHaveSeveralPlainSegmentsAndStillStaysBelowDocs()
    {
        Path docs = JLiteScreenshotIT.outputDirectory(null)
                                     .getParent()
                                     .toAbsolutePath()
                                     .normalize();

        Path calibration = JLiteScreenshotIT.outputDirectory("k9o/calibration")
                                            .toAbsolutePath()
                                            .normalize();

        assertEquals(docs.resolve("k9o")
                         .resolve("calibration"),
                     calibration);
        assertTrue(calibration.startsWith(docs), calibration + " is not below " + docs);
    }
}
