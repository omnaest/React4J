package org.omnaest.react4j.browser.jlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Brief;
import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Outcome;
import org.omnaest.react4j.browser.jlite.JLiteRubricChecks.Result;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

/**
 * Plan-372 K9-O: the controls of the twelve checks of {@link JLiteRubricChecks}. Every check has a NEGATIVE control, a synthetic page it must FAIL, and a
 * POSITIVE control, one it must PASS, that differ in the one thing the check measures (padding 0 against 16px, two buttons overlapping against side by side, and
 * so on), so a check that always passed, always failed or measured something else would be red here. The pages are built with {@code setContent}, the check is
 * the very code that measures the served screens, and the interactive ones (C5, C6) have scripts of their own that behave the way the control says.
 * <p>
 * The test names say which check and which side: {@code c<N>Negative...} and {@code c<N>Positive...}; a check that can also answer N_A has a control for that
 * too, because an absence-shaped check (C5, C8, C10) must not pass on finding nothing.
 */
@Tag("browser")
public class JLiteRubricControlsIT
{
    private static final String BASE_STYLE = "body{margin:0;font:16px/24px Arial,sans-serif;background:#fff;color:#111}p{margin:0}"
                                             + ".btn{display:inline-block;padding:6px 12px;border:1px solid #888;background:#eee;color:#111;font:inherit}"
                                             + ".btn-primary{background:#0d6efd;border-color:#0d6efd;color:#fff}.btn-outline-primary{background:#fff;color:#0d6efd;border-color:#0d6efd}"
                                             + ".alert{padding:12px 16px;border:1px solid #cc9a06;background:#fff3cd}.badge{padding:2px 6px;background:#ddd}"
                                             + ".invalid-feedback{display:none;color:#b00020}.is-invalid~.invalid-feedback{display:block}"
                                             + "table{border-collapse:collapse}td,th{padding:4px 8px;text-align:left}";

    private static Playwright   playwright;
    private static Browser      browser;
    private Page                page;

    @BeforeAll
    static void openBrowser()
    {
        playwright = Playwright.create();
        browser = playwright.chromium()
                            .launch(new BrowserType.LaunchOptions().setHeadless(true));
    }

    @AfterAll
    static void closeBrowser()
    {
        browser.close();
        playwright.close();
    }

    /**
     * A page of its own at the given width holding the body inside {@code <main>}, with the measuring script installed
     */
    private void load(String body, int width)
    {
        if (this.page != null)
        {
            this.page.close();
        }
        this.page = browser.newContext()
                           .newPage();
        this.page.setViewportSize(width, 900);
        this.page.setContent("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><title>Control</title><style>" + BASE_STYLE + "</style></head><body><main>"
                             + body + "</main></body></html>");
        JLiteRubricChecks.install(this.page);
    }

    private Outcome script(String id, String expression)
    {
        return JLiteRubricChecks.script(this.page, id, expression);
    }

    private static void assertResult(Result expected, Outcome outcome, String evidenceContains)
    {
        assertEquals(expected, outcome.result(), outcome.evidence());
        assertTrue(outcome.evidence()
                          .contains(evidenceContains),
                   "the evidence should mention '" + evidenceContains + "' but is: " + outcome.evidence());
    }

    // ---------------------------------------------------------------------------------------------------------------- C1

    @Test
    void c1NegativeTextFlushWithTheEdgeOfABorderedPanelFails()
    {
        this.load("<div style=\"border:1px solid #000;width:300px;height:120px\"><p>Flush text</p></div>", 1280);

        assertResult(Result.FAIL, this.script("C1", "JLiteRubric.c1()"), "closer than 8px");
    }

    @Test
    void c1NegativeTextFlushWithTheEdgeOfATintedPanelWithoutBorderFails()
    {
        this.load("<div style=\"background:#e8eef7;width:300px;height:120px;padding:2px\"><p>Tinted and tight</p></div>", 1280);

        assertResult(Result.FAIL, this.script("C1", "JLiteRubric.c1()"), "closer than 8px");
    }

    @Test
    void c1PositivePanelWithSixteenPixelsOfPaddingPasses()
    {
        this.load("<div style=\"border:1px solid #000;width:300px;height:120px;padding:16px;box-sizing:border-box\"><p>Padded text</p></div>", 1280);

        Outcome outcome = this.script("C1", "JLiteRubric.c1()");

        assertResult(Result.PASS, outcome, "worst:");
        assertTrue(((Number) outcome.data()
                                    .get("worst")).doubleValue() >= 8,
                   outcome.evidence());
    }

    /**
     * Plan-372 section 39 (K9 fix round 2): only the sides that carry a visible border are edges. A box ruled on its top and bottom only has text flush with its left
     * side and that is not text at the edge of a frame.
     */
    @Test
    void c1PositiveTextFlushLeftInABoxRuledOnlyOnTopAndBottomPassesBecauseTheLeftSideHasNoEdge()
    {
        this.load("<div style=\"border-top:1px solid #000;border-bottom:1px solid #000;width:300px;height:120px;padding:16px 0;box-sizing:border-box\"><p>Flush left</p></div>", 1280);

        Outcome outcome = this.script("C1", "JLiteRubric.c1()");

        assertResult(Result.PASS, outcome, "worst:");
        assertTrue(outcome.evidence()
                          .matches(".*worst: div (top|bottom) \\d.*"),
                   "the worst side is one that carries a border, never the left one: " + outcome.evidence());
    }

