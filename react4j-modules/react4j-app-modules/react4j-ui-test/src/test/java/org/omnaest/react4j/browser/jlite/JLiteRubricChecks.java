package org.omnaest.react4j.browser.jlite;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.omnaest.react4j.test.BrowserSettleUtils;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;

/**
 * Plan-372 K9-O: the twelve objective checks of a J-lite screen (C1 to C12), run in a real browser against the page that is open. The measuring itself is
 * the script {@value #SCRIPT_RESOURCE} (installed into the page by {@link #install(Page)}), which answers for each check a result and the evidence for it;
 * this class installs it, does the clicking that C5 and C6 need, applies the brief of the screen and the width a check belongs to, and runs C12 (axe) through
 * {@link JLiteAxe}.
 * <p>
 * <b>Presence needs positive evidence.</b> C5, C8 and C10 ask that a thing is there; each answers PASS only with the thing found, and FAIL or N_A, with the
 * reason, when it found nothing.
 * <p>
 * <b>The brief</b> of a screen is the simple name of its class ({@link Brief#of(String)}); a check that depends on it answers N_A with that reason for a
 * brief it does not know.
 * <p>
 * <b>Order.</b> {@link #runInitialState(Page, Brief, int)} runs the checks that read the page as it was served first, and C5 last because it presses a
 * button that may change the server's state; C6 changes the selection and runs on a fresh application ({@link #c6EntryNamesLinkToDetail(Page)}).
 */
final class JLiteRubricChecks
{
    static final String         SCRIPT_RESOURCE  = "/jlite/rubric-checks.js";
    static final int            PHONE_WIDTH      = 400;
    static final String         PASSWORD         = "Synthetic-Passw0rd-42!";

    private static final String FRAME_BARRIER_JS = "() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(() => resolve(null))))";

    private JLiteRubricChecks()
    {
    }

    enum Result
    {
        PASS, FAIL, N_A, MEASURED
    }

    /**
     * The kind of screen, by the simple name of its class: the arm brief of the trial fixes it
     */
    enum Brief
    {
        SETUP, MASTER_DETAIL, DASHBOARD, UNKNOWN;

        static Brief of(String screenClassName)
        {
            String simple = screenClassName.substring(screenClassName.lastIndexOf('.') + 1);
            return switch (simple)
            {
                case "VaultSetupScreen" -> SETUP;
                case "PartnerManagementScreen" -> MASTER_DETAIL;
                case "PumpDashboardScreen" -> DASHBOARD;
                default -> UNKNOWN;
            };
        }

        boolean hasEntries()
        {
            return this == MASTER_DETAIL || this == DASHBOARD;
        }
    }

    /**
     * What one check found in one combination
     *
     * @param data
     *            the numbers behind the evidence (C7 puts its counts here), possibly empty
     */
    record Outcome(String id, Result result, String evidence, Map<String, Object> data) {

        static Outcome of(String id, Result result, String evidence)
        {
            return new Outcome(id, result, evidence, Map.of());
        }
    }

    // ---------------------------------------------------------------------------------------------------------------- installing and waiting

    /**
     * Puts the measuring script into the page; a page that was replaced ({@code setContent}, a navigation) needs it again
     */
    static void install(Page page)
    {
        page.evaluate(script());
    }

