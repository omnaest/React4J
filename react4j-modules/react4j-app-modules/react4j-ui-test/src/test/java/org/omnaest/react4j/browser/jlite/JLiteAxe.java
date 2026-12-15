package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.Page;

/**
 * Plan-372 K9-H: axe-core over the page that is open, as a measurement. It runs the same way the template checks do
 * ({@code TemplateScreenChecks#runAxe}): the library is read from the {@code react4j-core-ui} {@code node_modules} (built before this module) and run with
 * {@code axe.run(document)} and the default rules, but it reports every violation of every impact (id, impact, number of nodes, the target of the first node)
 * instead of failing on some of them. A violation is a finding, not a failure of the test: only an axe that could not run, or that returned no result
 * object, is ({@link #run(Page)} and {@link #parse(Object)} throw then).
 */
final class JLiteAxe
{
    /**
     * Relative to the module directory, the working directory of the failsafe fork: react4j-ui-test -> react4j-app-modules -> react4j-modules, then the
     * sibling module react4j-core-ui
     */
    static final Path                 AXE_SCRIPT = Paths.get("..", "..", "react4j-core-ui", "src", "main", "react", "node_modules", "axe-core", "axe.min.js");

    /**
     * Evaluated in the page after the library was loaded. It answers null when axe returns nothing, and otherwise only what {@link #parse(Object)} reads
     */
    private static final String       RUN_JS     = "async () => { const r = await window.axe.run(document); if (!r) { return null; }"
                                                   + " return { axeVersion: window.axe.version, rulesPassed: r.passes.length, violations: r.violations.map(v => ({ id: v.id,"
                                                   + " impact: v.impact, nodes: v.nodes.length, firstTarget: v.nodes.length > 0 ? v.nodes[0].target.join(' ') : '' })) }; }";

    private static final ObjectMapper MAPPER     = new ObjectMapper();

    private JLiteAxe()
    {
    }

    /**
     * One finding of axe
     *
     * @param nodes
     *            how many nodes of the page it concerns
     * @param firstTarget
     *            the selector path of the first of them
     */
    record Violation(String id, String impact, int nodes, String firstTarget) {
    }

    /**
     * What axe found on one page: its version, how many rules passed (the evidence that it ran), and every violation in the order axe reports them
     */
    record Report(String axeVersion, int rulesPassed, List<Violation> violations) {

        boolean has(String ruleId)
        {
            return this.violations.stream()
                                  .anyMatch(violation -> ruleId.equals(violation.id()));
        }

        /**
         * One line for the test output: where, how many, and each violation with its impact and node count
         */
        String summaryLine(String screen, int width, int height)
        {
            String where = "JLITE-AXE " + screen + " " + width + "x" + height + " light: ";
            if (this.violations.isEmpty())
            {
                return where + "0 violations (axe " + this.axeVersion + ", " + this.rulesPassed + " rules passed)";
            }
            return where + this.violations.size() + " violation" + (this.violations.size() == 1 ? "" : "s") + ": "
                   + this.violations.stream()
                                    .map(violation -> violation.impact() + " " + violation.id() + " (" + violation.nodes() + " node" + (violation.nodes() == 1 ? "" : "s") + ")")
                                    .collect(Collectors.joining(", "));
        }

        /**
         * The JSON document written beside the screenshot of the capture
         */
        String toJson(String screen, int width, int height)
        {
            Map<String, Object> document = new LinkedHashMap<>();
            document.put("screen", screen);
            document.put("width", width);
            document.put("height", height);
            document.put("colorScheme", "light");
            document.put("axeVersion", this.axeVersion);
            document.put("rulesPassed", this.rulesPassed);
            document.put("violationCount", this.violations.size());
            document.put("violations", this.violations.stream()
                                                      .map(violation ->
                                                      {
                                                          Map<String, Object> entry = new LinkedHashMap<>();
                                                          entry.put("id", violation.id());
                                                          entry.put("impact", violation.impact());
                                                          entry.put("nodes", violation.nodes());
                                                          entry.put("firstTarget", violation.firstTarget());
                                                          return entry;
                                                      })
                                                      .toList());
            try
            {
                return MAPPER.writerWithDefaultPrettyPrinter()
                             .writeValueAsString(document);
            }
            catch (JsonProcessingException e)
            {
                throw new IllegalStateException(e);
            }
        }
    }

    /**
     * Runs axe over the document of the page, which must have settled.
     *
     * @throws IllegalStateException
     *             if axe returned no result object
     * @throws AssertionError
     *             if the library is not where it is expected
     */
    static Report run(Page page) throws IOException
    {
        assertTrue(Files.exists(AXE_SCRIPT), "axe-core is read from the core-ui node_modules (built before this module): " + AXE_SCRIPT.toAbsolutePath()
                                                                                                                                       .normalize());
        page.evaluate(Files.readString(AXE_SCRIPT));
        return parse(page.evaluate(RUN_JS));
    }

    /**
     * Reads what {@link #RUN_JS} answered.
     *
     * @throws IllegalStateException
     *             if it is not an object that holds a list of violations
     */
    @SuppressWarnings("unchecked")
    static Report parse(Object raw)
    {
        if (!(raw instanceof Map<?, ?> result) || !(result.get("violations") instanceof List<?> rawViolations))
        {
            throw new IllegalStateException("axe returned no result object with a list of violations: " + raw);
        }
        List<Violation> violations = new ArrayList<>();
        for (Object rawViolation : rawViolations)
        {
            Map<String, Object> violation = (Map<String, Object>) rawViolation;
            violations.add(new Violation(String.valueOf(violation.get("id")), String.valueOf(violation.get("impact")), ((Number) violation.get("nodes")).intValue(),
                                         String.valueOf(violation.get("firstTarget"))));
        }
        Object axeVersion = result.get("axeVersion");
        Object rulesPassed = result.get("rulesPassed");
        return new Report(String.valueOf(axeVersion), rulesPassed instanceof Number number ? number.intValue() : 0, List.copyOf(violations));
    }
}