    @Test
    void c1NegativeTextFlushWithTheEdgeOfTheTopOfABoxRuledOnTopAndBottomStillFails()
    {
        this.load("<div style=\"border-top:1px solid #000;border-bottom:1px solid #000;width:300px;height:120px;padding:2px 0;box-sizing:border-box\"><p>Tight to the rule</p></div>", 1280);

        assertResult(Result.FAIL, this.script("C1", "JLiteRubric.c1()"), "closer than 8px");
    }

    @Test
    void c1NegativeABackgroundThatDiffersMeasuresAllFourSidesSoTextFlushLeftInATintedBoxRuledOnTopAndBottomFails()
    {
        this.load("<div style=\"background:#e8eef7;border-top:1px solid #000;border-bottom:1px solid #000;width:300px;height:120px;padding:16px 0;box-sizing:border-box\"><p>Flush left</p></div>",
                  1280);

        assertResult(Result.FAIL, this.script("C1", "JLiteRubric.c1()"), "left 0px");
    }

    @Test
    void c1NotApplicableWhenNoPanelIsFramedRatherThanPassing()
    {
        this.load("<p>Just a paragraph, no panel at all.</p>", 1280);

        assertResult(Result.N_A, this.script("C1", "JLiteRubric.c1()"), "no framed container");
    }

    // ---------------------------------------------------------------------------------------------------------------- C2

    @Test
    void c2NegativeTwoButtonsOverlappingFails()
    {
        this.load("<button class=\"btn\" style=\"position:absolute;left:10px;top:10px;width:100px;height:40px\">First</button>"
                  + "<button class=\"btn\" style=\"position:absolute;left:60px;top:20px;width:100px;height:40px\">Second</button>",
                  1280);

        assertResult(Result.FAIL, this.script("C2", "JLiteRubric.c2()"), "intersecting pairs");
    }

    @Test
    void c2NegativeTwoTextRunsOverlappingFails()
    {
        this.load("<span style=\"position:absolute;left:10px;top:100px\">Some words here</span><span style=\"position:absolute;left:30px;top:105px\">Other words</span>", 1280);

        assertResult(Result.FAIL, this.script("C2", "JLiteRubric.c2()"), "text");
    }

    @Test
    void c2PositiveButtonsSideBySideAndTextInsideAButtonPass()
    {
        this.load("<button class=\"btn\" style=\"position:absolute;left:10px;top:10px;width:100px;height:40px\">First</button>"
                  + "<button class=\"btn\" style=\"position:absolute;left:130px;top:10px;width:100px;height:40px\">Second</button>",
                  1280);

        assertResult(Result.PASS, this.script("C2", "JLiteRubric.c2()"), "leaf boxes");
    }

    // ---------------------------------------------------------------------------------------------------------------- C3

    @Test
    void c3NegativeABoxWiderThanThePhoneFails()
    {
        this.load("<div style=\"width:900px;height:20px;background:#ccc\">wide</div>", 400);

        assertResult(Result.FAIL, this.script("C3", "JLiteRubric.c3()"), "past the right edge");
    }

    @Test
    void c3NegativeAScrollingTableWrapperFailsAndIsNamed()
    {
        this.load("<div class=\"table-responsive\" style=\"overflow-x:auto\"><table style=\"width:700px\"><tr><td>a</td><td>b</td></tr></table></div>", 400);

        Outcome outcome = this.script("C3", "JLiteRubric.c3()");

        assertResult(Result.FAIL, outcome, "div.table-responsive scrolls sideways");
    }

    @Test
    void c3NegativeTextTruncatedByAnEllipsisFails()
    {
        this.load("<div style=\"width:80px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap\">a very long line of text that cannot fit</div>", 400);

        assertResult(Result.FAIL, this.script("C3", "JLiteRubric.c3()"), "ellipsis");
    }

    @Test
    void c3NegativeAnUnbreakableWordPaintedPastItsOwnBoxFails()
    {
        this.load("<div style=\"width:200px;border:1px solid #444\"><p style=\"white-space:nowrap\">AAAAAAAAAAAAAAAAAAAAAAAA</p></div>", 400);

        assertResult(Result.FAIL, this.script("C3", "JLiteRubric.c3()"), "overflows: p extends past it");
    }

    @Test
    void c3PositiveARowWithNegativeGutterMarginsThatPaintsNothingBeyondItsParentPasses()
    {
        this.load("<div style=\"margin:0 16px\"><div style=\"display:flex;margin:0 -8px\"><div style=\"flex:1;padding:0 8px\"><div style=\"border:1px solid #888;padding:8px\">tile</div></div></div></div>",
                  400);

        assertResult(Result.PASS, this.script("C3", "JLiteRubric.c3()"), "no sideways scroll");
    }

    @Test
    void c3PositiveAShortParagraphAtThePhoneWidthPasses()
    {
        this.load("<p>A short paragraph that wraps inside the phone width without any trouble at all.</p>", 400);

        assertResult(Result.PASS, this.script("C3", "JLiteRubric.c3()"), "no sideways scroll");
    }

    // ---------------------------------------------------------------------------------------------------------------- C4

