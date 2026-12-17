package org.omnaest.react4j.browser.jlite;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Brief;
import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Outcome;
import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Result;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Plan-372 K9-O: what the twelve checks found on one screen, over every combination of preset, colour mode and width they ran in, and the verdict per check
 * and per screen: the document written as {@code <code>-checks.json} and the one summary line printed per screen.
 * <p>
 * <b>Aggregation.</b> A check passes for a screen only if it passes in every combination it applies to: one FAIL fails it, and the failing combinations are
 * listed; a combination where the check does not apply (N_A) is left out; a check that is N_A everywhere is N_A. C7 is a measurement (MEASURED) and is not
 * scored. The program score is the checks that passed over the checks that applied, never counting C7.
 */
final class JLiteRubricReport
{
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * What a check is called and which line of the rubric it measures ({@code rubricLines} is empty for C12, which is the pass bar)
     */
    record CheckInfo(String id, String name, List<Integer> rubricLines, boolean scored) {
    }

    /**
     * The checks in order. Rubric lines: 1 information at a glance, 2 priority of the key message, 3 confirmation of irreversible actions, 4 drill-down to
     * detail, 5 summary of the whole, 6 clear information boundaries, 7 layout on the desktop, 8 layout on the phone; C12 is the pass bar.
     */
    static final List<CheckInfo> CHECKS = List.of(new CheckInfo("C1", "panel padding: text at least 8px off the edges of framed containers", List.of(6, 7), true),
                                                  new CheckInfo("C2", "no overlapping boxes", List.of(7, 8), true),
                                                  new CheckInfo("C3", "no clipping or sideways scroll at 400", List.of(8), true),
                                                  new CheckInfo("C4", "tap targets at least 44px at 400", List.of(8), true),
                                                  new CheckInfo("C5", "an irreversible action needs a confirmation", List.of(3), true),
                                                  new CheckInfo("C6", "entry names link to the detail", List.of(4), true),
                                                  new CheckInfo("C7", "columns and key attributes shown (measurement)", List.of(1), false),
                                                  new CheckInfo("C8", "a summary precedes the detail", List.of(1, 5), true),
                                                  new CheckInfo("C9", "at most one filled primary button (exactly one when the view holds a form with a submit button)", List.of(2), true),
                                                  new CheckInfo("C9v1", "exactly one filled primary button (C9 as first worded, kept as a measurement)", List.of(2), false),
                                                  new CheckInfo("C10", "the key warning has a bold lead sentence", List.of(2), true),
                                                  new CheckInfo("C11", "headings and nesting are consistent", List.of(6), true),
                                                  new CheckInfo("C12", "axe finds no violation", List.of(), true));

    /**
     * One combination the checks ran in: the preset (modern or tabler), the colour mode (light or dark) and the viewport width
     */
    record Combination(String preset, String colorMode, int width) {

        static Combination of(JLiteLook look, int width)
        {
            return new Combination(look.preset(), look.colorMode(), width);
        }

        String key()
        {
            return this.preset + "-" + this.colorMode + "@" + this.width;
        }
    }

    /**
     * The verdict over all combinations of one check
     */
    record Aggregate(String id, Result result, List<String> failingCombinations, int passedCombinations, int applicableCombinations) {
    }

    private final String                                 screen;
    private final Brief                                  brief;
    private final Map<Combination, Map<String, Outcome>> results = new LinkedHashMap<>();

    JLiteRubricReport(String screen, Brief brief)
    {
        this.screen = screen;
        this.brief = brief;
    }

    /**
     * Records the outcomes of the checks in one combination
     *
     * @throws IllegalArgumentException
     *             if the combination was recorded before, or an outcome names no known check
     */
    void add(Combination combination, List<Outcome> outcomes)
    {
        if (this.results.containsKey(combination))
        {
            throw new IllegalArgumentException("the combination " + combination.key() + " was recorded before");
        }
        Map<String, Outcome> byId = new LinkedHashMap<>();
        for (Outcome outcome : outcomes)
        {
            if (CHECKS.stream()
                      .noneMatch(info -> info.id()
                                             .equals(outcome.id())))
            {
                throw new IllegalArgumentException("no check is called " + outcome.id());
            }
            byId.put(outcome.id(), outcome);
        }
        this.results.put(combination, byId);
    }

