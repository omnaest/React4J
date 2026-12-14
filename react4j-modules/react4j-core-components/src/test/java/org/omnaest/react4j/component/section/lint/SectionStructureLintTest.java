package org.omnaest.react4j.component.section.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.page.internal.renderer.node.PageNode;
import org.omnaest.react4j.component.section.internal.renderer.node.SectionNode;
import org.omnaest.react4j.service.internal.nodes.CardNode;
import org.omnaest.react4j.service.internal.nodes.TextNode;

/**
 * Plan-372 K10d, AC1 for the test helper: it applies the same three predicates to the node JSON, and reports each rule for its case and not for the near
 * misses. The node types in the documents are the ones the real node classes write (read from them, not retyped), so a renamed type cannot leave the helper
 * silently matching nothing.
 */
public class SectionStructureLintTest
{
    private static final String PAGE    = new PageNode().getType();
    private static final String SECTION = new SectionNode().getType();
    private static final String CARD    = new CardNode().getType();
    private static final String TEXT    = new TextNode().getType();

    private static String node(String type, String extraFields, String... content)
    {
        return "{\"type\":\"" + type + "\"" + (extraFields.isEmpty() ? "" : "," + extraFields) + ",\"content\":[" + String.join(",", content) + "]}";
    }

    private static String section(int level, String role, String... content)
    {
        return node(SECTION, "\"level\":" + level + (role == null ? "" : ",\"role\":\"" + role + "\""), content);
    }

    private static String text()
    {
        return "{\"type\":\"" + TEXT + "\"}";
    }

    private static String card()
    {
        return "{\"type\":\"" + CARD + "\",\"content\":" + text() + "}";
    }

    private static String page(String... content)
    {
        return node(PAGE, "", content);
    }

    private static List<SectionLintRule> rules(String json)
    {
        return SectionStructureLint.findingsIn(json)
                                   .stream()
                                   .map(SectionStructureFinding::rule)
                                   .toList();
    }

    // ---- CARD_IN_SECTION

    @Test
    public void testACardDirectlyInASectionIsFoundAtTheCardsOwnPath()
    {
        List<SectionStructureFinding> findings = SectionStructureLint.findingsIn(page(section(1, null, text(), card())));

        assertEquals(List.of(SectionStructureFinding.of(SectionLintRule.CARD_IN_SECTION, "$/content/0/content/1")), findings);
        assertEquals(SectionLintRule.CARD_IN_SECTION.remedy(), findings.get(0)
                                                                       .remedy());
    }

    @Test
    public void testATextAndANestedSectionInASectionAreNotCardsInASection()
    {
        assertEquals(List.of(), rules(page(section(1, null, text(), section(2, null, text())))));
    }

    @Test
    public void testACardInAPageOrAroundASectionIsNotACardInASection()
    {
        assertEquals(List.of(), rules(page(card(), "{\"type\":\"" + CARD + "\",\"content\":" + section(1, null, text()) + "}")));
    }

    @Test
    public void testEveryCardOfASectionIsReportedSeparately()
    {
        assertEquals(List.of("$/content/0/content/0", "$/content/0/content/2"), SectionStructureLint.findingsIn(page(section(1, null, card(), text(), card())))
                                                                                                    .stream()
                                                                                                    .map(SectionStructureFinding::path)
                                                                                                    .toList());
    }

    // ---- SUMMARY_NOT_FIRST

    @Test
    public void testASummarySectionAfterAnotherBlockOfAPageIsFound()
    {
        List<SectionStructureFinding> findings = SectionStructureLint.findingsIn(page(text(), section(1, "SUMMARY", text())));

        assertEquals(List.of(SectionStructureFinding.of(SectionLintRule.SUMMARY_NOT_FIRST, "$/content/1")), findings);
    }

    @Test
    public void testASummarySectionAfterAnotherBlockOfASectionIsFound()
    {
        assertEquals(List.of(SectionLintRule.SUMMARY_NOT_FIRST), rules(page(section(1, null, text(), text(), section(2, "SUMMARY", text())))));
    }