    @Test
    void c4NegativeASmallButtonFails()
    {
        this.load("<button style=\"width:30px;height:20px\">x</button>", 400);

        assertResult(Result.FAIL, this.script("C4", "JLiteRubric.c4()"), "0/1");
    }

    @Test
    void c4NegativeACheckboxWhoseLabelIsOnlyAsTallAsALineFails()
    {
        this.load("<label style=\"display:block;height:24px\"><input type=\"checkbox\"> Accept</label>", 400);

        assertResult(Result.FAIL, this.script("C4", "JLiteRubric.c4()"), "0/1");
    }

    @Test
    void c4PositiveLargeTargetsAndACheckboxWithItsTallLabelPass()
    {
        this.load("<button style=\"width:120px;height:48px\">Go</button><label style=\"display:block;height:48px;line-height:48px\"><input type=\"checkbox\"> Accept</label>", 400);

        assertResult(Result.PASS, this.script("C4", "JLiteRubric.c4()"), "2/2");
    }

    // ---------------------------------------------------------------------------------------------------------------- C5

    private static final String SETUP_FORM = "<form onsubmit=\"return false\"><label>Password <input type=\"password\" id=\"p1\"></label>"
                                             + "<label>Confirm <input type=\"password\" id=\"p2\"></label>"
                                             + "<div class=\"form-check\"><input type=\"checkbox\" id=\"ack\"><label for=\"ack\">I understand</label><div class=\"invalid-feedback\" id=\"fb\"></div></div>"
                                             + "<button type=\"button\" class=\"btn btn-primary\" id=\"go\">Create vault</button></form><div id=\"out\"></div>";

    private Outcome setupWithHandler(String handler, String initialButtonAttributes)
    {
        this.load(SETUP_FORM.replace("id=\"go\"", "id=\"go\" " + initialButtonAttributes) + "<script>" + handler + "</script>", 1280);
        return JLiteRubricChecks.c5IrreversibleActionNeedsConfirmation(this.page, Brief.SETUP);
    }

    @Test
    void c5NegativeASetupActionThatReachesTheSuccessStateWithoutAskingFails()
    {
        Outcome outcome = this.setupWithHandler("document.getElementById('go').onclick = function () {"
                                                + " document.getElementById('out').innerHTML = '<div class=\"alert-success\">Vault created successfully</div>'; };",
                                                "");

        assertResult(Result.FAIL, outcome, "success state");
    }

    @Test
    void c5NegativeASetupActionThatDoesNothingObservableFailsRatherThanPassing()
    {
        Outcome outcome = this.setupWithHandler("document.getElementById('go').onclick = function () {};", "");

        assertResult(Result.FAIL, outcome, "no confirmation was asked for");
    }

    @Test
    void c5PositiveAnUntickedAcknowledgementIsMarkedInvalidPasses()
    {
        Outcome outcome = this.setupWithHandler("document.getElementById('go').onclick = function () { var ack = document.getElementById('ack');"
                                                + " if (!ack.checked) { ack.classList.add('is-invalid'); document.getElementById('fb').textContent = 'Please confirm that you understand.'; }"
                                                + " else { document.getElementById('out').textContent = 'Vault created'; } };",
                                                "");

        assertResult(Result.PASS, outcome, "marked invalid");
    }

    @Test
    void c5PositiveADialogOpeningAfterTheClickPasses()
    {
        Outcome outcome = this.setupWithHandler("document.getElementById('go').onclick = function () {"
                                                + " document.getElementById('out').innerHTML = '<div role=\"dialog\">Are you sure you want to create the vault?</div>'; };",
                                                "");

        assertResult(Result.PASS, outcome, "dialog opened");
    }

    @Test
    void c5PositiveAnActionDisabledUntilTheAcknowledgementIsTickedPasses()
    {
        Outcome outcome = this.setupWithHandler("document.getElementById('ack').onchange = function () { document.getElementById('go').disabled = !this.checked; };", "disabled");

        assertResult(Result.PASS, outcome, "disabled");
    }

    @Test
    void c5NotApplicableWhenThereIsNoPasswordFormToPress()
    {
        this.load("<p>No form here.</p>", 1280);

        assertResult(Result.N_A, JLiteRubricChecks.c5IrreversibleActionNeedsConfirmation(this.page, Brief.SETUP), "no visible password field");
    }

    private static final String RECORDS_TABLE = "<table><thead><tr><th>Name</th><th>Action</th></tr></thead><tbody>"
                                                + "<tr><td>Pump 1</td><td><button class=\"btn\">Delete</button></td></tr>"
                                                + "<tr><td>Pump 2</td><td><button class=\"btn\">Delete</button></td></tr>"
                                                + "<tr><td>Pump 3</td><td><button class=\"btn\">Delete</button></td></tr></tbody></table><div id=\"out\"></div>";

    private Outcome deleteWithHandler(String table, String handler)
    {
        this.load(table + "<script>" + handler + "</script>", 1280);
        return JLiteRubricChecks.c5IrreversibleActionNeedsConfirmation(this.page, Brief.MASTER_DETAIL);
    }

    @Test
    void c5NegativeADeleteThatRemovesTheRecordAtOnceFails()
    {
        Outcome outcome = this.deleteWithHandler(RECORDS_TABLE, "document.querySelectorAll('.btn').forEach(function (b) { b.onclick = function () { b.closest('tr').remove(); }; });");

        assertResult(Result.FAIL, outcome, "disappeared without a confirmation");
    }

