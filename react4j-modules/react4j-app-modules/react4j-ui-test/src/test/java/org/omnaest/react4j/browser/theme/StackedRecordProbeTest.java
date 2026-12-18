package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Plan-372 K9 fix round 3: {@link StackedRecordProbe#violations} and the pure checks of {@link ContentFitChecks}, shown able to pass and to fail on synthetic
 * measurements (testing P13), without a browser.
 */
public class StackedRecordProbeTest
{
    private static Map<String, Object> field(String title, double top, double bottom, double ddWidth, double dtWidth, double lines)
    {
        return Map.of("title", title, "top", top, "bottom", bottom, "left", 0, "ddWidth", ddWidth, "dtWidth", dtWidth, "ddLines", lines, "text", title + " value", "classes", "col");
    }

    private static Map<String, Object> record(double content, Map<String, Object>... fields)
    {
        return Map.of("contentWidth", content, "fields", List.of(fields));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asDeclared(double content)
    {
        return record(content, field("City", 0, 40, content * 0.49, content * 0.49, 1), field("Status", 0, 40, content * 0.49, content * 0.49, 1),
                      field("Email", 40, 80, content, content, 1));
    }

    @Test
    public void testARecordAsDeclaredHasNoViolation()
    {
        assertEquals(List.of(), StackedRecordProbe.violations(List.of(asDeclared(318)), "Email"));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testAHalfWidthEmailThatWrapsIsReportedWithItsWidthAndItsLines()
    {
        Map<String, Object> record = record(318, field("City", 0, 40, 156, 156, 1), field("Status", 0, 40, 156, 156, 1), field("Email", 40, 100, 156, 156, 3));

        List<String> violations = StackedRecordProbe.violations(List.of(record), "Email");

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("value box of 'Email'")),
                   violations.toString());
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("label box of 'Email'")),
                   violations.toString());
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("wraps over")),
                   violations.toString());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testAFieldThatSharesTheLineOfTheDeclaredOneAndAnUndeclaredFieldAtFullWidthAreReported()
    {
        Map<String, Object> shares = record(318, field("City", 40, 80, 156, 156, 1), field("Email", 40, 80, 318, 318, 1));
        Map<String, Object> wide = record(318, field("City", 0, 40, 318, 318, 1), field("Email", 40, 80, 318, 318, 1));

        assertTrue(StackedRecordProbe.violations(List.of(shares), "Email")
                                     .stream()
                                     .anyMatch(violation -> violation.contains("shares the line")));
        assertTrue(StackedRecordProbe.violations(List.of(wide), "Email")
                                     .stream()
                                     .anyMatch(violation -> violation.contains("not in a half-width slot")));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testNoRecordsAndAMissingDeclaredFieldAreViolationsSoNothingPassesBecauseNothingWasMeasured()
    {
        assertFalse(StackedRecordProbe.violations(List.of(), "Email")
                                      .isEmpty());
        assertTrue(StackedRecordProbe.violations(List.of(record(318, field("City", 0, 40, 156, 156, 1))), "Email")
                                     .get(0)
                                     .contains("is missing"));
    }

    private static Map<String, Object> tile(double left, double top, double width)
    {
        return Map.of("left", left, "top", top, "width", width, "classes", "col");
    }

    @Test
    public void testThreeTilesAsSpecifiedAtPhoneAndDesktopHaveNoViolationAndTheOldPhoneLayoutIsReported()
    {
        Map<String, Object> phone = Map.of("containerWidth", 350.0, "items", List.of(tile(0, 0, 175), tile(175, 0, 175), tile(0, 100, 350)));
        Map<String, Object> oldPhone = Map.of("containerWidth", 350.0, "items", List.of(tile(0, 0, 175), tile(175, 0, 175), tile(0, 100, 175)));
        Map<String, Object> desktop = Map.of("containerWidth", 1200.0, "items", List.of(tile(0, 0, 300), tile(300, 0, 300), tile(600, 0, 300)));
        Map<String, Object> stackedDesktop = Map.of("containerWidth", 1200.0, "items", List.of(tile(0, 0, 1200), tile(0, 100, 1200), tile(0, 200, 1200)));

        assertEquals(List.of(), ContentFitChecks.tileViolations(phone, 400));
        assertEquals(List.of(), ContentFitChecks.tileViolations(desktop, 1280));
        assertTrue(ContentFitChecks.tileViolations(oldPhone, 400)
                                   .stream()
                                   .anyMatch(violation -> violation.contains("half-width")));
        assertFalse(ContentFitChecks.tileViolations(stackedDesktop, 1280)
                                    .isEmpty());
        assertFalse(ContentFitChecks.tileViolations(null, 400)
                                    .isEmpty());
    }
}
