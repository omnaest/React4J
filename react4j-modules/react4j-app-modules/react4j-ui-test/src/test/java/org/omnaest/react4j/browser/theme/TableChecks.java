package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-372 K2 (cards bcd233e2, a64b59c7, 8fbafc2a), the sheet and behaviour guard of the table options ({@code withDensity}, {@code withHover},
 * {@code withStriped}), of the row action menu ({@code Row.withActions}) and of the table surface inside a Section, in a real browser, on MODERN, TABLER and
 * stock Bootstrap, light and dark (stock dark through the attribute {@code data-bs-theme}, see {@link #extraColorModes()}), at 1280 and at 400. The fixture is
 * {@value SectionWalkingSkeletonUI#TABLE_PROFILE} of {@link SectionWalkingSkeletonUI}: a Pumps section whose COMPACT, hoverable table of eight pumps has a row
 * menu per row, holding a level 2 panel with a striped table and a level 3 group with a table.
 * <ul>
 * <li>COMPACT cell padding is smaller than the regular padding of another table of the same page;</li>
 * <li>the hovered row and a striped row paint a different background than a plain row (pixel of the cell, so a box-shadow tint counts);</li>
 * <li>the open row menu of the last row is visible, inside the viewport and not clipped by the responsive wrapper (every edge midpoint, {@link OverlayProbes});</li>
 * <li>the menu opens with Enter and with Space on the toggle, its items are reached with the arrow keys and Escape returns the focus to the toggle;</li>
 * <li>the table cells inside a level 1, 2 and 3 section equal the surface of the section, and the row rules stay visible;</li>
 * <li>the eight-row COMPACT table fits a 1280x800 viewport;</li>
 * <li>the ids are unique per row and every id reference resolves, with a menu open;</li>
 * <li>axe-core finds no {@code aria-allowed-attr} violation and no critical one over the page with an open menu (the open item used to carry
 * {@code aria-selected} on {@code role=button}, defect 8fbafc2a); serious findings are printed with their source.</li>
 * </ul>
 * Every limb has a negative control in this class (testing P13): the same probe, run on a page made to violate the property, must report it.
 */
abstract class TableChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH        = 1280;
    static final int            PHONE_WIDTH          = 400;
    static final int            VIEWPORT_HEIGHT      = 900;
    static final int            FIT_HEIGHT           = 800;
    /** The least summed per-channel difference (0 to 765) between two painted pixels that counts as "visibly different". */
    static final int            MIN_PIXEL_DIFFERENCE = 6;

    private static final Path   SCREENSHOT_DIRECTORY = Paths.get("..", "..", "..", "docs", "tables");
    /** axe-core of the core-ui module (a dev dependency of its CRA toolchain), read from its node_modules. */
    private static final Path   AXE_SCRIPT           = Paths.get("..", "..", "react4j-core-ui", "src", "main", "react", "node_modules", "axe-core", "axe.min.js");

    private static final String NO_MOTION_STYLE      = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                       + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS           = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static final String LEVEL_1              = SectionLevelsChecks.LEVEL_1;
    private static final String LEVEL_2              = SectionLevelsChecks.LEVEL_2;
    private static final String LEVEL_3              = SectionLevelsChecks.LEVEL_3;

    private static final String PUMPS_TABLE          = "main table.table-sm";
    private static final String HISTORY_TABLE        = "main table.table-striped";

    private static final String COLOR_HELPERS_JS     = " const ctx = document.createElement('canvas').getContext('2d', { willReadFrequently: true });"
                                                       + " const rgba = c => { ctx.clearRect(0, 0, 1, 1); ctx.fillStyle = '#000'; ctx.fillStyle = c; ctx.fillRect(0, 0, 1, 1);"
                                                       + "   const d = ctx.getImageData(0, 0, 1, 1).data; return [d[0], d[1], d[2], d[3] / 255]; };"
                                                       + " const effective = el => { const layers = []; for (let e = el; e; e = e.parentElement) { const c = rgba(getComputedStyle(e).backgroundColor);"
                                                       + "   if (c[3] > 0) { layers.push(c); if (c[3] >= 0.999) { break; } } }"
                                                       + "   let base = [255, 255, 255]; layers.reverse().forEach(c => { base = base.map((v, i) => v * (1 - c[3]) + c[i] * c[3]); }); return base; };";

    private static final String PADDING_JS           = "() => { const pad = sel => { const cell = document.querySelector(sel + ' tbody td'); if (!cell) { return null; }"
                                                       + " const cs = getComputedStyle(cell); return { top: parseFloat(cs.paddingTop), left: parseFloat(cs.paddingLeft) }; };"
                                                       + " return { compact: pad('main table.table-sm'), regular: pad('main table.table-striped') }; }";

    private static final String SURFACE_JS           = "(sel) => {" + COLOR_HELPERS_JS
                                                       + " const section = document.querySelector(sel); if (!section) { return { found: false }; }"
                                                       + " const table = section.querySelector('table'); if (!table) { return { found: false }; }"
                                                       + " const surface = effective(section);"
                                                       + " const cells = Array.from(table.querySelectorAll('th, td')).map(c => { const cs = getComputedStyle(c);"
                                                       + "   const border = rgba(cs.borderBottomColor); const bg = effective(c);"
                                                       + "   const painted = [0, 1, 2].map(i => surface[i] * (1 - border[3]) + border[i] * border[3]);"
                                                       + "   return { tag: c.tagName.toLowerCase(), bg: bg.map(Math.round), rule: painted.map(Math.round), ruleWidth: parseFloat(cs.borderBottomWidth) }; });"
                                                       + " return { found: true, surface: surface.map(Math.round), cells: cells }; }";

    protected abstract String expectedThemeSheet();

    /**
     * The stem of the screenshot files ({@code tables-modern-light}), or null for a sheet that gets none.
     */
    protected abstract String screenshotStem();

    /**
     * Colour modes to check besides the one the page is served in, each applied as {@code data-bs-theme} on the root element (stock Bootstrap has no colour mode
     * of its own, but its 5.3 sheet has the dark variables).
     */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    // ---- freshness and denominators

    @Test
    public void testTheServedBundleHoldsTheTableOptionsAndTheRowActions()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("table-sm", "table-hover", "table-striped", "dropdown-menu", "outline-secondary"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    @Test
    public void testTheFixtureHoldsWhatTheChecksAreAbout()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);

        assertEquals(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT, this.page.locator(PUMPS_TABLE + " tbody tr")
                                                                         .count());
        assertEquals(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT, this.page.locator(PUMPS_TABLE + " tbody button.dropdown-toggle")
                                                                         .count(),
                     "one row menu toggle per pump");
        assertEquals(1, this.page.locator("main table.table-hover")
                                 .count());
        assertEquals(1, this.page.locator(HISTORY_TABLE)
                                 .count());
        assertTrue(this.page.locator("main .table-responsive")
                            .count() >= 3,
                   "every table sits in its responsive wrapper");
        assertEquals(1, this.page.locator(LEVEL_1)
                                 .count());
        assertEquals(1, this.page.locator(LEVEL_2)
                                 .count());
        assertEquals(1, this.page.locator(LEVEL_3)
                                 .count());
        assertEquals(1, this.page.locator("main h1")
                                 .count());
    }

    // ---- density

    @Test
    public void testCompactCellPaddingIsSmallerThanRegularCellPadding()
    {
        // At 400 the pumps table is stacked records (plan-372 K3d, TableStackedChecks), so its compact padding exists at desktop width only.
        this.checkEverywhere(DESKTOP_WIDTH, () -> paddingViolations(this.paddings()));
    }

    @Test
    public void testThePaddingProbeReportsACompactTableThatIsAsLooseAsARegularOne()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("table.table-sm > :not(caption) > * > * { padding: 3rem !important; }"));

        List<String> violations = paddingViolations(this.paddings());

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("not smaller")),
                   "a compact table with regular padding is reported: " + violations);
    }

    // ---- hover and stripe

    @Test
    public void testTheHoveredRowAndAStripedRowPaintADifferentBackgroundThanAPlainRow()
    {
        // Desktop only: below md the pumps table is stacked records without rows to hover (plan-372 K3d).
        this.checkEverywhere(DESKTOP_WIDTH, () -> this.hoverAndStripeViolations());
    }

    @Test
    public void testTheBackgroundProbeReportsATableWithoutHoverAndATableWithoutStripes()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { document.querySelector('main table.table-hover').classList.remove('table-hover');"
                           + " document.querySelector('main table.table-striped').classList.remove('table-striped'); }");

        List<String> violations = this.backgroundViolations(true, true);

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.startsWith("hover")),
                   "a table without table-hover is reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.startsWith("stripe")),
                   "a table without table-striped is reported: " + violations);
    }

    // ---- the row menu

    @Test
    public void testTheOpenRowMenuIsVisibleInsideTheViewportAndNotClippedByTheResponsiveWrapper()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            for (String mode : this.colorModes())
            {
                this.openAt(width, VIEWPORT_HEIGHT);
                this.applyColorMode(mode);

                Locator menu = this.openRowMenu(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT);

                assertEquals(null, this.menuDetachedFromToggle(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT), "the row menu opens at its own toggle (width " + width + ", mode " + mode + ")");
                OverlayProbes.assertMenuVisibleInsideViewportAndUnclipped(menu, SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(0), SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(2));
                assertEquals("fixed", computedStyle(menu, "position"), "the row menu is positioned fixed (width " + width + ", mode " + mode + ")");
            }
        }
    }

    @Test
    public void testThePumpsTableFitsItsResponsiveWrapperAtDesktopWidthAndIsNoLongerAScrollingTableAtPhoneWidth()
    {
        // Until plan-372 K3d the table scrolled sideways inside its wrapper at 400; the user's layout criterion withdrew that, so below md it is stacked records.
        this.openAt(PHONE_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(0, this.page.locator(PUMPS_TABLE)
                                 .count(),
                     "the pumps table is stacked records at 400");
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertTrue(!this.wrapperOverflows(), "the pumps table fits its wrapper at 1280");
    }

    @Test
    public void testTheClippingProbeReportsAMenuThatTheResponsiveWrapperClips()
    {
        // The stacked form at 400 has its own control in TableStackedChecks (there is no responsive wrapper around records).
        for (int width : new int[] {DESKTOP_WIDTH})
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main .table-responsive, main .table-responsive-sm { transform: translateZ(0) !important; max-height: 150px !important; overflow: auto !important; }"));
            Locator menu = this.openRowMenu(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT);

            assertThrows(AssertionError.class, () -> OverlayProbes.assertMenuVisibleInsideViewportAndUnclipped(menu, SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(0),
                                                                                                               SectionWalkingSkeletonUI.TABLE_MENU_ITEMS.get(2)),
                         "a menu clipped by the responsive wrapper must be reported at width " + width);
        }
    }

    // ---- keyboard

    @Test
    public void testTheRowMenuOpensWithEnterAndWithSpaceAndItsItemsAreReachedWithTheArrowKeys()
    {
        for (String key : new String[] {"Enter", "Space"})
        {
            this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
            Locator toggle = this.rowToggle(1);
            toggle.focus();
            assertEquals("false", toggle.getAttribute("aria-expanded"), "closed before the key " + key);

            this.page.keyboard()
                     .press(key);

            assertEquals("true", toggle.getAttribute("aria-expanded"), "the menu opens with " + key);
            Locator menu = this.page.locator("main .dropdown-menu.show");
            menu.waitFor(new Locator.WaitForOptions().setTimeout(10000));
            // from the toggle, ArrowDown moves into the menu, then on from item to item; the divider is skipped
            this.page.keyboard()
                     .press("ArrowDown");
            assertEquals("Edit", this.focusedText(), "first item after " + key);
            this.page.keyboard()
                     .press("ArrowDown");
            assertEquals("Restart", this.focusedText());
            this.page.keyboard()
                     .press("ArrowDown");
            assertEquals("Delete", this.focusedText(), "the divider is skipped");
            this.page.keyboard()
                     .press("ArrowUp");
            assertEquals("Restart", this.focusedText());

            this.page.keyboard()
                     .press("Escape");

            assertEquals("false", toggle.getAttribute("aria-expanded"), "Escape closes the menu");
            assertEquals(Boolean.TRUE, toggle.evaluate("e => e === document.activeElement"), "the focus returns to the toggle");
        }
    }

    @Test
    public void testTheKeyboardProbeSeesAMenuThatIsNotOpenAndAFocusThatIsNotInTheMenu()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        Locator toggle = this.rowToggle(1);

        // no key pressed: the same predicates the test above relies on report "closed" and "focus outside the menu"
        assertEquals("false", toggle.getAttribute("aria-expanded"));
        assertEquals(0, this.page.locator("main .dropdown-menu.show")
                                 .count());
        assertNotEquals("Edit", this.focusedText());
        // a key on something that is not a toggle opens nothing
        this.page.locator("main h1")
                 .evaluate("e => { e.tabIndex = -1; e.focus(); }");
        this.page.keyboard()
                 .press("Enter");
        assertEquals(0, this.page.locator("main .dropdown-menu.show")
                                 .count());
    }

    // ---- the surface

    @Test
    public void testTheCellsOfATableInsideALevel1And2And3SectionTakeTheSurfaceOfTheSectionAndKeepTheirRowRules()
    {
        this.checkEverywhere(DESKTOP_WIDTH, () -> this.surfaceViolations());
        this.checkEverywhere(PHONE_WIDTH, () -> this.surfaceViolations());
    }

    @Test
    public void testTheSurfaceProbeReportsCellsThatPaintAnotherSurfaceAndRulesThatAreNotThere()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-section table { --bs-table-bg: rgb(255, 0, 0) !important; }"
                                                                       + " .react4j-section td, .react4j-section th { border-bottom-color: transparent !important; }"));

        List<String> violations = this.surfaceViolations();

        for (String level : List.of("level 1", "level 2", "level 3"))
        {
            assertTrue(violations.stream()
                                 .anyMatch(violation -> violation.contains(level) && violation.contains(" paint ")),
                       level + " cells on another surface are reported: " + violations);
            assertTrue(violations.stream()
                                 .anyMatch(violation -> violation.contains(level) && violation.contains("rule")),
                       level + " missing rules are reported: " + violations);
        }
    }

    // ---- fit

    @Test
    public void testTheEightRowCompactTableFitsAViewportOf1280By800()
    {
        this.openAt(DESKTOP_WIDTH, FIT_HEIGHT);

        double bottom = this.pumpsBottom();

        assertTrue(bottom <= FIT_HEIGHT, "the pumps table must end inside a 1280x" + FIT_HEIGHT + " viewport, it ends at " + bottom);
        System.out.println("K2 fit " + this.expectedThemeSheet() + ": the eight-row COMPACT table ends at " + bottom + "px of " + FIT_HEIGHT);
    }

    @Test
    public void testTheFitProbeReportsATableThatIsTooTallForTheViewport()
    {
        this.openAt(DESKTOP_WIDTH, FIT_HEIGHT);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main table.table-sm td, main table.table-sm th { padding: 2rem .5rem !important; }"));

        assertTrue(this.pumpsBottom() > FIT_HEIGHT, "a table with 2rem cells does not fit and the probe says so");
    }

    // ---- ids

    @Test
    public void testEveryRowHasItsOwnToggleIdAndEveryIdReferenceResolvesWithAMenuOpen()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.openRowMenu(2);

        assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page));
        assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page));
        @SuppressWarnings("unchecked")
        List<String> ids = (List<String>) this.page.evaluate("() => Array.from(document.querySelectorAll('main table.table-sm tbody button.dropdown-toggle')).map(b => b.id)");
        assertEquals(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT, ids.stream()
                                                                   .filter(id -> !id.isBlank())
                                                                   .distinct()
                                                                   .count(),
                     "the eight toggles carry eight distinct ids: " + ids);
    }

    @Test
    public void testTheIdProbeReportsTwoTogglesThatShareAnId()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { const toggles = document.querySelectorAll('main table.table-sm tbody button.dropdown-toggle'); toggles[1].id = toggles[0].id; }");

        assertEquals(1, DomIdProbe.duplicateIdsInMain(this.page)
                                  .size(),
                     "the shared id is reported");
    }

    // ---- accessibility (axe-core)

    @Test
    public void testAxeFindsNoAriaAllowedAttrAndNoCriticalViolationOverThePageWithAnOpenRowMenu() throws IOException
    {
        for (String mode : this.colorModes())
        {
            this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
            this.applyColorMode(mode);
            this.openRowMenu(2);
            assertEquals(1, this.page.locator("main table tr[aria-current=true]")
                                     .count(),
                         "the page axe runs over holds a selected row (K2b: aria-allowed-attr must hold for aria-current too)");

            List<Map<String, Object>> violations = this.runAxe();

            List<String> critical = new ArrayList<>();
            for (Map<String, Object> violation : violations)
            {
                String line = violation.get("id") + " (" + violation.get("impact") + ") " + violation.get("nodes");
                if ("serious".equals(violation.get("impact")))
                {
                    System.out.println("K2 axe serious [" + this.expectedThemeSheet() + ", mode " + mode + "]: " + line);
                }
                if ("critical".equals(violation.get("impact")) || "aria-allowed-attr".equals(violation.get("id")))
                {
                    critical.add(line);
                }
            }
            assertEquals(List.of(), critical, "axe must report no aria-allowed-attr and nothing critical with an open row menu (mode " + mode + ")");
        }
    }

    @Test
    public void testAxeReportsAnAriaSelectedOnARoleButtonSoTheAxeCheckCanFail() throws IOException
    {
        this.page.setContent("<main><h1>x</h1><div class='dropdown-menu show'><a class='dropdown-item' role='button' href='#' aria-selected='false'>Edit</a></div></main>");

        List<Map<String, Object>> violations = this.runAxe();

        assertTrue(violations.stream()
                             .anyMatch(violation -> "aria-allowed-attr".equals(violation.get("id"))),
                   "the old item markup is reported: " + violations);
    }

    // ---- screenshots

    @Test
    public void testTheScreenshotsWithOneRowMenuOpenAreWrittenAtDesktopAndPhoneWidth() throws IOException
    {
        if (this.screenshotStem() == null)
        {
            return;
        }
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            this.openRowMenu(3);
            Path target = SCREENSHOT_DIRECTORY.resolve(this.screenshotStem() + "-" + width + ".png")
                                              .normalize();
            Files.createDirectories(target.getParent());
            Files.write(target, this.page.screenshot(new Page.ScreenshotOptions().setFullPage(true)
                                                                                 .setAnimations(ScreenshotAnimations.DISABLED)
                                                                                 .setCaret(ScreenshotCaret.HIDE)));
            assertTrue(Files.size(target) > 3_000, "screenshot is suspiciously small: " + target);
        }
    }

    // ---- K2b: the name link and the selected row

    /** Within this many pixels the link text sits on the baseline of the cells beside it and on the left edge of its column header (plan-372 section 32). */
    static final double         ALIGNMENT_TOLERANCE = 1.0;
    /** The selected row is set in at least this font weight (semibold), a plain row in at most {@link #MAX_PLAIN_WEIGHT}: the cue that is not colour (plan-372 section 32, R4 answer). */
    static final int            MIN_SELECTED_WEIGHT = 600;
    static final int            MAX_PLAIN_WEIGHT    = 400;
    private static final String LINK_ALIGNMENT_JS   = "(row) => {"
                                                      + " const tr = document.querySelectorAll('main table.table-sm tbody tr')[row];"
                                                      + " const link = tr.querySelector('td:first-child button'); const neighbour = tr.querySelector('td:nth-child(2) span');"
                                                      + " const header = document.querySelector('main table.table-sm thead th:first-child');"
                                                      + " const baselineOf = el => { const probe = document.createElement('span');"
                                                      + "   probe.style.cssText = 'display:inline-block;width:0;height:0;vertical-align:baseline'; el.insertBefore(probe, el.firstChild);"
                                                      + "   const y = probe.getBoundingClientRect().bottom; probe.remove(); return y; };"
                                                      + " const leftOf = el => { const r = document.createRange(); r.selectNodeContents(el); return r.getBoundingClientRect().left; };"
                                                      + " return { linkBaseline: baselineOf(link), neighbourBaseline: baselineOf(neighbour), linkLeft: leftOf(link), headerLeft: leftOf(header),"
                                                      + "   linkHeight: link.getBoundingClientRect().height, lineHeight: parseFloat(getComputedStyle(neighbour.closest('td')).lineHeight) * Math.max(1, new Set(Array.from((r => { r.selectNodeContents(link); return r; })(document.createRange()).getClientRects()).map(q => Math.round(q.top))).size), linkClass: link.className, linkPadding: getComputedStyle(link).paddingLeft + '/' + getComputedStyle(link).borderLeftWidth,"
                                                      + "   style: (el => { const c = getComputedStyle(el); return [c.display, c.fontSize, c.lineHeight, c.fontWeight, c.verticalAlign, c.height, c.minHeight, c.alignItems].join(' | '); })(link),"
                                                      + "   neighbourStyle: (el => { const c = getComputedStyle(el.closest('td')); return [c.display, c.fontSize, c.lineHeight, c.fontWeight, c.verticalAlign, c.height].join(' | '); })(neighbour) }; }";

    private static final String SELECTED_ROW_JS     = "(row) => {"
                                                      + " const rows = Array.from(document.querySelectorAll('main table.table-sm tbody tr')); const tr = rows[row];"
                                                      + " const weights = r => Array.from(r.querySelectorAll('td')).map(c => parseInt(getComputedStyle(c).fontWeight, 10));"
                                                      + " const others = rows.filter((r, i) => i !== row);"
                                                      + " return { active: tr.classList.contains('table-active'), current: tr.getAttribute('aria-current'), ariaSelected: tr.getAttribute('aria-selected'),"
                                                      + "   selectedWeight: Math.min(...weights(tr)), plainWeight: Math.max(...others.flatMap(weights)),"
                                                      + "   currentRows: document.querySelectorAll('main tr[aria-current=\"true\"]').length, ariaSelectedAnywhere: document.querySelectorAll('main [aria-selected]').length }; }";
    private static final String RING_JS             = "(sel) => { const el = document.querySelector(sel); const cs = getComputedStyle(el);"
                                                      + " return { focused: document.activeElement === el, focusVisible: el.matches(':focus-visible'), shadow: cs.boxShadow,"
                                                      + "   outline: cs.outlineStyle + ' ' + cs.outlineWidth, hasShadow: cs.boxShadow !== 'none',"
                                                      + "   hasOutline: cs.outlineStyle !== 'none' && parseFloat(cs.outlineWidth) > 0 }; }";

    static List<String> alignmentViolations(Map<String, Object> measured)
    {
        List<String> violations = new ArrayList<>();
        double baselineGap = Math.abs(number(measured, "linkBaseline") - number(measured, "neighbourBaseline"));
        if (baselineGap > ALIGNMENT_TOLERANCE)
        {
            violations.add("baseline: the link text sits " + baselineGap + "px away from the baseline of the cell beside it (" + measured + ")");
        }
        double edgeGap = Math.abs(number(measured, "linkLeft") - number(measured, "headerLeft"));
        if (edgeGap > ALIGNMENT_TOLERANCE)
        {
            violations.add("left edge: the link text starts " + edgeGap + "px away from the text of its column header (" + measured + ")");
        }
        double heightExcess = number(measured, "linkHeight") - number(measured, "lineHeight");
        if (heightExcess > ALIGNMENT_TOLERANCE)
        {
            violations.add("height: the link box is " + heightExcess + "px taller than the line of the cells beside it, so it inflates its row (" + measured + ")");
        }
        return violations;
    }

    static List<String> selectedRowViolations(Map<String, Object> measured)
    {
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(measured.get("active")))
        {
            violations.add("the selected row lacks table-active");
        }
        if (!"true".equals(measured.get("current")))
        {
            violations.add("the selected row lacks aria-current=\"true\"");
        }
        if (measured.get("ariaSelected") != null || number(measured, "ariaSelectedAnywhere") > 0)
        {
            violations.add("aria-selected is written, which a plain table row does not allow");
        }
        if (number(measured, "currentRows") != 1)
        {
            violations.add("aria-current=\"true\" is on " + measured.get("currentRows") + " rows, not on exactly one");
        }
        if (number(measured, "selectedWeight") < MIN_SELECTED_WEIGHT || number(measured, "plainWeight") > MAX_PLAIN_WEIGHT)
        {
            violations.add("the selection is not set in a heavier weight: the selected row's cells compute " + measured.get("selectedWeight") + ", the other rows' up to " + measured.get("plainWeight")
                           + " (at least " + MIN_SELECTED_WEIGHT + " against at most " + MAX_PLAIN_WEIGHT + "): a row that differs by its background only is colour alone");
        }
        return violations;
    }

    /** The painted background of the selected row (a pixel of its first cell) differs from the one of a plain row. */
    private List<String> selectionBackgroundViolations()
    {
        int selected = this.pixelOf(this.page.locator(PUMPS_TABLE + " tbody tr")
                                             .nth(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                                             .locator("td")
                                             .nth(1));
        int plain = this.pixelOf(this.page.locator(PUMPS_TABLE + " tbody tr")
                                          .nth(0)
                                          .locator("td")
                                          .nth(1));
        System.out.println("K2b selection background " + this.expectedThemeSheet() + ": selected " + hex(selected) + ", plain " + hex(plain));
        return difference(selected, plain) < MIN_PIXEL_DIFFERENCE ? List.of("the selected row paints " + hex(selected) + " like a plain row " + hex(plain)) : List.of();
    }
    static List<String> ringViolations(Map<String, Object> measured)
    {
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(measured.get("focused")))
        {
            violations.add("the link does not hold the focus");
        }
        else if (!Boolean.TRUE.equals(measured.get("focusVisible")) || (!Boolean.TRUE.equals(measured.get("hasShadow")) && !Boolean.TRUE.equals(measured.get("hasOutline"))))
        {
            violations.add("the focused link shows no focus ring (" + measured + ")");
        }
        return violations;
    }

    private static double number(Map<String, Object> measured, String key)
    {
        return ((Number) measured.get(key)).doubleValue();
    }

    private Locator nameLink(int pump)
    {
        return this.page.locator(PUMPS_TABLE + " tbody tr")
                        .nth(pump - 1)
                        .locator("td")
                        .first()
                        .locator("button");
    }

    private void waitUntilSelected(int pump)
    {
        this.page.waitForFunction("n => document.querySelectorAll('main table.table-sm tbody tr')[n - 1].getAttribute('aria-current') === 'true'", pump);
        this.page.waitForFunction(SETTLED_JS);
    }

    /** Puts the server state back to the pump the other checks of this class expect. */
    private void selectInitialPump()
    {
        if (!"true".equals(this.page.locator(PUMPS_TABLE + " tbody tr")
                                    .nth(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                                    .getAttribute("aria-current")))
        {
            this.nameLink(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP)
                .click();
            this.waitUntilSelected(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> measure(String script, Object argument)
    {
        return (Map<String, Object>) this.page.evaluate(script, argument);
    }

    @Test
    public void testTheServedBundleHoldsTheNameLinkAndTheSelectedRow()
    {
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(this.fetchServedIndexHtml());
        assertTrue(bundle.find());
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("p-0 border-0 align-baseline text-start", "table-active fw-semibold"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle lacks '" + token + "', a stale bundle was served");
        }
    }

    @Test
    public void testThePumpNamesAreLinksAndPump3IsTheSelectedRowAtFirst()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);

        assertEquals(SectionWalkingSkeletonUI.TABLE_PUMP_COUNT, this.page.locator(PUMPS_TABLE + " tbody td:first-child > button.btn.btn-link")
                                                                         .count());
        assertEquals(1, this.page.locator("main table tr[aria-current=true]")
                                 .count());
        assertEquals("true", this.page.locator(PUMPS_TABLE + " tbody tr")
                                      .nth(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                                      .getAttribute("aria-current"));
        assertEquals(0, this.page.locator("main table [aria-selected]")
                                 .count());
        assertEquals(1, this.page.getByText(SectionWalkingSkeletonUI.tablePanelTitle(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP), new Page.GetByTextOptions().setExact(true))
                                 .count());
    }

    @Test
    public void testTheLinkTextSitsOnTheBaselineOfItsRowAndOnTheLeftEdgeOfItsColumnHeaderAtDesktopWidth()
    {
        // At 400 the names sit in stacked records, with no column header; their alignment is TableStackedChecks' (plan-372 K3d).
        for (int width : new int[] {DESKTOP_WIDTH})
        {
            this.checkEverywhere(width, () ->
            {
                List<String> violations = new ArrayList<>();
                for (int row : new int[] {0, 2, 7})
                {
                    Map<String, Object> measured = this.measure(LINK_ALIGNMENT_JS, row);
                    System.out.println("K2b alignment " + this.expectedThemeSheet() + " row " + row + ": " + measured);
                    violations.addAll(alignmentViolations(measured));
                }
                return violations;
            });
        }
    }

    @Test
    public void testTheAlignmentProbeReportsALinkWithPaddingAndALinkOnAnotherBaseline()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { document.querySelectorAll('main table.table-sm tbody td:first-child button').forEach(b => { b.style.setProperty('padding-left', '8px', 'important'); }); }");
        assertTrue(alignmentViolations(this.measure(LINK_ALIGNMENT_JS, 1)).stream()
                                                                          .anyMatch(violation -> violation.startsWith("left edge")),
                   "padding on the link moves its text off the header edge");

        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { document.querySelectorAll('main table.table-sm tbody td:first-child button').forEach(b => { b.style.setProperty('font-size', '2.5rem', 'important'); b.style.setProperty('line-height', '2', 'important'); }); }");
        assertTrue(alignmentViolations(this.measure(LINK_ALIGNMENT_JS, 1)).stream()
                                                                          .anyMatch(violation -> violation.startsWith("baseline")),
                   "a link set in another size sits on another baseline");
    }

    @Test
    public void testTheSelectedRowIsTintedAndSetInASemiboldWeightWhileEveryOtherRowIsRegularAtDesktopWidth()
    {
        // The selected RECORD at 400 is checked in TableStackedChecks (plan-372 K3d).
        for (int width : new int[] {DESKTOP_WIDTH})
        {
            this.checkEverywhere(width, () ->
            {
                Map<String, Object> measured = this.measure(SELECTED_ROW_JS, SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1);
                System.out.println("K2b selected " + this.expectedThemeSheet() + " width " + width + ": " + measured);
                List<String> violations = new ArrayList<>(selectedRowViolations(measured));
                violations.addAll(this.selectionBackgroundViolations());
                return violations;
            });
        }
    }

    @Test
    public void testTheAlignmentProbeReportsALinkWithoutTheHookClassOnTablerAndALinkWithAMinimumHeightOnEverySheet()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(List.of(), alignmentViolations(this.measure(LINK_ALIGNMENT_JS, 1)), "the real page is clean, so the controls below change something");

        this.page.evaluate("() => document.querySelectorAll('main table.table-sm tbody td:first-child button').forEach(b => b.classList.remove('react4j-inline-link'))");
        List<String> withoutHook = alignmentViolations(this.measure(LINK_ALIGNMENT_JS, 1));
        if (this.expectedThemeSheet()
                .contains("tabler"))
        {
            assertTrue(withoutHook.stream()
                                  .anyMatch(violation -> violation.startsWith("baseline")),
                       "without the hook class Tabler's btn minimum height moves the link off the baseline: " + withoutHook);
        }
        assertTrue(this.page.evaluate("() => document.querySelectorAll('main table.table-sm tbody td:first-child button.react4j-inline-link').length")
                            .equals(0),
                   "the control really removed the hook class");

        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => document.querySelectorAll('main table.table-sm tbody td:first-child button').forEach(b => b.style.setProperty('min-height', '40px', 'important'))");
        List<String> tall = alignmentViolations(this.measure(LINK_ALIGNMENT_JS, 1));
        assertTrue(tall.stream()
                       .anyMatch(violation -> violation.startsWith("height")),
                   "a link with a 40px minimum height inflates its row and is reported: " + tall);
    }
    @Test
    public void testTheSelectionProbeReportsARowThatDiffersByItsBackgroundOnlyAndATintThatIsGoneAndASecondCurrentRowAndAnAriaSelected()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        int row = SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1;
        assertEquals(List.of(), selectedRowViolations(this.measure(SELECTED_ROW_JS, row)), "the real page is clean, so the controls below change something");
        assertEquals(List.of(), this.selectionBackgroundViolations());

        this.page.evaluate("(row) => document.querySelectorAll('main table.table-sm tbody tr')[row].classList.remove('fw-semibold')", row);
        assertTrue(selectedRowViolations(this.measure(SELECTED_ROW_JS, row)).stream()
                                                                            .anyMatch(violation -> violation.contains("not set in a heavier weight")),
                   "a row that differs by its background only is reported");

        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("(row) => document.querySelectorAll('main table.table-sm tbody tr')[row].classList.remove('table-active')", row);
        assertTrue(this.selectionBackgroundViolations()
                       .size() == 1,
                   "a selected row painted like a plain row is reported");

        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.page.evaluate("() => { document.querySelectorAll('main table.table-sm tbody tr')[0].setAttribute('aria-current', 'true'); document.querySelectorAll('main table.table-sm tbody tr')[1].setAttribute('aria-selected', 'true'); }");
        List<String> violations = selectedRowViolations(this.measure(SELECTED_ROW_JS, row));
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("not on exactly one")),
                   "two current rows are reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("aria-selected")),
                   "an aria-selected row is reported: " + violations);
    }
    @Test
    public void testAClickOnAPumpNameSelectsThatRowAloneAndTheHistoryPanelFollows()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        try
        {
            this.nameLink(6)
                .click();
            this.waitUntilSelected(6);

            assertEquals(List.of("6"),
                         this.page.evaluate("() => Array.from(document.querySelectorAll('main table.table-sm tbody tr')).map((tr, i) => tr.getAttribute('aria-current') === 'true' ? String(i + 1) : null).filter(Boolean)"));
            assertEquals(1, this.page.locator("main table tr[aria-current=true]")
                                     .count());
            assertEquals(1, this.page.getByText(SectionWalkingSkeletonUI.tablePanelTitle(6), new Page.GetByTextOptions().setExact(true))
                                     .count());
            assertEquals(0, this.page.getByText(SectionWalkingSkeletonUI.tablePanelTitle(3), new Page.GetByTextOptions().setExact(true))
                                     .count());
            assertEquals(List.of(), selectedRowViolations(this.measure(SELECTED_ROW_JS, 5)));
            assertEquals(List.of(), this.page.evaluate("() => Array.from(document.querySelectorAll('main [id]')).map(e => e.id).filter((id, i, all) => all.indexOf(id) !== i)"),
                         "no id occurs twice after the row was re-rendered");
        }
        finally
        {
            this.selectInitialPump();
        }
    }

    @Test
    public void testTheNameLinkActivatesWithEnterAndWithSpaceAndKeepsAVisibleFocusRing()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        try
        {
            assertTrue(ringViolations(this.measure(RING_JS, PUMPS_TABLE + " tbody tr:nth-child(5) td:first-child button")).size() > 0,
                       "control: a link that holds no focus is reported by the ring probe");

            this.focusByKeyboard(5);
            assertEquals(List.of(), ringViolations(this.measure(RING_JS, PUMPS_TABLE + " tbody tr:nth-child(5) td:first-child button")), "the focused link shows a ring");
            this.page.keyboard()
                     .press("Enter");
            this.waitUntilSelected(5);
            assertEquals(List.of(), ringViolations(this.measure(RING_JS, PUMPS_TABLE + " tbody tr:nth-child(5) td:first-child button")), "after Enter the link still holds the focus and shows a ring");

            this.focusByKeyboard(7);
            this.page.keyboard()
                     .press("Space");
            this.waitUntilSelected(7);
            assertEquals(1, this.page.locator("main table tr[aria-current=true]")
                                     .count());
            assertEquals(List.of(), ringViolations(this.measure(RING_JS, PUMPS_TABLE + " tbody tr:nth-child(7) td:first-child button")), "after Space the link still holds the focus and shows a ring");
        }
        finally
        {
            this.selectInitialPump();
        }
    }

    /** Moves the focus onto the name link of the pump through the keyboard, so that :focus-visible applies. */
    private void focusByKeyboard(int pump)
    {
        this.nameLink(pump)
            .focus();
        this.page.keyboard()
                 .press("Shift+Tab");
        this.page.keyboard()
                 .press("Tab");
    }

    // ---- probes

    static List<String> paddingViolations(Map<String, Object> paddings)
    {
        List<String> violations = new ArrayList<>();
        @SuppressWarnings("unchecked")
        Map<String, Object> compact = (Map<String, Object>) paddings.get("compact");
        @SuppressWarnings("unchecked")
        Map<String, Object> regular = (Map<String, Object>) paddings.get("regular");
        if (compact == null || regular == null)
        {
            return List.of("the page holds no compact or no regular table: " + paddings);
        }
        for (String side : List.of("top", "left"))
        {
            double c = ((Number) compact.get(side)).doubleValue();
            double r = ((Number) regular.get(side)).doubleValue();
            if (!(c < r))
            {
                violations.add("the compact " + side + " padding " + c + "px is not smaller than the regular " + r + "px");
            }
        }
        return violations;
    }

    private Map<String, Object> paddings()
    {
        @SuppressWarnings("unchecked")
        Map<String, Object> paddings = (Map<String, Object>) this.page.evaluate(PADDING_JS);
        return paddings;
    }

    private List<String> hoverAndStripeViolations()
    {
        return this.backgroundViolations(true, true);
    }

    /**
     * Hover: the first body cell of the second pumps row while the pointer is over it against the first body cell of the first row (plain, pointer elsewhere).
     * Stripe: the first body cell of the first and of the second row of the history table (odd and even). Pixels of the cell's top left corner, which holds no
     * text and no border, so that a tint drawn as a box-shadow counts as it does on screen.
     */
    private List<String> backgroundViolations(boolean checkHover, boolean checkStripe)
    {
        List<String> violations = new ArrayList<>();
        if (checkHover)
        {
            this.page.mouse()
                     .move(0, 0);
            int plain = this.pixelOf(this.page.locator(PUMPS_TABLE + " tbody tr")
                                              .nth(0)
                                              .locator("td")
                                              .first());
            Locator hoveredRow = this.page.locator(PUMPS_TABLE + " tbody tr")
                                          .nth(1);
            hoveredRow.hover();
            int hovered = this.pixelOf(hoveredRow.locator("td")
                                                 .first());
            this.page.mouse()
                     .move(0, 0);
            if (difference(plain, hovered) < MIN_PIXEL_DIFFERENCE)
            {
                violations.add("hover: the hovered row paints " + hex(hovered) + " like the plain row " + hex(plain));
            }
            System.out.println("K2 hover " + this.expectedThemeSheet() + ": plain " + hex(plain) + ", hovered " + hex(hovered));
        }
        if (checkStripe)
        {
            this.page.mouse()
                     .move(0, 0);
            int odd = this.pixelOf(this.page.locator("main table.table tbody tr")
                                            .filter(new Locator.FilterOptions().setHasText("Filter changed"))
                                            .locator("td")
                                            .first());
            int even = this.pixelOf(this.page.locator("main table.table tbody tr")
                                             .filter(new Locator.FilterOptions().setHasText("Pressure checked"))
                                             .locator("td")
                                             .first());
            if (difference(odd, even) < MIN_PIXEL_DIFFERENCE)
            {
                violations.add("stripe: the striped row paints " + hex(odd) + " like the plain row " + hex(even));
            }
            System.out.println("K2 stripe " + this.expectedThemeSheet() + ": first row " + hex(odd) + ", second row " + hex(even));
        }
        return violations;
    }

    private List<String> surfaceViolations()
    {
        List<String> violations = new ArrayList<>();
        String[][] levels = {{"level 1", LEVEL_1}, {"level 2", LEVEL_2}, {"level 3", LEVEL_3}};
        for (String[] level : levels)
        {
            if (LEVEL_1.equals(level[1]) && this.page.locator(PUMPS_TABLE)
                                                     .count() == 0)
            {
                continue; // below md the level 1 table is stacked records (plan-372 K3d): no cells of its own to measure (the tables nested below are levels 2 and 3)
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> measured = (Map<String, Object>) this.page.evaluate(SURFACE_JS, level[1]);
            if (!Boolean.TRUE.equals(measured.get("found")))
            {
                violations.add(level[0] + ": no section with a table found for " + level[1]);
                continue;
            }
            @SuppressWarnings("unchecked")
            List<Number> surface = (List<Number>) measured.get("surface");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> cells = (List<Map<String, Object>>) measured.get("cells");
            int wrongSurface = 0;
            int missingRule = 0;
            int headerCells = 0;
            String headerBand = null;
            String firstWrong = null;
            for (Map<String, Object> cell : cells)
            {
                @SuppressWarnings("unchecked")
                List<Number> bg = (List<Number>) cell.get("bg");
                @SuppressWarnings("unchecked")
                List<Number> rule = (List<Number>) cell.get("rule");
                // the header band: Tabler draws a deliberate header strip (thead th, its own tertiary surface); the header must stay visible, so it is reported, not required to equal the surface
                if ("th".equals(cell.get("tag")))
                {
                    headerCells++;
                    if (channelDifference(bg, surface) > 1)
                    {
                        headerBand = bg.toString();
                    }
                }
                else if (channelDifference(bg, surface) > 1)
                {
                    wrongSurface++;
                    firstWrong = firstWrong == null ? cell.get("tag") + " " + bg : firstWrong;
                }
                if (((Number) cell.get("ruleWidth")).doubleValue() < 1 || channelDifference(rule, surface) < MIN_PIXEL_DIFFERENCE)
                {
                    missingRule++;
                }
            }
            if (wrongSurface > 0)
            {
                violations.add(level[0] + ": " + wrongSurface + " of " + cells.size() + " cells paint another surface than the section's " + surface + " (first: " + firstWrong + ")");
            }
            if (missingRule > 0)
            {
                violations.add(level[0] + ": " + missingRule + " of " + cells.size() + " cells have no visible row rule against the surface " + surface);
            }
            System.out.println("K2 surface " + this.expectedThemeSheet() + " " + level[0] + ": section " + surface + ", cells " + cells.size() + ", wrong " + wrongSurface + ", no rule " + missingRule
                               + ", header cells " + headerCells + ", header band " + headerBand);
        }
        return violations;
    }

    private static int channelDifference(List<Number> a, List<Number> b)
    {
        int sum = 0;
        for (int index = 0; index < 3; index++)
        {
            sum += Math.abs(a.get(index)
                             .intValue()
                            - b.get(index)
                               .intValue());
        }
        return sum;
    }

    private static int difference(int a, int b)
    {
        return Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF)) + Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF));
    }

    private static String hex(int rgb)
    {
        return String.format("#%06x", rgb & 0xFFFFFF);
    }

    private int pixelOf(Locator cell)
    {
        try
        {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(cell.screenshot()));
            return image.getRGB(2, 2);
        }
        catch (IOException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private double pumpsBottom()
    {
        return ((Number) this.page.evaluate("() => document.querySelector('main .table-responsive').getBoundingClientRect().bottom")).doubleValue();
    }

    private boolean wrapperOverflows()
    {
        return Boolean.TRUE.equals(this.page.evaluate("() => { const w = document.querySelector('main .table-responsive'); return w.scrollWidth > w.clientWidth + 1; }"));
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

    // ---- plumbing

    private Locator rowToggle(int pump)
    {
        return this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(SectionWalkingSkeletonUI.TABLE_ACTIONS_LABEL + pump)
                                                                               .setExact(true));
    }

    /**
     * Opens the menu of the given pump and returns it
     */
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

    /**
     * Where the open menu of the pump sits against its toggle: the menu must touch the toggle (a gap of at most 16px above or below, and the two overlap sideways)
     */
    private String menuDetachedFromToggle(int pump)
    {
        com.microsoft.playwright.options.BoundingBox toggle = this.rowToggle(pump)
                                                                  .boundingBox();
        com.microsoft.playwright.options.BoundingBox menu = this.page.locator("main .dropdown-menu.show")
                                                                     .boundingBox();
        double toggleLeft = toggle.x;
        double toggleRight = toggle.x + toggle.width;
        double toggleTop = toggle.y;
        double toggleBottom = toggle.y + toggle.height;
        double menuLeft = menu.x;
        double menuRight = menu.x + menu.width;
        double menuTop = menu.y;
        double menuBottom = menu.y + menu.height;
        boolean sideways = menuRight >= toggleLeft - 1 && menuLeft <= toggleRight + 1;
        boolean vertical = Math.abs(menuTop - toggleBottom) <= 16 || Math.abs(menuBottom - toggleTop) <= 16;
        String debug = (String) this.page.evaluate("() => { const m = document.querySelector('main .dropdown-menu.show'); let s = 'style=' + m.getAttribute('style') + ' class=' + m.className + ' placement=' + m.getAttribute('data-popper-placement') + ' | ';"
                                                   + " for (let e = m.parentElement; e; e = e.parentElement) { const c = getComputedStyle(e); if (c.transform !== 'none' || c.filter !== 'none' || c.contain !== 'none' || c.willChange !== 'auto' || c.perspective !== 'none' || c.overflowX !== 'visible')"
                                                   + " { s += e.tagName + '.' + e.className + ' tf=' + c.transform + ' ov=' + c.overflowX + ' cn=' + c.contain + ' ; '; } } return s + ' scrollY=' + window.scrollY + ' vv=' + window.innerWidth; }");
        System.out.println("K2 menu debug: " + debug);
        return sideways && vertical ? null
                : "the open menu (" + menuLeft + ".." + menuRight + " x " + menuTop + ".." + menuBottom + ") is not beside its toggle (" + toggleLeft + ".." + toggleRight + " x "
                  + toggleTop + ".." + toggleBottom + ")";
    }

    private String focusedText()
    {
        return (String) this.page.evaluate("() => (document.activeElement && document.activeElement.textContent || '').trim()");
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

    /** The served colour mode (null) and each extra one. */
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

    /** The least contrast (WCAG AA for normal text) of the name link of the selected row or record against what is painted behind it. */
    static final double         MIN_LINK_CONTRAST = 4.5;

    private static final String LINK_COLOR_JS     = "(link) => {" + COLOR_HELPERS_JS + " return rgba(getComputedStyle(link).color); }";

    /**
     * Plan-372 K3c, the finding of the K3d review: the primary link colour measured under 4.5:1 on the tint of the selected row on the stock sheet (axe serious
     * {@code color-contrast}). The link of the selected row takes {@code text-body-emphasis}; its computed colour is composited over the painted background of its own
     * cell (a real pixel, because {@code table-active} is a box-shadow tint) and must reach {@link #MIN_LINK_CONTRAST} on every sheet and colour mode.
     */
    @Test
    public void testTheNameLinkOfTheSelectedRowContrastsAtLeast4Point5WithItsTintOnEveryPresetAndMode()
    {
        this.checkEverywhere(DESKTOP_WIDTH, () ->
        {
            Locator link = this.nameLink(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP);
            double ratio = this.linkContrast(link, this.page.locator(PUMPS_TABLE + " tbody tr")
                                                            .nth(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                                                            .locator("td")
                                                            .first());
            System.out.println("K3c selected row link contrast " + this.expectedThemeSheet() + ": " + String.format("%.2f", ratio));
            List<String> violations = new ArrayList<>(linkContrastViolations(ratio));
            if (!link.getAttribute("class")
                     .contains("text-body-emphasis"))
            {
                violations.add("the link of the selected row does not carry text-body-emphasis: " + link.getAttribute("class"));
            }
            Locator other = this.nameLink(1);
            if (other.getAttribute("class")
                     .contains("text-body-emphasis"))
            {
                violations.add("the link of a row that is not selected carries text-body-emphasis");
            }
            return violations;
        });
    }

    /**
     * Negative control of the contrast guard: a link painted in the colour of its own background has the contrast 1.0 and must be reported, so the guard is shown
     * to measure the link's real computed colour and the real painted background.
     */
    @Test
    public void testTheLinkContrastGuardReportsALinkPaintedInTheColourOfItsBackground()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        Locator cell = this.page.locator(PUMPS_TABLE + " tbody tr")
                                .nth(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP - 1)
                                .locator("td")
                                .first();
        int background = this.pixelOf(cell);
        this.nameLink(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP)
            .evaluate("(link, color) => link.style.setProperty('color', color, 'important')", "rgb(" + ((background >> 16) & 0xff) + "," + ((background >> 8) & 0xff) + ","
                                                                                              + (background & 0xff) + ")");
        double ratio = this.linkContrast(this.nameLink(SectionWalkingSkeletonUI.TABLE_INITIAL_PUMP), cell);

        assertTrue(ratio < 1.05, "a link in its background colour has contrast " + ratio);
        assertFalse(linkContrastViolations(ratio).isEmpty(), "the guard must report a contrast of " + ratio);
        assertEquals(List.of(), linkContrastViolations(21.0), "black on white passes");
    }

    static List<String> linkContrastViolations(double ratio)
    {
        return ratio < MIN_LINK_CONTRAST ? List.of("the link contrasts " + String.format("%.2f", ratio) + ":1 with its background, under " + MIN_LINK_CONTRAST) : List.of();
    }

    /** The contrast of the computed text colour of {@code link} over the pixel painted at the start of {@code background}. */
    double linkContrast(Locator link, Locator background)
    {
        // the link AT REST: a hovered link takes another colour on some sheets, and the pointer of the click that selected the row is still over it
        this.page.mouse()
                 .move(0, 0);
        @SuppressWarnings("unchecked")
        List<Number> foreground = (List<Number>) link.evaluate(LINK_COLOR_JS);
        return contrast(foreground, this.pixelOf(background));
    }

    /** WCAG contrast of an rgba text colour (channels 0 to 255, alpha 0 to 1) composited over an opaque background pixel. */
    static double contrast(List<Number> rgba, int backgroundPixel)
    {
        int[] background = {(backgroundPixel >> 16) & 0xff, (backgroundPixel >> 8) & 0xff, backgroundPixel & 0xff};
        double alpha = rgba.get(3)
                           .doubleValue();
        double[] foreground = new double[3];
        for (int index = 0; index < 3; index++)
        {
            foreground[index] = rgba.get(index)
                                    .doubleValue()
                                * alpha + background[index] * (1 - alpha);
        }
        double lighter = Math.max(luminance(foreground), luminance(new double[] {background[0], background[1], background[2]}));
        double darker = Math.min(luminance(foreground), luminance(new double[] {background[0], background[1], background[2]}));
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static double luminance(double[] rgb)
    {
        double[] linear = new double[3];
        for (int index = 0; index < 3; index++)
        {
            double channel = rgb[index] / 255.0;
            linear[index] = channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2];
    }
}