    @Test
    void c5PositiveADeleteThatOpensAConfirmationDialogPasses()
    {
        Outcome outcome = this.deleteWithHandler(RECORDS_TABLE,
                                                 "document.querySelectorAll('.btn').forEach(function (b) { b.onclick = function () {"
                                                                + " document.getElementById('out').innerHTML = '<div role=\"dialog\">Delete this pump? This cannot be undone.</div>'; }; });");

        assertResult(Result.PASS, outcome, "dialog opened");
    }

    @Test
    void c5PositiveADeleteInsideAMenuIsFoundByOpeningTheMenuAndAsksForConfirmation()
    {
        String menu = "<table><tbody><tr><td>Pump 1</td><td><button class=\"dropdown-toggle btn\" aria-expanded=\"false\" aria-label=\"Actions\">...</button>"
                      + "<ul class=\"dropdown-menu\" style=\"display:none;list-style:none;margin:0;padding:0\"><li><a class=\"dropdown-item\" href=\"#\">Delete</a></li></ul></td></tr>"
                      + "<tr><td>Pump 2</td><td>-</td></tr></tbody></table><div id=\"out\"></div>";

        Outcome outcome = this.deleteWithHandler(menu,
                                                 "document.querySelector('.dropdown-toggle').onclick = function () { document.querySelector('.dropdown-menu').style.display = 'block'; };"
                                                       + " document.querySelector('.dropdown-item').onclick = function (e) { e.preventDefault();"
                                                       + " document.getElementById('out').textContent = 'Are you sure you want to delete Pump 1?'; };");

        assertResult(Result.PASS, outcome, "confirmation prompt");
    }

    @Test
    void c5NotApplicableWhenTheScreenOffersNoDeleteAtAll()
    {
        this.load("<table><tbody><tr><td>Pump 1</td></tr><tr><td>Pump 2</td></tr></tbody></table>", 1280);

        assertResult(Result.N_A, JLiteRubricChecks.c5IrreversibleActionNeedsConfirmation(this.page, Brief.DASHBOARD), "offers no delete or remove action");
    }

    // ---------------------------------------------------------------------------------------------------------------- C6

    private static final String NAME_BUTTONS = "<table><thead><tr><th>Name</th><th>City</th></tr></thead><tbody>"
                                               + "<tr><td><button class=\"btn\" data-id=\"1\">Alder GmbH</button></td><td>Hamburg</td></tr>"
                                               + "<tr><td><button class=\"btn\" data-id=\"2\">Brenner KG</button></td><td>Munich</td></tr>"
                                               + "<tr><td><button class=\"btn\" data-id=\"3\">Citadel AG</button></td><td>Zurich</td></tr></tbody></table>";
    private static final String SHOW_DETAIL  = "document.querySelectorAll('button[data-id]').forEach(function (b) { b.onclick = function () {"
                                               + " document.getElementById('detail').textContent = 'Details: ' + b.textContent; }; });";

    @Test
    void c6NegativeEntryNamesThatArePlainTextFail()
    {
        this.load("<table><tbody><tr><td>Alder GmbH</td><td>Hamburg</td></tr><tr><td>Brenner KG</td><td>Munich</td></tr></tbody></table><aside id=\"detail\">Nothing</aside>", 1280);

        assertResult(Result.FAIL, JLiteRubricChecks.c6EntryNamesLinkToDetail(this.page), "0 of 2");
    }

    @Test
    void c6NegativeNamesThatAreButtonsButChangeNothingOutsideTheListFail()
    {
        this.load(NAME_BUTTONS + "<aside id=\"detail\">Nothing selected</aside>", 1280);

        assertResult(Result.FAIL, JLiteRubricChecks.c6EntryNamesLinkToDetail(this.page), "did not show its name or attributes");
    }

    @Test
    void c6PositiveNameButtonsThatFillTheDetailAreaPass()
    {
        this.load(NAME_BUTTONS + "<aside id=\"detail\">Nothing selected</aside><script>" + SHOW_DETAIL + "</script>", 1280);

        assertResult(Result.PASS, JLiteRubricChecks.c6EntryNamesLinkToDetail(this.page), "Details: Alder GmbH");
    }

    @Test
    void c6PositiveTheNextEntryIsUsedWhenTheFirstIsAlreadyShownOutsideTheList()
    {
        this.load(NAME_BUTTONS + "<aside id=\"detail\">Details: Alder GmbH</aside><script>" + SHOW_DETAIL + "</script>", 1280);

        Outcome outcome = JLiteRubricChecks.c6EntryNamesLinkToDetail(this.page);

        assertResult(Result.PASS, outcome, "already shown outside the list");
        assertTrue(outcome.evidence()
                          .contains("Brenner KG"),
                   outcome.evidence());
    }

    @Test
    void c6PositiveStackedRecordsWithANameLinkInTheFirstValueWork()
    {
        this.load("<div role=\"list\">" + "<div role=\"listitem\"><dl><dt>Name</dt><dd><button class=\"btn\" data-id=\"1\">Pump 5</button></dd><dt>Location</dt><dd>Well house</dd></dl></div>"
                  + "<div role=\"listitem\"><dl><dt>Name</dt><dd><button class=\"btn\" data-id=\"2\">Pump 3</button></dd><dt>Location</dt><dd>Cooling loop</dd></dl></div></div>"
                  + "<aside id=\"detail\">Nothing</aside><script>" + SHOW_DETAIL + "</script>",
                  400);

        assertResult(Result.PASS, JLiteRubricChecks.c6EntryNamesLinkToDetail(this.page), "Details: Pump 5");
    }