    private static String script()
    {
        try (InputStream in = JLiteRubricChecks.class.getResourceAsStream(SCRIPT_RESOURCE))
        {
            if (in == null)
            {
                throw new IllegalStateException("the rubric script " + SCRIPT_RESOURCE + " is not on the test classpath");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e)
        {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Waits until the page has settled: for a React4J page that is no round trip in flight, for any other page two animation frames; and in both cases no
     * running finite animation
     */
    static void settle(Page page)
    {
        if (page.locator(".App")
                .count() > 0)
        {
            BrowserSettleUtils.waitForIdle(page);
        }
        else
        {
            page.evaluate(FRAME_BARRIER_JS);
        }
        BrowserSettleUtils.waitForNoRunningAnimations(page);
    }

    // ---------------------------------------------------------------------------------------------------------------- running

    /**
     * C1 to C5 and C7 to C12 on the page as served, in this order: the ones that only read first, axe next, and C5 last because pressing its button may
     * change what the server holds. C6 is not here (see {@link #c6EntryNamesLinkToDetail(Page)}).
     */
    static List<Outcome> runInitialState(Page page, Brief brief, int width) throws IOException
    {
        install(page);
        List<Outcome> outcomes = new ArrayList<>();
        outcomes.add(script(page, "C1", "JLiteRubric.c1()"));
        outcomes.add(script(page, "C2", "JLiteRubric.c2()"));
        outcomes.add(width <= PHONE_WIDTH ? script(page, "C3", "JLiteRubric.c3()") : notApplicable("C3", "applies at the phone width (400) only"));
        outcomes.add(width <= PHONE_WIDTH ? script(page, "C4", "JLiteRubric.c4()") : notApplicable("C4", "applies at the phone width (400) only"));
        outcomes.add(brief.hasEntries() ? script(page, "C7", "JLiteRubric.c7()") : notApplicable("C7", entriesReason(brief)));
        outcomes.add(brief.hasEntries() ? script(page, "C8", "JLiteRubric.c8()") : notApplicable("C8", entriesReason(brief)));
        outcomes.add(script(page, "C9", "JLiteRubric.c9()"));
        // v1 (exactly one filled primary button), kept as a separate measurement so that old and new results can be compared (plan-372 section 39)
        outcomes.add(script(page, "C9v1", "JLiteRubric.c9v1()"));
        outcomes.add(brief == Brief.UNKNOWN ? notApplicable("C10", unknownBriefReason()) : script(page, "C10", "JLiteRubric.c10('" + brief.name() + "')"));
        outcomes.add(script(page, "C11", "JLiteRubric.c11()"));
        outcomes.add(c12Axe(page));
        outcomes.add(c5IrreversibleActionNeedsConfirmation(page, brief));
        outcomes.sort((first, second) -> number(first.id()) != number(second.id()) ? Integer.compare(number(first.id()), number(second.id()))
                : first.id()
                       .compareTo(second.id()));
        return outcomes;
    }

    /**
     * The number of a check id: 9 for {@code C9} and for its measurement {@code C9v1}
     */
    private static int number(String id)
    {
        int end = 1;
        while (end < id.length() && Character.isDigit(id.charAt(end)))
        {
            end++;
        }
        return Integer.parseInt(id.substring(1, end));
    }

    static String unknownBriefReason()
    {
        return "the brief of this screen is unknown (its class is not VaultSetupScreen, PartnerManagementScreen or PumpDashboardScreen)";
    }

    private static String entriesReason(Brief brief)
    {
        return brief == Brief.UNKNOWN ? unknownBriefReason() : "a setup screen has no list of entries";
    }

    static Outcome notApplicable(String id, String reason)
    {
        return Outcome.of(id, Result.N_A, reason);
    }

    /**
     * Calls one script function that answers {@code {result, evidence, data}}
     */
    @SuppressWarnings("unchecked")
    static Outcome script(Page page, String id, String expression)
    {
        return parse(id, (Map<String, Object>) page.evaluate(expression));
    }

    @SuppressWarnings("unchecked")
    private static Outcome parse(String id, Map<String, Object> raw)
    {
        Map<String, Object> data = raw.get("data") instanceof Map<?, ?> map ? new LinkedHashMap<>((Map<String, Object>) map) : Map.of();
        return new Outcome(id, Result.valueOf((String) raw.get("result")), String.valueOf(raw.get("evidence")), data);
    }

    // ---------------------------------------------------------------------------------------------------------------- C12

    /**
     * C12: axe-core finds no violation of any impact
     */
    static Outcome c12Axe(Page page) throws IOException
    {
        JLiteAxe.Report report = JLiteAxe.run(page);
        if (report.violations()
                  .isEmpty())
        {
            return Outcome.of("C12", Result.PASS, "axe " + report.axeVersion() + ": 0 violations, " + report.rulesPassed() + " rules passed");
        }
        return Outcome.of("C12", Result.FAIL, "axe " + report.axeVersion() + ": " + report.violations()
                                                                                          .size()
                                              + " violation(s): "
                                              + String.join(", ", report.violations()
                                                                        .stream()
                                                                        .map(violation -> violation.impact() + " " + violation.id() + " (" + violation.nodes() + " node"
                                                                                          + (violation.nodes() == 1 ? "" : "s")
                                                                                          + ", first " + violation.firstTarget() + ")")
                                                                        .toList()));
    }

    // ---------------------------------------------------------------------------------------------------------------- C5

    /**
     * C5: the irreversible action needs a confirmation. A setup screen: both password fields are filled with one strong synthetic value, nothing is ticked,
     * the primary action is pressed. Master-detail and dashboard: a delete or remove action is pressed.
     */
    static Outcome c5IrreversibleActionNeedsConfirmation(Page page, Brief brief)
    {
        return switch (brief)
        {
            case SETUP -> c5Setup(page);
            case MASTER_DETAIL, DASHBOARD -> c5Delete(page);
            case UNKNOWN -> notApplicable("C5", unknownBriefReason());
        };
    }

    @SuppressWarnings("unchecked")
    static Outcome c5Setup(Page page)
    {
        Map<String, Object> prepared = (Map<String, Object>) page.evaluate("JLiteRubric.c5SetupPrepare()");
        if (!Boolean.TRUE.equals(prepared.get("found")))
        {
            return notApplicable("C5", "the action that creates the vault cannot be found: " + prepared.get("why"));
        }
        Locator fields = page.locator("[data-rubric-fill]");
        for (int i = 0; i < fields.count(); i++)
        {
            fields.nth(i)
                  .fill(PASSWORD);
        }
        settle(page);
        prepared = (Map<String, Object>) page.evaluate("JLiteRubric.c5SetupPrepare()");
        String action = String.valueOf(prepared.get("action"));
        if (Boolean.TRUE.equals(page.evaluate("JLiteRubric.actionDisabled()")))
        {
            return Outcome.of("C5", Result.PASS, "the action " + action + " is disabled while both password fields are filled and nothing is ticked");
        }
        page.evaluate("JLiteRubric.snapshot()");
        try
        {
            page.locator("[data-rubric-action]")
                .click(new Locator.ClickOptions().setTimeout(5000));
        }
        catch (PlaywrightException e)
        {
            return notApplicable("C5", "the action " + action + " could not be pressed: " + firstLine(e));
        }
        settle(page);
        return script(page, "C5", "JLiteRubric.c5SetupClassify()");
    }

    @SuppressWarnings("unchecked")
    static Outcome c5Delete(Page page)
    {
        Map<String, Object> prepared = (Map<String, Object>) page.evaluate("JLiteRubric.c5DeletePrepare()");
        int toggles = prepared.get("toggles") instanceof Number number ? number.intValue() : 0;
        String why = String.valueOf(prepared.get("why"));
        for (int i = 0; !Boolean.TRUE.equals(prepared.get("found")) && i < toggles; i++)
        {
            try
            {
                page.locator("[data-rubric-toggle='" + i + "']")
                    .click(new Locator.ClickOptions().setTimeout(5000));
                settle(page);
            }
            catch (PlaywrightException e)
            {
                continue;
            }
            prepared = (Map<String, Object>) page.evaluate("JLiteRubric.c5DeleteFindAfterToggle()");
            if (!Boolean.TRUE.equals(prepared.get("found")))
            {
                page.keyboard()
                    .press("Escape");
                settle(page);
                page.evaluate("JLiteRubric.c5DeletePrepare()");
            }
        }
        if (!Boolean.TRUE.equals(prepared.get("found")))
        {
            return notApplicable("C5", "the screen offers no delete or remove action: " + why + " (" + toggles + " menus opened)");
        }
        try
        {
            page.locator("[data-rubric-delete]")
                .click(new Locator.ClickOptions().setTimeout(5000));
        }
        catch (PlaywrightException e)
        {
            return notApplicable("C5", "the delete action " + prepared.get("action") + " could not be pressed: " + firstLine(e));
        }
        settle(page);
        return script(page, "C5", "JLiteRubric.c5DeleteClassify()");
    }

    // ---------------------------------------------------------------------------------------------------------------- C6

    /**
     * C6: the entry names are links or buttons, and activating the first one changes a detail area outside the list. It selects an entry, so it belongs on an
     * application of its own, not on the one the other checks ran on.
     */
    @SuppressWarnings("unchecked")
    static Outcome c6EntryNamesLinkToDetail(Page page)
    {
        Map<String, Object> prepared = c6PrepareTarget(page);
        if (!Boolean.TRUE.equals(prepared.get("found")))
        {
            return notApplicable("C6", String.valueOf(prepared.get("why")));
        }
        boolean clicked = false;
        if (Boolean.TRUE.equals(prepared.get("hasTarget")))
        {
            try
            {
                c6ActivateTarget(page);
                clicked = true;
            }
            catch (PlaywrightException e)
            {
                return Outcome.of("C6", Result.FAIL, "the first entry name could not be activated: " + firstLine(e));
            }
        }
        return parse("C6", (Map<String, Object>) page.evaluate("arg => JLiteRubric.c6Verdict(arg.prep, arg.clicked)", Map.of("prep", prepared, "clicked", clicked)));
    }

    /**
     * The entry name C6 activates, found and tagged ({@code data-rubric-target}): the first entry's, or the second one's when the first is already shown
     * outside the list. The answer of the script: {@code found} (a list with two entries or more exists, else {@code why}), {@code hasTarget} (that entry's name
     * is a link or a button), {@code entries}, {@code name}. Plan-372 section 39 (F2): the phone-detail capture of {@code JLiteScreenshotIT} taps the very same
     * target, so the check and the photograph agree on what "the first entry" is.
     */
    @SuppressWarnings("unchecked")
    static Map<String, Object> c6PrepareTarget(Page page)
    {
        install(page);
        Map<String, Object> prepared = (Map<String, Object>) page.evaluate("JLiteRubric.c6Prepare(0)");
        if (Boolean.TRUE.equals(prepared.get("found")) && Boolean.TRUE.equals(prepared.get("alreadyShown")) && ((Number) prepared.get("entries")).intValue() > 1)
        {
            prepared = (Map<String, Object>) page.evaluate("JLiteRubric.c6Prepare(1)");
        }
        return prepared;
    }

    /**
     * Activates the target {@link #c6PrepareTarget(Page)} tagged and waits until the page has settled
     *
     * @throws PlaywrightException
     *             if it cannot be activated within 5 seconds
     */
    static void c6ActivateTarget(Page page)
    {
        page.locator("[data-rubric-target]")
            .first()
            .click(new Locator.ClickOptions().setTimeout(5000));
        settle(page);
    }

    private static String firstLine(Exception e)
    {
        String message = String.valueOf(e.getMessage());
        int end = message.indexOf('\n');
        return end < 0 ? message : message.substring(0, end);
    }
}
