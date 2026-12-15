package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Plan-372 K9-H: the pure part of {@link JLiteAxe}, with no browser: what an answer of axe becomes (a report, or a failure when axe returned no result
 * object), the JSON written beside a screenshot and the summary line of the test output. That a real axe run over a real page finds what it should is
 * {@code JLiteProviderIT}'s job.
 */
public class JLiteAxeTest
{
    private static final Map<String, Object> TITLE_VIOLATION  = Map.of("id", "document-title", "impact", "serious", "nodes", 1, "firstTarget", "html");
    private static final Map<String, Object> REGION_VIOLATION = Map.of("id", "region", "impact", "moderate", "nodes", 3, "firstTarget", "#a > .b");

    private static Map<String, Object> answer(List<Map<String, Object>> violations)
    {
        return Map.of("axeVersion", "4.7.0", "rulesPassed", 40, "violations", violations);
    }

    @Test
    public void testAnAnswerWithViolationsBecomesAReportThatKeepsEveryViolationOfEveryImpactInOrder()
    {
        JLiteAxe.Report report = JLiteAxe.parse(answer(List.of(TITLE_VIOLATION, REGION_VIOLATION)));

        assertEquals("4.7.0", report.axeVersion());
        assertEquals(40, report.rulesPassed());
        assertEquals(List.of(new JLiteAxe.Violation("document-title", "serious", 1, "html"), new JLiteAxe.Violation("region", "moderate", 3, "#a > .b")), report.violations());
        assertTrue(report.has("document-title"));
        assertTrue(!report.has("image-alt"));
    }

    @Test
    public void testNoResultObjectIsAFailureNotAnEmptyReport()
    {
        assertThrows(IllegalStateException.class, () -> JLiteAxe.parse(null));
        assertThrows(IllegalStateException.class, () -> JLiteAxe.parse("axe did not answer"));
        assertThrows(IllegalStateException.class, () -> JLiteAxe.parse(Map.of("axeVersion", "4.7.0")));
        assertThrows(IllegalStateException.class, () -> JLiteAxe.parse(Map.of("violations", "none")));
    }

    @Test
    public void testAnEmptyListOfViolationsIsACleanReportAndNotAFailure()
    {
        JLiteAxe.Report report = JLiteAxe.parse(answer(List.of()));

        assertEquals(List.of(), report.violations());
        assertEquals(40, report.rulesPassed());
    }

    @Test
    public void testTheJsonHoldsTheCaptureAndEveryViolationWithIdImpactNodesAndFirstTarget() throws Exception
    {
        String json = JLiteAxe.parse(answer(List.of(TITLE_VIOLATION, REGION_VIOLATION)))
                              .toJson("org.omnaest.react4j.jlite.abc.SetupScreen", 400, 900);

        JsonNode document = new ObjectMapper().readTree(json);
        assertEquals("org.omnaest.react4j.jlite.abc.SetupScreen", document.get("screen")
                                                                          .asText());
        assertEquals(400, document.get("width")
                                  .asInt());
        assertEquals(900, document.get("height")
                                  .asInt());
        assertEquals("light", document.get("colorScheme")
                                      .asText());
        assertEquals("4.7.0", document.get("axeVersion")
                                      .asText());
        assertEquals(2, document.get("violationCount")
                                .asInt());
        JsonNode violations = document.get("violations");
        assertEquals(2, violations.size());
        assertEquals("document-title", violations.get(0)
                                                 .get("id")
                                                 .asText());
        assertEquals("serious", violations.get(0)
                                          .get("impact")
                                          .asText());
        assertEquals(1, violations.get(0)
                                  .get("nodes")
                                  .asInt());
        assertEquals("html", violations.get(0)
                                       .get("firstTarget")
                                       .asText());
        assertEquals("region", violations.get(1)
                                         .get("id")
                                         .asText());
        assertEquals(3, violations.get(1)
                                  .get("nodes")
                                  .asInt());
        assertEquals("#a > .b", violations.get(1)
                                          .get("firstTarget")
                                          .asText());
    }

    @Test
    public void testACleanCaptureWritesAnEmptyListAndACountOfZero() throws Exception
    {
        JsonNode document = new ObjectMapper().readTree(JLiteAxe.parse(answer(List.of()))
                                                                .toJson("a.b.C", 1280, 900));

        assertEquals(0, document.get("violationCount")
                                .asInt());
        assertTrue(document.get("violations")
                           .isArray());
        assertEquals(0, document.get("violations")
                                .size());
    }

    @Test
    public void testTheSummaryLineNamesTheCaptureTheCountAndEveryViolationWithItsImpactAndNodes()
    {
        assertEquals("JLITE-AXE a.b.C 1280x900 light: 2 violations: serious document-title (1 node), moderate region (3 nodes)",
                     JLiteAxe.parse(answer(List.of(TITLE_VIOLATION, REGION_VIOLATION)))
                             .summaryLine("a.b.C", 1280, 900));
        assertEquals("JLITE-AXE a.b.C 400x900 light: 1 violation: serious document-title (1 node)", JLiteAxe.parse(answer(List.of(TITLE_VIOLATION)))
                                                                                                            .summaryLine("a.b.C", 400, 900));
        assertEquals("JLITE-AXE a.b.C 400x900 light: 0 violations (axe 4.7.0, 40 rules passed)", JLiteAxe.parse(answer(List.of()))
                                                                                                         .summaryLine("a.b.C", 400, 900));
    }
}
