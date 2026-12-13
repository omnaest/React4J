package org.omnaest.react4j.skill;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * How the guard finds the skill, in the live tree and in a build copy under TEMP, and that it fails closed, naming every location it tried, when it cannot.
 * <p>
 * The scratch directory is made under the operating system's own temp directory, not under {@code java.io.tmpdir}: this module's POM points {@code java.io.tmpdir}
 * at {@code target/surefire-java-io-tmpdir}, which in the live tree lies below the workspace, so a directory made there has the workspace's own skill file
 * among its ancestors and two of these tests (which need a directory with none) failed when run in place (plan-372 R3-Y). The precondition is asserted,
 * not assumed.
 */
public class SkillFileTest
{
    Path temp;

    @BeforeEach
    void createScratchDirectoryOutsideTheWorkspace() throws IOException
    {
        String osTemp = System.getenv("TEMP");
        Path root = Paths.get(osTemp == null || osTemp.isBlank() ? System.getProperty("java.io.tmpdir") : osTemp);
        this.temp = Files.createTempDirectory(root, "skillfile-test");
        for (Path directory = this.temp.toAbsolutePath(); directory != null; directory = directory.getParent())
        {
            assertTrue(!Files.exists(directory.resolve(".claude")
                                              .resolve("skills")
                                              .resolve("react4j-ui")
                                              .resolve("SKILL.md")),
                       "the scratch directory must have no skill file among its ancestors, but " + directory + " has one");
        }
    }

    @AfterEach
    void deleteScratchDirectory() throws IOException
    {
        try (Stream<Path> files = Files.walk(this.temp))
        {
            files.sorted(Comparator.reverseOrder())
                 .forEach(file -> file.toFile()
                                      .delete());
        }
    }

    private Path writeSkill(Path root, String text) throws IOException
    {
        Path skill = root.resolve(".claude")
                         .resolve("skills")
                         .resolve("react4j-ui")
                         .resolve("SKILL.md");
        Files.createDirectories(skill.getParent());
        Files.writeString(skill, text);
        return skill;
    }

    @Test
    public void testTheSkillIsFoundByWalkingUpFromADirectoryInsideTheWorkspace() throws IOException
    {
        Path skill = this.writeSkill(this.temp.resolve("workspace"), "live skill");
        Path workingDirectory = Files.createDirectories(this.temp.resolve("workspace")
                                                                 .resolve("React4J")
                                                                 .resolve("project"));

        SkillFile found = SkillFile.locate(null, workingDirectory, this.temp.resolve("no-fallback.md"));

        assertEquals(skill.toAbsolutePath(), found.path());
        assertEquals("live skill", found.text());
        assertEquals(this.temp.resolve("workspace")
                              .toAbsolutePath(),
                     found.workspaceRoot());
    }

    @Test
    public void testTheWorkspaceCopyIsUsedWhenTheWorkingDirectoryIsABuildCopyOutsideTheWorkspace() throws IOException
    {
        Path fallback = this.writeSkill(this.temp.resolve("workspace"), "workspace skill");
        Path buildCopy = Files.createDirectories(this.temp.resolve("temp-build-copy")
                                                          .resolve("react4j-ui-test"));

        SkillFile found = SkillFile.locate(null, buildCopy, fallback);

        assertEquals(fallback.toAbsolutePath(), found.path());
        assertEquals("workspace skill", found.text());
    }

    @Test
    public void testTheSystemPropertyOverridesTheWalkAndTheFallback() throws IOException
    {
        Path other = Files.writeString(this.temp.resolve("other-skill.md"), "overridden");
        Path fallback = this.writeSkill(this.temp.resolve("workspace"), "workspace skill");

        SkillFile found = SkillFile.locate(other.toString(), this.temp, fallback);

        assertEquals("overridden", found.text());
    }

    @Test
    public void testAnOverrideThatDoesNotExistFailsInsteadOfFallingBackToTheLiveFile() throws IOException
    {
        Path fallback = this.writeSkill(this.temp.resolve("workspace"), "workspace skill");
        Path missing = this.temp.resolve("missing-skill.md");

        AssertionError failure = assertThrows(AssertionError.class, () -> SkillFile.locate(missing.toString(), this.temp, fallback));

        assertTrue(failure.getMessage()
                          .contains(missing.toAbsolutePath()
                                           .toString()),
                   failure.getMessage());
        assertTrue(!failure.getMessage()
                           .contains(fallback.toAbsolutePath()
                                             .toString()),
                   "a wrong override must not be answered by the live file, nor name it as tried: " + failure.getMessage());
    }

    @Test
    public void testAnAbsentSkillFailsAndNamesEveryLocationItTried() throws IOException
    {
        Path workingDirectory = Files.createDirectories(this.temp.resolve("a")
                                                                 .resolve("b"));
        Path fallback = this.temp.resolve("nothing-here")
                                 .resolve("SKILL.md");

        AssertionError failure = assertThrows(AssertionError.class, () -> SkillFile.locate(null, workingDirectory, fallback));

        String message = failure.getMessage();
        for (Path directory = workingDirectory.toAbsolutePath(); directory != null; directory = directory.getParent())
        {
            assertTrue(message.contains(directory.resolve(".claude")
                                                 .resolve("skills")
                                                 .resolve("react4j-ui")
                                                 .resolve("SKILL.md")
                                                 .toString()),
                       "the ancestor location " + directory + " must be named in: " + message);
        }
        assertTrue(message.contains(fallback.toAbsolutePath()
                                            .toString()),
                   "the fallback location must be named in: " + message);
        assertTrue(message.contains(SkillFile.OVERRIDE_PROPERTY), "the way to override must be named in: " + message);
    }
}
