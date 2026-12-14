package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.ReducedMotion;

/**
 * Plan-372 K3d (kanban 08948b4b), the browser guard of {@code Table.withStackedBelow(MD)}: below the breakpoint the pumps table is stacked records that keep every
 * field, at and above it the table is as it always was, in a real browser, on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through the
 * attribute {@code data-bs-theme}, see {@link #extraColorModes()}). The fixture is {@value SectionWalkingSkeletonUI#TABLE_PROFILE}.
 * <ul>
 * <li>at 400 every field of every row is visible, every column title is present once per record and in column order, and neither the page, the body, {@code main} nor the
 * Section scrolls sideways ({@code scrollWidth <= clientWidth});</li>
 * <li>at 1280 the pumps are a table with a header row and no records;</li>
 * <li>resizing from 1280 to 400 and back switches the form, an open menu closes cleanly and the focus is not trapped;</li>
 * <li>ids are unique and every id reference resolves in both forms (with a menu open);</li>
 * <li>the row menu of a record opens beside its toggle, unclipped, and the toggle sits at the record's top right;</li>
 * <li>a click on the link of a record selects it; the selected record is set in a weight of at least 600 and is tinted;</li>
 * <li>axe-core at 400 with a menu open: no {@code aria-allowed-attr}, nothing critical, every serious finding printed with its source.</li>
 * </ul>
 * Every limb has a negative control in this class (testing P13): the same probe, run on a page made to violate the property, must report it.
 */
