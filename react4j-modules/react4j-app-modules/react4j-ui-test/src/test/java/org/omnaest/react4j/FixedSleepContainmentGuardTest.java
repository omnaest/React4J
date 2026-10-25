package org.omnaest.react4j;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Guard for the defect class "a browser test must wait on an observable settled state, never on a fixed sleep"
 * (kanban 98b80c68; the class is recorded in KanbanBoardServer's CLAUDE.md, three occurrences there). Playwright's
 * fixed-delay call is the only way a browser test in this module can sleep, so the guard is a source-text scan: it
 * fails, naming file and line, on every call to it under {@code src/test/java} that is not on the reasoned
 * {@link #ALLOWED} list.
 * <p>
 * The fix a failure asks for is almost never an allowlist entry: wait on an observable state with
 * {@code org.omnaest.react4j.test.BrowserSettleUtils} (a settled modal, React4J in-flight idle, a stable scroll or
 * element position, no running animation, or a bounded poll of any condition), or on Playwright's own auto-waiting.
 * Allowlist a site only where wall-clock time passing is itself the subject of the test, and say why.
 * <p>
 * An absence-asserting scan returns clean whether it looked at everything or at nothing. Instruments against that: a
 * denominator (files and {@code *IT} classes the walk saw), an allowlist whose every entry must still match its
 * file's exact call count (a stale entry fails), and control tests that plant a call in a temporary tree and require
 * the scan to name it. The control that matters most - one planted call in a REAL IT, this test red naming it - cannot
 * be automated (a test must not edit production sources) and was performed by hand by the slice that added this.
 */
class FixedSleepContainmentGuardTest
{
    private static final Path                   SRC_TEST_JAVA    = Path.of("src", "test", "java");

    /** Built by concatenation so that this file never contains the token itself and cannot trip its own scan. */
    private static final String                 FIXED_DELAY_CALL = "waitFor" + "Timeout(";

    /**
     * A site that may keep a fixed delay: path relative to {@code src/test/java}, exact number of calls, and why
     * wall-clock time is the subject.
     */
    private static final Map<String, Allowance> ALLOWED          = Map.of("org/omnaest/react4j/browser/DragDropRoundTripIT.java",
                                                                          new Allowance(1,
                                                                                        "a NEGATIVE proof: picking a card up must fire zero /ui/event requests. There is no event to wait for - "
                                                                                           + "the window has to pass for an absent request to be meaningful"),
                                                                          "org/omnaest/react4j/browser/ClipboardCopyButtonRoundTripIT.java",
                                                                          new Allowance(1,
                                                                                        "waits out the component's own clear-after timeout (CLEAR_AFTER_DURATION_SECONDS): the clipboard is "
                                                                                           + "cleared by a timer, so the configured duration must elapse before 'empty again' means anything"));

    record Allowance(int count, String reason) {
    }

    record Scan(int filesScanned, int itFilesScanned, Map<String, List<Integer>> callLinesByFile) {
    }

    @Test
    void noBrowserTestWaitsOnAFixedDelayUnlessItIsAllowlistedWithAReason() throws IOException
    {
        Scan scan = scan(SRC_TEST_JAVA);

        List<String> problems = problems(scan, ALLOWED);

        assertTrue(problems.isEmpty(), () -> "fixed-delay calls outside the allowlist (wait on an observable state instead, see this class's javadoc):\n  "
                                             + String.join("\n  ", problems));
    }

    @Test
    void theScanRootIsAliveAndCoversTheBrowserITs() throws IOException
    {
        Scan scan = scan(SRC_TEST_JAVA);

        assertTrue(scan.filesScanned() >= 30, "denominator: expected a realistic number of test sources under " + SRC_TEST_JAVA + ", the walk found "
                                              + scan.filesScanned() + " - a dead scan root would make the verdict above meaningless");
        assertTrue(scan.itFilesScanned() >= 15, "denominator: expected the browser IT classes under " + SRC_TEST_JAVA + ", the walk found only "
                                                + scan.itFilesScanned());
    }

    @Test
    void everyAllowlistEntryNamesAReasonAndAPositiveCount()
    {
        for (Map.Entry<String, Allowance> entry : ALLOWED.entrySet())
        {
            assertFalse(entry.getValue()
                             .reason()
                             .isBlank(),
                        "allowlist entry " + entry.getKey() + " has no reason");
            assertTrue(entry.getValue()
                            .count() > 0,
                       "allowlist entry " + entry.getKey() + " has a non-positive count");
        }
    }

    @Test
    void control_aPlantedCallIsReportedByFileAndLine(@TempDir Path root) throws IOException
    {
        write(root.resolve("pkg/PlantedIT.java"), "class PlantedIT {\n    void t(Object page) {\n        page." + FIXED_DELAY_CALL + "1);\n    }\n}\n");
        write(root.resolve("pkg/CleanIT.java"), "class CleanIT {\n}\n");

        List<String> problems = problems(scan(root), Map.of());

        assertEquals(1, problems.size(), "exactly the planted call must be reported, got " + problems);
        assertTrue(problems.get(0)
                           .contains("pkg/PlantedIT.java:3"),
                   "the report must name the file and the 1-based line of the planted call: " + problems);
    }

    @Test
    void control_anAllowlistedCallPassesOnlyWhileItsCountIsExact(@TempDir Path root) throws IOException
    {
        write(root.resolve("pkg/TimedIT.java"), "class TimedIT {\n    void t(Object p) {\n        p." + FIXED_DELAY_CALL + "5);\n    }\n}\n");

        assertTrue(problems(scan(root), Map.of("pkg/TimedIT.java", new Allowance(1, "wall-clock is the subject"))).isEmpty(),
                   "an exact allowlisted count must pass");
        assertFalse(problems(scan(root), Map.of("pkg/TimedIT.java", new Allowance(2, "stale count"))).isEmpty(),
                    "an allowlist count above the real count is stale and must fail");
        assertFalse(problems(scan(root), Map.of("pkg/TimedIT.java", new Allowance(0, "zero"))).isEmpty(),
                    "an allowlist count below the real count must fail (the extra call is unallowlisted)");
        assertFalse(problems(scan(root), Map.of("pkg/TimedIT.java", new Allowance(1, " "))).isEmpty(), "a blank reason must fail");
        assertFalse(problems(scan(root), Map.of("pkg/MissingIT.java", new Allowance(1, "file is gone"))).isEmpty(),
                    "an allowlist entry for a file that does not exist (or has no call) is stale and must fail");
    }

    private static List<String> problems(Scan scan, Map<String, Allowance> allowed)
    {
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, List<Integer>> hit : scan.callLinesByFile()
                                                        .entrySet())
        {
            Allowance allowance = allowed.get(hit.getKey());
            if (allowance == null)
            {
                for (int line : hit.getValue())
                {
                    problems.add(hit.getKey() + ":" + line + " - fixed-delay call, not allowlisted");
                }
            }
            else if (hit.getValue()
                        .size() != allowance.count())
            {
                problems.add(hit.getKey() + " - allowlisted for " + allowance.count() + " call(s) but has " + hit.getValue()
                                                                                                                 .size()
                             + " at lines " + hit.getValue());
            }
        }
        for (Map.Entry<String, Allowance> entry : allowed.entrySet())
        {
            if (entry.getValue()
                     .reason()
                     .isBlank())
            {
                problems.add(entry.getKey() + " - allowlist entry has no reason");
            }
            if (!scan.callLinesByFile()
                     .containsKey(entry.getKey()))
            {
                problems.add(entry.getKey() + " - stale allowlist entry: the file has no fixed-delay call (or does not exist)");
            }
        }
        return problems;
    }

    private static Scan scan(Path root) throws IOException
    {
        Map<String, List<Integer>> callLinesByFile = new TreeMap<>();
        int files = 0;
        int itFiles = 0;
        List<Path> javaFiles;
        try (Stream<Path> stream = Files.walk(root))
        {
            javaFiles = stream.filter(Files::isRegularFile)
                              .filter(path -> path.toString()
                                                  .endsWith(".java"))
                              .toList();
        }
        for (Path file : javaFiles)
        {
            files++;
            if (file.getFileName()
                    .toString()
                    .endsWith("IT.java"))
            {
                itFiles++;
            }
            List<String> lines = Files.readAllLines(file);
            List<Integer> hits = new ArrayList<>();
            for (int i = 0; i < lines.size(); i++)
            {
                if (lines.get(i)
                         .contains(FIXED_DELAY_CALL))
                {
                    hits.add(i + 1);
                }
            }
            if (!hits.isEmpty())
            {
                callLinesByFile.put(root.relativize(file)
                                        .toString()
                                        .replace('\\', '/'),
                                    hits);
            }
        }
        return new Scan(files, itFiles, callLinesByFile);
    }

    private static void write(Path file, String content) throws IOException
    {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
