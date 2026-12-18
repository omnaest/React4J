package org.omnaest.react4j.browser.theme;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.omnaest.react4j.component.form.lint.ContextIdConflictLint;
import org.omnaest.react4j.component.master.MasterDetails;
import org.omnaest.react4j.component.section.lint.SectionStructureLint;
import org.omnaest.react4j.template.MasterDetailTemplate;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-372 K3c: the {@code master-detail} screen template ({@link MasterDetailTemplate}) as served by the template gallery under
 * {@code react4j.template=master-detail}, in a real browser, on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through
 * {@code data-bs-theme}, see {@link #extraColorModes()}). The subclass supplies the Spring context; each of them runs these checks.
 * <ul>
 * <li>At 1280 both panes stand side by side (the list wider), the back action is hidden, the selected row is bold and tinted and its link contrasts at least
 * 4.5:1 with the tint.</li>
 * <li>At 400 only the active pane shows: the list while nothing is selected, the details with the back action once a partner is; "back" returns to the list
 * with the focus on the link of the partner that was selected (the selection survives "back"); nothing scrolls sideways.</li>
 * <li>The form data follows the record (plan-372 e71534a5 O3): switching partners shows the new partner's data, saving one changes no other.</li>
 * <li>The screen opens with the first partner selected (details and form visible, Save the one filled primary); the empty state shows only when nothing
 * can be selected any more (the selected partner was deleted); the ids are unique and every reference resolves; axe finds no critical violation and no serious
 * {@code color-contrast}; the structure lint and the context id lint are clean.</li>
 * </ul>
 * Every geometry, focus and contrast limb has a negative control in this class (testing P13). The partners and the selection are server state shared by the
 * tests of one context, so the one test that needs the pristine start (the first partner selected, nothing saved) runs first, each other test selects what it
 * needs through the UI, and the one test that deletes a partner (and so reaches the empty state) runs last.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
abstract class MasterDetailTemplateChecks extends ThemeBrowserSupport
{
    /**
     * The served root is a cache element that the server builds again 10 seconds after it was built ({@code ui.cache.duration}), and building it again runs the
     * template's {@code apply}, which creates the partners and the selection anew. The checks hold the selection and edits across many seconds and read the
     * served document ({@code GET /ui}) after them, so each IT keeps its root for the whole run: the precondition is explicit, not left to the timing.
     */
    static final String         ROOT_KEPT_PROPERTY   = "ui.cache.duration=86400";

    static final int            DESKTOP_WIDTH        = 1280;
    static final int            PHONE_WIDTH          = 400;
    static final int            VIEWPORT_HEIGHT      = 900;
    static final int            PHONE_DETAILS_HEIGHT = 1500;

    private static final String FIRST                = "Aqua Systems GmbH";
    private static final String SECOND               = "Brandt Pumpen";
    private static final String THIRD                = "Cascade Water Ltd";
    private static final String FOURTH               = "Delta Flow";
    private static final String LAST                 = "Hydro Partners";

    private static final Path   SCREENSHOT_DIRECTORY = Paths.get("..", "..", "..", "docs", "templates", "master-detail");
    private static final Path   AXE_SCRIPT           = Paths.get("..", "..", "react4j-core-ui", "src", "main", "react", "node_modules", "axe-core", "axe.min.js");

    private static final String NO_MOTION_STYLE      = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                       + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS           = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static final String MASTER_COLUMN        = "main .column.col-md-" + MasterDetailTemplate.MASTER_SPAN;
    private static final String DETAILS_COLUMN       = "main .column.col-md-" + MasterDetailTemplate.DETAILS_SPAN;
    private static final String DETAIL_SECTION       = "main [data-role='detail']";

    /** Canvas helpers: {@code rgba(css colour)} gives [r, g, b, a] for any CSS colour, oklch() and color-mix() included. */
    private static final String COLOR_HELPERS_JS     = " const ctx = document.createElement('canvas').getContext('2d', { willReadFrequently: true });"
                                                       + " const rgba = c => { ctx.clearRect(0, 0, 1, 1); ctx.fillStyle = '#000'; ctx.fillStyle = c; ctx.fillRect(0, 0, 1, 1);"
                                                       + "   const d = ctx.getImageData(0, 0, 1, 1).data; return [d[0], d[1], d[2], d[3] / 255]; };";

    /** The geometry of both columns and the display of the back action, in one read. */
    private static final String PANES_JS             = "() => { const r = e => e.getBoundingClientRect(); const master = document.querySelector('" + MASTER_COLUMN + "');"
                                                       + " const details = document.querySelector('" + DETAILS_COLUMN + "');"
                                                       + " const back = Array.from(document.querySelectorAll('main button')).find(b => b.textContent.trim() === '" + MasterDetailTemplate.BACK_TEXT
                                                       + "');"
                                                       + " const shown = e => !!e && getComputedStyle(e).display !== 'none' && r(e).width > 0;"
                                                       + " const m = master ? r(master) : null; const d = details ? r(details) : null;"
                                                       + " return { found: !!master && !!details, masterShown: shown(master), detailsShown: shown(details),"
                                                       + "   masterWidth: m ? m.width : 0, detailsWidth: d ? d.width : 0, masterRight: m ? m.right : 0, detailsLeft: d ? d.left : 0,"
                                                       + "   topDifference: m && d ? Math.abs(m.top - d.top) : 9999, backExists: !!back,"
                                                       + " sectionTopDifference: (() => { const a = master && master.querySelector('section'); const b = details && details.querySelector('section'); return a && b ? Math.abs(r(a).top - r(b).top) : 0; })(),"
                                                       + "   backShown: back ? shown(back.closest('.column')) && shown(back) : false, backName: back ? back.textContent.trim() : null,"
                                                       + "   viewport: document.documentElement.clientWidth, scrollWidth: document.documentElement.scrollWidth }; }";

    private static final String SELECTED_LINK_JS     = "() => {" + COLOR_HELPERS_JS + " const link = document.querySelector('main [aria-current=true] button.react4j-inline-link');"
                                                       + " if (!link) { return { found: false }; } const cs = getComputedStyle(link);"
                                                       + " return { found: true, fg: rgba(cs.color), cls: link.className, text: link.textContent.trim() }; }";

    private static final String ROW_WEIGHTS_JS       = "() => { const rows = Array.from(document.querySelectorAll('main table.table-sm tbody tr'));"
                                                       + " return { count: rows.length, current: rows.filter(r => r.getAttribute('aria-current') === 'true').length,"
                                                       + "   weights: rows.map(r => parseInt(getComputedStyle(r.querySelector('td')).fontWeight, 10)),"
                                                       + "   currentIndex: rows.findIndex(r => r.getAttribute('aria-current') === 'true') }; }";

    /** The share of its cell's width above which the back action counts as stretched; a link of the text "All partners" is far below it. */
    private static final double MAX_BACK_WIDTH_SHARE = 0.6;

    private static final String BACK_JS              = "() => {" + COLOR_HELPERS_JS + " const back = Array.from(document.querySelectorAll('main button')).find(b => b.textContent.trim() === '"
                                                       + MasterDetailTemplate.BACK_TEXT + "');"
                                                       + " if (!back) { return { found: false }; } const cell = back.closest('.column'); const b = back.getBoundingClientRect();"
                                                       + " const c = cell.getBoundingClientRect(); const cs = getComputedStyle(back);"
                                                       + " return { found: true, width: b.width, cellWidth: c.width, backgroundAlpha: rgba(cs.backgroundColor)[3], classes: back.className }; }";

    private static final String MASTER_SHOWN_JS      = "() => { const m = document.querySelector('" + MASTER_COLUMN + "'); return !!m && getComputedStyle(m).display !== 'none'; }";

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    /**
     * The stem of the screenshot files ({@code master-detail-modern-light}), or null for a sheet that gets none
     */
    protected String screenshotStem()
    {
        return null;
    }

    /**
     * Whether this class also writes the phone shot of the master list
     */
    protected boolean writesPhoneListScreenshot()
    {
        return false;
    }

    /**
     * Colour modes to check besides the served one, each applied as {@code data-bs-theme} on the root element (stock Bootstrap has no colour mode of its
     * own, but its 5.3 sheet has the dark variables).
     */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    // ---- freshness, landmarks, denominators, the empty start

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
        for (String token : List.of("returnFocusToSelection", "text-body-emphasis", "react4j-table-record"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    /**
     * Runs first, on the pristine start (plan-372 section 39, K9 fix round 1, F2): the screen opens with the first partner selected. At 1280 the details pane holds
     * that partner's details and form, not the empty state, with exactly one filled primary button, Save; the selected row is the first one; at 400 the list is
     * still the first pane (no details, no back action), so tapping a name still opens the detail. The page has one main and one h1, and the list holds the eight
     * partners, each name a link. Red first: with no initial selection the "no empty state" assertion fails.
     */
    @Test
    @Order(0)
    public void testTheScreenOpensWithTheFirstPartnerSelectedItsDetailAndFormVisibleAndSaveTheOneFilledPrimaryAndAtPhoneWidthTheListIsStillTheFirstPane() throws IOException
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);

        assertEquals(1, this.page.locator("main")
                                 .count());
        assertEquals(1, this.page.locator("h1")
                                 .count());
        assertEquals(MasterDetailTemplate.TITLE, this.page.locator("h1")
                                                          .innerText());
        assertEquals(8, this.page.locator("main table.table-sm tbody tr")
                                 .count(),
                     "the denominator: eight partners in the list");
        assertEquals(1, this.page.locator("main h2", new Page.LocatorOptions().setHasText("Partners (8)"))
                                 .count());
        assertEquals(8, this.page.locator("main table.table-sm tbody button.react4j-inline-link")
                                 .count(),
                     "every partner name is a link");
        assertFalse(this.page.getByText(MasterDetailTemplate.EMPTY_TITLE, new Page.GetByTextOptions().setExact(true))
                             .isVisible(),
                    "a partner is selected from the start: no empty state");
        assertEquals(1, this.page.locator("main table tr[aria-current=true]")
                                 .count(),
                     "one row is selected");
        assertEquals(FIRST, this.page.locator("main table tr[aria-current=true] button.react4j-inline-link")
                                     .innerText(),
                     "the first partner is the selected one");
        assertEquals(List.of(), selectedRowViolations(this.measure(ROW_WEIGHTS_JS), 0));
        assertEquals(FIRST, this.page.locator(DETAIL_SECTION + " h2")
                                     .innerText(),
                     "the details are those of the first partner");
        assertEquals(1, this.page.locator("main form")
                                 .count(),
                     "the edit form is visible");
        assertEquals(List.of(MasterDetailTemplate.SAVE_LABEL), this.page.locator("main button.btn-primary")
                                                                        .allInnerTexts(),
                     "Save is the one filled primary action");
        assertEquals(List.of(), desktopViolations(this.measure(PANES_JS)));
        if (this.screenshotStem() != null)
        {
            this.persistScreenshot(this.screenshotStem() + "-open-desktop.png");
        }

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        if (this.screenshotStem() != null)
        {
            this.persistScreenshot(this.screenshotStem() + "-open-phone.png");
        }
        assertEquals(List.of(), phoneViolations(this.measure(PANES_JS), MasterDetails.Pane.MASTER), "a partner is selected but the list is still the first pane at 400");
        assertEquals(8, this.page.locator("main [role=list] > [role=listitem]")
                                 .count(),
                     "the list is stacked records at 400");
        assertFalse(this.page.getByText(MasterDetailTemplate.EMPTY_TITLE, new Page.GetByTextOptions().setExact(true))
                             .isVisible(),
                    "there is no empty state at 400 either");
    }

    // ---- summary first and the key message (plan-372 section 39, K9 fix round 2, R2-F)

    private static final String SUMMARY_SECTION = "main [data-role='summary']";
    private static final String WARNING_SECTION = "main [data-role='warning']";
    private static final String TILES_JS        = "() => Array.from(document.querySelectorAll('main [data-role=\"summary\"] .react4j-stat-tile')).map(t => ({"
                                                  + " label: t.querySelector('.react4j-stat-tile-label')?.textContent.trim(), value: t.querySelector('.react4j-stat-tile-value')?.textContent.trim() }))";
    /** The position of the three blocks in document order: the summary, the key message (or -1) and the master-detail columns. */
    private static final String ORDER_JS        = "() => { const pos = s => { const e = document.querySelector(s); return e ? e : null; };"
                                                  + " const summary = pos(\"main [data-role='summary']\"); const warning = pos(\"main [data-role='warning']\");"
                                                  + " const list = document.querySelector('" + MASTER_COLUMN + "');"
                                                  + " const before = (a, b) => !!(a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING);"
                                                  + " return { summary: !!summary, warning: !!warning, summaryBeforeList: !!summary && before(summary, list),"
                                                  + "   summaryBeforeWarning: !!summary && !!warning && before(summary, warning), warningBeforeList: !!warning && before(warning, list),"
                                                  + "   firstContentIsSummary: document.querySelector('main section') === summary }; }";

    /**
     * Runs first, on the pristine start (two partners are pending, Cascade Water Ltd and Grundwasser Nord): the page opens with a SUMMARY section of stat tiles
     * holding the number of partners per status, then, directly after it and before the list, a WARNING section whose title is the one bold sentence of the key
     * message, with the count and the entries, then the explanation. Red first: the template had neither.
     */
    @Test
    @Order(0)
    public void testThePageOpensWithASummaryOfCountsPerStatusThenAKeyMessageWithItsBoldLeadNamingTheCountAndThePendingPartnersBeforeTheList()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            assertEquals(1, this.page.locator(SUMMARY_SECTION)
                                     .count(),
                         "one summary section at " + width);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> tiles = (List<Map<String, Object>>) this.page.evaluate(TILES_JS);
            assertEquals(List.of("Partners=8", "Active=5", "Pending=2", "Inactive=1"), tiles.stream()
                                                                                            .map(tile -> tile.get("label") + "=" + tile.get("value"))
                                                                                            .toList(),
                         "the summary holds the number of partners in total and per status at " + width);

            assertEquals(1, this.page.locator(WARNING_SECTION)
                                     .count(),
                         "two partners are pending: one key message at " + width);
            String sentence = String.format(MasterDetailTemplate.PENDING_MANY, 2, THIRD + " and " + "Grundwasser Nord");
            assertEquals(sentence, this.page.locator(WARNING_SECTION + " h2, " + WARNING_SECTION + " p")
                                            .first()
                                            .innerText(),
                         "the first sentence of the key message states the count and the entries at " + width);
            assertTrue(Integer.parseInt(String.valueOf(this.page.locator(WARNING_SECTION + " h2, " + WARNING_SECTION + " p")
                                                                .first()
                                                                .evaluate("e => getComputedStyle(e).fontWeight"))) >= 600,
                       "the lead sentence is bold at " + width);
            assertEquals(MasterDetailTemplate.PENDING_ADVICE, this.page.locator(WARNING_SECTION + " p", new Page.LocatorOptions().setHasText(MasterDetailTemplate.PENDING_ADVICE))
                                                                       .first()
                                                                       .innerText(),
                         "the explanation follows the bold sentence");

            @SuppressWarnings("unchecked")
            Map<String, Object> order = (Map<String, Object>) this.page.evaluate(ORDER_JS);
            assertEquals(Boolean.TRUE, order.get("firstContentIsSummary"), "the summary is the first section of the page at " + width + ": " + order);
            assertEquals(Boolean.TRUE, order.get("summaryBeforeWarning"), "the key message comes directly after the summary at " + width + ": " + order);
            assertEquals(Boolean.TRUE, order.get("warningBeforeList"), "the key message comes before the list and the details at " + width + ": " + order);
        }
    }

    /**
     * Runs after the pristine checks and before the deletion: the key message follows the statuses. Setting one pending partner to Active and saving leaves one
     * pending (the sentence is the singular one, the tile says 1), setting the other leaves none: no key message at all, the Pending tile says 0 and is neutral.
     * Negative control for the first test: a probe that answered "present" on a page with nothing pending would fail here.
     */
    @Test
    @Order(Integer.MAX_VALUE - 1)
    public void testTheKeyMessageFollowsTheStatusesAndIsAbsentWhenNoPartnerIsPending()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.selectPartner(THIRD);
        this.field("Status")
            .selectOption("ACTIVE");
        this.saveAndWaitUntilSettled();
        assertEquals(1, this.page.locator(WARNING_SECTION)
                                 .count(),
                     "one partner is still pending");
        assertEquals(String.format(MasterDetailTemplate.PENDING_ONE, "Grundwasser Nord"), this.page.locator(WARNING_SECTION + " h2, " + WARNING_SECTION + " p")
                                                                                                   .first()
                                                                                                   .innerText(),
                     "one partner left: the singular sentence names it");
        assertTrue(this.tileValues()
                       .contains("Pending=1"),
                   "the Pending tile follows: " + this.tileValues());
        assertTrue(this.tileValues()
                       .contains("Active=6"),
                   "the Active tile follows: " + this.tileValues());

        this.selectPartner("Grundwasser Nord");
        this.field("Status")
            .selectOption("INACTIVE");
        this.saveAndWaitUntilSettled();
        assertEquals(0, this.page.locator(WARNING_SECTION)
                                 .count(),
                     "nothing is pending: no key message");
        assertEquals(1, this.page.locator(SUMMARY_SECTION)
                                 .count(),
                     "the summary stays");
        assertTrue(this.tileValues()
                       .containsAll(List.of("Pending=0", "Inactive=2")),
                   "the tiles follow: " + this.tileValues());
    }

    @SuppressWarnings("unchecked")
    private List<String> tileValues()
    {
        return ((List<Map<String, Object>>) this.page.evaluate(TILES_JS)).stream()
                                                                         .map(tile -> tile.get("label") + "=" + tile.get("value"))
                                                                         .toList();
    }

    private void saveAndWaitUntilSettled()
    {
        this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(MasterDetailTemplate.SAVE_LABEL)
                                                                        .setExact(true))
                 .click();
        this.page.waitForFunction(SETTLED_JS);
    }

    // ---- 1280: both panes side by side

    @Test
    public void testAt1280BothPanesStandSideBySideTheListIsWiderTheBackActionIsHiddenAndTheSelectedRowIsBoldAndTinted()
    {
        for (String mode : this.colorModes())
        {
            this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
            this.applyColorMode(mode);
            this.selectPartner(SECOND);

            List<String> violations = new ArrayList<>(desktopViolations(this.measure(PANES_JS)));
            violations.addAll(selectedRowViolations(this.measure(ROW_WEIGHTS_JS), 1));
            violations.addAll(this.selectedLinkViolations());
            int tinted = this.pixelOf(this.page.locator("main table.table-sm tbody tr")
                                               .nth(1)
                                               .locator("td")
                                               .first());
            int plain = this.pixelOf(this.page.locator("main table.table-sm tbody tr")
                                              .nth(0)
                                              .locator("td")
                                              .first());
            if (channelDifference(tinted, plain) < TableChecks.MIN_PIXEL_DIFFERENCE)
            {
                violations.add("the selected row paints the same background as a plain row: " + hex(tinted) + " and " + hex(plain));
            }
            assertEquals(List.of(), violations, "[" + this.expectedThemeSheet() + ", mode " + mode + "]");
        }
    }

    /**
     * Negative controls of the 1280 probes: panes forced to stack, the back action forced visible, a selected row without weight and a link in the colour of
     * its background must each be reported.
     */
    @Test
    public void testTheDesktopProbesReportStackedPanesAVisibleBackActionAnUnboldSelectedRowAndAnInvisibleLink()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.selectPartner(SECOND);

        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(MASTER_COLUMN.replace("main ", "") + ", " + DETAILS_COLUMN.replace("main ", "")
                                                                       + " { flex: 0 0 100% !important; width: 100% !important; max-width: 100% !important; }"
                                                                       + " .d-md-none { display: block !important; }"
                                                                       + " main table tr[aria-current=true] { font-weight: 400 !important; }"
                                                                       + " main table tr[aria-current=true] td { font-weight: 400 !important; }"
                                                                       + " main [aria-current=true] button.react4j-inline-link { color: transparent !important; }"));
        List<String> desktop = desktopViolations(this.measure(PANES_JS));
        assertTrue(desktop.stream()
                          .anyMatch(violation -> violation.startsWith("the list is not wider") || violation.startsWith("the panes are not side by side")),
                   "stacked panes: " + desktop);
        assertTrue(desktop.stream()
                          .anyMatch(violation -> violation.startsWith("the back action is shown")),
                   "visible back action: " + desktop);
        assertFalse(desktopViolations(Map.of("found", true, "masterShown", true, "detailsShown", true, "masterWidth", 700, "detailsWidth", 500, "masterRight", 700, "detailsLeft", 720, "topDifference",
                                             0,
                                             "sectionTopDifference", 16, "backShown", false)).isEmpty(),
                    "details that start 16px below the list must be reported");
        assertEquals(List.of(),
                     desktopViolations(Map.of("found", true, "masterShown", true, "detailsShown", true, "masterWidth", 700, "detailsWidth", 500, "masterRight", 700, "detailsLeft", 720,
                                              "topDifference", 0,
                                              "sectionTopDifference", 0, "backShown", false)),
                     "aligned panes pass");
        assertFalse(selectedRowViolations(this.measure(ROW_WEIGHTS_JS), 1).isEmpty(), "a selected row at weight 400 must be reported");
        assertFalse(this.selectedLinkViolations()
                        .isEmpty(),
                    "a transparent selected link must be reported");
    }

    // ---- 400: one pane at a time, back with focus

    @Test
    public void testAt400OnlyTheActivePaneShowsSelectingShowsTheDetailsWithTheBackActionAndBackReturnsToTheListWithFocusOnThePartnerLink()
    {
        this.openListAt(PHONE_WIDTH, PHONE_DETAILS_HEIGHT);
        assertEquals(List.of(), phoneViolations(this.measure(PANES_JS), MasterDetails.Pane.MASTER), "the list alone");

        this.selectPartner(THIRD);
        Map<String, Object> details = this.measure(PANES_JS);
        assertEquals(List.of(), phoneViolations(details, MasterDetails.Pane.DETAILS), "a partner selected: the details alone with the back action");
        assertEquals(MasterDetailTemplate.BACK_TEXT, details.get("backName"));
        assertTrue(this.backButton()
                       .isVisible());
        assertEquals(THIRD, this.page.locator(DETAIL_SECTION + " h2")
                                     .innerText(),
                     "the details are those of the selected partner");

        assertEquals(List.of(), backActionViolations(this.measure(BACK_JS)), "the back action is a link at its natural width, not a filled full-width bar");

        this.goBack();

        assertEquals(List.of(), phoneViolations(this.measure(PANES_JS), MasterDetails.Pane.MASTER), "after back the list alone shows again");
        assertEquals(List.of(), this.focusViolations(THIRD), "after back the focus is on the link of the partner that was selected");
    }

    /**
     * Plan-372 K9 fix round 3: at 400 every stacked record of the list declares its email column full width ({@link MasterDetailTemplate#EMAIL_COLUMN}), so each
     * email value is one line (it used to wrap in the middle of a word in a half-width slot) and its value box spans the record's whole content width; city and
     * status, undeclared, stay in two half-width slots. The probe is the one {@code ContentFitChecks} runs on its fixture, and it has its negative controls there.
     */
    @Test
    public void testAt400TheEmailOfEveryStackedRecordIsOneLineAndSpansTheContentWidthOfItsRecord()
    {
        this.openListAt(PHONE_WIDTH, PHONE_DETAILS_HEIGHT);

        List<Map<String, Object>> records = StackedRecordProbe.measure(this.page);

        assertEquals(8, records.size(), "the denominator: one record per partner");
        assertEquals(List.of(), StackedRecordProbe.violations(records, MasterDetailTemplate.EMAIL_LABEL));
        // the longest address of the sample data is the one that wrapped first: it is measured, not assumed
        assertTrue(records.stream()
                          .flatMap(record -> ((List<?>) record.get("fields")).stream())
                          .map(field -> (Map<?, ?>) field)
                          .anyMatch(field -> "ufficio@fontana-impianti.example".equals(field.get("text"))),
                   "the longest address is on the page: " + records);
    }

    /**
     * Negative control of the back action probe: a back action stretched to the full width of its cell and painted with a background must be reported.
     */
    @Test
    public void testTheBackActionProbeReportsAStretchedFilledBackButton()
    {
        this.openListAt(PHONE_WIDTH, PHONE_DETAILS_HEIGHT);
        this.selectPartner(FIRST);
        assertEquals(List.of(), backActionViolations(this.measure(BACK_JS)));

        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main button.btn-link { display: block !important; width: 100% !important; background-color: rgb(200, 200, 200) !important; }"));
        List<String> violations = backActionViolations(this.measure(BACK_JS));
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("stretches")),
                   "a full-width back action must be reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("filled")),
                   "a filled back action must be reported: " + violations);
    }

    /**
     * Negative controls: the phone probe reports both panes at once; the focus probe reports a focus left on body and a focus on another partner's link; and
     * the scoping holds: a page with a navigation link marked {@code aria-current="page"} never receives the focus.
     */
    @Test
    public void testThePhoneProbesReportBothPanesAndTheFocusProbeReportsFocusLeftOnBodyAndFocusOnAnotherLinkAndTheNavigationIsNeverTheTarget()
    {
        this.openListAt(PHONE_WIDTH, PHONE_DETAILS_HEIGHT);
        this.page.evaluate("() => { const nav = document.createElement('nav'); nav.innerHTML = '<a href=\"#home\" id=\"nav-home\" aria-current=\"page\">Home</a>';"
                           + " document.body.prepend(nav); }");
        this.selectPartner(FOURTH);

        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main .column.d-none { display: block !important; }"));
        List<String> both = phoneViolations(this.measure(PANES_JS), MasterDetails.Pane.DETAILS);
        assertTrue(both.stream()
                       .anyMatch(violation -> violation.startsWith("the list shows")),
                   "the list shown beside the details must be reported: " + both);

        this.goBack();
        assertEquals(List.of(), this.focusViolations(FOURTH));
        assertEquals(1, this.page.locator("#nav-home")
                                 .count());
        assertFalse((boolean) this.page.evaluate("() => !!document.activeElement && document.activeElement.id === 'nav-home'"), "the navigation link must never take the focus");

        this.page.evaluate("() => document.activeElement.blur()");
        assertFalse(this.focusViolations(FOURTH)
                        .isEmpty(),
                    "a focus left on body must be reported");
        this.page.locator("main button.react4j-inline-link", new Page.LocatorOptions().setHasText(FIRST))
                 .first()
                 .focus();
        List<String> wrong = this.focusViolations(FOURTH);
        assertTrue(wrong.stream()
                        .anyMatch(violation -> violation.contains("not the partner")),
                   "a focus on another partner's link must be reported: " + wrong);
    }

    @Test
    public void testAt400TheSelectedRecordsLinkContrastsAtLeast4Point5AndNothingScrollsSideways()
    {
        for (String mode : this.colorModes())
        {
            this.openListAt(PHONE_WIDTH, PHONE_DETAILS_HEIGHT);
            this.applyColorMode(mode);
            this.selectPartner(SECOND);
            this.goBack();

            List<String> violations = new ArrayList<>(this.selectedLinkViolations());
            Map<String, Object> panes = this.measure(PANES_JS);
            if (((Number) panes.get("scrollWidth")).intValue() > ((Number) panes.get("viewport")).intValue())
            {
                violations.add("the page scrolls sideways at 400: " + panes);
            }
            assertEquals(List.of(), violations, "[" + this.expectedThemeSheet() + ", mode " + mode + "]");
        }
    }

    // ---- O3: the form follows the record

    @Test
    public void testSwitchingPartnersShowsTheNewPartnersFormDataAndSavingOnePartnerChangesNoOther()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);

        this.selectPartner(FIRST);
        assertEquals("Hamburg", this.field("City")
                                    .inputValue());
        assertEquals(FIRST, this.field("Name")
                                .inputValue());

        this.selectPartner(SECOND);
        assertThat(this.field("City")).hasValue("Munich");
        assertEquals("Munich", this.field("City")
                                   .inputValue(),
                     "the form shows the second partner's data, not the first one's");
        assertEquals("info@brandt-pumpen.example", this.field("Email")
                                                       .inputValue());
        this.field("City")
            .fill("Frankfurt");
        this.selectPartner(FOURTH);
        assertThat(this.field("City")).hasValue("Rotterdam");
        assertEquals("Rotterdam", this.field("City")
                                      .inputValue(),
                     "an edit of the second partner does not leak into the fourth");

        this.selectPartner(THIRD);
        assertEquals("Bristol", this.field("City")
                                    .inputValue());
        this.field("City")
            .fill("Cardiff");
        this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(MasterDetailTemplate.SAVE_LABEL)
                                                                        .setExact(true))
                 .click();
        this.page.locator(DETAIL_SECTION + " dd", new Page.LocatorOptions().setHasText("Cardiff"))
                 .waitFor(new Locator.WaitForOptions().setTimeout(10000));
        this.page.waitForFunction(SETTLED_JS);

        assertEquals("Cardiff", this.field("City")
                                    .inputValue(),
                     "the saved form starts again from the stored values");
        assertEquals("Cardiff", this.cityInList(THIRD), "the list shows the saved city");
        assertEquals("Rotterdam", this.cityInList(FOURTH), "saving the third partner does not change the fourth");
        assertEquals("Munich", this.cityInList(SECOND), "an edit that was never saved is not in the list");
        assertEquals("Hamburg", this.cityInList(FIRST));

        this.selectPartner(FOURTH);
        assertThat(this.field("City")).hasValue("Rotterdam");
        assertEquals("Rotterdam", this.field("City")
                                      .inputValue(),
                     "the fourth partner's form shows its own data after the third was saved; the server holds: " + this.serverFormData());
    }

    @Test
    public void testSavingWithoutANameShowsTheValidationMessageAndChangesNothing()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.selectPartner(FIRST);
        this.field("Name")
            .fill("");
        this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(MasterDetailTemplate.SAVE_LABEL)
                                                                        .setExact(true))
                 .click();
        this.page.getByText(MasterDetailTemplate.NAME_REQUIRED)
                 .waitFor(new Locator.WaitForOptions().setTimeout(10000));
        assertEquals(1, this.page.locator("main table.table-sm tbody button.react4j-inline-link", new Page.LocatorOptions().setHasText(FIRST))
                                 .count(),
                     "the partner keeps its name");
        this.field("Name")
            .fill(FIRST);
    }

    // ---- ids, axe, lints

    @Test
    public void testIdsAreUniqueAndEveryReferenceResolvesAtBothWidthsWithAPartnerSelectedAndAMenuOpen()
    {
        this.openAt(DESKTOP_WIDTH, PHONE_DETAILS_HEIGHT);
        this.selectPartner(SECOND);
        assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page), "duplicate ids at 1280");
        assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "dangling references at 1280");
        assertEquals(List.of(), DomIdProbe.describedByViolationsInMain(this.page), "descriptions at 1280");

        this.openAt(PHONE_WIDTH, PHONE_DETAILS_HEIGHT);
        assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page), "duplicate ids at 400 in the details");
        assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "dangling references at 400 in the details");
        this.goBack();
        this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(MasterDetailTemplate.ACTIONS_LABEL + FIRST)
                                                                        .setExact(true))
                 .click();
        assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page), "duplicate ids at 400 in the list with a menu open");
        assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "dangling references at 400 in the list with a menu open");
    }

    @Test
    public void testAxeFindsNoCriticalViolationAndNoSeriousColorContrastOnEveryPaneAndMode() throws IOException
    {
        List<String> failures = new ArrayList<>();
        for (String mode : this.colorModes())
        {
            for (String view : List.of("desktop", "phone-details", "phone-list"))
            {
                int width = "desktop".equals(view) ? DESKTOP_WIDTH : PHONE_WIDTH;
                this.openListAt(width, PHONE_DETAILS_HEIGHT);
                this.applyColorMode(mode);
                this.selectPartner(SECOND);
                if ("phone-list".equals(view))
                {
                    this.goBack();
                }
                for (Map<String, Object> violation : this.runAxe())
                {
                    String impact = String.valueOf(violation.get("impact"));
                    String id = String.valueOf(violation.get("id"));
                    boolean blocking = "critical".equals(impact) || ("serious".equals(impact) && "color-contrast".equals(id));
                    String line = "[" + this.expectedThemeSheet() + ", mode " + mode + ", " + view + "] " + impact + " " + id + " " + violation.get("nodes");
                    if (blocking)
                    {
                        failures.add(line);
                    }
                    else
                    {
                        System.out.println("K3c axe " + line);
                    }
                }
            }
        }
        assertEquals(List.of(), failures);
    }

    @Test
    public void testTheStructureLintAndTheContextIdLintAreCleanOverTheRealUiAndTheAxeGateCanFail() throws IOException
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.selectPartner(SECOND);
        String ui = this.page.request()
                             .get(this.baseUrl() + "/ui")
                             .text();

        assertTrue(ui.contains("\"type\":\"SECTION\"") && ui.contains("\"type\":\"FORM\""), "the document holds sections and a form, so 'clean' is not 'nothing read'");
        assertEquals(List.of(), SectionStructureLint.findingsIn(ui));
        assertEquals(List.of(), ContextIdConflictLint.findingsIn(ui));
        assertTrue(ui.contains("\"contextId\":\"partner-2-r"), "the form carries its record key: " + ui.substring(0, Math.min(400, ui.length())));

        // negative control of the axe gate: a page with a low-contrast text is reported as a serious color-contrast violation
        this.page.setContent("<main><h1>x</h1><p style='color:#ccc;background:#fff'>low contrast text here</p></main>");
        assertTrue(this.runAxe()
                       .stream()
                       .anyMatch(violation -> "color-contrast".equals(violation.get("id")) && "serious".equals(violation.get("impact"))),
                   "axe must report light grey on white");
    }

    // ---- screenshots (a test of their own, last but one)

    /**
     * Runs second, straight after the one test that needs the pristine start (Order 0) and before any test that saves or deletes a partner, so that the
     * screenshots show the fixture data and not what another test of the same Spring context left behind (the dark shots once showed "Cardiff"). The only state
     * it adds is the selection of one partner, which is what the screenshots are about.
     */
    @Test
    @Order(1)
    public void testTheScreenshotsWithASelectedPartnerAreWrittenAtDesktopAndPhoneWidthFromPristineFixtureData() throws IOException
    {
        if (this.screenshotStem() == null)
        {
            return;
        }
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.selectPartner(SECOND);
        assertEquals("Munich", this.cityInList(SECOND), "pristine fixture data: nothing has been saved yet");
        assertEquals("Bristol", this.cityInList(THIRD), "pristine fixture data: nothing has been saved yet");
        this.persistScreenshot(this.screenshotStem() + "-desktop.png");

        this.openAt(PHONE_WIDTH, PHONE_DETAILS_HEIGHT);
        this.persistScreenshot(this.screenshotStem() + "-phone-details.png");

        if (this.writesPhoneListScreenshot())
        {
            this.goBack();
            this.page.setViewportSize(PHONE_WIDTH, VIEWPORT_HEIGHT);
            this.page.waitForFunction(SETTLED_JS);
            this.persistScreenshot(this.screenshotStem() + "-phone-list.png");
        }
    }

    // ---- delete runs last: it changes the data the other checks read

    @Test
    @Order(Integer.MAX_VALUE)
    public void testDeletingAPartnerRemovesItShowsTheNoteAndEmptiesTheDetailsOfThatPartner()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.selectPartner(LAST);
        assertEquals(LAST, this.page.locator(DETAIL_SECTION + " h2")
                                    .innerText());

        this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(MasterDetailTemplate.ACTIONS_LABEL + LAST)
                                                                        .setExact(true))
                 .click();
        this.page.getByText(MasterDetailTemplate.DELETE_LABEL, new Page.GetByTextOptions().setExact(true))
                 .first()
                 .click();
        this.page.waitForFunction(SETTLED_JS);
        this.page.getByText(MasterDetailTemplate.DELETED_NOTE_TITLE, new Page.GetByTextOptions().setExact(true))
                 .waitFor(new Locator.WaitForOptions().setTimeout(10000));

        assertEquals(7, this.page.locator("main table.table-sm tbody tr")
                                 .count());
        assertEquals(1, this.page.locator("main h2", new Page.LocatorOptions().setHasText("Partners (7)"))
                                 .count());
        assertEquals(0, this.page.locator("main table.table-sm tbody button.react4j-inline-link", new Page.LocatorOptions().setHasText(LAST))
                                 .count(),
                     "the deleted partner is gone from the list");
        assertTrue(this.page.getByText(MasterDetailTemplate.EMPTY_TITLE, new Page.GetByTextOptions().setExact(true))
                            .isVisible(),
                   "the deleted partner was the selected one: the details pane is empty again");
        assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page));
    }

    // ---- probes

    static List<String> desktopViolations(Map<String, Object> panes)
    {
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(panes.get("found")))
        {
            return List.of("the two panes were not found: " + panes);
        }
        if (!Boolean.TRUE.equals(panes.get("masterShown")) || !Boolean.TRUE.equals(panes.get("detailsShown")))
        {
            violations.add("a pane is not shown at 1280: " + panes);
            return violations;
        }
        if (number(panes, "masterWidth") <= number(panes, "detailsWidth"))
        {
            violations.add("the list is not wider than the details: " + panes.get("masterWidth") + " against " + panes.get("detailsWidth"));
        }
        if (number(panes, "detailsLeft") < number(panes, "masterRight") - 1 || number(panes, "topDifference") > 1)
        {
            violations.add("the panes are not side by side: list right " + panes.get("masterRight") + ", details left " + panes.get("detailsLeft") + ", top difference "
                           + panes.get("topDifference"));
        }
        if (number(panes, "sectionTopDifference") > 1)
        {
            violations.add("the first sections of the two panes do not start at the same height: " + panes.get("sectionTopDifference") + "px apart");
        }
        if (Boolean.TRUE.equals(panes.get("backShown")))
        {
            violations.add("the back action is shown at 1280");
        }
        return violations;
    }

    /**
     * The phone state: exactly the active pane shows, the back action shows with the details only and the page does not scroll sideways
     */
    static List<String> phoneViolations(Map<String, Object> panes, MasterDetails.Pane active)
    {
        List<String> violations = new ArrayList<>();
        boolean masterShown = Boolean.TRUE.equals(panes.get("masterShown"));
        boolean detailsShown = Boolean.TRUE.equals(panes.get("detailsShown"));
        if (active == MasterDetails.Pane.MASTER)
        {
            if (!masterShown)
            {
                violations.add("the list does not show: " + panes);
            }
            if (detailsShown)
            {
                violations.add("the details show beside the list at 400: " + panes);
            }
            if (Boolean.TRUE.equals(panes.get("backShown")))
            {
                violations.add("the back action shows with the list");
            }
        }
        else
        {
            if (masterShown)
            {
                violations.add("the list shows beside the details at 400: " + panes);
            }
            if (!detailsShown)
            {
                violations.add("the details do not show: " + panes);
            }
            if (!Boolean.TRUE.equals(panes.get("backShown")))
            {
                violations.add("the back action does not show with the details: " + panes);
            }
        }
        if (number(panes, "scrollWidth") > number(panes, "viewport"))
        {
            violations.add("the page scrolls sideways: " + panes.get("scrollWidth") + " against " + panes.get("viewport"));
        }
        return violations;
    }

    /**
     * The back action of the phone (plan-372 K7a1) is a link-styled button at its natural width: narrower than its cell and without a background
     */
    static List<String> backActionViolations(Map<String, Object> back)
    {
        if (!Boolean.TRUE.equals(back.get("found")))
        {
            return List.of("no back action found: " + back);
        }
        List<String> violations = new ArrayList<>();
        if (number(back, "width") > number(back, "cellWidth") * MAX_BACK_WIDTH_SHARE)
        {
            violations.add("the back action stretches over " + back.get("width") + " of the " + back.get("cellWidth") + "px of its cell");
        }
        if (number(back, "backgroundAlpha") > 0)
        {
            violations.add("the back action is filled (background alpha " + back.get("backgroundAlpha") + ", classes " + back.get("classes") + ")");
        }
        return violations;
    }

    @SuppressWarnings("unchecked")
    static List<String> selectedRowViolations(Map<String, Object> rows, int expectedIndex)
    {
        List<String> violations = new ArrayList<>();
        if (((Number) rows.get("current")).intValue() != 1 || ((Number) rows.get("currentIndex")).intValue() != expectedIndex)
        {
            violations.add("expected exactly the row " + expectedIndex + " to be current: " + rows);
        }
        List<Number> weights = (List<Number>) rows.get("weights");
        for (int index = 0; index < weights.size(); index++)
        {
            int weight = weights.get(index)
                                .intValue();
            if (index == expectedIndex && weight < TableChecks.MIN_SELECTED_WEIGHT)
            {
                violations.add("the selected row has weight " + weight + ", below " + TableChecks.MIN_SELECTED_WEIGHT);
            }
            if (index != expectedIndex && weight > TableChecks.MAX_PLAIN_WEIGHT)
            {
                violations.add("row " + index + " has weight " + weight + ", above " + TableChecks.MAX_PLAIN_WEIGHT);
            }
        }
        return violations;
    }

    /**
     * The selected link (row at 1280, record at 400) contrasts at least {@link TableChecks#MIN_LINK_CONTRAST} with the background painted behind it and
     * carries {@code text-body-emphasis}.
     */
    private List<String> selectedLinkViolations()
    {
        // the contrast of the link AT REST: the pointer of the last click (the back button, the same spot as a record) would otherwise hover it
        this.page.mouse()
                 .move(0, 0);
        Map<String, Object> link = this.measure(SELECTED_LINK_JS);
        if (!Boolean.TRUE.equals(link.get("found")))
        {
            return List.of("no selected link found");
        }
        Locator background = this.page.locator("main table tr[aria-current=true] td, main [role=list] > [aria-current=true]")
                                      .first();
        @SuppressWarnings("unchecked")
        double ratio = TableChecks.contrast((List<Number>) link.get("fg"), this.pixelOf(background));
        System.out.println("K3c template selected link contrast " + this.expectedThemeSheet() + ": " + String.format("%.2f", ratio) + " link=" + link + " bg="
                           + Integer.toHexString(this.pixelOf(background)));
        List<String> violations = new ArrayList<>(TableChecks.linkContrastViolations(ratio));
        if (!String.valueOf(link.get("cls"))
                   .contains("text-body-emphasis"))
        {
            violations.add("the selected link lacks text-body-emphasis: " + link.get("cls"));
        }
        return violations;
    }

    /**
     * After "back" the focus is on the link of the partner that was selected, inside the selected record
     */
    private List<String> focusViolations(String partner)
    {
        Map<String, Object> focused = this.measure("() => { const a = document.activeElement; if (!a || a === document.body) { return { onBody: true }; }"
                                                   + " return { onBody: false, link: a.classList.contains('react4j-inline-link'), text: a.textContent.trim(),"
                                                   + "   inCurrent: !!a.closest('[aria-current=true]'), inNav: !!a.closest('nav') }; }");
        List<String> violations = new ArrayList<>();
        if (Boolean.TRUE.equals(focused.get("onBody")))
        {
            violations.add("the focus is on body");
        }
        else if (!Boolean.TRUE.equals(focused.get("link")) || !partner.equals(focused.get("text")) || !Boolean.TRUE.equals(focused.get("inCurrent")))
        {
            violations.add("the focus is not the partner's link inside the selected record (wanted '" + partner + "', not the partner: " + focused + ")");
        }
        return violations;
    }

    // ---- plumbing

    private static double number(Map<String, Object> measured, String key)
    {
        return ((Number) measured.get(key)).doubleValue();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> measure(String script)
    {
        return (Map<String, Object>) this.page.evaluate(script);
    }

    private Locator field(String label)
    {
        return this.page.locator(DETAIL_SECTION)
                        .getByLabel(label, new Locator.GetByLabelOptions().setExact(true));
    }

    private Locator backButton()
    {
        return this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(MasterDetailTemplate.BACK_TEXT)
                                                                               .setExact(true));
    }

    /**
     * Clicks the back action and waits for the list to show again and for the focus to arrive on a link
     */
    private void goBack()
    {
        this.backButton()
            .click();
        this.page.waitForFunction(SETTLED_JS);
        this.page.waitForFunction(MASTER_SHOWN_JS);
        this.page.waitForFunction("() => !!document.activeElement && document.activeElement.classList.contains('react4j-inline-link')");
    }

    /**
     * What the server hands the browser as the data of each form, for the failure message of the data check
     */
    private String serverFormData()
    {
        String ui = this.page.request()
                             .get(this.baseUrl() + "/ui")
                             .text();
        Matcher matcher = Pattern.compile("\"uiContextData\":\\{\"contextId\":\"(partner-[^\"]*)\",\"data\":\\{([^}]*)\\}")
                                 .matcher(ui);
        List<String> found = new ArrayList<>();
        while (matcher.find())
        {
            found.add(matcher.group(1) + " " + matcher.group(2));
        }
        return String.valueOf(found);
    }

    private String cityInList(String partner)
    {
        return this.page.locator("main table.table-sm tbody tr", new Page.LocatorOptions().setHas(this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(partner)
                                                                                                                                                                  .setExact(true))))
                        .locator("td")
                        .nth(1)
                        .innerText()
                        .trim();
    }

    /**
     * Clicks the name link of the partner (a table link at 1280, a record link at 400) and waits until the details show that partner
     */
    private void selectPartner(String partner)
    {
        this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(partner)
                                                                        .setExact(true))
                 .click();
        this.page.locator(DETAIL_SECTION + " h2", new Page.LocatorOptions().setHasText(partner))
                 .waitFor(new Locator.WaitForOptions().setTimeout(10000));
        this.page.waitForFunction(SETTLED_JS);
    }

    /**
     * Opens the page at the given width with the LIST showing: at phone width the details may be the active pane (the selection and the pane are server
     * state shared by the tests of one context), then "back" is pressed first.
     */
    private void openListAt(int width, int height)
    {
        this.openAt(width, height);
        if (width < 768 && this.backButton()
                               .count() > 0
            && this.backButton()
                   .first()
                   .isVisible())
        {
            this.goBack();
        }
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
    }

    private int pixelOf(Locator element)
    {
        try
        {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(element.screenshot()));
            return image.getRGB(2, 2);
        }
        catch (IOException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static int channelDifference(int a, int b)
    {
        return Math.abs(((a >> 16) & 0xff) - ((b >> 16) & 0xff)) + Math.abs(((a >> 8) & 0xff) - ((b >> 8) & 0xff)) + Math.abs((a & 0xff) - (b & 0xff));
    }

    private static String hex(int rgb)
    {
        return String.format("#%06x", rgb & 0xffffff);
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