    /**
     * Plan-372 section 39 (F1 changed the shape): a React4J stacked record shows the first column as its title line and the other fields as dt/dd pairs. The name
     * is the title line's link, not the first value; the old rule took the first value (the city) and failed such a screen at 400 with "no link", and the phone-detail
     * capture, which taps the same target, wrote nothing for it.
     */
    @Test
    void c6PositiveStackedRecordsWithTheNameLinkInTheTitleLineWorkAndTheTapTargetIsThatLink()
    {
        this.load("<div role=\"list\">"
                  + "<div role=\"listitem\"><div class=\"react4j-table-record-title\"><button class=\"btn\" data-id=\"1\">Pump 5</button></div><dl><dt>Location</dt><dd>Well house</dd></dl></div>"
                  + "<div role=\"listitem\"><div class=\"react4j-table-record-title\"><button class=\"btn\" data-id=\"2\">Pump 3</button></div><dl><dt>Location</dt><dd>Cooling loop</dd></dl></div></div>"
                  + "<aside id=\"detail\">Nothing</aside><script>" + SHOW_DETAIL + "</script>",
                  400);

        Map<String, Object> target = JLiteRubricChecks.c6PrepareTarget(this.page);
        assertEquals(Boolean.TRUE, target.get("hasTarget"), "the name in the title line is a button, so there is something to tap: " + target);
        assertEquals("Pump 5", target.get("name"));
        JLiteRubricChecks.c6ActivateTarget(this.page);
        assertEquals("Details: Pump 5", this.page.locator("#detail")
                                                 .innerText(),
                     "tapping the target is what shows the detail");

        this.load("<div role=\"list\">"
                  + "<div role=\"listitem\"><div class=\"react4j-table-record-title\"><button class=\"btn\" data-id=\"1\">Pump 5</button></div><dl><dt>Location</dt><dd>Well house</dd></dl></div>"
                  + "<div role=\"listitem\"><div class=\"react4j-table-record-title\"><button class=\"btn\" data-id=\"2\">Pump 3</button></div><dl><dt>Location</dt><dd>Cooling loop</dd></dl></div></div>"
                  + "<aside id=\"detail\">Nothing</aside><script>" + SHOW_DETAIL + "</script>",
                  400);
        assertResult(Result.PASS, JLiteRubricChecks.c6EntryNamesLinkToDetail(this.page), "Details: Pump 5");
    }

    @Test
    void c6NotApplicableWhenThereIsNoListOfEntries()
    {
        this.load("<p>Nothing listed.</p>", 1280);

        assertResult(Result.N_A, JLiteRubricChecks.c6EntryNamesLinkToDetail(this.page), "no table or list");
    }

    // ---------------------------------------------------------------------------------------------------------------- C7

    @Test
    void c7MeasuresTheColumnsAndFieldsOfTheFirstEntry()
    {
        this.load("<table><thead><tr><th>Name</th><th>City</th><th>Email</th><th>Status</th><th>Contact</th></tr></thead><tbody>"
                  + "<tr><td>A</td><td>B</td><td>C</td><td>D</td><td>E</td></tr><tr><td>A2</td><td>B2</td><td>C2</td><td>D2</td><td>E2</td></tr></tbody></table>",
                  1280);

        Outcome outcome = this.script("C7", "JLiteRubric.c7()");

        assertEquals(Result.MEASURED, outcome.result(), outcome.evidence());
        assertEquals(5, ((Number) outcome.data()
                                         .get("columns")).intValue(),
                     outcome.evidence());
        assertEquals(5, ((Number) outcome.data()
                                         .get("fields")).intValue(),
                     outcome.evidence());
    }

    @Test
    void c7ACollapsedTableOfThreeColumnsMeasuresThreeNotFive()
    {
        this.load("<table><thead><tr><th>Name</th><th>City</th><th class=\"hidden\" style=\"display:none\">Email</th></tr></thead><tbody>"
                  + "<tr><td>A</td><td>B</td><td style=\"display:none\">C</td></tr><tr><td>A2</td><td>B2</td><td style=\"display:none\">C2</td></tr></tbody></table>",
                  400);

        Outcome outcome = this.script("C7", "JLiteRubric.c7()");

        assertEquals(2, ((Number) outcome.data()
                                         .get("columns")).intValue(),
                     outcome.evidence());
        assertEquals(2, ((Number) outcome.data()
                                         .get("fields")).intValue(),
                     outcome.evidence());
    }

    private static final String ACTION_TOGGLE = "<td><button class=\"btn dropdown-toggle\"><i class=\"fa fa-ellipsis-v\"></i><span class=\"visually-hidden\">Actions for %s</span></button></td>";

