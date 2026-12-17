package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Brief;
import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Outcome;
import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Result;
import org.omnaest.react4j.browser.jlite.JLiteRubricReport.Aggregate;
import org.omnaest.react4j.browser.jlite.JLiteRubricReport.Combination;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Plan-372 K9-O: how the outcomes of the twelve checks add up to a verdict per check and a program score per screen, and what the written document holds.
 * No browser: the outcomes are given.
 */
public class JLiteRubricReportTest
{
    private static final String SCREEN = "org.omnaest.react4j.jlite.abc.VaultSetupScreen";

    private static Outcome outcome(String id, Result result)
    {
        return Outcome.of(id, result, id + " " + result + " evidence");
    }

    private static Combination combination(JLiteLook look, int width)
    {
        return Combination.of(look, width);
    }

    @Test
    public void testACheckPassesOnlyIfItPassesInEveryCombinationItAppliesToAndTheFailingOnesAreListed()
    {
        JLiteRubricReport report = new JLiteRubricReport(SCREEN, Brief.SETUP);
        report.add(combination(JLiteLook.MODERN_LIGHT, 1280), List.of(outcome("C2", Result.PASS), outcome("C3", Result.N_A)));
        report.add(combination(JLiteLook.MODERN_LIGHT, 400), List.of(outcome("C2", Result.PASS), outcome("C3", Result.PASS)));
        report.add(combination(JLiteLook.TABLER_DARK, 1280), List.of(outcome("C2", Result.FAIL), outcome("C3", Result.N_A)));
        report.add(combination(JLiteLook.TABLER_DARK, 400), List.of(outcome("C2", Result.PASS), outcome("C3", Result.PASS)));

        Aggregate c2 = report.aggregate("C2");
        Aggregate c3 = report.aggregate("C3");

        assertEquals(Result.FAIL, c2.result());
        assertEquals(List.of("tabler-dark@1280"), c2.failingCombinations());
        assertEquals(3, c2.passedCombinations());
        assertEquals(4, c2.applicableCombinations());
        assertEquals(Result.PASS, c3.result(), "the combinations where C3 does not apply are left out");
        assertEquals(2, c3.applicableCombinations());
    }

    @Test
    public void testACheckThatAppliesNowhereIsNotApplicableAndAnAbsentCheckToo()
    {
        JLiteRubricReport report = new JLiteRubricReport(SCREEN, Brief.SETUP);
        report.add(combination(JLiteLook.MODERN_LIGHT, 1280), List.of(outcome("C6", Result.N_A)));
        report.add(combination(JLiteLook.MODERN_LIGHT, 400), List.of(outcome("C6", Result.N_A)));

        assertEquals(Result.N_A, report.aggregate("C6").result());
        assertEquals(Result.N_A, report.aggregate("C9").result(), "no outcome at all is not a pass");
    }

    @Test
    public void testTheProgramScoreIsPassedOverApplicableAndNeverCountsTheMeasurement()
    {
        JLiteRubricReport report = new JLiteRubricReport("org.omnaest.react4j.jlite.abc.PartnerManagementScreen", Brief.MASTER_DETAIL);
        report.add(combination(JLiteLook.MODERN_LIGHT, 1280), List.of(outcome("C1", Result.PASS), outcome("C2", Result.FAIL), outcome("C5", Result.N_A), outcome("C7", Result.MEASURED),
                                                                      outcome("C9", Result.PASS)));

        assertEquals(2, report.passedChecks());
        assertEquals(3, report.applicableChecks(), "C1, C2 and C9 applied; C5 is N_A and C7 is a measurement");
        assertEquals(2.0 / 3.0, report.score(), 1e-9);
        assertEquals(Result.MEASURED, report.aggregate("C7").result());
    }

    @Test
    public void testAScreenOnWhichNothingAppliedHasNoScoreRatherThanAPerfectOne()
    {
        JLiteRubricReport report = new JLiteRubricReport(SCREEN, Brief.UNKNOWN);
        report.add(combination(JLiteLook.MODERN_LIGHT, 1280), List.of(outcome("C1", Result.N_A)));

        assertEquals(0, report.applicableChecks());
        assertTrue(Double.isNaN(report.score()));
    }

    @Test
    public void testTheDocumentHoldsEveryCheckWithItsRubricLinesResultsPerCombinationAndEvidence() throws Exception
    {
        JLiteRubricReport report = new JLiteRubricReport(SCREEN, Brief.SETUP);
        report.add(combination(JLiteLook.MODERN_LIGHT, 1280), List.of(new Outcome("C7", Result.MEASURED, "5 columns", Map.of("columns", 5)), outcome("C12", Result.PASS)));
        report.add(combination(JLiteLook.TABLER_DARK, 400), List.of(outcome("C12", Result.FAIL)));

        JsonNode document = new ObjectMapper().readTree(report.toJson());

        assertEquals("abc", document.get("code")
                                    .asText());
        assertEquals("SETUP", document.get("brief")
                                      .asText());
        assertEquals(List.of("modern-light@1280", "tabler-dark@400"), new ObjectMapper().convertValue(document.get("combinations"), List.class));
        assertEquals(13, document.get("checks")
                                 .size(),
                     "all twelve checks and the C9v1 measurement are written, also those that never ran");
        JsonNode c7 = document.get("checks")
                              .get(6);
        assertEquals("C7", c7.get("id")
                             .asText());
        assertEquals("measurement", c7.get("role")
                                      .asText());
        assertEquals(List.of(1), new ObjectMapper().convertValue(c7.get("rubricLines"), List.class));
        assertEquals("5 columns", c7.get("results")
                                    .get("modern-light@1280")
                                    .get("evidence")
                                    .asText());
        assertEquals(5, c7.get("results")
                          .get("modern-light@1280")
                          .get("data")
                          .get("columns")
                          .asInt());
        JsonNode c12 = document.get("checks")
                               .get(12);
        assertEquals("C12", c12.get("id")
                               .asText());
        assertEquals("pass bar", c12.get("role")
                                    .asText());
        assertEquals("FAIL", c12.get("aggregate")
                                .asText());
        assertEquals(List.of("tabler-dark@400"), new ObjectMapper().convertValue(c12.get("failingCombinations"), List.class));
        assertEquals(1, document.get("program")
                                .get("applicable")
                                .asInt());
    }

