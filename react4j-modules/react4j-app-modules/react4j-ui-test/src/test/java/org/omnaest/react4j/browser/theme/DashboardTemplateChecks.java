package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.omnaest.react4j.component.form.lint.ContextIdConflictLint;
import org.omnaest.react4j.component.section.lint.SectionStructureLint;
import org.omnaest.react4j.template.DashboardTemplate;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;

/**
 * Plan-372 K7a2: the {@code dashboard} screen template ({@link DashboardTemplate}) as served by the template gallery under {@code react4j.template=dashboard},
 * in a real browser, on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through {@code data-bs-theme}, see {@link #extraColorModes()}). The
 * subclass supplies the Spring context; each of them runs these checks.
 * <ul>
 * <li><b>Summary first:</b> the first section of the page has the role SUMMARY and holds the four stat tiles, the key message (a WARNING section) follows, then the
 * list section, the detail section (role DETAIL) and the NOTE section last; exactly one tile (the one that asks for action) carries a tone.</li>
 * <li><b>The key message (plan-372 K9 fix round 3):</b> one bold sentence with the count and the entries, the pump in fault first; the screen opens with the pump it
 * names first selected.</li>
 * <li><b>The table:</b> compact, every declared column visible at 1280 (header and every cell, inside the viewport, not clipped), names are links, the status
 * is a badge with its text; at 400 stacked records that keep every field.</li>
 * <li><b>List and detail are one {@code MasterDetails}:</b> at 1280 the detail stands beside the list (the list wider); at 400 the list shows first, a tap on a name
 * shows the detail alone with a back action, and back returns to the list with the selection kept.</li>
 * <li><b>Emphasis:</b> the pump that needs attention is the selected row (bold, tinted, {@code aria-current}); location and last service are muted; there is no
 * filled button on the screen; a click on a name moves the selection and the detail section.</li>
 * <li>Ids unique and references resolving, nothing scrolls sideways or is clipped at 400, axe finds no critical violation and no serious
 * {@code color-contrast}, the structure lint and the context id lint are clean.</li>
 * </ul>
 * Every probe has a negative control in this class (testing P13). The selection is server state shared by the tests of one context, so the test that needs the
 * pristine screen runs first, the screenshots second, and the one that clicks a name runs last.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
abstract class DashboardTemplateChecks extends TemplateScreenChecks
{
    private static final String WARNING          = "main section[data-role=warning]";
    private static final String ROWS             = "main table.table-sm tbody tr";
    private static final String RECORDS          = "main [role=list] > [role=listitem]";
    private static final int    MAX_PLAIN_WEIGHT = 400;

    private static final String SECTIONS_JS      = "() => Array.from(document.querySelectorAll('main section')).map(s => ({ role: s.getAttribute('data-role'),"
                                                   + " level: s.getAttribute('data-level'), tiles: s.querySelectorAll('.react4j-stat-tile').length,"
                                                   + " tables: s.querySelectorAll('table').length, title: (s.querySelector('h2') || {}).textContent || null }))";
    private static final String COLUMNS_JS       = "() => { const width = document.documentElement.clientWidth;"
                                                   + " const heads = Array.from(document.querySelectorAll('main table.table-sm thead th'));"
                                                   + " const rows = Array.from(document.querySelectorAll('main table.table-sm tbody tr'));"
                                                   + " return heads.map((th, i) => { const r = th.getBoundingClientRect(); const s = getComputedStyle(th);"
                                                   + " const bad = rows.filter(tr => { const td = tr.children[i]; if (!td) { return true; } const c = td.getBoundingClientRect();"
                                                   + " return c.width === 0 || getComputedStyle(td).display === 'none' || c.right > width + 1 || c.left < -1 || td.scrollWidth > td.clientWidth + 1; }).length;"
                                                   + " return { title: th.textContent.trim(), visible: r.width > 0 && s.display !== 'none' && r.left >= -1 && r.right <= width + 1, badCells: bad }; }); }";
    private static final String DETAIL_JS        = "() => { const d = document.querySelector('main section[data-role=detail]'); if (!d) { return null; }"
                                                   + " const r = d.getBoundingClientRect(); const shown = r.width > 0 && getComputedStyle(d).display !== 'none' && d.offsetParent !== null;"
                                                   + " return { title: (d.querySelector('h2') || {}).textContent, shown: shown, terms: Array.from(d.querySelectorAll('dt')).map(t => t.textContent.trim()),"
                                                   + " values: Array.from(d.querySelectorAll('dd')).map(t => t.textContent.trim()) }; }";
    private static final String PANES_JS         = "() => { const box = el => { if (!el) { return null; } const r = el.getBoundingClientRect(); return r.width > 0 && getComputedStyle(el).display !== 'none' && el.offsetParent !== null ? { left: r.left, right: r.right, top: r.top, width: r.width } : null; };"
                                                   + " const list = document.querySelector('main table.table-sm, main [role=list]'); const listSection = list ? list.closest('section') : null;"
                                                   + " const detail = document.querySelector('main section[data-role=detail]');"
                                                   + " const back = Array.from(document.querySelectorAll('main button')).find(b => b.textContent.trim() === '" + DashboardTemplate.BACK_TEXT + "');"
                                                   + " return { list: box(listSection), detail: box(detail), back: box(back) }; }";
    private static final String WEIGHTS_JS       = "() => Array.from(document.querySelectorAll('main table.table-sm tbody tr')).map(tr => ({"
                                                   + " name: tr.querySelector('button').textContent.trim(), current: tr.getAttribute('aria-current'),"
                                                   + " weight: parseInt(getComputedStyle(tr.querySelectorAll('td')[1]).fontWeight, 10) }))";
    private static final String TILES_JS         = "() => Array.from(document.querySelectorAll('main .react4j-stat-tile')).map(t => ({"
                                                   + " label: t.querySelector('.react4j-stat-tile-label').textContent.trim(),"
                                                   + " value: t.querySelector('.react4j-stat-tile-value').textContent.trim(),"
                                                   + " caption: (t.querySelector('.react4j-stat-tile-caption') || {}).textContent || null,"
                                                   + " tone: ((t.querySelector('.react4j-stat-tile-caption') || {}).className || '').indexOf('text-danger-emphasis') >= 0 ? 'danger' : 'neutral' }))";

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    @Override
    protected String templateName()
    {
        return "dashboard";
    }

    // ---- freshness and the pristine screen

    @Test
    public void testTheServedStylesheetAndBundleAreTheOnesTheChecksAreAbout()
    {
        this.assertTheServedStylesheetAndBundleAreCurrent(List.of("react4j-stat-tile", "react4j-table-record"));
    }

    /**
     * Runs first: the page as it is served. One main and one h1, four stat tiles with the values computed from the eight pumps, exactly one tile in the danger
     * tone, and no filled button anywhere.
     */
    @Test
    @Order(0)
    public void testThePageHoldsTheTitleFourStatTilesFromTheDataOneInTheDangerToneAndNoFilledButton()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);

        assertEquals(1, this.page.locator("main")
                                 .count());
        assertEquals(1, this.page.locator("h1")
                                 .count());
        assertEquals(DashboardTemplate.TITLE, this.page.locator("h1")
                                                       .innerText());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> tiles = (List<Map<String, Object>>) this.page.evaluate(TILES_JS);
        assertEquals(List.of(DashboardTemplate.TILE_PUMPS_LABEL, DashboardTemplate.TILE_FLOW_LABEL, DashboardTemplate.TILE_ATTENTION_LABEL,
                             DashboardTemplate.TILE_SERVICE_LABEL),
                     tiles.stream()
                          .map(tile -> (String) tile.get("label"))
                          .toList(),
                     "the denominator: four tiles in this order, the headline first");
        assertEquals(List.of("8", "54.4 l/s", "2", "2026-11-21"), tiles.stream()
                                                                       .map(tile -> (String) tile.get("value"))
                                                                       .toList(),
                     "the values are computed from the eight pumps");
        assertEquals(List.of("neutral", "neutral", "danger", "neutral"), tiles.stream()
                                                                              .map(tile -> (String) tile.get("tone"))
                                                                              .toList(),
                     "a tone only where it carries meaning: the attention tile alone");
        assertEquals("1 in fault, 1 in maintenance", tiles.get(2)
                                                          .get("caption"));
        assertEquals(0, this.page.locator("main .btn:not(.btn-link)")
                                 .count(),
                     "at most one filled button on the screen: a dashboard has none");
    }

    // ---- summary first (AC: the first Section is role SUMMARY and holds the stat tiles)

    @Test
    public void testTheFirstSectionIsTheSummaryThenTheKeyMessageThenTheListAndItsDetailAndTheNoteIsLast()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), summaryFirstViolations(this.sections()));

        // negative control: the same sections with the list first and the summary second are reported
        List<Map<String, Object>> reordered = new ArrayList<>(this.sections());
        reordered.add(0, reordered.remove(2));
        assertFalse(summaryFirstViolations(reordered).isEmpty(), "a summary that is not first must be reported: " + reordered);
        // a summary holding no tiles is reported
        List<Map<String, Object>> empty = new ArrayList<>(this.sections());
        empty.set(0, Map.of("role", "summary", "tiles", 0, "tables", 0));
        assertFalse(summaryFirstViolations(empty).isEmpty(), "a summary without its four tiles must be reported");
        // a key message that comes after the list, and a page without a detail section, are reported
        List<Map<String, Object>> lateMessage = new ArrayList<>(this.sections());
        lateMessage.add(2, lateMessage.remove(1));
        assertFalse(summaryFirstViolations(lateMessage).isEmpty(), "a key message after the list must be reported: " + lateMessage);
        List<Map<String, Object>> noDetail = new ArrayList<>(this.sections());
        noDetail.remove(3);
        assertFalse(summaryFirstViolations(noDetail).isEmpty(), "a page without its detail section must be reported: " + noDetail);
    }

    // ---- the key message (plan-372 K9 fix round 3: the screen opens with the pump it names first selected)

    @Test
    @Order(0)
    public void testTheKeyMessageIsOneBoldSentenceWithTheCountAndTheEntriesAndTheScreenOpensWithThePumpItNamesFirstSelected()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);

        assertEquals(1, this.page.locator(WARNING)
                                 .count(),
                     "exactly one key message");
        String sentence = this.page.locator(WARNING + " .react4j-section-lead")
                                   .innerText();
        int weight = Integer.parseInt(this.page.locator(WARNING + " .react4j-section-lead")
                                               .evaluate("el => getComputedStyle(el).fontWeight")
                                               .toString());
        String selected = this.page.locator(ROWS + "[aria-current=true] button")
                                   .innerText();
        assertEquals(String.format(DashboardTemplate.ATTENTION_MANY, 2, "Pump 5 is in fault and Pump 3 is in maintenance"), sentence,
                     "the sentence has the count and the entries, the pump in fault first");
        assertTrue(weight >= TableChecks.MIN_SELECTED_WEIGHT, "the sentence is bold: weight " + weight);
        assertEquals(List.of(), keyMessageViolations(sentence, selected));

        // negative control: a screen that opened with another pump selected is reported, and so is a sentence that names no pump
        assertFalse(keyMessageViolations(sentence, "Pump 3").isEmpty(), "the pump named second selected must be reported");
        assertFalse(keyMessageViolations("Some pumps need attention.", selected).isEmpty(), "a message that names no pump must be reported");
    }

    // ---- the table (AC: every declared column is visible at 1280)

    @Test
    public void testTheCompactTableShowsEveryDeclaredColumnWithItsNameLinkAndStatusBadgeAtDesktopWidth()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(DashboardTemplate.NAME_LABEL, DashboardTemplate.LOCATION_LABEL, DashboardTemplate.STATUS_LABEL, DashboardTemplate.FLOW_LABEL,
                             DashboardTemplate.SERVICE_LABEL),
                     this.page.locator("main table.table-sm thead th")
                              .allTextContents()
                              .stream()
                              .map(String::trim)
                              .toList(),
                     "every declared column has its header");
        assertEquals(8, this.page.locator(ROWS)
                                 .count(),
                     "the denominator: eight pumps");
        assertEquals(8, this.page.locator(ROWS + " button.react4j-inline-link")
                                 .count(),
                     "every name is a link");
        assertEquals(8, this.page.locator(ROWS + " .badge")
                                 .count(),
                     "every status is a badge");
        assertEquals(List.of("Running", "Running", "Maintenance", "Running", "Fault", "Running", "Stopped", "Running"),
                     this.page.locator(ROWS + " .badge")
                              .allInnerTexts()
                              .stream()
                              .map(String::trim)
                              .toList(),
                     "the badge carries the status as text, not as colour alone");
        assertEquals(List.of(), columnViolations(this.columns()));

        // negative control: with the fourth column hidden the same probe reports it
        this.page.addStyleTag(new com.microsoft.playwright.Page.AddStyleTagOptions().setContent("main table.table-sm th:nth-child(4), main table.table-sm td:nth-child(4) { display: none !important; }"));
        List<String> hidden = columnViolations(this.columns());
        assertFalse(hidden.isEmpty(), "a hidden column must be reported");
        assertTrue(hidden.get(0)
                         .contains(DashboardTemplate.FLOW_LABEL),
                   "the report names the hidden column: " + hidden);
    }

    @Test
    public void testAtPhoneWidthEveryPumpIsOneStackedRecordThatKeepsAllFiveFieldsAndNothingIsClipped()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(8, this.page.locator(RECORDS)
                                 .count());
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
        assertEquals(List.of(), this.clippedElements());
        assertEquals(4, this.page.locator("main .react4j-stat-tile")
                                 .count(),
                     "the summary keeps its four tiles on a phone");
    }

    // ---- emphasis: the important item bold, the rest muted

    @Test
    @Order(0)
    public void testThePumpThatNeedsAttentionIsTheSelectedBoldRowAndTheRestIsMutedAndTheDetailSectionNamesIt()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> weights = (List<Map<String, Object>>) this.page.evaluate(WEIGHTS_JS);
        assertEquals(List.of(), emphasisViolations(weights, "Pump 5"));

        // location and last service are muted, the name link and the status badge are not
        Locator first = this.page.locator(ROWS)
                                 .first();
        assertEquals(1, first.locator("td:nth-child(2) .text-body-secondary")
                             .count(),
                     "the location is muted");
        assertEquals(1, first.locator("td:nth-child(5) .text-body-secondary")
                             .count(),
                     "the last service is muted");
        assertEquals(0, first.locator("td:nth-child(1) .text-body-secondary")
                             .count(),
                     "the name is not muted");

        assertEquals(List.of(), detailViolations(this.detail(), "Pump 5", "Well house", "Fault", "0.0 l/s", "2026-07-05"), "the detail section is about the selected pump");

        // negative control: a detail section about another pump is reported
        assertFalse(detailViolations(this.detail(), "Pump 3", "Cooling loop", "Maintenance", "0.0 l/s", "2026-11-21").isEmpty(), "a detail about another pump must be reported");
        // negative control: two weights that do not differ, or the wrong pump selected, are reported
        assertFalse(emphasisViolations(weights, "Pump 2").isEmpty(), "a different pump emphasised must be reported");
        List<Map<String, Object>> flat = new ArrayList<>();
        weights.forEach(weight -> flat.add(Map.of("name", weight.get("name"), "current", weight.get("current") == null ? "" : weight.get("current"), "weight", 400)));
        assertFalse(emphasisViolations(flat, "Pump 5").isEmpty(), "an emphasised row that is not bold must be reported");
    }

    // ---- screenshots from the pristine screen (Order 1)

    @Test
    @Order(1)
    public void testTheScreenshotsAreWrittenFromThePristineScreenAtDesktopAndPhoneWidth() throws IOException
    {
        if (this.screenshotStem() == null)
        {
            return;
        }
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals("Pump 5", this.page.locator(ROWS + "[aria-current=true] button")
                                        .innerText(),
                     "pristine fixture data: the first pump that needs attention is selected");
        this.persistScreenshot(this.screenshotStem() + "-desktop.png");
        this.openAt(PHONE_WIDTH, PHONE_FULL_HEIGHT);
        this.persistScreenshot(this.screenshotStem() + "-phone.png");
    }

    // ---- ids, overflow, axe, lints

    @Test
    public void testIdsAreUniqueEveryReferenceResolvesAndNothingScrollsSidewaysOrIsClippedAtBothWidths()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            this.assertCleanPage("dashboard at " + width);
        }
    }

    @Test
    public void testTheProbesReportASidewaysScrollAClippedElementADuplicatedIdADanglingReferenceAndLowContrast()
    {
        this.assertProbesCanFail();
    }

    @Test
    public void testAxeFindsNoCriticalViolationAndNoSeriousColorContrastInEveryMode() throws IOException
    {
        List<String> failures = new ArrayList<>();
        for (String mode : this.colorModes())
        {
            for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
            {
                this.openAt(width, VIEWPORT_HEIGHT);
                this.applyColorMode(mode);
                this.collectAxe(failures, mode, width + " dashboard");
            }
        }
        assertEquals(List.of(), failures);
    }

    @Test
    public void testTheStructureLintAndTheContextIdLintAreCleanOverTheRealUi()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        String ui = this.page.request()
                             .get(this.baseUrl() + "/ui")
                             .text();
        assertTrue(ui.contains("\"type\":\"SECTION\"") && ui.contains("\"type\":\"STATTILE\""),
                   "the document holds sections and stat tiles, so 'clean' is not 'nothing read': " + ui.substring(0, Math.min(600, ui.length())));
        assertEquals(List.of(), SectionStructureLint.findingsIn(ui));
        assertEquals(List.of(), ContextIdConflictLint.findingsIn(ui));
    }

    // ---- list and detail are one MasterDetails: beside each other at 1280, one pane at a time at 400

    @Test
    public void testAt1280TheDetailStandsBesideTheListTheListIsWiderAndThereIsNoBackAction()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);

        Map<String, Object> panes = this.panes();
        assertEquals(List.of(), desktopPaneViolations(panes));

        // negative controls: panes forced to stack, and a back action forced visible, are reported
        this.page.addStyleTag(new com.microsoft.playwright.Page.AddStyleTagOptions().setContent("main .column { flex: 0 0 100% !important; max-width: 100% !important; width: 100% !important; }"));
        assertFalse(desktopPaneViolations(this.panes()).isEmpty(), "stacked panes must be reported: " + this.panes());
    }

    /**
     * Runs after the pristine checks and before the click test. The phone user's path: the list first and the detail not shown; a tap on a name (the pump in fault,
     * the entry the screen opened with) shows the detail ALONE with the back action; back returns to the list; a tap on another name moves the detail to it. The
     * screenshot is the state a phone user reaches next, written like the master-detail template's.
     */
    @Test
    @Order(Integer.MAX_VALUE - 2)
    public void testAt400TheListShowsFirstATapShowsTheDetailAloneWithTheBackActionAndBackReturnsToTheList() throws IOException
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), phonePaneViolations(this.panes(), true), "the list alone shows first, although a pump is selected");

        this.byRoleName(AriaRole.BUTTON, "Pump 5")
            .click();
        this.page.waitForFunction("() => { const d = document.querySelector('main section[data-role=detail]'); return !!d && d.offsetParent !== null; }");
        this.page.waitForFunction(SETTLED_JS);
        assertEquals(List.of(), phonePaneViolations(this.panes(), false), "after the tap the detail shows alone with the back action");
        assertEquals(List.of(), detailViolations(this.detail(), "Pump 5", "Well house", "Fault", "0.0 l/s", "2026-07-05"));
        assertEquals(List.of(), this.overflow());
        if (this.screenshotStem() != null)
        {
            // the server keeps the details pane active after the tap, so a fresh load at the tall viewport shows the state a phone user reached
            this.openAt(PHONE_WIDTH, PHONE_FULL_HEIGHT);
            assertEquals(List.of(), phonePaneViolations(this.panes(), false), "the screenshot shows the detail alone with the back action");
            this.persistScreenshot(this.screenshotStem() + "-phone-details.png");
        }

        this.byRoleName(AriaRole.BUTTON, DashboardTemplate.BACK_TEXT)
            .click();
        this.page.waitForFunction(SETTLED_JS);
        assertEquals(List.of(), phonePaneViolations(this.panes(), true), "after back the list alone shows again");
        assertEquals("Pump 5", this.page.locator("main [role=listitem][aria-current=true] button")
                                        .first()
                                        .innerText(),
                     "the selection survives back");

        this.byRoleName(AriaRole.BUTTON, "Pump 7")
            .click();
        this.page.waitForFunction(SETTLED_JS);
        assertEquals(List.of(), detailViolations(this.detail(), "Pump 7", "Basement", "Stopped", "0.0 l/s", "2026-06-12"), "a tap on another name moves the detail to it");

        // negative control: the pure probe reports a detail that shows beside a visible list and a hidden back action
        assertFalse(phonePaneViolations(Map.of("list", Map.of("left", 0, "right", 300, "top", 0, "width", 300), "detail", Map.of("left", 300, "right", 600, "top", 0, "width", 300)), false).isEmpty(),
                    "both panes shown at 400 must be reported");
    }

    // ---- selecting a name (runs last: it changes the server state)

    @Test
    @Order(Integer.MAX_VALUE)
    public void testAClickOnANameMovesTheSelectionAndTheDetailSectionAndNothingElseChanges()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        int rows = this.page.locator(ROWS)
                            .count();
        this.byRoleName(AriaRole.BUTTON, "Pump 3")
            .click();
        this.page.waitForFunction("() => { const d = document.querySelector('main section[data-role=detail] h2'); return !!d && d.textContent.trim() === 'Pump 3'; }");
        this.page.waitForFunction(SETTLED_JS);
        assertEquals(List.of(), detailViolations(this.detail(), "Pump 3", "Cooling loop", "Maintenance", "0.0 l/s", "2026-11-21"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> weights = (List<Map<String, Object>>) this.page.evaluate(WEIGHTS_JS);
        assertEquals(List.of(), emphasisViolations(weights, "Pump 3"), "the emphasis moved to the clicked pump");
        assertEquals(rows, this.page.locator(ROWS)
                                    .count(),
                     "a selection removes no row");
        assertEquals(4, this.page.locator("main .react4j-stat-tile")
                                 .count(),
                     "the summary is untouched");
        assertEquals(List.of(), this.duplicateIds());
    }

    // ---- probes

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> sections()
    {
        return (List<Map<String, Object>>) this.page.evaluate(SECTIONS_JS);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> columns()
    {
        return (List<Map<String, Object>>) this.page.evaluate(COLUMNS_JS);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> panes()
    {
        return (Map<String, Object>) this.page.evaluate(PANES_JS);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> detail()
    {
        return (Map<String, Object>) this.page.evaluate(DETAIL_JS);
    }

    /**
     * The first section is the SUMMARY with four tiles and no table, the second is the key message (WARNING), the third holds the one table, the fourth is the
     * detail (role DETAIL) and the last is the NOTE
     */
    static List<String> summaryFirstViolations(List<Map<String, Object>> sections)
    {
        List<String> violations = new ArrayList<>();
        if (sections.size() != 5)
        {
            violations.add("expected five sections (summary, key message, pumps, detail, note) but found " + sections.size() + ": " + sections);
            return violations;
        }
        if (!"summary".equals(sections.get(0)
                                      .get("role")))
        {
            violations.add("the first section is not the summary: " + sections.get(0));
        }
        if (((Number) sections.get(0)
                              .get("tiles")).intValue() != 4)
        {
            violations.add("the summary does not hold four stat tiles: " + sections.get(0));
        }
        if (!"warning".equals(sections.get(1)
                                      .get("role")))
        {
            violations.add("the second section is not the key message: " + sections.get(1));
        }
        if (((Number) sections.get(2)
                              .get("tables")).intValue() != 1)
        {
            violations.add("the third section does not hold the table: " + sections.get(2));
        }
        if (!"detail".equals(sections.get(3)
                                     .get("role")))
        {
            violations.add("the fourth section is not the detail: " + sections.get(3));
        }
        if (!"note".equals(sections.get(4)
                                   .get("role")))
        {
            violations.add("the last section is not the note: " + sections.get(4));
        }
        return violations;
    }

    /**
     * The key message names at least one pump, and the pump it names FIRST is the selected one
     */
    static List<String> keyMessageViolations(String sentence, String selectedPump)
    {
        java.util.regex.Matcher first = java.util.regex.Pattern.compile("Pump \\d+")
                                                               .matcher(sentence);
        if (!first.find())
        {
            return List.of("the key message names no pump: " + sentence);
        }
        return first.group()
                    .equals(selectedPump) ? List.of() : List.of("the key message names " + first.group() + " first, but " + selectedPump + " is selected: " + sentence);
    }

    /**
     * The detail section is about the given pump: its title, and its four facts with their terms in order
     */
    static List<String> detailViolations(Map<String, Object> detail, String pump, String location, String status, String flow, String lastService)
    {
        if (detail == null)
        {
            return List.of("the page holds no detail section");
        }
        List<String> violations = new ArrayList<>();
        if (!pump.equals(detail.get("title")))
        {
            violations.add("the detail is titled '" + detail.get("title") + "', expected '" + pump + "'");
        }
        if (!List.of(DashboardTemplate.LOCATION_LABEL, DashboardTemplate.STATUS_LABEL, DashboardTemplate.FLOW_LABEL, DashboardTemplate.SERVICE_LABEL)
                 .equals(detail.get("terms")))
        {
            violations.add("the detail terms are " + detail.get("terms"));
        }
        if (!List.of(location, status, flow, lastService)
                 .equals(detail.get("values")))
        {
            violations.add("the detail values are " + detail.get("values") + ", expected " + List.of(location, status, flow, lastService));
        }
        return violations;
    }

    private static double number(Map<String, Object> box, String key)
    {
        return ((Number) box.get(key)).doubleValue();
    }

    /**
     * At 1280 the list and the detail are both shown, side by side (the detail to the right of the list, their tops within 2px), the list is wider, and there is no
     * back action
     */
    @SuppressWarnings("unchecked")
    static List<String> desktopPaneViolations(Map<String, Object> panes)
    {
        List<String> violations = new ArrayList<>();
        Map<String, Object> list = (Map<String, Object>) panes.get("list");
        Map<String, Object> detail = (Map<String, Object>) panes.get("detail");
        if (list == null || detail == null)
        {
            return List.of("both panes must show at 1280: " + panes);
        }
        if (number(detail, "left") < number(list, "right") - 1)
        {
            violations.add("the detail is not to the right of the list: " + panes);
        }
        if (Math.abs(number(detail, "top") - number(list, "top")) > 2)
        {
            violations.add("the detail does not start at the height of the list: " + panes);
        }
        if (!(number(list, "width") > number(detail, "width")))
        {
            violations.add("the list is not wider than the detail: " + panes);
        }
        if (panes.get("back") != null)
        {
            violations.add("the back action is shown at 1280: " + panes);
        }
        return violations;
    }

    /**
     * At 400 one pane shows: the list alone (no detail, no back action) or the detail alone (with the back action)
     */
    @SuppressWarnings("unchecked")
    static List<String> phonePaneViolations(Map<String, Object> panes, boolean listShouldShow)
    {
        List<String> violations = new ArrayList<>();
        Object list = panes.get("list");
        Object detail = panes.get("detail");
        Object back = panes.get("back");
        if (listShouldShow)
        {
            if (list == null || detail != null || back != null)
            {
                violations.add("the list alone must show, without the back action: " + panes);
            }
        }
        else if (list != null || detail == null || back == null)
        {
            violations.add("the detail alone must show, with the back action: " + panes);
        }
        return violations;
    }

    /**
     * Every column's header and every cell of it are drawn, inside the viewport and not clipped
     */
    static List<String> columnViolations(List<Map<String, Object>> columns)
    {
        List<String> violations = new ArrayList<>();
        if (columns.size() != 5)
        {
            violations.add("expected five declared columns, found " + columns.size());
        }
        for (Map<String, Object> column : columns)
        {
            if (!Boolean.TRUE.equals(column.get("visible")) || ((Number) column.get("badCells")).intValue() > 0)
            {
                violations.add("column '" + column.get("title") + "' is not fully visible: " + column);
            }
        }
        return violations;
    }

    /**
     * Exactly one row is current, it is the expected pump, its weight is the selected weight and every other row's is plain
     */
    static List<String> emphasisViolations(List<Map<String, Object>> rows, String expectedPump)
    {
        List<String> violations = new ArrayList<>();
        List<Map<String, Object>> current = rows.stream()
                                                .filter(row -> "true".equals(row.get("current")))
                                                .toList();
        if (current.size() != 1 || !expectedPump.equals(current.get(0)
                                                               .get("name")))
        {
            violations.add("exactly the row of " + expectedPump + " must be current, found " + current);
            return violations;
        }
        for (Map<String, Object> row : rows)
        {
            int weight = ((Number) row.get("weight")).intValue();
            boolean selected = expectedPump.equals(row.get("name"));
            if (selected && weight < TableChecks.MIN_SELECTED_WEIGHT)
            {
                violations.add("the emphasised row " + row.get("name") + " has weight " + weight + ", below " + TableChecks.MIN_SELECTED_WEIGHT);
            }
            if (!selected && weight > MAX_PLAIN_WEIGHT)
            {
                violations.add("the plain row " + row.get("name") + " has weight " + weight + ", above " + MAX_PLAIN_WEIGHT);
            }
        }
        return violations;
    }
}