abstract class TableStackedChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH   = 1280;
    static final int            PHONE_WIDTH     = 400;
    static final int            VIEWPORT_HEIGHT = 900;
    static final List<String>   TITLES          = List.of("Pump", "Location", "Status", "Flow", "Pressure", "Last service");

    private static final Path   AXE_SCRIPT      = Paths.get("..", "..", "react4j-core-ui", "src", "main", "react", "node_modules", "axe-core", "axe.min.js");
    private static final String NO_MOTION_STYLE = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                  + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS      = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";
    private static final String RECORDS         = "main [role=list] > [role=listitem]";
    private static final String PUMPS_TABLE     = "main table.table-sm";

    private static final String COLOR_JS        = " const ctx = document.createElement('canvas').getContext('2d', { willReadFrequently: true });"
                                                  + " const rgba = c => { ctx.clearRect(0, 0, 1, 1); ctx.fillStyle = '#000'; ctx.fillStyle = c; ctx.fillRect(0, 0, 1, 1);"
                                                  + "   const d = ctx.getImageData(0, 0, 1, 1).data; return [d[0], d[1], d[2], d[3] / 255]; };"
                                                  + " const effective = el => { const layers = []; for (let e = el; e; e = e.parentElement) { const c = rgba(getComputedStyle(e).backgroundColor);"
                                                  + "   if (c[3] > 0) { layers.push(c); if (c[3] >= 0.999) { break; } } }"
                                                  + "   let base = [255, 255, 255]; layers.reverse().forEach(c => { base = base.map((v, i) => v * (1 - c[3]) + c[i] * c[3]); }); return base.map(Math.round); };";

    /** What each record looks like: its titles, the visibility of every field and the room it takes. */
    private static final String RECORDS_JS      = "(width) => { const out = []; const view = document.documentElement.clientWidth;"
                                                  + " document.querySelectorAll('main [role=list] > [role=listitem]').forEach(record => {"
                                                  + "   const dts = Array.from(record.querySelectorAll('dl > dt')); const dds = Array.from(record.querySelectorAll('dl > dd'));"
                                                  + "   const box = el => { const b = el.getBoundingClientRect(); const cs = getComputedStyle(el);"
                                                  + "     return { w: b.width, h: b.height, l: b.left, r: b.right, shown: b.width > 0 && b.height > 0 && cs.visibility !== 'hidden' && cs.display !== 'none' }; };"
                                                  + "   out.push({ titles: dts.map(e => e.textContent.trim()), values: dds.map(e => e.textContent.trim()),"
                                                  + "     titleBoxes: dts.map(box), valueBoxes: dds.map(box), view: view }); });"
                                                  + " return out; }";

    private static final String OVERFLOW_JS     = "(sectionSelector) => { const sel = ['html', 'body', 'main', sectionSelector]; const out = {};"
                                                  + " sel.forEach(s => { const e = document.querySelector(s); out[s] = e ? [e.scrollWidth, e.clientWidth] : null; }); return out; }";

    private static final String WEIGHT_JS       = "(n) => { const r = document.querySelectorAll('main [role=list] > [role=listitem]')[n]; const dd = r.querySelector('dl > dd');" + COLOR_JS
                                                  + " return { weight: parseInt(getComputedStyle(dd).fontWeight, 10), bg: effective(r), current: r.getAttribute('aria-current') }; }";

    protected abstract String expectedThemeSheet();

    /** Colour modes to check besides the one the page is served in, each applied as {@code data-bs-theme} on the root element. */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    // ---- freshness

    @Test
    public void testTheServedBundleHoldsTheStackedRecords()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-table-record", "--bs-breakpoint-", "bg-body-tertiary"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    // ---- 400: every field, every title, no overflow

    @Test
    public void testAtPhoneWidthEveryFieldOfEveryRowIsVisibleEveryTitleIsPresentPerRecordAndNothingScrollsSideways()
    {
        this.checkEverywhere(PHONE_WIDTH, this::fieldViolations);
    }

    @Test
    public void testTheFieldProbeReportsARecordWithoutAFieldAndAPageThatScrollsSideways()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), this.fieldViolations(), "the controls start from a page that is fine");

        this.page.evaluate("() => { const dd = document.querySelectorAll('main [role=list] > [role=listitem]')[2].querySelectorAll('dl > dd')[3]; dd.style.display = 'none'; }");
        assertTrue(this.fieldViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("not visible")),
                   "a hidden field is reported");

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { const dt = document.querySelectorAll('main [role=list] > [role=listitem]')[1].querySelectorAll('dl > dt')[0]; dt.remove(); }");
        assertTrue(this.fieldViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("titles")),
                   "a missing column title is reported");

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] { min-width: 900px !important; }"));
        assertTrue(this.fieldViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("scrolls sideways") || violation.contains("outside the viewport")),
                   "a list wider than the phone is reported: " + this.fieldViolations());
    }

    // ---- 1280: a table

    @Test
    public void testAtDesktopWidthThePumpsAreATableWithItsHeaderAndNoRecords()
    {
        this.checkEverywhere(DESKTOP_WIDTH, () ->
        {
            List<String> violations = new ArrayList<>();
            long rows = this.page.locator(PUMPS_TABLE + " tbody tr")
                                 .count();
            if (rows != SectionWalkingSkeletonUI.TABLE_PUMP_COUNT)
            {
                violations.add("expected " + SectionWalkingSkeletonUI.TABLE_PUMP_COUNT + " table rows, found " + rows);
            }
            if (this.page.locator(RECORDS)
                         .count() != 0)
            {
                violations.add("records are drawn beside the table");
            }
            List<String> headers = new ArrayList<>(this.page.locator(PUMPS_TABLE + " thead th")
                                                            .allTextContents()
                                                            .stream()
                                                            .map(String::trim)
                                                            .toList());
            headers.removeIf(String::isEmpty);
            headers.remove("Actions"); // the visually hidden header of the row menu column
            if (!headers.equals(TITLES))
            {
                violations.add("table headers " + headers + " differ from " + TITLES);
            }
            return violations;
        });
    }

    // ---- the switch

    @Test
    public void testResizingFromDesktopToPhoneAndBackSwitchesTheFormAndClosesAnOpenMenuCleanly()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals("table", this.formOfPumps());

        this.page.setViewportSize(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.waitForForm("records");
        assertEquals(List.of(), this.fieldViolations(), "the records after the resize");

        this.openRowMenu(2);
        assertEquals(1, this.page.locator("main .dropdown-menu.show")
                                 .count());
        this.page.setViewportSize(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.waitForForm("table");
        assertEquals(0, this.page.locator("main .dropdown-menu.show")
                                 .count(),
                     "the open menu does not survive the switch");
        assertEquals(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT, this.page.locator("main table.table-sm tbody button.dropdown-toggle")
                                                                         .count(),
                     "the table form holds its toggles again");
        String focus = (String) this.page.evaluate("() => document.activeElement ? document.activeElement.tagName : 'none'");
        assertTrue("BODY".equals(focus) || "HTML".equals(focus) || "BUTTON".equals(focus), "the focus is on the page, not lost in a removed node: " + focus);
        this.page.keyboard()
                 .press("Tab");
        assertTrue((Boolean) this.page.evaluate("() => document.activeElement !== document.body && document.activeElement !== document.documentElement"),
                   "Tab still reaches a control after the switch");

        this.page.setViewportSize(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.waitForForm("records");
        assertEquals(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT, this.page.locator(RECORDS)
                                                                         .count());
    }

    @Test
    public void testTheFormProbeNamesNeitherFormForAPageWithoutThePumps()
    {
        this.page.setContent("<main><h1>x</h1><p>nothing</p></main>");
        assertEquals("none", this.formOfPumps());
        this.page.setContent("<main><div role='list'><div role='listitem'></div></div><table class='table-sm'></table></main>");
        assertEquals("both", this.formOfPumps(), "a page holding both forms is reported as both");
    }

    // ---- ids

    @Test
    public void testIdsAreUniqueAndEveryReferenceResolvesInBothFormsWithAMenuOpen()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            for (String mode : this.colorModes())
            {
                this.openAt(width, VIEWPORT_HEIGHT);
                this.applyColorMode(mode);
                this.openRowMenu(4);
                assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page), "duplicate ids at " + width + ", mode " + mode);
                assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "dangling id references at " + width + ", mode " + mode);
            }
        }
        long toggles = this.page.locator("main button.dropdown-toggle")
                                .count();
        assertTrue(toggles >= SectionWalkingSkeletonUI.TABLE_PUMP_COUNT, "the eight row toggles were on the page the probe read: " + toggles);
    }

    @Test
    public void testTheIdProbeReportsTwoRecordTogglesThatShareAnId()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { const toggles = document.querySelectorAll('main [role=list] button.dropdown-toggle'); toggles[1].id = toggles[0].id; }");
        assertEquals(1, DomIdProbe.duplicateIdsInMain(this.page)
                                  .size(),
                     "the shared id is reported");
    }

    // ---- the menu

    @Test
    public void testTheRowMenuOfARecordOpensBesideItsToggleUncippedAndTheToggleSitsAtTheTopRightOfItsRecord()
    {
        for (String mode : this.colorModes())
        {
            this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
            this.applyColorMode(mode);
            for (int pump : new int[] {1, 3, SectionWalkingSkeletonUI.TABLE_PUMP_COUNT})
            {
                String corner = this.toggleOutsideTopRight(pump);
                assertEquals(null, corner, "mode " + mode);
                Locator menu = this.openRowMenu(pump);
                assertEquals(null, this.menuDetachedFromToggle(pump), "the menu opens at its own toggle (pump " + pump + ", mode " + mode + ")");
                OverlayProbes.assertMenuVisibleInsideViewportAndUnclipped(menu, SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(0), SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(2));
                assertEquals("fixed", computedStyle(menu, "position"), "the menu is positioned fixed (pump " + pump + ", mode " + mode + ")");
                this.page.keyboard()
                         .press("Escape");
            }
        }
    }

    @Test
    public void testTheClippingProbeReportsAMenuThatTheListClips()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] { transform: translateZ(0) !important; max-height: 150px !important; overflow: auto !important; }"));
        Locator menu = this.openRowMenu(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT);
        assertThrows(AssertionError.class, () -> OverlayProbes.assertMenuVisibleInsideViewportAndUnclipped(menu, SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(0),
                                                                                                           SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(2)),
                     "a menu clipped by an overflow container must be reported in the stacked form");
    }

    @Test
    public void testTheToggleProbeReportsAToggleThatIsNotAtTheTopRight()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main [role=list] > [role=listitem] { flex-direction: column-reverse !important; align-items: flex-start !important; }"));
        assertTrue(this.toggleOutsideTopRight(2) != null, "a toggle below the fields, at the left, is reported");
    }

    // ---- selection

    @Test
    public void testAClickOnTheLinkOfARecordSelectsThatRecordAloneAndTheHistoryPanelFollows()
    {
        try
        {
            this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
            this.page.locator(RECORDS)
                     .nth(4)
                     .locator("dd button")
                     .first()
                     .click();
            this.waitUntilSelected(5);
            assertEquals(1, this.page.locator("main [aria-current=true]")
                                     .count(),
                         "exactly one record is current");
            assertEquals(SectionWalkingSkeletonUI.tablePanelTitle(5), this.page.locator("main h3")
                                                                               .first()
                                                                               .textContent()
                                                                               .trim(),
                         "the history panel follows the selection");
            assertEquals(TITLES.size(), this.page.locator(RECORDS)
                                                 .nth(4)
                                                 .locator("dl > dt")
                                                 .count(),
                         "the form is still the stacked one after the round trip");
        }
        finally
        {
            this.restoreInitialPump();
        }
    }

    @Test
    public void testTheSelectedRecordIsTintedAndSetInASemiboldWeightWhileEveryOtherRecordIsRegular()
    {
        this.checkEverywhere(PHONE_WIDTH, this::selectionViolations);
    }

    @Test
    public void testTheSelectionProbeReportsARecordWithoutWeightWithoutTintAndASecondCurrentOne()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), this.selectionViolations(), "the controls start from a page that is fine");

        this.page.evaluate("() => { const r = document.querySelectorAll('main [role=list] > [role=listitem]')[" + (SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                           + "]; r.classList.remove('fw-semibold'); }");
        assertTrue(this.selectionViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("weight")),
                   "a selected record without the weight is reported");

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { const r = document.querySelectorAll('main [role=list] > [role=listitem]')[" + (SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                           + "]; r.classList.remove('bg-body-tertiary'); }");
        assertTrue(this.selectionViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("tint")),
                   "a selected record without the tint is reported");

        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { document.querySelectorAll('main [role=list] > [role=listitem]')[0].setAttribute('aria-current', 'true'); }");
        assertTrue(this.selectionViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("aria-current")),
                   "a second current record is reported");
    }

    // ---- accessibility (axe-core)

    @Test
    public void testAxeFindsNoAriaAllowedAttrAndNothingCriticalAtPhoneWidthWithAnOpenRowMenu() throws IOException
    {
        for (String mode : this.colorModes())
        {
            this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
            this.applyColorMode(mode);
            this.openRowMenu(2);
            assertEquals(1, this.page.locator("main [role=listitem][aria-current=true]")
                                     .count(),
                         "the page axe runs over holds a selected record");

            List<String> critical = new ArrayList<>();
            for (Map<String, Object> violation : this.runAxe())
            {
                String line = violation.get("id") + " (" + violation.get("impact") + ") " + violation.get("nodes");
                if ("serious".equals(violation.get("impact")))
                {
                    System.out.println("K3d axe serious [" + this.expectedThemeSheet() + ", mode " + mode + "]: " + line);
                }
                if ("critical".equals(violation.get("impact")) || "aria-allowed-attr".equals(violation.get("id")))
                {
                    critical.add(line);
                }
            }
            assertEquals(List.of(), critical, "axe must report no aria-allowed-attr and nothing critical at 400 with an open row menu (mode " + mode + ")");
        }
    }

    @Test
    public void testAxeReportsAListWhoseChildIsNotAListitemSoTheAxeCheckCanFail() throws IOException
    {
        this.page.setContent("<main><h1>x</h1><div role='list'><div>not an item</div></div></main>");
        List<String> ids = this.runAxe()
                               .stream()
                               .map(violation -> String.valueOf(violation.get("id")))
                               .toList();
        assertTrue(ids.contains("aria-required-children") || ids.contains("list"), "axe reports a role=list without listitem children, got " + ids);
    }

    private static final String LINK_CONTRAST_JS = "(n) => {" + COLOR_JS + " const record = document.querySelectorAll('main [role=list] > [role=listitem]')[n];"
                                                   + " const link = record.querySelector('button.react4j-inline-link');"
                                                   + " return { fg: rgba(getComputedStyle(link).color), bg: effective(record), cls: link.className }; }";

    /**
     * Plan-372 K3c, the finding of the K3d review: the primary link on the {@code bg-body-tertiary} tint of the selected record measured under 4.5:1 on the stock
     * sheet in light mode (axe serious {@code color-contrast}). The link of the selected record takes {@code text-body-emphasis}; its computed colour against the
     * record's effective background must reach {@link TableChecks#MIN_LINK_CONTRAST} on every sheet and colour mode at 400.
     */
    @Test
    public void testTheLinkOfTheSelectedRecordContrastsAtLeast4Point5WithItsTintOnEveryPresetAndMode()
    {
        this.checkEverywhere(PHONE_WIDTH, () ->
        {
            this.waitForForm("records");
            int selected = SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1;
            double ratio = this.linkContrast(selected);
            System.out.println("K3c selected record link contrast " + this.expectedThemeSheet() + ": " + String.format("%.2f", ratio));
            List<String> violations = new ArrayList<>(TableChecks.linkContrastViolations(ratio));
            @SuppressWarnings("unchecked")
            Map<String, Object> measured = (Map<String, Object>) this.page.evaluate(LINK_CONTRAST_JS, selected);
            if (!String.valueOf(measured.get("cls"))
                       .contains("text-body-emphasis"))
            {
                violations.add("the link of the selected record does not carry text-body-emphasis: " + measured.get("cls"));
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> other = (Map<String, Object>) this.page.evaluate(LINK_CONTRAST_JS, 0);
            if (String.valueOf(other.get("cls"))
                      .contains("text-body-emphasis"))
            {
                violations.add("the link of a record that is not selected carries text-body-emphasis");
            }
            return violations;
        });
    }

    /**
     * Negative control: a record link painted in the colour of its own background has contrast 1.0 and is reported.
     */
    @Test
    public void testTheRecordLinkContrastGuardReportsALinkPaintedInTheColourOfItsBackground()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        this.waitForForm("records");
        int selected = SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1;
        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) this.page.evaluate(LINK_CONTRAST_JS, selected);
        @SuppressWarnings("unchecked")
        List<Number> bg = (List<Number>) measured.get("bg");
        this.page.locator(RECORDS)
                 .nth(selected)
                 .locator("button.react4j-inline-link")
                 .evaluate("(link, color) => link.style.setProperty('color', color, 'important')", "rgb(" + bg.get(0) + "," + bg.get(1) + "," + bg.get(2) + ")");

        double ratio = this.linkContrast(selected);

        assertTrue(ratio < 1.05, "a link in its background colour has contrast " + ratio);
        assertFalse(TableChecks.linkContrastViolations(ratio)
                               .isEmpty());
    }

    private double linkContrast(int record)
    {
        // the link AT REST (see TableChecks#linkContrast)
        this.page.mouse()
                 .move(0, 0);
        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) this.page.evaluate(LINK_CONTRAST_JS, record);
        @SuppressWarnings("unchecked")
        List<Number> bg = (List<Number>) measured.get("bg");
        @SuppressWarnings("unchecked")
        List<Number> fg = (List<Number>) measured.get("fg");
        return TableChecks.contrast(fg, (bg.get(0)
                                           .intValue() << 16)
                                        | (bg.get(1)
                                             .intValue() << 8)
                                        | bg.get(2)
                                            .intValue());
    }
    // ---- probes

    private List<String> fieldViolations()
    {
        List<String> violations = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) this.page.evaluate(RECORDS_JS, PHONE_WIDTH);
        if (records.size() != SectionWalkingSkeletonUI.TABLE_PUMP_COUNT)
        {
            violations.add("expected " + SectionWalkingSkeletonUI.TABLE_PUMP_COUNT + " records, found " + records.size());
        }
        if (this.page.locator(PUMPS_TABLE)
                     .count() != 0)
        {
            violations.add("a table is drawn beside the records");
        }
        int index = 0;
        for (Map<String, Object> record : records)
        {
            index++;
            if (!TITLES.equals(record.get("titles")))
            {
                violations.add("record " + index + ": titles " + record.get("titles") + " differ from " + TITLES);
            }
            @SuppressWarnings("unchecked")
            List<String> values = (List<String>) record.get("values");
            if (values.size() != TITLES.size() || values.stream()
                                                        .anyMatch(String::isBlank))
            {
                violations.add("record " + index + ": fields " + values + " are not all present");
            }
            for (String key : new String[] {"titleBoxes", "valueBoxes"})
            {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> boxes = (List<Map<String, Object>>) record.get(key);
                for (Map<String, Object> box : boxes)
                {
                    double view = ((Number) record.get("view")).doubleValue();
                    if (!Boolean.TRUE.equals(box.get("shown")))
                    {
                        violations.add("record " + index + ": a field is not visible (" + key + ")");
                    }
                    else if (((Number) box.get("l")).doubleValue() < -0.5 || ((Number) box.get("r")).doubleValue() > view + 0.5)
                    {
                        violations.add("record " + index + ": a field lies outside the viewport (" + key + " " + box + ")");
                    }
                }
            }
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> overflow = (Map<String, Object>) this.page.evaluate(OVERFLOW_JS, SectionLevelsChecks.LEVEL_1);
        for (Map.Entry<String, Object> entry : overflow.entrySet())
        {
            if (entry.getValue() == null)
            {
                violations.add(entry.getKey() + " is not on the page");
                continue;
            }
            @SuppressWarnings("unchecked")
            List<Number> sizes = (List<Number>) entry.getValue();
            if (sizes.get(0)
                     .doubleValue() > sizes.get(1)
                                           .doubleValue())
            {
                violations.add(entry.getKey() + " scrolls sideways: scrollWidth " + sizes.get(0) + " > clientWidth " + sizes.get(1));
            }
        }
        return violations;
    }

    private List<String> selectionViolations()
    {
        List<String> violations = new ArrayList<>();
        int selected = SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1;
        int current = 0;
        Map<String, Object> measuredSelected = this.measure(selected);
        @SuppressWarnings("unchecked")
        List<Number> selectedBg = (List<Number>) measuredSelected.get("bg");
        for (int record = 0; record < SectionWalkingSkeletonUI.TABLE_PUMP_COUNT; record++)
        {
            Map<String, Object> measured = this.measure(record);
            if ("true".equals(measured.get("current")))
            {
                current++;
            }
            int weight = ((Number) measured.get("weight")).intValue();
            if (record == selected)
            {
                if (weight < TableChecks.MIN_SELECTED_WEIGHT)
                {
                    violations.add("the selected record has weight " + weight + ", below " + TableChecks.MIN_SELECTED_WEIGHT);
                }
            }
            else
            {
                if (weight > TableChecks.MAX_PLAIN_WEIGHT)
                {
                    violations.add("record " + (record + 1) + " has weight " + weight + ", above " + TableChecks.MAX_PLAIN_WEIGHT);
                }
                @SuppressWarnings("unchecked")
                List<Number> bg = (List<Number>) measured.get("bg");
                int difference = 0;
                for (int channel = 0; channel < 3; channel++)
                {
                    difference += Math.abs(bg.get(channel)
                                             .intValue()
                                           - selectedBg.get(channel)
                                                       .intValue());
                }
                if (difference < TableChecks.MIN_PIXEL_DIFFERENCE)
                {
                    violations.add("the selected record has no tint: its background " + selectedBg + " differs from record " + (record + 1) + " " + bg + " by only " + difference);
                }
            }
        }
        if (current != 1)
        {
            violations.add(current + " records carry aria-current, expected exactly one");
        }
        return violations;
    }

    private Map<String, Object> measure(int record)
    {
        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) this.page.evaluate(WEIGHT_JS, record);
        return measured;
    }

    private String formOfPumps()
    {
        boolean table = this.page.locator(PUMPS_TABLE)
                                 .count() > 0;
        boolean records = this.page.locator(RECORDS)
                                   .count() > 0;
        return table && records ? "both" : table ? "table" : records ? "records" : "none";
    }

    private void waitForForm(String form)
    {
        this.page.waitForFunction("form => { const table = !!document.querySelector('main table.table-sm'); const records = !!document.querySelector('main [role=list] > [role=listitem]');"
                                  + " return form === 'table' ? table && !records : records && !table; }",
                                  form);
        assertEquals(form, this.formOfPumps());
    }

    /** The toggle of the pump's record must sit in its top right corner: within 24px of the right edge and of the top of the record. */
    private String toggleOutsideTopRight(int pump)
    {
        BoundingBox toggle = this.rowToggle(pump)
                                 .boundingBox();
        BoundingBox record = this.page.locator(RECORDS)
                                      .nth(pump - 1)
                                      .boundingBox();
        boolean right = record.x + record.width - (toggle.x + toggle.width) <= 24 && toggle.x + toggle.width <= record.x + record.width + 1;
        boolean top = toggle.y - record.y <= 24 && toggle.y >= record.y - 1;
        return right && top ? null
                : "the toggle (" + toggle.x + "," + toggle.y + " " + toggle.width + "x" + toggle.height + ") is not at the top right of its record (" + record.x + ","
                  + record.y + " " + record.width + "x" + record.height + ")";
    }

    private String menuDetachedFromToggle(int pump)
    {
        BoundingBox toggle = this.rowToggle(pump)
                                 .boundingBox();
        BoundingBox menu = this.page.locator("main .dropdown-menu.show")
                                    .boundingBox();
        boolean sideways = menu.x + menu.width >= toggle.x - 1 && menu.x <= toggle.x + toggle.width + 1;
        boolean vertical = Math.abs(menu.y - (toggle.y + toggle.height)) <= 16 || Math.abs(menu.y + menu.height - toggle.y) <= 16;
        return sideways && vertical ? null
                : "the open menu (" + menu.x + "," + menu.y + " " + menu.width + "x" + menu.height + ") is not beside its toggle (" + toggle.x + "," + toggle.y + " "
                  + toggle.width + "x" + toggle.height + ")";
    }

    // ---- plumbing

    private void waitUntilSelected(int pump)
    {
        this.page.waitForFunction("n => document.querySelectorAll('main [role=list] > [role=listitem]')[n - 1].getAttribute('aria-current') === 'true'", pump);
        this.page.waitForFunction(SETTLED_JS);
    }

    private void restoreInitialPump()
    {
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        if (!"true".equals(this.page.locator(RECORDS)
                                    .nth(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                                    .getAttribute("aria-current")))
        {
            this.page.locator(RECORDS)
                     .nth(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                     .locator("dd button")
                     .first()
                     .click();
            this.waitUntilSelected(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP);
        }
    }

    private Locator rowToggle(int pump)
    {
        return this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(SectionWalkingSkeletonUI.TABLE_ACTIONS_LABEL + pump)
                                                                               .setExact(true));
    }

    private Locator openRowMenu(int pump)
    {
        this.rowToggle(pump)
            .click();
        Locator menu = this.page.locator("main .dropdown-menu.show");
        menu.waitFor(new Locator.WaitForOptions().setTimeout(10000));
        this.page.evaluate("async () => { const m = document.querySelector('main .dropdown-menu.show'); const at = () => { const b = m.getBoundingClientRect(); return b.left + ',' + b.top; };"
                           + " let previous = at(); for (let i = 0; i < 30; i++) { await new Promise(f => requestAnimationFrame(f)); await new Promise(f => requestAnimationFrame(f));"
                           + " const current = at(); if (current === previous) { return true; } previous = current; } return false; }");
        return menu;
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

    private interface Probe
    {
        List<String> violations();
    }

    private void checkEverywhere(int width, Probe probe)
    {
        List<String> violations = new ArrayList<>();
        for (String mode : this.colorModes())
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            this.applyColorMode(mode);
            violations.addAll(probe.violations()
                                   .stream()
                                   .map(violation -> "[" + this.expectedThemeSheet() + ", mode " + mode + ", width " + width + "] " + violation)
                                   .toList());
        }
        assertEquals(List.of(), violations);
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
}