    /** Plan-372 section 39 (K9 fix round 2): a column of row menu toggles is the means to act on an entry, not an attribute of it. */
    @Test
    void c7PositiveARowActionColumnOfMenuTogglesIsNotCountedAsAColumnOrAField()
    {
        this.load("<table><thead><tr><th>Name</th><th>City</th><th>Actions</th></tr></thead><tbody>"
                  + "<tr><td>A</td><td>B</td>" + ACTION_TOGGLE.formatted("A") + "</tr><tr><td>A2</td><td>B2</td>" + ACTION_TOGGLE.formatted("A2") + "</tr></tbody></table>",
                  1280);

        Outcome outcome = this.script("C7", "JLiteRubric.c7()");

        assertEquals(Result.MEASURED, outcome.result(), outcome.evidence());
        assertEquals(2, ((Number) outcome.data()
                                         .get("columns")).intValue(),
                     outcome.evidence());
        assertEquals(2, ((Number) outcome.data()
                                         .get("fields")).intValue(),
                     outcome.evidence());
        assertEquals(1, ((Number) outcome.data()
                                         .get("actionColumns")).intValue(),
                     outcome.evidence());
    }

    @Test
    void c7PositiveAToggleNamedOnlyByItsAriaLabelIsAlsoARowActionColumn()
    {
        this.load("<table><thead><tr><th>Name</th><th>City</th><th>Actions</th></tr></thead><tbody>"
                  + "<tr><td>A</td><td>B</td><td><button aria-label=\"Actions for A\"></button></td></tr>"
                  + "<tr><td>A2</td><td>B2</td><td><button aria-label=\"Actions for A2\"></button></td></tr></tbody></table>",
                  1280);

        Outcome outcome = this.script("C7", "JLiteRubric.c7()");

        assertEquals(2, ((Number) outcome.data()
                                         .get("columns")).intValue(),
                     outcome.evidence());
        assertEquals(2, ((Number) outcome.data()
                                         .get("fields")).intValue(),
                     outcome.evidence());
    }

    @Test
    void c7NegativeAColumnWhoseButtonsCarryAVisibleTextIsAnAttributeAndIsCounted()
    {
        this.load("<table><thead><tr><th>Name</th><th>City</th><th>Details</th></tr></thead><tbody>"
                  + "<tr><td>A</td><td>B</td><td><button>Show</button></td></tr><tr><td>A2</td><td>B2</td><td><button>Show</button></td></tr></tbody></table>",
                  1280);

        Outcome outcome = this.script("C7", "JLiteRubric.c7()");

        assertEquals(3, ((Number) outcome.data()
                                         .get("columns")).intValue(),
                     outcome.evidence());
        assertEquals(3, ((Number) outcome.data()
                                         .get("fields")).intValue(),
                     outcome.evidence());
        assertEquals(0, ((Number) outcome.data()
                                         .get("actionColumns")).intValue(),
                     outcome.evidence());
    }

    @Test
    void c7NegativeAColumnWithAToggleInOnlyOneRowIsNotARowActionColumn()
    {
        this.load("<table><thead><tr><th>Name</th><th>Note</th></tr></thead><tbody>"
                  + "<tr><td>A</td>" + ACTION_TOGGLE.formatted("A") + "</tr><tr><td>A2</td><td>text</td></tr></tbody></table>",
                  1280);

        Outcome outcome = this.script("C7", "JLiteRubric.c7()");

        assertEquals(2, ((Number) outcome.data()
                                         .get("columns")).intValue(),
                     outcome.evidence());
        assertEquals(0, ((Number) outcome.data()
                                         .get("actionColumns")).intValue(),
                     outcome.evidence());
    }

    @Test
    void c7NotApplicableWithoutAList()
    {
        this.load("<p>nothing</p>", 1280);

        assertResult(Result.N_A, this.script("C7", "JLiteRubric.c7()"), "no table or list");
    }

    // ---------------------------------------------------------------------------------------------------------------- C8

    private static final String STATUS_TABLE = "<table><thead><tr><th>Partner</th><th>Status</th></tr></thead><tbody>"
                                               + "<tr><td>A</td><td><span class=\"badge\">Active</span></td></tr><tr><td>B</td><td><span class=\"badge\">Active</span></td></tr>"
                                               + "<tr><td>C</td><td><span class=\"badge\">Inactive</span></td></tr><tr><td>D</td><td><span class=\"badge\">Active</span></td></tr></tbody></table>";

    @Test
    void c8NegativeAHeadingWithoutAnyCountAboveTheTableFails()
    {
        this.load("<h2>Overview</h2><p>Welcome to the list of partners.</p>" + STATUS_TABLE, 1280);

        assertResult(Result.FAIL, this.script("C8", "JLiteRubric.c8()"), "nothing above the first table");
    }

    @Test
    void c8NegativeTheCountStandingBelowTheTableDoesNotCount()
    {
        this.load(STATUS_TABLE + "<p>4 partners</p>", 1280);

        assertResult(Result.FAIL, this.script("C8", "JLiteRubric.c8()"), "nothing above the first table");
    }

    @Test
    void c8PositiveTheNumberOfEntriesInAHeadingAboveTheTablePasses()
    {
        this.load("<h2>Partners (4)</h2>" + STATUS_TABLE, 1280);

        assertResult(Result.PASS, this.script("C8", "JLiteRubric.c8()"), "the number of entries (4)");
    }

    @Test
    void c8PositiveTheNumberOfEntriesSharingAStatusAboveTheTablePasses()
    {
        this.load("<p>3 partners are active, the rest is not.</p>" + STATUS_TABLE, 1280);

        assertResult(Result.PASS, this.script("C8", "JLiteRubric.c8()"), "sharing a status (3)");
    }

