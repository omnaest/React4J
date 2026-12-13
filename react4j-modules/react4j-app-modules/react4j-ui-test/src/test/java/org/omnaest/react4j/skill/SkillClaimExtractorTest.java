package org.omnaest.react4j.skill;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/**
 * What counts as a claim: the extractor reads a skill text by the shape of its backticked tokens and of the calls in its Java block, and records what it does
 * not recognise instead of dropping it silently.
 */
public class SkillClaimExtractorTest
{
    private static List<SkillClaim> claimsOf(String skillText, ClaimKind kind)
    {
        return SkillClaimExtractor.extract(skillText)
                                  .claims()
                                  .stream()
                                  .filter(claim -> claim.kind() == kind)
                                  .collect(Collectors.toList());
    }

    @Test
    public void testATokenOfNoRecognisedShapeIsIgnoredAndRecorded()
    {
        String text = "A selector `.App[data-inflight-count=\"0\"]`, a tool `mcp__script-tool__script_run`, a word `main`, "
                      + "an environment path `%LOCALAPPDATA%\\ms-playwright` and `$env:TEMP`, and a build output `target/site/index.js`.";

        SkillClaimExtractor.Extraction extraction = SkillClaimExtractor.extract(text);

        assertEquals(List.of(), extraction.claims());
        assertEquals(6, extraction.ignored()
                                  .size(),
                     extraction.ignored()
                               .toString());
    }

    @Test
    public void testATypeANestedTypeAMemberAndAQualifiedConstantAreRead()
    {
        String text = "`Page`, `Page.Width`, `Form#addRange`, `UIComponentFactory#newPage()`, `Button.withAriaLabel`, `Heading.Level.H2`.";

        List<SkillClaim> claims = SkillClaimExtractor.extract(text)
                                                     .claims();

        assertEquals(List.of(ClaimKind.TYPE, ClaimKind.NESTED_TYPE, ClaimKind.MEMBER, ClaimKind.MEMBER, ClaimKind.MEMBER, ClaimKind.CONSTANT),
                     claims.stream()
                           .map(SkillClaim::kind)
                           .collect(Collectors.toList()));
        assertEquals("Page.Width", claims.get(1)
                                         .owner());
        assertEquals("Form", claims.get(2)
                                   .owner());
        assertEquals("addRange", claims.get(2)
                                       .member());
        assertEquals("newPage", claims.get(3)
                                      .member());
        assertEquals("Heading.Level", claims.get(5)
                                            .owner());
        assertEquals("H2", claims.get(5)
                                 .member());
    }

    @Test
    public void testABareConstantKeepsTheTypesNamedBeforeItNearestFirst()
    {
        String text = "| Intent | `Page.Width` |\n| one task | `NARROW` |\n";

        SkillClaim constant = claimsOf(text, ClaimKind.CONSTANT).get(0);

        assertEquals("NARROW", constant.member());
        assertEquals(null, constant.owner());
        assertEquals(List.of("Page.Width"), constant.precedingTypes());
    }

    @Test
    public void testACamelCaseWordIsAClaimOnlyWhereATypeIsNamedBeforeItOnItsLine()
    {
        String text = "Pass `executablePath` to the browser.\nThe `Stack` (`withGap`) spaces its children.\n";

        List<SkillClaim> claims = claimsOf(text, ClaimKind.BARE_METHOD);

        assertEquals(1, claims.size());
        assertEquals("withGap", claims.get(0)
                                      .member());
        assertEquals(List.of("Stack"), claims.get(0)
                                             .sameLineTypes());
    }

    @Test
    public void testAMethodWithParenthesesIsAClaimWhereverItStands()
    {
        List<SkillClaim> claims = claimsOf("Gets `withLabel(...)` and `newNativeHtml()`.", ClaimKind.BARE_METHOD);

        assertEquals(List.of("withLabel", "newNativeHtml"), claims.stream()
                                                                  .map(SkillClaim::member)
                                                                  .collect(Collectors.toList()));
    }

    @Test
    public void testAnAnnotationKeepsTheMembersItIsWrittenWith()
    {
        List<SkillClaim> claims = claimsOf("Marked `@Template(name, intent)`, found by `@Template(`.", ClaimKind.ANNOTATION);

        assertEquals(List.of("name", "intent"), claims.get(0)
                                                      .details());
        assertEquals("Template", claims.get(1)
                                       .owner());
        assertEquals(List.of(), claims.get(1)
                                      .details());
    }

    @Test
    public void testAClaudeMdFollowedByAQuotedHeadingIsAHeadingClaimAndBareClaudeMdKeepsThePathNamedBefore()
    {
        String text = "In `C:\\W\\workspace\\proj` see `CLAUDE.md`, \"Screen templates\". Also `react4j-core/CLAUDE.md`, \"Theme\". Not this `CLAUDE.md`.";

        List<SkillClaim> headings = claimsOf(text, ClaimKind.HEADING);

        assertEquals(2, headings.size());
        assertEquals("CLAUDE.md", headings.get(0)
                                          .owner());
        assertEquals("Screen templates", headings.get(0)
                                                 .member());
        assertEquals(List.of("C:\\W\\workspace\\proj"), headings.get(0)
                                                                .precedingPaths());
        assertEquals("react4j-core/CLAUDE.md", headings.get(1)
                                                       .owner());
        assertEquals("Theme", headings.get(1)
                                      .member());
    }

    @Test
    public void testAPathWithAPlaceholderSegmentIsAPathClaimAsWritten()
    {
        List<SkillClaim> paths = claimsOf("Screenshots under `C:\\W\\workspace\\docs\\templates\\<name>\\`.", ClaimKind.PATH);

        assertEquals(List.of("C:\\W\\workspace\\docs\\templates\\<name>\\"), paths.stream()
                                                                                  .map(SkillClaim::text)
                                                                                  .collect(Collectors.toList()));
    }

    @Test
    public void testCallsAndTypeReferencesInTheJavaBlockAreReadAndCommentsAndStringsAreNot()
    {
        String text = """
                ```java
                reactUI.addNewComponent(factory -> factory.newPage()
                        .withWidth(Page.Width.NARROW)   // .commentedOut(1)
                        .withTitle("x.insideString(1)")
                        .addAction(factory.newButton() /* .insideComment(2) */));
                ```
                """;

        SkillClaimExtractor.Extraction extraction = SkillClaimExtractor.extract(text);

        assertEquals(List.of("addNewComponent", "newPage", "withWidth", "withTitle", "addAction", "newButton"),
                     extraction.claims()
                               .stream()
                               .filter(claim -> claim.kind() == ClaimKind.METHOD_CALL)
                               .map(SkillClaim::member)
                               .collect(Collectors.toList()));
        assertTrue(extraction.claims()
                             .stream()
                             .allMatch(claim -> claim.kind() != ClaimKind.METHOD_CALL || claim.inCodeBlock()));
        SkillClaim constant = extraction.claims()
                                        .stream()
                                        .filter(claim -> claim.kind() == ClaimKind.CONSTANT)
                                        .findFirst()
                                        .orElseThrow();
        assertEquals("Page.Width", constant.owner());
        assertEquals("NARROW", constant.member());
        assertEquals(3, constant.line(), "the line is the line of the skill, counted through the fence");
    }

    @Test
    public void testAFenceOtherThanJavaIsNotReadAndIsRecorded()
    {
        SkillClaimExtractor.Extraction extraction = SkillClaimExtractor.extract("```powershell\nx.notAClaim(1)\n```\n");

        assertEquals(List.of(), extraction.claims());
        assertEquals(1, extraction.ignored()
                                  .size());
    }
}