    /**
     * One check over all recorded combinations: any FAIL fails it, else any PASS passes it, else MEASURED for a measurement, else N_A
     */
    Aggregate aggregate(String id)
    {
        List<String> failing = new ArrayList<>();
        int passed = 0;
        int applicable = 0;
        boolean measured = false;
        for (Map.Entry<Combination, Map<String, Outcome>> entry : this.results.entrySet())
        {
            Outcome outcome = entry.getValue()
                                   .get(id);
            if (outcome == null)
            {
                continue;
            }
            switch (outcome.result())
            {
                case PASS ->
                {
                    passed++;
                    applicable++;
                }
                case FAIL ->
                {
                    failing.add(entry.getKey()
                                     .key());
                    applicable++;
                }
                case MEASURED -> measured = true;
                case N_A ->
                {
                }
            }
        }
        Result result = !failing.isEmpty() ? Result.FAIL : passed > 0 ? Result.PASS : measured ? Result.MEASURED : Result.N_A;
        return new Aggregate(id, result, failing, passed, applicable);
    }

    /**
     * The scored checks that passed
     */
    int passedChecks()
    {
        return (int) CHECKS.stream()
                           .filter(CheckInfo::scored)
                           .filter(info -> this.aggregate(info.id())
                                               .result() == Result.PASS)
                           .count();
    }

    /**
     * The scored checks that applied (passed or failed), which is what the score is divided by
     */
    int applicableChecks()
    {
        return (int) CHECKS.stream()
                           .filter(CheckInfo::scored)
                           .map(info -> this.aggregate(info.id())
                                            .result())
                           .filter(result -> result == Result.PASS || result == Result.FAIL)
                           .count();
    }

    /**
     * The program score of the screen, between 0 and 1, or NaN when no check applied
     */
    double score()
    {
        int applicable = this.applicableChecks();
        return applicable == 0 ? Double.NaN : (double) this.passedChecks() / applicable;
    }

    String code()
    {
        return JLiteScreenshotIT.screenshotBaseName(this.screen);
    }

    /**
     * The one line printed per screen: the score and each check's verdict, with the failing combinations
     */
    String summaryLine()
    {
        String verdicts = CHECKS.stream()
                                .map(info -> info.id() + " " + this.aggregate(info.id())
                                                                   .result())
                                .collect(Collectors.joining(", "));
        String failing = CHECKS.stream()
                               .map(info -> this.aggregate(info.id()))
                               .filter(aggregate -> !aggregate.failingCombinations()
                                                              .isEmpty())
                               .map(aggregate -> aggregate.id() + " in " + String.join(" ", aggregate.failingCombinations()))
                               .collect(Collectors.joining("; "));
        return "JLITE-CHECKS " + this.code() + " " + this.brief + " program score " + this.passedChecks() + "/" + this.applicableChecks() + " | " + verdicts
               + (failing.isEmpty() ? "" : " | failing: " + failing);
    }

    /**
     * The document written to {@code <code>-checks.json}
     */
    String toJson()
    {
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("screen", this.screen);
        document.put("code", this.code());
        document.put("brief", this.brief.name());
        document.put("combinations", this.results.keySet()
                                                 .stream()
                                                 .map(Combination::key)
                                                 .toList());
        Map<String, Object> program = new LinkedHashMap<>();
        program.put("passed", this.passedChecks());
        program.put("applicable", this.applicableChecks());
        program.put("score", Double.isNaN(this.score()) ? null : Math.round(this.score() * 1000) / 1000.0);
        document.put("program", program);
        List<Object> checks = new ArrayList<>();
        for (CheckInfo info : CHECKS)
        {
            Aggregate aggregate = this.aggregate(info.id());
            Map<String, Object> check = new LinkedHashMap<>();
            check.put("id", info.id());
            check.put("name", info.name());
            check.put("rubricLines", info.rubricLines());
            check.put("role", info.rubricLines()
                                  .isEmpty() ? "pass bar" : info.scored() ? "scored" : "measurement");
            check.put("aggregate", aggregate.result());
            check.put("passedCombinations", aggregate.passedCombinations());
            check.put("applicableCombinations", aggregate.applicableCombinations());
            check.put("failingCombinations", aggregate.failingCombinations());
            Map<String, Object> perCombination = new LinkedHashMap<>();
            this.results.forEach((combination, outcomes) ->
            {
                Outcome outcome = outcomes.get(info.id());
                if (outcome != null)
                {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("result", outcome.result());
                    entry.put("evidence", outcome.evidence());
                    if (!outcome.data()
                                .isEmpty())
                    {
                        entry.put("data", outcome.data());
                    }
                    perCombination.put(combination.key(), entry);
                }
            });
            check.put("results", perCombination);
            checks.add(check);
        }
        document.put("checks", checks);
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