    /**
     * Plan-372 section 39: C9 v1 stays in the document as a separate measurement beside C9 v2, so that old and new results can be compared, and it never counts
     * in the program score. It would fail on the report as it was: the document held no C9v1.
     */
    @Test
    public void testTheFirstWordingOfC9IsKeptAsAMeasurementBesideTheNewOneAndNeverScores() throws Exception
    {
        JLiteRubricReport report = new JLiteRubricReport("org.omnaest.react4j.jlite.abc.PumpDashboardScreen", Brief.DASHBOARD);
        report.add(combination(JLiteLook.MODERN_LIGHT, 1280), List.of(outcome("C9", Result.PASS), outcome("C9v1", Result.FAIL)));

        JsonNode document = new ObjectMapper().readTree(report.toJson());
        JsonNode c9 = document.get("checks")
                              .get(8);
        JsonNode c9v1 = document.get("checks")
                                .get(9);

        assertEquals("C9", c9.get("id")
                             .asText());
        assertEquals("scored", c9.get("role")
                                 .asText());
        assertEquals("PASS", c9.get("aggregate")
                               .asText());
        assertEquals("C9v1", c9v1.get("id")
                                 .asText());
        assertEquals("measurement", c9v1.get("role")
                                        .asText());
        assertEquals("FAIL", c9v1.get("aggregate")
                                 .asText(),
                     "the v1 verdict is kept as it was");
        assertEquals(1, report.passedChecks());
        assertEquals(1, report.applicableChecks(), "C9v1 is not scored: v1 failing does not lower the score");
    }

    @Test
    public void testTheSummaryLineNamesTheScoreEveryVerdictAndTheFailingCombinations()
    {
        JLiteRubricReport report = new JLiteRubricReport(SCREEN, Brief.SETUP);
        report.add(combination(JLiteLook.MODERN_LIGHT, 400), List.of(outcome("C4", Result.FAIL), outcome("C9", Result.PASS)));

        String line = report.summaryLine();

        assertTrue(line.startsWith("JLITE-CHECKS abc SETUP program score 1/2"), line);
        assertTrue(line.contains("C4 FAIL") && line.contains("C9 PASS"), line);
        assertTrue(line.contains("failing: C4 in modern-light@400"), line);
    }

    @Test
    public void testACombinationRecordedTwiceOrAnUnknownCheckIsRefused()
    {
        JLiteRubricReport report = new JLiteRubricReport(SCREEN, Brief.SETUP);
        report.add(combination(JLiteLook.MODERN_LIGHT, 1280), List.of(outcome("C1", Result.PASS)));

        assertThrows(IllegalArgumentException.class, () -> report.add(combination(JLiteLook.MODERN_LIGHT, 1280), List.of(outcome("C1", Result.PASS))));
        assertThrows(IllegalArgumentException.class, () -> report.add(combination(JLiteLook.MODERN_LIGHT, 400), List.of(outcome("C99", Result.PASS))));
    }

    @Test
    public void testTheBriefOfAScreenIsTheSimpleNameOfItsClass()
    {
        assertEquals(Brief.SETUP, Brief.of("org.omnaest.react4j.jlite.jkq.VaultSetupScreen"));
        assertEquals(Brief.MASTER_DETAIL, Brief.of("org.omnaest.react4j.jlite.jtp.PartnerManagementScreen"));
        assertEquals(Brief.DASHBOARD, Brief.of("org.omnaest.react4j.jlite.kxe.PumpDashboardScreen"));
        assertEquals(Brief.UNKNOWN, Brief.of("org.omnaest.react4j.jlite.sample.SampleScreen"));
        assertEquals(Brief.UNKNOWN, Brief.of("NoPackage"));
    }

    @Test
    public void testTheFourLooksAreTheTwoPresetsInLightAndDarkAndOnlyTheDefaultNeedsNoProfile()
    {
        assertEquals(4, JLiteLook.values().length);
        assertEquals(List.of("modern-light", "modern-dark", "tabler-light", "tabler-dark"), java.util.Arrays.stream(JLiteLook.values())
                                                                                                            .map(JLiteLook::label)
                                                                                                            .toList());
        assertEquals(null, JLiteLook.MODERN_LIGHT.profile());
        assertEquals("theme-tabler-dark", JLiteLook.TABLER_DARK.profile());
        assertEquals("theme-tabler", JLiteLook.TABLER_LIGHT.profile());
        assertEquals("theme-dark", JLiteLook.MODERN_DARK.profile());
        for (JLiteLook look : JLiteLook.values())
        {
            assertEquals(look.profile() == null, look.configuration() == null, look.label());
        }
    }
}
