package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-372 K3a and K3b: breakpoint-aware grid cells and the description list in a real browser, on the fixture of {@code SectionWalkingSkeletonUI} (profile
 * {@code responsiveFixture}). The sheet guard of the defect class "a Bootstrap utility class React4J maps must produce its intended effect on every served
 * sheet", on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through the attribute {@code data-bs-theme}):
 * <ul>
 * <li>cells, each {@code withColumnSpan(MD, 6)} and {@code withColumnSpan(LG, 4)}: at 1280 each is a third of its row, at 800 (md) two are half of the row and the
 * third, which {@code withHiddenBelow(MD)} hides below md, is the whole row, at 400 the visible ones are stacked at the full row width;</li>
 * <li>the cell hidden below md is {@code display: none} at 400 and displayed at 800 and 1280;</li>
 * <li>the description list: term and description are side by side from sm (the term a third of the list at 1280) and stacked at 400, one {@code dt} and one
 * {@code dd} per item, one of them holding a badge;</li>
 * <li>the term's text contrasts at least {@value #MIN_TERM_CONTRAST}:1 with its surface;</li>
 * <li>axe-core finds nothing critical, and every serious finding is printed with its source.</li>
 * </ul>
 * Every limb has a negative control that shows the check can fail (testing P13).
 */
