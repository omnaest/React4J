package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.sectionlint.SectionLintTrees;

/**
 * Plan-372 K10d, criterion 2a: the structure lint is advisory and never changes what is rendered. The output of a tree that BREAKS every rule (the node tree as
 * {@code /ui} serialises it, and the static markup) is pinned byte for byte against goldens that were captured from the renderer BEFORE the lint existed, so
 * the pin shows that a finding changes nothing: not a node field, not a class, not an id.
 * <p>
 * Line terminators are normalised on both sides: the template resources are read from the checkout and carry its terminators, which no code of the lint can
 * influence.
 * <p>
 * The goldens in {@code src/test/resources/section/lint/} are written ONLY when the system property {@value #CAPTURE_PROPERTY} names a directory (the
 * convention of {@code UnchangedOutputPinTest}); regenerate them only deliberately, and never from a renderer that already carries a change to the output.
 */
public class SectionStructureLintOutputPinTest
{
    private static final String CAPTURE_PROPERTY = "section.lint.capture";
    private static final String GOLDEN_DIRECTORY = "/section/lint/";

    @Test
    public void testTheNodeTreeOfATreeThatBreaksEveryRuleIsByteIdenticalToTheOneBeforeTheLint() throws IOException
    {
        assertEquals(golden("bad-tree.json"), normalise(SectionPipeline.json(SectionLintTrees.BAD_TREE)));
    }

    @Test
    public void testTheStaticMarkupOfATreeThatBreaksEveryRuleIsByteIdenticalToTheOneBeforeTheLint() throws IOException
    {
        assertEquals(golden("bad-tree.html"), normalise(SectionPipeline.html(SectionLintTrees.BAD_TREE)));
    }

    /**
     * Not an assertion: writes the goldens when {@value #CAPTURE_PROPERTY} is set, and is skipped otherwise
     */
    @Test
    public void testCaptureTheGoldens() throws IOException
    {
        String directory = System.getProperty(CAPTURE_PROPERTY);
        assumeTrue(directory != null && !directory.isBlank(), "set -D" + CAPTURE_PROPERTY + "=<directory> to write the goldens");
        Path target = Path.of(directory);
        Files.createDirectories(target);
        Files.writeString(target.resolve("bad-tree.json"), normalise(SectionPipeline.json(SectionLintTrees.BAD_TREE)), StandardCharsets.UTF_8);
        Files.writeString(target.resolve("bad-tree.html"), normalise(SectionPipeline.html(SectionLintTrees.BAD_TREE)), StandardCharsets.UTF_8);
    }

    private static String golden(String name) throws IOException
    {
        try (InputStream stream = SectionStructureLintOutputPinTest.class.getResourceAsStream(GOLDEN_DIRECTORY + name))
        {
            if (stream == null)
            {
                throw new IllegalStateException("the golden " + GOLDEN_DIRECTORY + name + " is missing; capture it from the unchanged renderer with -D" + CAPTURE_PROPERTY);
            }
            return normalise(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static String normalise(String text)
    {
        return text.replace("\r\n", "\n");
    }
}
