package org.omnaest.react4j.skill;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * The located {@code /react4j-ui} skill file. It is found in the live tree and also in a build copy of this project under TEMP (the {@code maven-test}
 * runbook builds there by default), so a path relative to the project directory would break. Locations are tried in this order, and the first file that
 * exists wins:
 * <ol>
 * <li>the system property {@value #OVERRIDE_PROPERTY}; when it is set it is the only location, so a wrong override can never be answered by the live file;</li>
 * <li>{@code .claude/skills/react4j-ui/SKILL.md} below each ancestor of the working directory, nearest first;</li>
 * <li>the workspace's own copy, {@link #FALLBACK}.</li>
 * </ol>
 * When none exists the guard fails closed with every location it tried, rather than skipping: a guard that silently does not run is the failure it exists to
 * prevent.
 */
record SkillFile(Path path, String text) {
    static final String OVERRIDE_PROPERTY = "react4j.ui.skill.file";
    static final Path FALLBACK = Paths.get("C:\\W\\workspace\\.claude\\skills\\react4j-ui\\SKILL.md");

    private static final Path RELATIVE_LOCATION = Paths.get(".claude", "skills", "react4j-ui", "SKILL.md");

    static SkillFile locate()
    {
        String override = System.getProperty(OVERRIDE_PROPERTY);
        return locate(override, Paths.get("")
                                     .toAbsolutePath(),
                      FALLBACK);
    }

    static SkillFile locate(String overrideProperty, Path workingDirectory, Path fallback)
    {
        List<Path> tried = new ArrayList<>();
        if (overrideProperty != null && !overrideProperty.isBlank())
        {
            tried.add(Paths.get(overrideProperty)
                           .toAbsolutePath());
        }
        else
        {
            for (Path directory = workingDirectory.toAbsolutePath(); directory != null; directory = directory.getParent())
            {
                tried.add(directory.resolve(RELATIVE_LOCATION));
            }
            tried.add(fallback.toAbsolutePath());
        }

        for (Path candidate : tried)
        {
            if (Files.isRegularFile(candidate))
            {
                return new SkillFile(candidate, read(candidate));
            }
        }
        throw new AssertionError("The /react4j-ui skill file was not found, so the staleness guard cannot run (it fails closed, it never skips). Tried, in order:\n  "
                                 + String.join("\n  ", tried.stream()
                                                            .map(Path::toString)
                                                            .toList())
                                 + "\nSet -D" + OVERRIDE_PROPERTY + "=<path to SKILL.md> to point the guard at a copy.");
    }

    /**
     * The workspace root this skill belongs to: three levels above its directory when it sits at {@code <root>/.claude/skills/react4j-ui/SKILL.md}, else
     * the root of the fallback location.
     */
    Path workspaceRoot()
    {
        Path skillDirectory = this.path.getParent();
        if (skillDirectory != null && skillDirectory.getNameCount() >= 3 && ".claude".equals(nameAt(skillDirectory, 2)))
        {
            return skillDirectory.getParent()
                                 .getParent()
                                 .getParent();
        }
        return FALLBACK.getParent()
                       .getParent()
                       .getParent()
                       .getParent();
    }

    private static String nameAt(Path skillDirectory, int levelsUp)
    {
        Path current = skillDirectory;
        for (int level = 0; level < levelsUp && current != null; level++)
        {
            current = current.getParent();
        }
        return current == null || current.getFileName() == null ? ""
                : current.getFileName()
                         .toString();
    }

    private static String read(Path file)
    {
        try
        {
            return Files.readString(file, StandardCharsets.UTF_8);
        }
        catch (IOException e)
        {
            throw new UncheckedIOException("cannot read " + file, e);
        }
    }
}