abstract class ResponsiveLayoutChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH        = 1280;
    static final int            MEDIUM_WIDTH         = 800;
    static final int            PHONE_WIDTH          = 400;
    static final int            VIEWPORT_HEIGHT      = 900;
    static final double         MIN_TERM_CONTRAST    = 4.5;
    static final double         TOLERANCE            = 1.0;

    private static final Path   SCREENSHOT_DIRECTORY = Paths.get("..", "..", "..", "docs", "descriptionlist");
    /** axe-core of the core-ui module (a dev dependency of its CRA toolchain), read from its node_modules. */
    private static final Path   AXE_SCRIPT           = Paths.get("..", "..", "react4j-core-ui", "src", "main", "react", "node_modules", "axe-core", "axe.min.js");

    private static final String NO_MOTION_STYLE      = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                       + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS           = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static final String MEASURE_CELLS_JS     = """
            () => {
              const row = [...document.querySelectorAll('main .row')].find(r => r.querySelector(':scope > .column'));
              if (!row) { return null; }
              const rr = row.getBoundingClientRect();
              return { rowWidth: rr.width, rowLeft: rr.left,
                cells: [...row.querySelectorAll(':scope > .column')].map(c => { const r = c.getBoundingClientRect();
                  return { width: r.width, left: r.left, top: r.top, bottom: r.bottom, display: getComputedStyle(c).display, text: c.textContent.trim() }; }) }; }
            """;

    private static final String MEASURE_LIST_JS      = """
            () => {
              const ctx = document.createElement('canvas').getContext('2d', { willReadFrequently: true });
              const rgba = c => { ctx.clearRect(0, 0, 1, 1); ctx.fillStyle = '#000'; ctx.fillStyle = c; ctx.fillRect(0, 0, 1, 1);
                const d = ctx.getImageData(0, 0, 1, 1).data; return [d[0], d[1], d[2], d[3] / 255]; };
              const effective = el => { const layers = []; for (let e = el; e; e = e.parentElement) { const c = rgba(getComputedStyle(e).backgroundColor);
                if (c[3] > 0) { layers.push(c); if (c[3] >= 0.999) { break; } } }
                let base = [255, 255, 255]; layers.reverse().forEach(c => { base = base.map((v, i) => v * (1 - c[3]) + c[i] * c[3]); }); return base; };
              const lum = c => { const f = v => { v = v / 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); };
                return 0.2126 * f(c[0]) + 0.7152 * f(c[1]) + 0.0722 * f(c[2]); };
              const over = (c, bg) => [0, 1, 2].map(i => bg[i] * (1 - c[3]) + c[i] * c[3]);
              const contrast = (a, b) => { const l1 = lum(a); const l2 = lum(b); return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05); };
              const ratioOf = el => { const bg = effective(el); return contrast(over(rgba(getComputedStyle(el).color), bg), bg); };
              const dl = document.querySelector('main dl.react4j-description-list');
              if (!dl) { return null; }
              const lr = dl.getBoundingClientRect();
              const terms = [...dl.querySelectorAll(':scope > dt')]; const descriptions = [...dl.querySelectorAll(':scope > dd')];
              const box = el => { const r = el.getBoundingClientRect(); return { left: r.left, right: r.right, top: r.top, bottom: r.bottom, width: r.width }; };
              return { listWidth: lr.width, terms: terms.map(t => ({ text: t.textContent.trim(), box: box(t), contrast: ratioOf(t) })),
                descriptions: descriptions.map(d => ({ text: d.textContent.trim(), box: box(d), badges: d.querySelectorAll('.badge').length })),
                childCount: dl.children.length }; }
            """;

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    /**
     * The stem of the screenshot files ({@code descr-modern-light}), or null for a sheet that gets none.
     */
    protected abstract String screenshotStem();

    /**
     * Colour modes to check besides the one the page is served in, each applied as {@code data-bs-theme} on the root element.
     */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    @Test
    public void testTheServedBundleHoldsTheNewMarkup()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        java.util.regex.Matcher bundle = java.util.regex.Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-description-list row gx-0 mb-0", "col-sm-4 pe-sm-3 text-break text-body-secondary fw-normal", "d-none", "col-"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    // ---- cells

    @SuppressWarnings("unchecked")
    private Map<String, Object> measureCells()
    {
        Object measured = this.page.evaluate(MEASURE_CELLS_JS);
        assertTrue(measured != null, "the fixture holds no grid row inside main");
        return (Map<String, Object>) measured;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> cellsOf(Map<String, Object> measured)
    {
        return (List<Map<String, Object>>) measured.get("cells");
    }

    private static double number(Map<String, Object> map, String key)
    {
        return ((Number) map.get(key)).doubleValue();
    }

    private List<String> cellWidthViolations(String name, int width)
    {
        Map<String, Object> measured = this.measureCells();
        double row = number(measured, "rowWidth");
        List<Map<String, Object>> cells = cellsOf(measured);
        List<String> violations = new ArrayList<>();
        if (cells.size() != 3)
        {
            violations.add(name + ": the grid has " + cells.size() + " cells, not 3");
            return violations;
        }
        double[] expectedShare;
        if (width >= DESKTOP_WIDTH)
        {
            expectedShare = new double[] {4.0 / 12, 4.0 / 12, 4.0 / 12};
        }
        else if (width >= MEDIUM_WIDTH)
        {
            expectedShare = new double[] {6.0 / 12, 6.0 / 12, 12.0 / 12};
        }
        else
        {
            expectedShare = new double[] {1, 1, 1};
        }
        for (int index = 0; index < 3; index++)
        {
            boolean hidden = "none".equals(cells.get(index)
                                                .get("display"));
            if (hidden && !(width < MEDIUM_WIDTH && index == 2))
            {
                violations.add(name + ": cell " + index + " is not displayed at " + width);
            }
            if (!hidden && Math.abs(number(cells.get(index), "width") - row * expectedShare[index]) > TOLERANCE)
            {
                violations.add(name + ": cell " + index + " is " + number(cells.get(index), "width") + "px wide at " + width + ", expected " + row * expectedShare[index]
                               + "px (" + expectedShare[index] * 12 + " of 12 columns of a " + row + "px row)");
            }
        }
        if (width < MEDIUM_WIDTH)
        {
            double firstBottom = number(cells.get(0), "bottom");
            if (!(number(cells.get(1), "top") >= firstBottom - TOLERANCE))
            {
                violations.add(name + ": the cells are not stacked at " + width + ": the second starts at " + number(cells.get(1), "top") + " above the end of the first "
                               + firstBottom);
            }
            if (Math.abs(number(cells.get(0), "left") - number(cells.get(1), "left")) > TOLERANCE)
            {
                violations.add(name + ": the stacked cells do not share their left edge at " + width);
            }
        }
        else
        {
            if (Math.abs(number(cells.get(0), "top") - number(cells.get(1), "top")) > TOLERANCE)
            {
                violations.add(name + ": the first two cells are not side by side at " + width);
            }
            if (width >= DESKTOP_WIDTH && Math.abs(number(cells.get(0), "top") - number(cells.get(2), "top")) > TOLERANCE)
            {
                violations.add(name + ": the three cells are not on one line at " + width);
            }
            if (width < DESKTOP_WIDTH && !(number(cells.get(2), "top") >= number(cells.get(0), "bottom") - TOLERANCE))
            {
                violations.add(name + ": the third cell does not wrap below the first two at " + width);
            }
        }
        System.out.println("K3a cells " + name + ": row " + row + "px, widths " + cells.stream()
                                                                                       .map(cell -> cell.get("width") + "/" + cell.get("display"))
                                                                                       .toList());
        return violations;
    }

    @Test
    public void testTheCellWidthsFollowTheirSpansAtDesktopMediumAndPhoneWidth()
    {
        assertEquals(List.of(), this.checkEverywhere(new int[] {DESKTOP_WIDTH, MEDIUM_WIDTH, PHONE_WIDTH}, this::cellWidthViolations));
    }

    private List<String> hiddenViolations(String name, int width)
    {
        List<Map<String, Object>> cells = cellsOf(this.measureCells());
        String display = String.valueOf(cells.get(2)
                                             .get("display"));
        boolean shouldBeHidden = width < MEDIUM_WIDTH;
        System.out.println("K3a hidden " + name + ": third cell display " + display);
        if (shouldBeHidden && !"none".equals(display))
        {
            return List.of(name + ": the cell hidden below md is displayed (" + display + ") at " + width);
        }
        if (!shouldBeHidden && "none".equals(display))
        {
            return List.of(name + ": the cell hidden below md is not displayed at " + width);
        }
        return List.of();
    }

    @Test
    public void testTheCellHiddenBelowMdIsNotDisplayedAtPhoneWidthAndDisplayedFromMd()
    {
        assertEquals(List.of(), this.checkEverywhere(new int[] {DESKTOP_WIDTH, MEDIUM_WIDTH, PHONE_WIDTH}, this::hiddenViolations));
    }

    // ---- description list

    @SuppressWarnings("unchecked")
    private Map<String, Object> measureList()
    {
        Object measured = this.page.evaluate(MEASURE_LIST_JS);
        assertTrue(measured != null, "the fixture holds no description list inside main");
        return (Map<String, Object>) measured;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> boxOf(Map<String, Object> entry)
    {
        return (Map<String, Object>) entry.get("box");
    }

    @SuppressWarnings("unchecked")
    private List<String> listLayoutViolations(String name, int width)
    {
        Map<String, Object> measured = this.measureList();
        List<Map<String, Object>> terms = (List<Map<String, Object>>) measured.get("terms");
        List<Map<String, Object>> descriptions = (List<Map<String, Object>>) measured.get("descriptions");
        List<String> violations = new ArrayList<>();
        if (terms.size() != SectionWalkingSkeletonUI.DESCRIPTION_TERMS.size() || descriptions.size() != terms.size()
            || number(measured, "childCount") != 2.0 * terms.size())
        {
            violations.add(name + ": the list holds " + terms.size() + " terms and " + descriptions.size() + " descriptions in " + measured.get("childCount") + " children");
            return violations;
        }
        double list = number(measured, "listWidth");
        for (int index = 0; index < terms.size(); index++)
        {
            Map<String, Object> term = boxOf(terms.get(index));
            Map<String, Object> description = boxOf(descriptions.get(index));
            String label = "item " + terms.get(index)
                                          .get("text");
            if (width >= 576)
            {
                if (!(number(description, "left") >= number(term, "right") - TOLERANCE))
                {
                    violations.add(name + ": " + label + ": the description starts at " + number(description, "left") + " before the term ends at " + number(term, "right"));
                }
                if (Math.abs(number(term, "top") - number(description, "top")) > TOLERANCE)
                {
                    violations.add(name + ": " + label + ": term and description are not on one line at " + width);
                }
                if (Math.abs(number(term, "width") - list / 3) > TOLERANCE)
                {
                    violations.add(name + ": " + label + ": the term is " + number(term, "width") + "px wide, expected a third of the list " + list / 3);
                }
            }
            else
            {
                if (!(number(description, "top") >= number(term, "bottom") - TOLERANCE))
                {
                    violations.add(name + ": " + label + ": the description is not stacked below its term at " + width);
                }
                if (Math.abs(number(description, "left") - number(term, "left")) > TOLERANCE)
                {
                    violations.add(name + ": " + label + ": the stacked description does not share the left edge of its term at " + width);
                }
            }
        }
        System.out.println("K3b layout " + name + ": list " + list + "px, first term " + boxOf(terms.get(0)) + ", first description " + boxOf(descriptions.get(0)));
        return violations;
    }

    @Test
    public void testTermAndDescriptionSitSideBySideAtDesktopWidthAndStackAtPhoneWidth()
    {
        assertEquals(List.of(), this.checkEverywhere(new int[] {DESKTOP_WIDTH, PHONE_WIDTH}, this::listLayoutViolations));
    }

    @Test
    public void testTheListHasOneTermAndOneDescriptionPerItemAndOneBadge()
    {
        this.openAt(DESKTOP_WIDTH);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> descriptions = (List<Map<String, Object>>) this.measureList()
                                                                                 .get("descriptions");
        assertEquals(SectionWalkingSkeletonUI.DESCRIPTION_TERMS.size(), descriptions.size());
        assertEquals(1, descriptions.stream()
                                    .filter(description -> number(description, "badges") == 1)
                                    .count(),
                     "exactly one description holds the badge");
        assertEquals(1, this.page.locator("main section h2")
                                 .filter(new Locator.FilterOptions().setHasText(SectionWalkingSkeletonUI.DESCRIPTION_LIST_SECTION_TITLE))
                                 .count(),
                     "the list sits in the section titled Partner");
    }

    @SuppressWarnings("unchecked")
    private List<String> termContrastViolations(String name, int width)
    {
        List<String> violations = new ArrayList<>();
        double lowest = Double.MAX_VALUE;
        for (Map<String, Object> term : (List<Map<String, Object>>) this.measureList()
                                                                        .get("terms"))
        {
            double contrast = number(term, "contrast");
            lowest = Math.min(lowest, contrast);
            if (contrast < MIN_TERM_CONTRAST)
            {
                violations.add(name + ": the term " + term.get("text") + " contrasts " + contrast + ":1 with its surface, under " + MIN_TERM_CONTRAST + ":1");
            }
        }
        System.out.println("K3b contrast " + name + ": lowest term " + lowest);
        return violations;
    }

    @Test
    public void testTheTermTextContrastsWithItsSurfaceOnEveryWidthAndMode()
    {
        assertEquals(List.of(), this.checkEverywhere(new int[] {DESKTOP_WIDTH, PHONE_WIDTH}, this::termContrastViolations));
    }

    // ---- axe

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

    @SuppressWarnings("unchecked")
    @Test
    public void testAxeFindsNothingCriticalAndEverySeriousFindingIsReportedWithItsSource() throws IOException
    {
        List<String> critical = new ArrayList<>();
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            for (Map<String, Object> violation : this.runAxe())
            {
                String line = violation.get("id") + " (" + violation.get("impact") + ") " + violation.get("nodes");
                if ("critical".equals(violation.get("impact")))
                {
                    critical.add("@" + width + " " + line);
                }
                else if ("serious".equals(violation.get("impact")))
                {
                    System.out.println("K3 axe serious [" + this.expectedThemeSheet() + ", " + this.expectedColorMode() + ", " + width + "]: " + line);
                }
            }
        }
        assertEquals(List.of(), critical, "axe must report nothing critical over the responsive fixture");
    }

    // ---- negative controls

    @Test
    public void testTheCellCheckReportsCellsForcedToFullWidthAtDesktopWidth()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main .row > .column { flex: 0 0 100% !important; width: 100% !important; }"));

        List<String> violations = this.cellWidthViolations("control", DESKTOP_WIDTH);

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("px wide at " + DESKTOP_WIDTH)),
                   "the widths are reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("not side by side") || violation.contains("not on one line")),
                   "the stacking is reported: " + violations);
    }

    @Test
    public void testTheCellCheckReportsCellsThatAreSideBySideAtPhoneWidth()
    {
        this.openAt(PHONE_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main .row > .column { flex: 0 0 50% !important; width: 50% !important; }"));

        List<String> violations = this.cellWidthViolations("control", PHONE_WIDTH);

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("not stacked")),
                   "the missing stack is reported: " + violations);
    }

    @Test
    public void testTheHiddenCellCheckReportsACellThatIsDisplayedAtPhoneWidthAndOneThatIsNotDisplayedAtDesktopWidth()
    {
        this.openAt(PHONE_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main .row > .column { display: block !important; }"));
        assertTrue(this.hiddenViolations("control", PHONE_WIDTH)
                       .stream()
                       .anyMatch(violation -> violation.contains("is displayed")),
                   "a displayed cell at phone width is reported");

        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main .row > .column { display: none !important; }"));
        assertTrue(this.hiddenViolations("control", DESKTOP_WIDTH)
                       .stream()
                       .anyMatch(violation -> violation.contains("is not displayed")),
                   "a hidden cell at desktop width is reported");
    }

    @Test
    public void testTheListCheckReportsAListThatStaysStackedAtDesktopWidthAndOneThatIsSideBySideAtPhoneWidth()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main dl.react4j-description-list > * { flex: 0 0 100% !important; width: 100% !important; }"));
        assertTrue(this.listLayoutViolations("control", DESKTOP_WIDTH)
                       .stream()
                       .anyMatch(violation -> violation.contains("starts at")),
                   "a stacked list at desktop width is reported");

        this.openAt(PHONE_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main dl.react4j-description-list > * { flex: 0 0 50% !important; width: 50% !important; }"));
        assertTrue(this.listLayoutViolations("control", PHONE_WIDTH)
                       .stream()
                       .anyMatch(violation -> violation.contains("not stacked below its term")),
                   "a list that is side by side at phone width is reported");
    }

    @Test
    public void testTheContrastCheckReportsATermTheColourOfItsSurface()
    {
        this.openAt(DESKTOP_WIDTH);
        String surface = (String) this.page.evaluate("getComputedStyle(document.querySelector('main section.react4j-section')).backgroundColor");
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main dl.react4j-description-list > dt { color: " + surface + " !important; }"));

        List<String> violations = this.termContrastViolations("control", DESKTOP_WIDTH);

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("under " + MIN_TERM_CONTRAST)),
                   "the terms are reported: " + violations);
    }

    // ---- screenshots

    @Test
    public void testTheScreenshotsAreWrittenAtDesktopAndPhoneWidth() throws IOException
    {
        if (this.screenshotStem() == null)
        {
            return;
        }
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            Path target = SCREENSHOT_DIRECTORY.resolve(this.screenshotStem() + "-" + width + ".png")
                                              .normalize();
            Files.createDirectories(target.getParent());
            Files.write(target, this.page.screenshot(new Page.ScreenshotOptions().setFullPage(true)
                                                                                 .setAnimations(ScreenshotAnimations.DISABLED)
                                                                                 .setCaret(ScreenshotCaret.HIDE)));
            assertTrue(Files.size(target) > 3_000, "screenshot is suspiciously small: " + target);
        }
    }

    // ---- support

    private List<String> checkEverywhere(int[] widths, CheckAt check)
    {
        List<String> violations = new ArrayList<>();
        List<String> modes = new ArrayList<>();
        modes.add(null);
        modes.addAll(this.extraColorModes());
        for (int width : widths)
        {
            for (String mode : modes)
            {
                this.openAt(width);
                if (mode != null)
                {
                    this.page.evaluate("m => document.documentElement.setAttribute('data-bs-theme', m)", mode);
                }
                violations.addAll(check.violations(this.expectedThemeSheet() + "-" + this.expectedColorMode() + (mode == null ? "" : "+" + mode) + "@" + width, width));
            }
        }
        return violations;
    }

    @FunctionalInterface
    private interface CheckAt
    {
        List<String> violations(String name, int width);
    }

    void openAt(int width)
    {
        this.page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));
        this.page.setViewportSize(width, VIEWPORT_HEIGHT);
        this.page.navigate(this.baseUrl() + "/");
        this.page.locator("h1.react4j-page-title")
                 .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        this.page.waitForFunction(SETTLED_JS);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(NO_MOTION_STYLE));
        this.page.evaluate("document.fonts.ready.then(() => true)");
    }
}