    @Test
    public void testASummarySectionAsTheFirstBlockOfAPageOrASectionIsNotFound()
    {
        assertEquals(List.of(), rules(page(section(1, "SUMMARY", text()), section(1, null, section(2, "SUMMARY", text()), text()))));
    }

    @Test
    public void testASummarySectionInAnActionsListOrOutsideAParentHasNoFirstBlockToComeAfter()
    {
        String inActions = "{\"type\":\"" + PAGE + "\",\"actions\":[" + text() + "," + section(1, "SUMMARY", text()) + "],\"content\":[]}";
        assertEquals(List.of(), rules(inActions), "an actions list is no content list");
        assertEquals(List.of(), rules(section(1, "SUMMARY", text())), "a root section has no parent content");
    }

    @Test
    public void testASectionOfAnotherRoleAfterOtherBlocksIsNotFound()
    {
        assertEquals(List.of(), rules(page(text(), section(1, "GROUP", text()), section(1, "ASIDE", text()), section(1, null, text()))));
    }

    // ---- DEEPER_THAN_LEVEL_3

    @Test
    public void testLevelFourAndFiveAreFoundAndLevelThreeIsNot()
    {
        String json = page(section(1, null, section(2, null, section(3, null, section(4, null, section(5, null, text()))))));

        assertEquals(List.of(SectionStructureFinding.of(SectionLintRule.DEEPER_THAN_LEVEL_3, "$/content/0/content/0/content/0/content/0"),
                             SectionStructureFinding.of(SectionLintRule.DEEPER_THAN_LEVEL_3, "$/content/0/content/0/content/0/content/0/content/0")),
                     SectionStructureLint.findingsIn(json));
    }

    @Test
    public void testThreeLevelsAreClean()
    {
        assertEquals(List.of(), rules(page(section(1, null, section(2, null, section(3, null, text()))))));
    }

    // ---- the walk

    @Test
    public void testSectionsAreFoundWhereverTheyLieInTheDocumentAndFindingsComeInDocumentOrder()
    {
        String json = "{\"type\":\"HOMEPAGE\",\"body\":{\"type\":\"COMPOSITE\",\"elements\":[" + page(text(), section(1, "SUMMARY", card())) + "]}}";

        assertEquals(List.of("$/body/elements/0/content/1", "$/body/elements/0/content/1/content/0"), SectionStructureLint.findingsIn(json)
                                                                                                                           .stream()
                                                                                                                           .map(SectionStructureFinding::path)
                                                                                                                           .toList());
    }

    @Test
    public void testACleanScreenAndAScreenWithoutSectionsHaveNoFindings()
    {
        assertEquals(List.of(), rules(page(section(1, "SUMMARY", text()), section(1, null, text()))));
        assertEquals(List.of(), rules("{\"type\":\"HOMEPAGE\",\"body\":{\"type\":\"TEXT\"}}"));
        assertEquals(List.of(), rules("[]"));
        assertEquals(List.of(), rules("null"));
    }

    // ---- malformed input

    @Test
    public void testMalformedJsonThrowsAnIllegalArgumentException()
    {
        for (String malformed : new String[] {"{", "not json", "{\"type\":", "{} trailing", "[1,"})
        {
            assertThrows(IllegalArgumentException.class, () -> SectionStructureLint.findingsIn(malformed), malformed);
        }
    }

    @Test
    public void testANullOrBlankTextThrowsAnIllegalArgumentException()
    {
        assertThrows(IllegalArgumentException.class, () -> SectionStructureLint.findingsIn(null));
        assertThrows(IllegalArgumentException.class, () -> SectionStructureLint.findingsIn(""));
        assertThrows(IllegalArgumentException.class, () -> SectionStructureLint.findingsIn("   "));
    }

    @Test
    public void testTheMessageOfAMalformedDocumentSaysWhatWasWrong()
    {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> SectionStructureLint.findingsIn("{"));
        assertTrue(exception.getMessage()
                            .contains("not well-formed JSON"),
                   exception.getMessage());
    }
}
