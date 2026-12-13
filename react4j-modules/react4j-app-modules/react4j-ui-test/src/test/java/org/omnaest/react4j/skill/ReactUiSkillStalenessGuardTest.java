package org.omnaest.react4j.skill;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/**
 * Plan-372 E1-G, the staleness guard of the {@code /react4j-ui} skill ({@code .claude/skills/react4j-ui/SKILL.md}). The skill is a cookbook that names Java
 * types, members and constants, packages, an annotation, workspace paths, a {@code CLAUDE.md} section and method calls. When the code moves and the skill no
 * longer matches, this test goes red and names the stale claim and what it expected.
 * <p>
 * <b>A red guard means the skill has to be updated by someone allowed to edit it. It does not mean the guard is relaxed.</b> Skills are user-owned (RULES.md,
 * Skills boundary), so an implementer who meets a red guard reports the stale claim and does not edit the skill. Where the skill is read from is
 * {@link SkillFile}; what counts as a claim is {@link SkillClaimExtractor}; how each is verified is {@link SkillClaimChecker}.
 * <p>
 * The test cannot go inert in two ways: {@link #FLOORS} fail it if the extraction yields too few resolved claims of a kind, and
 * {@link #testASkillNamingMissingThingsIsReportedStale()} with {@link #testEachKindOfClaimIsReportedStaleWhenItNamesSomethingMissing()} feed the same
 * checker synthetic skills naming things that do not exist and demand that it reports them.
 */
public class ReactUiSkillStalenessGuardTest
{
    private static final String               SCANNED_ROOT = "org.omnaest.react4j";

    /**
     * The least number of RESOLVED claims of each kind that today's skill yields. Today's skill yields, per kind: TYPE 43, NESTED_TYPE 5, MEMBER 35, CONSTANT
     * 25, ANNOTATION 2, PACKAGE 2, PATH 8, HEADING 2, PROJECT 1, BARE_METHOD 12, METHOD_CALL 17 (with the interim recipes section of 2026-12-12). The floors are about 60 per cent of that (a kind with one or
     * two claims keeps a floor of one): low enough that an ordinary edit of the skill never touches them, high enough that an extractor that stopped
     * recognising a kind, or half of one, fails here instead of passing with nothing checked. Every kind has a floor; a kind without one would guard nothing.
     */
    private static final Map<ClaimKind, Long> FLOORS       = new EnumMap<>(ClaimKind.class);
    static
    {
        FLOORS.put(ClaimKind.TYPE, 26L);
        FLOORS.put(ClaimKind.NESTED_TYPE, 3L);
        FLOORS.put(ClaimKind.MEMBER, 21L);
        FLOORS.put(ClaimKind.CONSTANT, 15L);
        FLOORS.put(ClaimKind.ANNOTATION, 1L);
        FLOORS.put(ClaimKind.PACKAGE, 1L);
        FLOORS.put(ClaimKind.PATH, 5L);
        FLOORS.put(ClaimKind.HEADING, 1L);
        FLOORS.put(ClaimKind.PROJECT, 1L);
        FLOORS.put(ClaimKind.BARE_METHOD, 7L);
        FLOORS.put(ClaimKind.METHOD_CALL, 10L);
    }

    private record StaleCase(String description, String skillText, String failureMustName) {
    }

    private final SkillFile skill = SkillFile.locate();

    private SkillClaimChecker checker()
    {
        return new SkillClaimChecker(ClassIndex.ofClasspath(SCANNED_ROOT), this.skill.workspaceRoot());
    }

    private List<String> failuresOf(String skillText)
    {
        return this.checker()
                   .check(SkillClaimExtractor.extract(skillText)
                                             .claims())
                   .failures();
    }

    @Test
    public void testEveryClaimOfTheSkillResolvesAgainstTheCodeAndTheWorkspace()
    {
        SkillClaimExtractor.Extraction extraction = SkillClaimExtractor.extract(this.skill.text());

        SkillClaimChecker.Result result = this.checker()
                                              .check(extraction.claims());

        assertTrue(result.failures()
                         .isEmpty(),
                   "The /react4j-ui skill (" + this.skill.path() + ") names things that no longer exist. Update the skill (it is user-owned: report this, do not "
                                     + "relax the guard):\n  " + String.join("\n  ", result.failures()));
    }