    @Test
    void c8PositiveSummaryMarkupAboveTheTableCountsAndIsReportedAsTheSignal()
    {
        this.load("<section data-role=\"summary\"><p>Healthy</p></section>" + STATUS_TABLE, 1280);

        assertResult(Result.PASS, this.script("C8", "JLiteRubric.c8()"), "summary markup");
    }

    @Test
    void c8NotApplicableWithoutAList()
    {
        this.load("<h2>Partners (4)</h2>", 1280);

        assertResult(Result.N_A, this.script("C8", "JLiteRubric.c8()"), "no table or list");
    }

    // ---------------------------------------------------------------------------------------------------------------- C9

    @Test
    void c9NegativeTwoFilledPrimaryButtonsFail()
    {
        this.load("<button class=\"btn btn-primary\">Save</button> <button class=\"btn btn-primary\">Create</button>", 1280);

        assertResult(Result.FAIL, this.script("C9", "JLiteRubric.c9()"), "2 filled primary");
    }

    // C9 v2 (plan-372 section 39): at most one filled primary; exactly one when the view holds a form with a submit button

    @Test
    void c9NegativeTwoFilledPrimaryButtonsInAFormFail()
    {
        this.load("<form><input aria-label=\"Name\"><button type=\"button\" class=\"btn btn-primary\">Save</button> <button type=\"button\" class=\"btn btn-primary\">Create</button></form>", 1280);

        Outcome outcome = this.script("C9", "JLiteRubric.c9()");

        assertResult(Result.FAIL, outcome, "2 filled primary");
        assertEquals("exactly-one-with-form", outcome.data()
                                                     .get("rule"));
    }

    @Test
    void c9NegativeNoFilledPrimaryButtonInAFormFailsBecauseAFormWithASubmitNeedsExactlyOne()
    {
        this.load("<form><input aria-label=\"Name\"><button type=\"button\" class=\"btn btn-outline-primary\">Save</button> <button type=\"button\" class=\"btn btn-link\">Cancel</button></form>",
                  1280);

        Outcome outcome = this.script("C9", "JLiteRubric.c9()");

        assertResult(Result.FAIL, outcome, "0 filled primary");
        assertEquals("exactly-one-with-form", outcome.data()
                                                     .get("rule"));
        assertTrue(outcome.evidence()
                          .contains("exactly one filled primary is required"),
                   outcome.evidence());
    }

    @Test
    void c9PositiveNoFilledPrimaryButtonOnAViewWithoutAFormPassesBecauseNoActionIsRequired()
    {
        this.load("<h2>Pumps</h2><button class=\"btn btn-outline-primary\">Refresh</button> <button class=\"btn\">Export</button>", 1280);

        Outcome outcome = this.script("C9", "JLiteRubric.c9()");

        assertResult(Result.PASS, outcome, "0 filled primary");
        assertEquals("at-most-one", outcome.data()
                                           .get("rule"));
        assertEquals(0, ((Number) outcome.data()
                                         .get("count")).intValue());
        assertTrue(outcome.evidence()
                          .contains("at most one filled primary is allowed"),
                   outcome.evidence());
    }

    @Test
    void c9PositiveOneFilledPrimaryBesideSecondaryAndOutlineButtonsPasses()
    {
        this.load("<button class=\"btn btn-primary\">Save</button> <button class=\"btn btn-outline-primary\">Preview</button> <button class=\"btn\">Cancel</button>", 1280);

        assertResult(Result.PASS, this.script("C9", "JLiteRubric.c9()"), "1 filled primary");
    }

    @Test
    void c9PositiveOneFilledPrimaryInAFormPasses()
    {
        this.load("<form><input aria-label=\"Name\"><button type=\"button\" class=\"btn btn-link\">Cancel</button> <button type=\"button\" class=\"btn btn-primary\">Save</button></form>", 1280);

        Outcome outcome = this.script("C9", "JLiteRubric.c9()");

        assertResult(Result.PASS, outcome, "1 filled primary");
        assertEquals("exactly-one-with-form", outcome.data()
                                                     .get("rule"));
    }

    @Test
    void c9PositiveAFormWithOnlyALinkButtonAndAFieldToggleHasNoSubmitButtonSoNoPrimaryIsRequired()
    {
        this.load("<form><div class=\"input-group\"><input aria-label=\"Password\"><button type=\"button\" class=\"input-group-text\" aria-pressed=\"false\">Show</button></div>"
                  + "<button type=\"button\" class=\"btn btn-link\">Cancel</button></form>",
                  1280);

        Outcome outcome = this.script("C9", "JLiteRubric.c9()");

        assertResult(Result.PASS, outcome, "0 filled primary");
        assertEquals("at-most-one", outcome.data()
                                           .get("rule"));
    }

    @Test
    void c9V1StillAnswersAsItDidOnePrimaryPassesNoneAndTwoFail()
    {
        this.load("<button class=\"btn btn-primary\">Save</button>", 1280);
        assertResult(Result.PASS, this.script("C9v1", "JLiteRubric.c9v1()"), "1 filled primary");

        this.load("<button class=\"btn btn-outline-primary\">Refresh</button>", 1280);
        assertResult(Result.FAIL, this.script("C9v1", "JLiteRubric.c9v1()"), "0 filled primary");

        this.load("<button class=\"btn btn-primary\">Save</button> <button class=\"btn btn-primary\">Create</button>", 1280);
        assertResult(Result.FAIL, this.script("C9v1", "JLiteRubric.c9v1()"), "2 filled primary");
    }

