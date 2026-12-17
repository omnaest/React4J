package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.omnaest.react4j.component.form.lint.ContextIdConflictLint;
import org.omnaest.react4j.component.section.lint.SectionStructureLint;
import org.omnaest.react4j.template.CrudListTemplate;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;
import com.microsoft.playwright.options.WaitForSelectorState;

/**
 * Plan-372 K7a1: the {@code crud-list} screen template ({@link CrudListTemplate}) as served by the template gallery under {@code react4j.template=crud-list},
 * in a real browser, on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through {@code data-bs-theme}, see {@link #extraColorModes()}). The
 * subclass supplies the Spring context; each of them runs these checks.
 * <ul>
 * <li>The page: WIDE, the title, the primary "New pump" action in the page header, one table with a link for every name and every key attribute in its own
 * column, a row menu per row, and (at 400) stacked records that keep every field.</li>
 * <li>Edit saves, Cancel discards, a missing name is answered with a validation message; New adds a pump.</li>
 * <li><b>The acknowledgement (the user's firm rule):</b> Delete names the pump, states the consequence with a bold lead, and does nothing until the checkbox is
 * ticked; ticked, it removes the pump and shows a note naming it.</li>
 * <li>The empty state with its action once every pump is gone.</li>
 * <li>Keyboard: the link, then the row menu, then the next link, in that order; the menu opens with Enter.</li>
 * <li>Every open dialog is named by its title (kanban b7766818: {@code aria-labelledby} resolves, axe finds no {@code aria-dialog-name}).</li>
 * <li>Ids unique, nothing scrolls sideways at 400, axe finds no critical violation and no serious {@code color-contrast}, the structure lint and the context
 * id lint are clean.</li>
 * </ul>
 * Every probe has a negative control in this class (testing P13). The pumps are server state shared by the tests of one context, so the one test that needs the
 * pristine list runs first, the screenshots second, each other test works on pumps of its own and counts relative to what it finds, and the test that
 * deletes every pump runs last.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
abstract class CrudListTemplateChecks extends ThemeBrowserSupport
{
    /**
     * The served root is a cache element that the server builds again 10 seconds after it was built ({@code ui.cache.duration}), and building it again runs the
     * template's {@code apply}, which creates the pumps and the dialog state anew. These checks hold server state across many seconds (an editor opened, a
     * delete in progress, all eight pumps deleted), so each IT keeps its root for the whole run: the precondition is explicit, not left to the timing.
     */
    static final String         ROOT_KEPT_PROPERTY     = "ui.cache.duration=86400";

    static final int            DESKTOP_WIDTH          = 1280;
    static final int            PHONE_WIDTH            = 400;
    static final int            VIEWPORT_HEIGHT        = 900;
    static final int            PHONE_LIST_HEIGHT      = 2300;

    private static final Path   SCREENSHOT_DIRECTORY   = Paths.get("..", "..", "..", "docs", "templates", "crud-list");
    private static final Path   AXE_SCRIPT             = Paths.get("..", "..", "react4j-core-ui", "src", "main", "react", "node_modules", "axe-core", "axe.min.js");

    private static final String NO_MOTION_STYLE        = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                         + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS             = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";
    private static final String ROWS                   = "main table.table-sm tbody tr";
    private static final String RECORDS                = "main [role=list] > [role=listitem]";

    private static final String OVERFLOW_JS            = "() => ({ scrollWidth: document.documentElement.scrollWidth, clientWidth: document.documentElement.clientWidth,"
                                                         + " bodyScrollWidth: document.body.scrollWidth })";
    /** Every id of the WHOLE document (modals live in a portal outside main) that occurs more than once, ids inside an inline svg excepted. */
    private static final String DUPLICATE_IDS_JS       = "() => { const seen = {}; const dup = [];"
                                                         + " document.querySelectorAll('[id]').forEach(e => { if (e.closest('svg')) { return; } seen[e.id] = (seen[e.id] || 0) + 1; });"
                                                         + " Object.keys(seen).forEach(id => { if (seen[id] > 1) { dup.push(id); } }); return dup; }";
    private static final String DANGLING_REFERENCES_JS = "() => { const bad = []; ['aria-controls', 'aria-labelledby', 'aria-describedby'].forEach(attribute => {"
                                                         + " document.querySelectorAll('[' + attribute + ']').forEach(e => { (e.getAttribute(attribute) || '').split(/\\s+/).filter(t => t.length > 0)"
                                                         + ".forEach(id => { if (document.querySelectorAll('[id=\"' + id + '\"]').length !== 1) { bad.push(attribute + ' ' + id); } }); }); }); return bad; }";
    private static final String ACTIVE_ELEMENT_JS      = "() => { const a = document.activeElement; if (!a) { return { label: null, text: null }; }"
                                                         + " return { label: a.getAttribute('aria-label'), text: a.textContent.trim(), cls: a.className }; }";
    private static final String BOLD_LEAD_JS           = "dialog => { const strong = Array.from(dialog.querySelectorAll('strong, b')).find(e => e.textContent.trim() === '"
                                                         + CrudListTemplate.DELETE_LEAD + "');"
                                                         + " if (!strong) { return { found: false }; } return { found: true, weight: parseInt(getComputedStyle(strong).fontWeight, 10) }; }";

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    /**
     * The stem of the screenshot files ({@code crud-list-modern-light}), or null for a sheet that gets none
     */
    protected String screenshotStem()
    {
        return null;
    }

    /**
     * Whether this class also writes the screenshot of the delete modal at desktop width
     */
    protected boolean writesDeleteScreenshot()
    {
        return false;
    }

    /**
     * Colour modes to check besides the served one, each applied as {@code data-bs-theme} on the root element
     */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    // ---- freshness and the pristine start

    @Test
    public void testTheServedStylesheetAndBundleAreTheOnesTheChecksAreAbout()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet()), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-table-record", "react4j-empty-state", "react4j-form-buttons"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    /**
     * Runs first: the page as it is served. One main and one h1 (the title), the primary "New pump" action in the page header, eight pumps in one compact
     * table whose names are links, every key attribute in its own column header, and every row has an action menu; no dialog is open. At 400 the table is
     * eight stacked records that keep every field.
     */
    @Test
    @Order(0)
    public void testThePageHoldsTheTitleThePrimaryNewActionAndEightPumpsWithEveryKeyAttributeInlineAndARowMenuEach()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);

        assertEquals(1, this.page.locator("main")
                                 .count());
        assertEquals(1, this.page.locator("h1")
                                 .count());
        assertEquals(CrudListTemplate.TITLE, this.page.locator("h1")
                                                      .innerText());
        assertEquals(String.format(CrudListTemplate.SUBTITLE, 8), this.page.locator("main .react4j-page-subtitle")
                                                                           .innerText());
        Locator newAction = this.page.locator("main .react4j-page-actions")
                                     .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.NEW_LABEL)
                                                                                               .setExact(true));
        assertEquals(1, newAction.count(), "the page header holds the New action");
        assertTrue(String.valueOf(newAction.getAttribute("class"))
                         .contains("btn-primary"),
                   "the New action is the primary button: " + newAction.getAttribute("class"));
        assertEquals(1, this.page.locator("main h2", new Page.LocatorOptions().setHasText("Pumps (8)"))
                                 .count());
        assertEquals(8, this.page.locator(ROWS)
                                 .count(),
                     "the denominator: eight pumps");
        assertEquals(8, this.page.locator(ROWS + " button.react4j-inline-link")
                                 .count(),
                     "every name is a link");
        assertEquals(List.of("Name", "Location", "Status", "Flow", "Last service", "Actions"), this.page.locator("main table.table-sm thead th")
                                                                                                        .allTextContents()
                                                                                                        .stream()
                                                                                                        .map(String::trim)
                                                                                                        .toList(),
                     "every key attribute has its own column");
        assertEquals(8, this.page.locator(ROWS + " .badge")
                                 .count(),
                     "the status is a badge in every row");
        assertEquals(8, this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(Pattern.compile("^" + CrudListTemplate.ACTIONS_LABEL)))
                                 .count(),
                     "every row has an action menu");
        assertEquals(0, this.page.getByRole(AriaRole.DIALOG)
                                 .count(),
                     "no dialog is open");
        assertEquals(List.of(), this.overflow());

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(8, this.page.locator(RECORDS)
                                 .count(),
                     "at 400 the list is eight stacked records");
        // the five fields of a record are its title line (the first column, plan-372 section 39) and four labelled fields
        assertEquals(8, this.page.locator(RECORDS + " .react4j-table-record-title")
                                 .count(),
                     "every record has its title line");
        assertTrue(this.page.locator(RECORDS + " .react4j-table-record-title")
                            .allTextContents()
                            .stream()
                            .noneMatch(String::isBlank),
                   "every title line holds the first field");
        assertEquals(8 * 4, this.page.locator(RECORDS + " dt")
                                     .count(),
                     "every record keeps its other four fields, each with its column title");
        assertEquals(8 * 4, this.page.locator(RECORDS + " dd")
                                     .count(),
                     "every record keeps the value of its other four fields");
        assertEquals(List.of(), this.overflow());
    }

    // ---- screenshots from the pristine list (Order 1, before any test changes a pump)

    @Test
    @Order(1)
    public void testTheScreenshotsAreWrittenFromTheUntouchedListAtDesktopAndPhoneWidthAndTheDeleteModal() throws IOException
    {
        if (this.screenshotStem() == null)
        {
            return;
        }
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(8, this.page.locator(ROWS)
                                 .count(),
                     "pristine fixture data: eight pumps");
        assertEquals("Boiler room", this.locationOf("Pump 1"), "pristine fixture data: nothing has been saved yet");
        this.persistScreenshot(this.screenshotStem() + "-desktop.png");

        if (this.writesDeleteScreenshot())
        {
            this.openDelete("Pump 3");
            this.page.waitForFunction(SETTLED_JS);
            this.persistScreenshot(this.screenshotStem() + "-delete.png");
            this.dialog()
                .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.CANCEL_LABEL)
                                                                          .setExact(true))
                .click();
            this.closed();
        }

        this.openAt(PHONE_WIDTH, PHONE_LIST_HEIGHT);
        this.persistScreenshot(this.screenshotStem() + "-phone.png");
    }

    // ---- edit and new

    @Test
    public void testEditOpensFromTheNameLinkSavesTheChangedValuesAndTheListShowsThem()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        int before = this.page.locator(ROWS)
                              .count();

        this.pump("Pump 2")
            .click();
        Locator dialog = this.dialogTitled(String.format(CrudListTemplate.EDIT_TITLE, "Pump 2"));
        assertEquals("Pump 2", this.field(dialog, CrudListTemplate.NAME_LABEL)
                                   .inputValue());
        assertEquals("Boiler room", this.field(dialog, CrudListTemplate.LOCATION_LABEL)
                                        .inputValue());
        assertEquals("11.8", this.field(dialog, CrudListTemplate.FLOW_LABEL)
                                 .inputValue());
        assertEquals("2026-10-02", this.field(dialog, CrudListTemplate.SERVICE_LABEL)
                                       .inputValue());
        this.field(dialog, CrudListTemplate.LOCATION_LABEL)
            .fill("Annex");
        this.field(dialog, CrudListTemplate.FLOW_LABEL)
            .fill("13.5");
        dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.SAVE_LABEL)
                                                                        .setExact(true))
              .click();
        this.closed();

        assertEquals("Annex", this.locationOf("Pump 2"), "the saved location is in the list");
        assertEquals(before, this.page.locator(ROWS)
                                      .count(),
                     "an edit adds no row");
        assertTrue(this.rowOf("Pump 2")
                       .innerText()
                       .contains("13.5 l/s"),
                   "the saved flow is in the list");
        assertEquals("Boiler room", this.locationOf("Pump 1"), "another pump is untouched");
    }

    @Test
    public void testCancelDiscardsWhatWasTypedAndReopeningStartsAgainFromTheStoredValues()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.pump("Pump 4")
            .click();
        Locator dialog = this.dialogTitled(String.format(CrudListTemplate.EDIT_TITLE, "Pump 4"));
        this.field(dialog, CrudListTemplate.LOCATION_LABEL)
            .fill("Nowhere");
        dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.CANCEL_LABEL)
                                                                        .setExact(true))
              .click();
        this.closed();
        assertEquals("Cooling loop", this.locationOf("Pump 4"), "Cancel stores nothing");

        this.pump("Pump 4")
            .click();
        Locator again = this.dialogTitled(String.format(CrudListTemplate.EDIT_TITLE, "Pump 4"));
        assertEquals("Cooling loop", this.field(again, CrudListTemplate.LOCATION_LABEL)
                                         .inputValue(),
                     "a reopened editor shows the stored values, not what was typed before Cancel");
        again.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.CANCEL_LABEL)
                                                                       .setExact(true))
             .click();
        this.closed();
    }

    @Test
    public void testSavingWithoutANameOrWithAnUnreadableFlowShowsTheValidationMessageAndKeepsTheEditorOpen()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.pump("Pump 6")
            .click();
        Locator dialog = this.dialogTitled(String.format(CrudListTemplate.EDIT_TITLE, "Pump 6"));
        this.field(dialog, CrudListTemplate.NAME_LABEL)
            .fill("");
        this.save(dialog);
        dialog.getByText(CrudListTemplate.NAME_REQUIRED)
              .waitFor(new Locator.WaitForOptions().setTimeout(10000));
        assertEquals(1, this.page.getByRole(AriaRole.DIALOG)
                                 .count(),
                     "the editor stays open");

        this.field(dialog, CrudListTemplate.NAME_LABEL)
            .fill("Pump 6");
        this.field(dialog, CrudListTemplate.FLOW_LABEL)
            .fill("fast");
        this.save(dialog);
        dialog.getByText(CrudListTemplate.FLOW_INVALID)
              .waitFor(new Locator.WaitForOptions().setTimeout(10000));
        dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.CANCEL_LABEL)
                                                                        .setExact(true))
              .click();
        this.closed();
        assertEquals("Well house", this.locationOf("Pump 6"));
    }

    @Test
    public void testNewPumpOpensAnEmptyEditorAndSavingAddsARow()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        int before = this.page.locator(ROWS)
                              .count();
        this.page.locator("main .react4j-page-actions")
                 .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.NEW_LABEL)
                                                                           .setExact(true))
                 .click();
        Locator dialog = this.dialogTitled(CrudListTemplate.NEW_TITLE);
        assertEquals("", this.field(dialog, CrudListTemplate.NAME_LABEL)
                             .inputValue(),
                     "the new pump's editor starts empty");

        this.field(dialog, CrudListTemplate.NAME_LABEL)
            .fill("Pump Z");
        this.field(dialog, CrudListTemplate.LOCATION_LABEL)
            .fill("Roof");
        this.field(dialog, CrudListTemplate.FLOW_LABEL)
            .fill("3.2");
        this.save(dialog);
        this.closed();

        assertEquals(before + 1, this.page.locator(ROWS)
                                          .count());
        assertEquals("Roof", this.locationOf("Pump Z"));
    }

    // ---- delete with an acknowledgement (AC2)

    /**
     * The delete dialog names the pump, states the consequence with a bold lead, holds the acknowledgement checkbox (unticked) and a DANGER Delete button
     * with Cancel as a link before it.
     */
    @Test
    public void testTheDeleteDialogNamesThePumpStatesTheConsequenceWithABoldLeadAndOffersTheAcknowledgement()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.openDelete("Pump 5");
        Locator dialog = this.dialogTitled(String.format(CrudListTemplate.DELETE_TITLE, "Pump 5"));

        assertTrue(dialog.innerText()
                         .contains(CrudListTemplate.DELETE_LEAD + String.format(CrudListTemplate.DELETE_CONSEQUENCE, "Pump 5")),
                   "the consequence names the pump: " + dialog.innerText());
        @SuppressWarnings("unchecked")
        Map<String, Object> lead = (Map<String, Object>) dialog.evaluate(BOLD_LEAD_JS);
        assertEquals(List.of(), boldLeadViolations(lead));
        Locator ticked = dialog.getByLabel(CrudListTemplate.ACKNOWLEDGEMENT_LABEL, new Locator.GetByLabelOptions().setExact(true));
        assertEquals(1, ticked.count());
        assertFalse(ticked.isChecked(), "the acknowledgement starts unticked");
        Locator delete = dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.DELETE_LABEL)
                                                                                         .setExact(true));
        assertTrue(String.valueOf(delete.getAttribute("class"))
                         .contains("btn-danger"),
                   "the Delete button is the danger button: " + delete.getAttribute("class"));
        Locator cancel = dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.CANCEL_LABEL)
                                                                                         .setExact(true));
        assertTrue(String.valueOf(cancel.getAttribute("class"))
                         .contains("btn-link"),
                   "Cancel is a link, not a filled button: " + cancel.getAttribute("class"));
        assertTrue(this.isBefore(cancel, delete), "Cancel comes before Delete, the destructive action last");

        // negative control of the lead probe: a lead that is not bold is reported
        dialog.page()
              .addStyleTag(new Page.AddStyleTagOptions().setContent("[role=dialog] strong, [role=dialog] b { font-weight: 400 !important; }"));
        @SuppressWarnings("unchecked")
        Map<String, Object> plain = (Map<String, Object>) dialog.evaluate(BOLD_LEAD_JS);
        assertFalse(boldLeadViolations(plain).isEmpty(), "a lead at weight 400 must be reported: " + plain);
        cancel.click();
        this.closed();
    }

    /**
     * AC2, the gate (plan-372 section 39, K9 fix round 1, F2): the Delete button is disabled until the acknowledgement is ticked, so an unticked click sends no
     * event and the pump stays; once ticked, the button is enabled, the click removes the pump and the list shows a note naming it, and unticking disables it
     * again. Red first: without {@code withDisabledUntilChecked} the button is enabled on the unticked dialog and the first assertion fails.
     */
    @Test
    public void testDeleteIsDisabledUntilTheAcknowledgementIsTickedThenRemovesThePumpAndNamesItInANote()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        int before = this.page.locator(ROWS)
                              .count();
        List<String> events = AcknowledgementWire.recordEventBodies(this.page);
        this.openDelete("Pump 7");
        Locator dialog = this.dialogTitled(String.format(CrudListTemplate.DELETE_TITLE, "Pump 7"));
        Locator delete = dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.DELETE_LABEL)
                                                                                         .setExact(true));
        Locator box = dialog.getByLabel(CrudListTemplate.ACKNOWLEDGEMENT_LABEL, new Locator.GetByLabelOptions().setExact(true));

        assertTrue(delete.isDisabled(), "unticked: the Delete button is disabled");
        events.clear();
        delete.click(new Locator.ClickOptions().setForce(true)
                                               .setTimeout(2000));
        this.page.waitForFunction(SETTLED_JS);
        assertEquals(List.of(), events, "a click on the disabled button sends no event");
        assertEquals(1, this.page.getByRole(AriaRole.DIALOG)
                                 .count(),
                     "the unticked click leaves the dialog open");
        assertEquals(1, this.pumpLinks("Pump 7")
                            .count(),
                     "the unticked click removed nothing");
        assertEquals(before, this.page.locator(ROWS)
                                      .count());

        box.check();
        this.page.waitForFunction(SETTLED_JS);
        assertTrue(delete.isEnabled(), "ticked: the Delete button is enabled");
        box.uncheck();
        assertTrue(delete.isDisabled(), "unticked again: the Delete button is disabled again");
        box.check();
        this.page.waitForFunction(SETTLED_JS);
        delete.click();
        this.closed();

        assertEquals(0, this.pumpLinks("Pump 7")
                            .count(),
                     "the ticked click removes the pump");
        assertEquals(before - 1, this.page.locator(ROWS)
                                          .count());
        Locator note = this.page.locator("main [data-role='note']");
        assertEquals(1, note.count(), "one NOTE section after the deletion");
        assertTrue(note.innerText()
                       .contains(CrudListTemplate.DELETED_NOTE_TITLE)
                   && note.innerText()
                          .contains(String.format(CrudListTemplate.DELETED_NOTE_TEXT, "Pump 7")),
                   "the note names what was deleted: " + note.innerText());
    }

    /**
     * The second line of defence stays: the server's own check. The page cannot press a disabled button, so the event of a legitimate click (box ticked) is
     * captured and kept from the server (the request is aborted), the acknowledgement of it is set to false and the event is replayed on the wire. The server
     * answers it with the message on the checkbox and removes nothing.
     */
    @Test
    public void testAnEventSentWithTheGateBypassedIsRefusedByTheServerAndThePumpStays() throws Exception
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        int before = this.page.locator(ROWS)
                              .count();
        this.openDelete("Pump 6");
        Locator dialog = this.dialogTitled(String.format(CrudListTemplate.DELETE_TITLE, "Pump 6"));
        dialog.getByLabel(CrudListTemplate.ACKNOWLEDGEMENT_LABEL, new Locator.GetByLabelOptions().setExact(true))
              .check();
        this.page.waitForFunction(SETTLED_JS);

        List<String> bodies = new java.util.concurrent.CopyOnWriteArrayList<>();
        this.page.route("**/ui/event", route ->
        {
            if (route.request()
                     .postData() != null)
            {
                bodies.add(route.request()
                                .postData());
            }
            route.abort();
        });
        dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.DELETE_LABEL)
                                                                        .setExact(true))
              .click();
        this.page.waitForCondition(() -> !bodies.isEmpty());
        this.page.unroute("**/ui/event");
        assertEquals(1, bodies.size(), "the legitimate click sent one event: " + bodies);

        AcknowledgementWire.Unticked bypass = AcknowledgementWire.untick(bodies.get(0), "acknowledged");
        assertTrue(bypass.changed > 0, "the captured event carries the acknowledgement, so it can be replayed unticked: " + bodies.get(0));
        String refusal = AcknowledgementWire.replay(this.page, this.baseUrl(), bypass.body);
        assertTrue(refusal.contains(CrudListTemplate.ACKNOWLEDGEMENT_NEEDED), "the bypassed event is refused by the server: " + refusal);

        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(before, this.page.locator(ROWS)
                                      .count(),
                     "the bypassed event removed nothing");
        assertEquals(1, this.pumpLinks("Pump 6")
                            .count());
    }

    @Test
    public void testAReopenedDeleteDialogStartsUntickedSoTheAcknowledgementIsGivenOncePerDialog()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.openDelete("Pump 8");
        Locator first = this.dialogTitled(String.format(CrudListTemplate.DELETE_TITLE, "Pump 8"));
        first.getByLabel(CrudListTemplate.ACKNOWLEDGEMENT_LABEL, new Locator.GetByLabelOptions().setExact(true))
             .check();
        first.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.CANCEL_LABEL)
                                                                       .setExact(true))
             .click();
        this.closed();

        this.openDelete("Pump 8");
        Locator second = this.dialogTitled(String.format(CrudListTemplate.DELETE_TITLE, "Pump 8"));
        assertFalse(second.getByLabel(CrudListTemplate.ACKNOWLEDGEMENT_LABEL, new Locator.GetByLabelOptions().setExact(true))
                          .isChecked(),
                    "a reopened delete dialog starts unticked: an acknowledgement is given once per dialog");
        second.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.CANCEL_LABEL)
                                                                        .setExact(true))
              .click();
        this.closed();
    }

    // ---- keyboard

    /**
     * From the name link the next stop is the row menu of the same row, then the name link of the next row; Enter opens the menu; the editor opens from
     * the keyboard. The negative control takes the menu out of the tab order and the probe reports it.
     */
    @Test
    public void testTheKeyboardReachesTheNameLinkThenItsRowMenuThenTheNextLinkAndEnterOpensTheMenuAndTheEditor()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), this.tabOrderViolations("Pump 1", "Pump 2"));

        this.pump("Pump 1")
            .focus();
        this.page.keyboard()
                 .press("Tab");
        this.page.keyboard()
                 .press("Enter");
        Locator menu = this.page.locator(".dropdown-menu.show");
        menu.waitFor(new Locator.WaitForOptions().setTimeout(10000));
        assertEquals(List.of(CrudListTemplate.EDIT_LABEL, CrudListTemplate.DELETE_LABEL), menu.locator(".dropdown-item")
                                                                                              .allInnerTexts()
                                                                                              .stream()
                                                                                              .map(String::trim)
                                                                                              .toList(),
                     "Enter on the row menu opens Edit and Delete");
        this.page.keyboard()
                 .press("Escape");

        this.pump("Pump 3")
            .focus();
        this.page.keyboard()
                 .press("Enter");
        this.dialogTitled(String.format(CrudListTemplate.EDIT_TITLE, "Pump 3"));
        this.page.keyboard()
                 .press("Escape");
        this.closed();
        assertEquals(0, this.page.getByRole(AriaRole.DIALOG)
                                 .count(),
                     "Escape closes the editor");

        // negative control: with the menu out of the tab order the same probe reports it
        this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(CrudListTemplate.ACTIONS_LABEL + "Pump 1")
                                                                        .setExact(true))
                 .evaluate("e => e.setAttribute('tabindex', '-1')");
        List<String> violations = this.tabOrderViolations("Pump 1", "Pump 2");
        assertFalse(violations.isEmpty(), "a row menu that Tab skips must be reported");
    }

    // ---- ids, overflow, axe, lints

    @Test
    public void testIdsAreUniqueEveryReferenceResolvesAndNothingScrollsSidewaysAtBothWidthsAlsoWithAMenuAndEachDialogOpen()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            this.assertCleanPage("list at " + width);

            this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(CrudListTemplate.ACTIONS_LABEL + "Pump 1")
                                                                            .setExact(true))
                     .click();
            this.page.locator(".dropdown-menu.show")
                     .waitFor(new Locator.WaitForOptions().setTimeout(10000));
            this.assertCleanPage("row menu open at " + width);
            this.page.keyboard()
                     .press("Escape");

            this.pump("Pump 1")
                .click();
            this.dialogTitled(String.format(CrudListTemplate.EDIT_TITLE, "Pump 1"));
            this.assertCleanPage("editor at " + width);
            this.page.keyboard()
                     .press("Escape");
            this.closed();

            this.openDelete("Pump 1");
            this.dialogTitled(String.format(CrudListTemplate.DELETE_TITLE, "Pump 1"));
            this.assertCleanPage("delete dialog at " + width);
            this.page.keyboard()
                     .press("Escape");
            this.closed();
        }
    }

    @Test
    public void testTheOverflowAndIdProbesReportASidewaysScrollAndADuplicatedIdAndADanglingReference()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), this.overflow());
        assertEquals(List.of(), this.duplicateIds());
        assertEquals(List.of(), this.danglingReferences());

        this.page.evaluate("() => { const wide = document.createElement('div'); wide.style.width = '900px'; wide.style.height = '10px'; wide.id = 'wide';"
                           + " document.body.appendChild(wide); const copy = document.createElement('div'); copy.id = 'wide'; document.body.appendChild(copy);"
                           + " copy.setAttribute('aria-controls', 'nothing-there'); }");
        assertFalse(this.overflow()
                        .isEmpty(),
                    "a 900px element at 400 must be reported as sideways scroll");
        assertEquals(List.of("wide"), this.duplicateIds());
        assertEquals(List.of("aria-controls nothing-there"), this.danglingReferences());
    }

    @Test
    public void testAxeFindsNoCriticalViolationAndNoSeriousColorContrastOnTheListAndEachDialogInEveryMode() throws IOException
    {
        List<String> failures = new ArrayList<>();
        for (String mode : this.colorModes())
        {
            for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
            {
                this.openAt(width, VIEWPORT_HEIGHT);
                this.applyColorMode(mode);
                this.collectAxe(failures, mode, width + " list");

                this.pump("Pump 1")
                    .click();
                this.dialogTitled(String.format(CrudListTemplate.EDIT_TITLE, "Pump 1"));
                this.collectAxe(failures, mode, width + " editor");
                this.page.keyboard()
                         .press("Escape");
                this.closed();

                this.openDelete("Pump 1");
                Locator dialog = this.dialogTitled(String.format(CrudListTemplate.DELETE_TITLE, "Pump 1"));
                // since the gate (plan-372 section 39) the refusal state cannot be reached by a click: the dialog is read with the button disabled and with it enabled
                this.collectAxe(failures, mode, width + " delete dialog, Delete disabled");
                dialog.getByLabel(CrudListTemplate.ACKNOWLEDGEMENT_LABEL, new Locator.GetByLabelOptions().setExact(true))
                      .check();
                this.page.waitForFunction(SETTLED_JS);
                this.collectAxe(failures, mode, width + " delete dialog, Delete enabled");
                this.page.keyboard()
                         .press("Escape");
                this.closed();
            }
        }
        assertEquals(List.of(), failures);
    }

    /**
     * Kanban b7766818: every open Modal is named. The dialog of the editor and of the delete confirmation carries {@code aria-labelledby} pointing at exactly one
     * element, its title, and axe finds no {@code aria-dialog-name} violation. Negative control: with the attribute removed from the open dialog the same axe
     * run reports the violation, so the check can fail.
     */
    @Test
    public void testEveryOpenDialogIsNamedByItsTitleAndAxeFindsNoDialogNameViolation() throws IOException
    {
        for (String mode : this.colorModes())
        {
            this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
            this.applyColorMode(mode);

            this.pump("Pump 1")
                .click();
            Locator editor = this.dialogTitled(String.format(CrudListTemplate.EDIT_TITLE, "Pump 1"));
            assertEquals(List.of(), this.dialogNameViolations(editor, String.format(CrudListTemplate.EDIT_TITLE, "Pump 1")), "editor, mode " + mode);
            assertEquals(List.of(), this.axeDialogNameViolations(), "axe on the open editor, mode " + mode);
            this.page.keyboard()
                     .press("Escape");
            this.closed();

            this.openDelete("Pump 1");
            Locator confirmation = this.dialogTitled(String.format(CrudListTemplate.DELETE_TITLE, "Pump 1"));
            assertEquals(List.of(), this.dialogNameViolations(confirmation, String.format(CrudListTemplate.DELETE_TITLE, "Pump 1")), "delete dialog, mode " + mode);
            assertEquals(List.of(), this.axeDialogNameViolations(), "axe on the open delete dialog, mode " + mode);

            // negative control: an unnamed dialog is reported by both probes
            confirmation.evaluate("dialog => dialog.removeAttribute('aria-labelledby')");
            assertFalse(this.dialogNameViolations(confirmation, String.format(CrudListTemplate.DELETE_TITLE, "Pump 1"))
                            .isEmpty(),
                        "a dialog without aria-labelledby must be reported");
            assertFalse(this.axeDialogNameViolations()
                            .isEmpty(),
                        "axe must report aria-dialog-name for a dialog without a name");
            this.page.keyboard()
                     .press("Escape");
            this.closed();
        }
    }
    @Test
    public void testTheStructureLintAndTheContextIdLintAreCleanOverTheRealUiWithAnEditorOpenAndTheAxeGateCanFail() throws IOException
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.pump("Pump 1")
            .click();
        this.dialogTitled(String.format(CrudListTemplate.EDIT_TITLE, "Pump 1"));
        // the served document is read once the server answers with the open editor (one flaky run read it without: it is polled, never slept on)
        this.page.waitForFunction("() => fetch('/ui').then(r => r.text()).then(t => t.includes('\"type\":\"FORM\"'))");
        String ui = this.page.request()
                             .get(this.baseUrl() + "/ui")
                             .text();

        assertTrue(ui.contains("\"type\":\"SECTION\"") && ui.contains("\"type\":\"FORM\""),
                   "the document holds a section and a form, so 'clean' is not 'nothing read': " + ui.substring(0, Math.min(600, ui.length())));
        assertEquals(List.of(), SectionStructureLint.findingsIn(ui));
        assertEquals(List.of(), ContextIdConflictLint.findingsIn(ui));
        assertTrue(ui.contains("\"contextId\":\"pump-1-o"), "the form carries its record key");
        this.page.keyboard()
                 .press("Escape");
        this.closed();

        this.page.setContent("<main><h1>x</h1><p style='color:#ccc;background:#fff'>low contrast text here</p></main>");
        assertTrue(this.runAxe()
                       .stream()
                       .anyMatch(violation -> "color-contrast".equals(violation.get("id")) && "serious".equals(violation.get("impact"))),
                   "axe must report light grey on white");
    }

    // ---- the empty state (runs last: it deletes every pump)

    @Test
    @Order(Integer.MAX_VALUE)
    public void testDeletingEveryPumpShowsTheEmptyStateWithItsNewActionWhichOpensTheEditor() throws IOException
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        int guard = 0;
        while (this.page.locator(ROWS)
                        .count() > 0
               && guard++ < 30)
        {
            String name = this.page.locator(ROWS + " button.react4j-inline-link")
                                   .first()
                                   .innerText()
                                   .trim();
            this.openDelete(name);
            Locator dialog = this.dialogTitled(String.format(CrudListTemplate.DELETE_TITLE, name));
            dialog.getByLabel(CrudListTemplate.ACKNOWLEDGEMENT_LABEL, new Locator.GetByLabelOptions().setExact(true))
                  .check();
            this.page.waitForFunction(SETTLED_JS);
            dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.DELETE_LABEL)
                                                                            .setExact(true))
                  .click();
            this.closed();
        }

        assertEquals(0, this.page.locator("main table")
                                 .count(),
                     "no table without pumps");
        Locator empty = this.page.locator("main .react4j-empty-state");
        assertEquals(1, empty.count(), "the empty state shows");
        assertEquals(CrudListTemplate.EMPTY_TITLE, empty.locator(".react4j-empty-state-title")
                                                        .innerText());
        assertEquals(CrudListTemplate.EMPTY_TEXT, empty.locator(".react4j-empty-state-text")
                                                       .innerText());
        assertEquals(1, empty.locator("i.fas")
                             .count(),
                     "the empty state has its icon");
        assertEquals(1, this.page.locator("main h2", new Page.LocatorOptions().setHasText("Pumps (0)"))
                                 .count());
        assertEquals(1, this.page.locator("main [data-role='note']")
                                 .count(),
                     "the last deletion is still named in the note");
        assertEquals(List.of(), this.duplicateIds());

        List<String> failures = new ArrayList<>();
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            this.collectAxe(failures, this.colorModes()
                                          .get(0),
                            width + " empty state");
            assertEquals(List.of(), this.overflow(), "empty state at " + width);
        }
        assertEquals(List.of(), failures);

        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        // wait for the state that is used, the empty state's own action, not for the h1 that openAt waits for
        Locator emptyAction = empty.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.NEW_LABEL)
                                                                                             .setExact(true));
        emptyAction.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE)
                                                        .setTimeout(10000));
        this.page.waitForFunction(SETTLED_JS);
        emptyAction.click();
        this.dialogTitled(CrudListTemplate.NEW_TITLE);
    }

    // ---- probes

    static List<String> boldLeadViolations(Map<String, Object> lead)
    {
        if (!Boolean.TRUE.equals(lead.get("found")))
        {
            return List.of("the bold lead '" + CrudListTemplate.DELETE_LEAD + "' was not found as an element of its own: " + lead);
        }
        int weight = ((Number) lead.get("weight")).intValue();
        return weight >= TableChecks.MIN_SELECTED_WEIGHT ? List.of() : List.of("the lead has weight " + weight + ", below " + TableChecks.MIN_SELECTED_WEIGHT);
    }

    /**
     * Focus on the link of {@code pump}, Tab: the row menu of that pump; Tab again: the link of {@code nextPump}
     */
    private List<String> tabOrderViolations(String pump, String nextPump)
    {
        List<String> violations = new ArrayList<>();
        this.pump(pump)
            .focus();
        this.page.keyboard()
                 .press("Tab");
        Map<String, Object> menu = this.measure(ACTIVE_ELEMENT_JS);
        if (!(CrudListTemplate.ACTIONS_LABEL + pump).equals(menu.get("label") != null ? menu.get("label") : menu.get("text")))
        {
            violations.add("Tab from the link of " + pump + " does not reach its row menu: " + menu);
        }
        this.page.keyboard()
                 .press("Tab");
        Map<String, Object> next = this.measure(ACTIVE_ELEMENT_JS);
        if (!nextPump.equals(next.get("text")))
        {
            violations.add("the stop after the row menu of " + pump + " is not the link of " + nextPump + ": " + next);
        }
        return violations;
    }

    /**
     * The dialog is modal, its {@code aria-labelledby} names exactly one element of the document, and that element's text is the title
     */
    @SuppressWarnings("unchecked")
    private List<String> dialogNameViolations(Locator dialog, String expectedTitle)
    {
        Map<String, Object> named = (Map<String, Object>) dialog.evaluate("dialog => { const id = dialog.getAttribute('aria-labelledby');"
                                                                          + " const targets = id ? document.querySelectorAll('[id=\"' + id + '\"]') : [];"
                                                                          + " return { id: id, count: targets.length, text: targets.length ? targets[0].textContent.trim() : null,"
                                                                          + " modal: dialog.getAttribute('aria-modal') }; }");
        List<String> violations = new ArrayList<>();
        if (!"true".equals(named.get("modal")))
        {
            violations.add("the dialog is not aria-modal: " + named);
        }
        if (named.get("id") == null || ((Number) named.get("count")).intValue() != 1)
        {
            violations.add("aria-labelledby does not name exactly one element: " + named);
        }
        else if (!expectedTitle.equals(named.get("text")))
        {
            violations.add("the named element does not hold the title '" + expectedTitle + "': " + named);
        }
        return violations;
    }

    private List<String> axeDialogNameViolations() throws IOException
    {
        return this.runAxe()
                   .stream()
                   .filter(violation -> "aria-dialog-name".equals(violation.get("id")))
                   .map(violation -> String.valueOf(violation.get("nodes")))
                   .toList();
    }
    private void assertCleanPage(String where)
    {
        assertEquals(List.of(), this.duplicateIds(), "duplicate ids: " + where);
        assertEquals(List.of(), this.danglingReferences(), "dangling references: " + where);
        assertEquals(List.of(), this.overflow(), "sideways scroll: " + where);
    }

    @SuppressWarnings("unchecked")
    private List<String> duplicateIds()
    {
        return (List<String>) this.page.evaluate(DUPLICATE_IDS_JS);
    }

    @SuppressWarnings("unchecked")
    private List<String> danglingReferences()
    {
        return (List<String>) this.page.evaluate(DANGLING_REFERENCES_JS);
    }

    private List<String> overflow()
    {
        Map<String, Object> measured = this.measure(OVERFLOW_JS);
        List<String> violations = new ArrayList<>();
        if (((Number) measured.get("scrollWidth")).intValue() > ((Number) measured.get("clientWidth")).intValue()
            || ((Number) measured.get("bodyScrollWidth")).intValue() > ((Number) measured.get("clientWidth")).intValue())
        {
            violations.add("the page scrolls sideways: " + measured);
        }
        return violations;
    }

    // ---- plumbing

    @SuppressWarnings("unchecked")
    private Map<String, Object> measure(String script)
    {
        return (Map<String, Object>) this.page.evaluate(script);
    }

    private Locator pump(String name)
    {
        return this.pumpLinks(name)
                   .first();
    }

    private Locator pumpLinks(String name)
    {
        return this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name)
                                                                               .setExact(true));
    }

    private Locator rowOf(String name)
    {
        return this.page.locator(ROWS, new Page.LocatorOptions().setHas(this.pumpLinks(name)));
    }

    private String locationOf(String name)
    {
        return this.rowOf(name)
                   .locator("td")
                   .nth(1)
                   .innerText()
                   .trim();
    }

    private Locator dialog()
    {
        return this.page.getByRole(AriaRole.DIALOG);
    }

    /**
     * Waits for the dialog whose title is {@code title} and returns it
     */
    private Locator dialogTitled(String title)
    {
        Locator dialog = this.page.getByRole(AriaRole.DIALOG)
                                  .filter(new Locator.FilterOptions().setHasText(title));
        dialog.waitFor(new Locator.WaitForOptions().setTimeout(10000));
        this.page.waitForFunction(SETTLED_JS);
        return dialog;
    }

    private void closed()
    {
        this.page.getByRole(AriaRole.DIALOG)
                 .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.DETACHED)
                                                      .setTimeout(10000));
        this.page.waitForFunction(SETTLED_JS);
    }

    private Locator field(Locator dialog, String label)
    {
        return dialog.getByLabel(label, new Locator.GetByLabelOptions().setExact(true));
    }

    private void save(Locator dialog)
    {
        dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(CrudListTemplate.SAVE_LABEL)
                                                                        .setExact(true))
              .click();
    }

    /**
     * Opens the row menu of {@code pump} and chooses Delete (the menu works the same on the table and on a stacked record)
     */
    private void openDelete(String pump)
    {
        this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(CrudListTemplate.ACTIONS_LABEL + pump)
                                                                        .setExact(true))
                 .click();
        this.page.locator(".dropdown-menu.show")
                 .getByText(CrudListTemplate.DELETE_LABEL, new Locator.GetByTextOptions().setExact(true))
                 .click();
        this.page.waitForFunction(SETTLED_JS);
    }

    private boolean isBefore(Locator first, Locator second)
    {
        return (boolean) first.evaluate("(a, b) => !!(a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING)", second.elementHandle());
    }

    private List<String> colorModes()
    {
        List<String> modes = new ArrayList<>();
        modes.add(null);
        modes.addAll(this.extraColorModes());
        return modes;
    }

    private void applyColorMode(String mode)
    {
        if (mode != null)
        {
            this.page.evaluate("mode => document.documentElement.setAttribute('data-bs-theme', mode)", mode);
        }
    }

    private void openAt(int width, int height)
    {
        this.page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));
        this.page.setViewportSize(width, height);
        this.page.navigate(this.baseUrl() + "/");
        this.page.locator("h1.react4j-page-title")
                 .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        this.page.waitForFunction(SETTLED_JS);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(NO_MOTION_STYLE));
        this.page.evaluate("document.fonts.ready.then(() => true)");
        // a test that failed half way may have left a dialog open in the server state shared by one Spring context: close it so that one failure is not many
        if (this.page.getByRole(AriaRole.DIALOG)
                     .count() > 0)
        {
            this.page.keyboard()
                     .press("Escape");
            this.closed();
        }
    }

    private void collectAxe(List<String> failures, String mode, String view) throws IOException
    {
        for (Map<String, Object> violation : this.runAxe())
        {
            String impact = String.valueOf(violation.get("impact"));
            String id = String.valueOf(violation.get("id"));
            boolean blocking = "critical".equals(impact) || ("serious".equals(impact) && "color-contrast".equals(id)) || "aria-dialog-name".equals(id);
            String line = "[" + this.expectedThemeSheet() + ", mode " + mode + ", " + view + "] " + impact + " " + id + " " + violation.get("nodes");
            if (blocking)
            {
                failures.add(line);
            }
            else
            {
                System.out.println("K7a1 crud-list axe " + line);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> runAxe() throws IOException
    {
        assertTrue(Files.exists(AXE_SCRIPT), "axe-core is read from the core-ui node_modules (built before this module): " + AXE_SCRIPT.toAbsolutePath()
                                                                                                                                       .normalize());
        this.page.evaluate(Files.readString(AXE_SCRIPT));
        Object result = this.page.evaluate("async () => { const r = await window.axe.run(document); return r.violations.map(v => ({ id: v.id, impact: v.impact,"
                                           + " nodes: v.nodes.map(n => n.target.join(' ') + ' :: ' + n.html.substring(0, 160)) })); }");
        return (List<Map<String, Object>>) result;
    }

    private void persistScreenshot(String fileName) throws IOException
    {
        Path target = SCREENSHOT_DIRECTORY.resolve(fileName)
                                          .normalize();
        Files.createDirectories(target.getParent());
        byte[] png = this.page.screenshot(new Page.ScreenshotOptions().setAnimations(ScreenshotAnimations.DISABLED)
                                                                      .setCaret(ScreenshotCaret.HIDE));
        Files.write(target, png);
        assertTrue(Files.size(target) > 3_000, "screenshot is suspiciously small: " + target);
    }
}
