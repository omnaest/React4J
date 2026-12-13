package org.omnaest.react4j.skill;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds project directories by name below the workspace root, so a skill path written project-relative ({@code react4j-ui-test/CLAUDE.md}) resolves wherever
 * the project sits in the module tree, with no module path kept in the test. The walk is bounded in depth and never enters source, build output, dependency
 * or hidden directories.
 */
final class WorkspaceDirectories
{
    private static final int         MAX_DEPTH = 5;
    private static final Set<String> SKIPPED   = Set.of("src", "target", "node_modules", "build", "dist");

    private final Path               root;
    private Map<String, List<Path>>  byName;

    WorkspaceDirectories(Path root)
    {
        this.root = root;
    }

    /** Every directory of that name within the depth bound, shallowest first. */
    List<Path> find(String directoryName)
    {
        if (this.byName == null)
        {
            this.byName = this.walk();
        }
        return this.byName.getOrDefault(directoryName, List.of());
    }

    private Map<String, List<Path>> walk()
    {
        Map<String, List<Path>> found = new HashMap<>();
        Deque<Path> queue = new ArrayDeque<>();
        Deque<Integer> depths = new ArrayDeque<>();
        queue.add(this.root);
        depths.add(0);
        while (!queue.isEmpty())
        {
            Path directory = queue.poll();
            int depth = depths.poll();
            if (depth >= MAX_DEPTH)
            {
                continue;
            }
            try (DirectoryStream<Path> children = Files.newDirectoryStream(directory, Files::isDirectory))
            {
                for (Path child : children)
                {
                    String name = child.getFileName()
                                       .toString();
                    if (name.startsWith(".") || SKIPPED.contains(name))
                    {
                        continue;
                    }
                    found.computeIfAbsent(name, key -> new ArrayList<>())
                         .add(child);
                    queue.add(child);
                    depths.add(depth + 1);
                }
            }
            catch (IOException e)
            {
                // an unreadable directory simply holds no project of that name
            }
        }
        return found;
    }
}
