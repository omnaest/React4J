package org.omnaest.react4j.skill;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The checks that need a controlled world rather than the real workspace: paths with placeholders, project-relative paths found by name, section headings,
 * ambiguous simple names, and a method named beside the type it belongs to.
 */
public class SkillClaimCheckerTest
{
    @TempDir
    Path workspace;

    private List<String> failuresOf(String skillText, ClassIndex index)
    {
        return new SkillClaimChecker(index, this.workspace).check(SkillClaimExtractor.extract(skillText)
                                                                                     .claims())
                                                           .failures();
    }

    private List<String> failuresOf(String skillText)
    {
        return this.failuresOf(skillText, ClassIndex.of(Thread.class));
    }

    private String pathIn(String... segments)
    {
        Path path = this.workspace;
        for (String segment : segments)
        {
            path = path.resolve(segment);
        }
        return path.toString();
    }

    @Test
    public void testAPathWithAPlaceholderSegmentCountsWhenItsParentDirectoryExists() throws IOException
    {
        Files.createDirectories(this.workspace.resolve("docs")
                                              .resolve("templates"));

        List<String> failures = this.failuresOf("Under `" + this.pathIn("docs", "templates") + "\\<name>\\` and `" + this.pathIn("docs", "missing")
                                                + "\\<name>\\`.");

        assertEquals(1, failures.size(), failures.toString());
        assertTrue(failures.get(0)
                           .contains("missing"),
                   failures.toString());
    }

    @Test
    public void testAProjectRelativePathIsFoundThroughTheProjectDirectoryWhereverItSits() throws IOException
    {
        Files.createDirectories(this.workspace.resolve("group")
                                              .resolve("modules")
                                              .resolve("proj-one")
                                              .resolve("src")
                                              .resolve("test"));
        Files.writeString(this.workspace.resolve("group")
                                        .resolve("modules")
                                        .resolve("proj-one")
                                        .resolve("CLAUDE.md"),
                          "# Proj\n\n## Theme: selected stylesheet\n");

        List<String> failures = this.failuresOf("Paths `proj-one/src/test`, `proj-one/CLAUDE.md`, `proj-one/src/gone`, `no-such-proj/x`.");

        assertEquals(2, failures.size(), failures.toString());
        assertTrue(failures.stream()
                           .anyMatch(failure -> failure.contains("proj-one") && failure.contains("gone")),
                   failures.toString());
        assertTrue(failures.stream()
                           .anyMatch(failure -> failure.contains("no-such-proj")),
                   failures.toString());
    }

    @Test
    public void testASectionHeadingMatchesWhenAHeadingIsItOrStartsWithItFollowedByAPunctuationMark() throws IOException
    {
        Files.createDirectories(this.workspace.resolve("proj-one"));
        Files.writeString(this.workspace.resolve("proj-one")
                                        .resolve("CLAUDE.md"),
                          "# Proj\n\n## Theme: selected stylesheet\n\n## Screen templates\n\n## Themed things\n");

        List<String> failures = this.failuresOf("`proj-one/CLAUDE.md`, \"Theme\". `proj-one/CLAUDE.md`, \"screen templates\". `proj-one/CLAUDE.md`, \"Them\".");

        assertEquals(1, failures.size(), failures.toString());
        assertTrue(failures.get(0)
                           .contains("\"Them\"")
                   && failures.get(0)
                              .contains("Screen templates"),
                   "the stale heading and the headings that exist must be named: " + failures);
    }

    @Test
    public void testABareClaudeMdBelongsToTheDirectoryNamedBeforeIt() throws IOException
    {
        Files.createDirectories(this.workspace.resolve("proj-one"));
        Files.writeString(this.workspace.resolve("proj-one")
                                        .resolve("CLAUDE.md"),
                          "## Screen templates\n");

        List<String> failures = this.failuresOf("In `" + this.pathIn("proj-one") + "` (see `CLAUDE.md`, \"Screen templates\") and (see `CLAUDE.md`, \"Nope\").");

        assertEquals(1, failures.size(), failures.toString());
        assertTrue(failures.get(0)
                           .contains("Nope"),
                   failures.toString());
    }

    @Test
    public void testAnAmbiguousSimpleNameFailsAndListsTheCandidates()
    {
        List<String> failures = this.failuresOf("The type `List`.", ClassIndex.of(java.util.List.class, java.awt.List.class));

        assertEquals(1, failures.size(), failures.toString());
        assertTrue(failures.get(0)
                           .contains("ambiguous")
                   && failures.get(0)
                              .contains("java.util.List")
                   && failures.get(0)
                              .contains("java.awt.List"),
                   failures.toString());
    }

    @Test
    public void testANestedTypeWithAnAmbiguousNameIsNarrowedByTheOuterTypeNamedOnItsLine()
    {
        ClassIndex index = ClassIndex.of(java.util.stream.Stream.class, java.util.stream.Stream.Builder.class, java.util.stream.IntStream.class,
                                         java.util.stream.IntStream.Builder.class);

        List<String> alone = this.failuresOf("`Builder#add` alone.", index);
        assertEquals(1, alone.size(), alone.toString());
        assertTrue(alone.get(0)
                        .contains("ambiguous")
                   && alone.get(0)
                           .contains("java.util.stream.Stream$Builder")
                   && alone.get(0)
                           .contains("java.util.stream.IntStream$Builder"),
                   alone.toString());
        assertTrue(this.failuresOf("`Stream` and its `Builder#add`.", index)
                       .isEmpty(),
                   "naming the outer type on the same line narrows the nested name");
    }

    @Test
    public void testAMethodNamedBesideItsTypeMustExistThereOrOnATypeReachableFromIt()
    {
        List<String> failures = this.failuresOf("The `Thread` (`interrupt()`, `noSuchThingOnThread`) runs.");

        assertEquals(1, failures.size(), failures.toString());
        assertTrue(failures.get(0)
                           .contains("noSuchThingOnThread"),
                   failures.toString());
    }

    @Test
    public void testAnAnnotationMustBeCarriedByAClassOfAPackageTheSkillNames()
    {
        ClassIndex index = ClassIndex.of(FunctionalInterface.class, java.util.function.Function.class, java.util.function.Supplier.class);

        assertTrue(this.failuresOf("Marked `@FunctionalInterface` in package `java.util.function`.", index)
                       .isEmpty(),
                   "Function carries the annotation");
        List<String> failures = this.failuresOf("Marked `@FunctionalInterface` in package `java.util.concurrent.x`.", index);
        assertTrue(failures.stream()
                           .anyMatch(failure -> failure.contains("FunctionalInterface") && failure.contains("carry")),
                   failures.toString());
    }
}