    @Test
    public void testTheExtractionYieldsAtLeastTheFloorOfResolvedClaimsPerKind()
    {
        SkillClaimExtractor.Extraction extraction = SkillClaimExtractor.extract(this.skill.text());

        SkillClaimChecker.Result result = this.checker()
                                              .check(extraction.claims());

        assertEquals(List.of(), List.of(ClaimKind.values())
                                    .stream()
                                    .filter(kind -> !FLOORS.containsKey(kind))
                                    .collect(Collectors.toList()),
                     "every kind of claim needs a floor");
        List<String> belowFloor = FLOORS.entrySet()
                                        .stream()
                                        .filter(floor -> result.resolved(floor.getKey()) < floor.getValue())
                                        .map(floor -> floor.getKey() + ": resolved " + result.resolved(floor.getKey()) + ", floor " + floor.getValue())
                                        .collect(Collectors.toList());
        assertTrue(belowFloor.isEmpty(),
                   "Too few claims were extracted and resolved, so the extraction may have stopped seeing the skill (resolved per kind " + result.resolved()
                                         + ", total per kind " + result.total() + "). Below floor: " + belowFloor + ". Tokens the extractor ignored: " + extraction.ignored());
    }

    /** The permanent negative control: the same checker, a synthetic skill with real claims and three stale ones. */
    @Test
    public void testASkillNamingMissingThingsIsReportedStale()
    {
        String syntheticSkill = """
                # Synthetic skill

                Real: `Form#addRange`, and `Page.Width.NARROW`, and `C:\\W\\workspace\\.claude\\skills\\react4j-ui\\SKILL.md`.
                Stale member: `Form#addFoo`.
                Stale nested constant: `Page.Width.NOT_A_WIDTH`.
                Stale path: `C:\\W\\workspace\\React4J\\this-directory-does-not-exist\\file.md`.
                """;

        List<String> failures = this.failuresOf(syntheticSkill);

        String report = String.join("\n", failures);
        assertEquals(3, failures.size(), "exactly the three stale claims, and none of the real ones, must be reported:\n" + report);
        assertTrue(failures.stream()
                           .anyMatch(failure -> failure.contains("`Form#addFoo`") && failure.contains("'addFoo'")),
                   report);
        assertTrue(failures.stream()
                           .anyMatch(failure -> failure.contains("`Page.Width.NOT_A_WIDTH`") && failure.contains("NOT_A_WIDTH")),
                   report);
        assertTrue(failures.stream()
                           .anyMatch(failure -> failure.contains("this-directory-does-not-exist") && failure.contains("to exist")),
                   report);
        assertFalse(report.contains("`Form#addRange`") || report.contains("`Page.Width.NARROW`") || report.contains("`C:\\W\\workspace\\.claude"),
                    "real claims must not be reported:\n" + report);
    }

    /** One synthetic stale claim per way the extractor reads a claim, so that no kind is only ever seen passing. */
    @Test
    public void testEachKindOfClaimIsReportedStaleWhenItNamesSomethingMissing()
    {
        List<StaleCase> cases = List.of(new StaleCase("a type", "A type: `NoSuchScreenWidget`.", "NoSuchScreenWidget"),
                                        new StaleCase("a nested type", "A nested type: `Page.NoSuchNested`.", "NoSuchNested"),
                                        new StaleCase("a constant of a named enum", "The enum `Page.Width`, then `NO_SUCH_WIDTH`.", "NO_SUCH_WIDTH"),
                                        new StaleCase("a bare constant with no enum before it", "A constant on its own: `NO_ENUM_BEFORE_ME`.", "NO_ENUM_BEFORE_ME"),
                                        new StaleCase("an annotation member", "An annotation: `@Template(name, noSuchMember)`.", "noSuchMember"),
                                        new StaleCase("a package", "A package: `org.omnaest.react4j.nosuchpackage`.", "nosuchpackage"),
                                        new StaleCase("a project", "A project: `react4j-no-such-project`.", "react4j-no-such-project"),
                                        new StaleCase("a project-relative path", "A path: `react4j-ui-test/src/no-such-directory`.", "no-such-directory"),
                                        new StaleCase("a section heading", "A section: `react4j-ui-test/CLAUDE.md`, \"A section that does not exist\".",
                                                      "A section that does not exist"),
                                        new StaleCase("a method of the type named before it on its line", "The type `Page` (`withNoSuchThing(...)`).",
                                                      "withNoSuchThing"),
                                        new StaleCase("a method with no owner", "A method: `withNoSuchLabel(...)`.", "withNoSuchLabel"),
                                        new StaleCase("a method called in an inline expression", "An expression: `onClick(x -> x.addNoSuchInline(1))`.",
                                                      "addNoSuchInline"),
                                        new StaleCase("a method called in the java block",
                                                      "```java\nreactUI.addNewComponent(factory -> factory.newPage().addNoSuchBlockCall(1));\n```\n",
                                                      "addNoSuchBlockCall"));

        for (StaleCase staleCase : cases)
        {
            List<String> failures = this.failuresOf(staleCase.skillText());

            assertTrue(failures.stream()
                               .anyMatch(failure -> failure.contains(staleCase.failureMustName())),
                       "a stale claim of this sort must be reported (" + staleCase.description() + "), got " + failures);
        }
    }
}