    // ---------------------------------------------------------------------------------------------------------------- C10

    private static final String BOLD_WARNING = "<div role=\"alert\" class=\"alert\"><p style=\"font-weight:700\">This password cannot be recovered.</p><p>If you forget it, everything is lost.</p></div>";

    private Outcome c10(String body, Brief brief)
    {
        this.load(body, 1280);
        return this.script("C10", "JLiteRubric.c10('" + brief.name() + "')");
    }

    @Test
    void c10NegativeAWarningWhoseFirstSentenceIsNotBoldFails()
    {
        assertResult(Result.FAIL, this.c10(BOLD_WARNING.replace("font-weight:700", "font-weight:400"), Brief.SETUP), "font weight 400");
    }

    @Test
    void c10NegativeASetupScreenWithNoSuchWarningFailsRatherThanPassing()
    {
        assertResult(Result.FAIL, this.c10("<p>Create your vault below.</p>", Brief.SETUP), "no warning container");
    }

    @Test
    void c10PositiveABoldLeadSentenceInTheWarningPasses()
    {
        assertResult(Result.PASS, this.c10(BOLD_WARNING, Brief.SETUP), "font weight 700");
    }

    @Test
    void c10PositiveADashboardWarningAboveTheTableWithABoldLeadPasses()
    {
        String warning = "<section class=\"alert\"><p style=\"font-weight:700\">3 pumps need attention.</p><p>Pump 5 is in fault.</p></section>";

        assertResult(Result.PASS, this.c10(warning + STATUS_TABLE, Brief.DASHBOARD), "3 pumps need attention.");
    }

    @Test
    void c10NegativeADashboardWarningThatStandsBelowTheTableDoesNotCount()
    {
        String warning = "<section class=\"alert\"><p style=\"font-weight:700\">3 pumps need attention.</p></section>";

        assertResult(Result.FAIL, this.c10(STATUS_TABLE + warning, Brief.DASHBOARD), "no warning container");
    }

    @Test
    void c10NotApplicableForMasterDetailWithoutSuchAWarning()
    {
        assertResult(Result.N_A, this.c10("<p>Pick a partner.</p>", Brief.MASTER_DETAIL), "no warning container");
    }

    // ---------------------------------------------------------------------------------------------------------------- C11

    private static final String FRAME = "border:1px solid #444;padding:20px;";

    @Test
    void c11NegativeAHeadingLevelSkippedOnDescentFails()
    {
        this.load("<h1>Title</h1><h2>Section</h2><h4>Skipped to four</h4>", 1280);

        assertResult(Result.FAIL, this.script("C11", "JLiteRubric.c11()"), "heading levels skip: h2");
    }

    @Test
    void c11NegativeASubheadingDrawnLargerThanItsParentHeadingFails()
    {
        this.load("<h1>Title</h1><h2 style=\"font-size:20px\">Section</h2><h3 style=\"font-size:40px\">Sub</h3>", 1280);

        assertResult(Result.FAIL, this.script("C11", "JLiteRubric.c11()"), "h2 is drawn at 20px, smaller than h3 at 40px");
    }

    @Test
    void c11NegativeFramedContainersNestedFourDeepFail()
    {
        String inner = "<p>x</p>";
        for (int i = 0; i < 4; i++)
        {
            inner = "<div style=\"" + FRAME + "min-height:100px\">" + inner + "</div>";
        }
        this.load(inner, 1280);

        assertResult(Result.FAIL, this.script("C11", "JLiteRubric.c11()"), "nest 4 deep");
    }

    @Test
    void c11PositiveDescendingLevelsFallingSizesAndThreeLevelsOfFramesPass()
    {
        String inner = "<p>x</p>";
        for (int i = 0; i < 3; i++)
        {
            inner = "<div style=\"" + FRAME + "min-height:100px\">" + inner + "</div>";
        }
        this.load("<h1 style=\"font-size:32px\">Title</h1><h2 style=\"font-size:24px\">Section</h2><h3 style=\"font-size:18px\">Group</h3>" + inner, 1280);

        Outcome outcome = this.script("C11", "JLiteRubric.c11()");

        assertResult(Result.PASS, outcome, "deepest nesting 3");
    }

    // ---------------------------------------------------------------------------------------------------------------- C12

    @Test
    void c12NegativeLightGreyTextOnWhiteIsAnAxeViolation() throws IOException
    {
        this.load("<h1>Title</h1><p style=\"color:#ccc;background:#fff\">low contrast text here</p>", 1280);

        Outcome outcome = JLiteRubricChecks.c12Axe(this.page);

        assertResult(Result.FAIL, outcome, "color-contrast");
    }

    @Test
    void c12PositiveACleanPagePassesWithTheRulesThatRan() throws IOException
    {
        this.load("<h1>Title</h1><p>Readable text on a white page.</p>", 1280);

        Outcome outcome = JLiteRubricChecks.c12Axe(this.page);

        assertResult(Result.PASS, outcome, "0 violations");
    }
}
