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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-372 K10c: the roles of {@code Section} in a real browser, on the dashboard of {@link SectionWalkingSkeletonUI} (profile
 * {@value SectionWalkingSkeletonUI#ROLES_PROFILE}). The sheet guard of the defect class "a Bootstrap utility class React4J maps must produce its intended effect
 * on every served sheet": one computed check per role, on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through the attribute
 * {@code data-bs-theme}, see {@link #extraColorModes()}), at 1280 and at 400:
 * <ul>
 * <li>SUMMARY: four tiles per row at 1280 and two at 400, gutters of 16px within 1px, and at level 1 no border, no background other than the page's, no body
 * padding, and the tiles' outer edges aligned within 1px with the edges of a sibling level 1 section;</li>
 * <li>ASIDE: the text colour equals the muted body colour ({@code text-body-secondary}), contrasts at least {@value #MIN_TEXT_CONTRAST}:1 with its surface, and
 * its font is smaller than the body's and than that of a detail section's text;</li>
 * <li>WARNING and NOTE: a surface that differs measurably from the page and from the card, text and lead contrast at least {@value #MIN_TEXT_CONTRAST}:1, a lead
 * of at least weight {@value #MIN_LEAD_WEIGHT}, padding of at least {@value #MIN_PADDING}px on every side and no text closer than {@value #MIN_TEXT_CLEARANCE}px
 * to the edge of the surface.</li>
 * </ul>
 * Every limb has a negative control that shows the check can fail (testing P13). Nothing here compares a screenshot; the screenshots are written after the
 * checks, to {@code docs/sections}.
 */
abstract class SectionRolesChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH        = 1280;
    static final int            PHONE_WIDTH          = 400;
    static final int            VIEWPORT_HEIGHT      = 900;
    static final double         GUTTER               = 16.0;
    static final double         TOLERANCE            = 1.0;
    static final double         MIN_TEXT_CONTRAST    = 4.5;
    static final int            MIN_LEAD_WEIGHT      = 600;
    static final double         MIN_PADDING          = 12.0;
    static final double         MIN_TEXT_CLEARANCE   = 8.0;
    /** the largest difference of one 8-bit channel the surface of a callout must have from the page and from the card */
    static final int            MIN_SURFACE_DISTANCE = 8;

    private static final String NO_MOTION_STYLE      = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                       + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS           = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";
    private static final Path   SCREENSHOT_DIRECTORY = Paths.get("..", "..", "..", "docs", "sections");
    private static final Path   STAT_TILE_SCREENSHOT_DIRECTORY = Paths.get("..", "..", "..", "docs", "stattiles");

    static final String         SUMMARY              = "main section[data-role=\"summary\"][data-level=\"1\"]";
    static final String         ASIDE                = "main [data-role=\"aside\"]";
    static final String         WARNING              = "main section[data-role=\"warning\"][data-level=\"1\"]";
    static final String         NOTE                 = "main section[data-role=\"note\"][data-level=\"1\"]";

    /** an 8-bit colour is read through a 1px canvas, so oklch() and color-mix() results of the Tabler sheet compare as the sRGB the screen shows */
    private static final String COLOR_HELPERS_JS     = """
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
            const sides = ['Top', 'Right', 'Bottom', 'Left'];
            """;

    private static final String SUMMARY_JS           = """
            (sel) => {
            """ + COLOR_HELPERS_JS + """
              const root = document.querySelector(sel); if (!root) { return { found: false }; }
              const tiles = Array.from(root.querySelectorAll(':scope > .react4j-section-body > .react4j-section-content > .react4j-section-item > *'));
              if (tiles.length === 0) { return { found: false }; }
              const rects = tiles.map(t => t.getBoundingClientRect());
              const rows = []; rects.forEach(r => { const row = rows.find(x => Math.abs(x.top - r.top) < 1); if (row) { row.rects.push(r); } else { rows.push({ top: r.top, rects: [r] }); } });
              const hGaps = []; rows.forEach(row => { for (let i = 1; i < row.rects.length; i++) { hGaps.push(row.rects[i].left - row.rects[i - 1].right); } });
              const vGaps = []; for (let i = 1; i < rows.length; i++) { vGaps.push(rows[i].top - Math.max(...rows[i - 1].rects.map(r => r.bottom))); }
              const cs = getComputedStyle(root); const body = root.querySelector(':scope > .react4j-section-body'); const bs = getComputedStyle(body);
              const sibling = document.querySelector('main section.card[data-level="1"]'); const sr = sibling ? sibling.getBoundingClientRect() : null;
              return { found: true, tiles: tiles.length, perRow: rows.map(r => r.rects.length), hGaps: hGaps, vGaps: vGaps,
                borders: sides.map(s => parseFloat(cs['border' + s + 'Width'])), bodyPadding: sides.map(s => parseFloat(bs['padding' + s])),
                rootPadding: sides.map(s => parseFloat(cs['padding' + s])), rootBg: effective(root).map(Math.round), pageBg: effective(root.parentElement).map(Math.round),
                left: Math.min(...rects.map(r => r.left)), right: Math.max(...rects.map(r => r.right)),
                siblingLeft: sr ? sr.left : null, siblingRight: sr ? sr.right : null, boxShadow: cs.boxShadow }; }
            """;

    private static final String ASIDE_JS             = """
            (sel) => {
            """ + COLOR_HELPERS_JS + """
              const root = document.querySelector(sel); if (!root) { return { found: false }; }
              const span = root.querySelector(':scope > .react4j-section-body > .react4j-section-content > .react4j-section-item span');
              if (!span) { return { found: false }; }
              const probe = document.createElement('span'); probe.className = 'text-body-secondary'; probe.textContent = 'probe'; root.parentElement.appendChild(probe);
              const muted = rgba(getComputedStyle(probe).color); probe.remove();
              const text = rgba(getComputedStyle(span).color); const surface = effective(span);
              const detail = document.querySelector('main [data-role="detail"] .react4j-section-item span');
              return { found: true, text: text, muted: muted, surface: surface.map(Math.round), contrast: contrast(over(text, surface), surface),
                fontSize: parseFloat(getComputedStyle(span).fontSize), bodyFontSize: parseFloat(getComputedStyle(document.body).fontSize),
                detailFontSize: detail ? parseFloat(getComputedStyle(detail).fontSize) : null }; }
            """;

    private static final String CALLOUT_JS           = """
            (sel) => {
            """ + COLOR_HELPERS_JS + """
              const root = document.querySelector(sel); if (!root) { return { found: false }; }
              const rb = root.getBoundingClientRect(); const rs = getComputedStyle(root);
              const body = root.querySelector(':scope > .react4j-section-body'); const bs = getComputedStyle(body);
              const surface = effective(root); const page = effective(root.parentElement);
              const cardEl = document.querySelector('main section.card[data-level="1"]'); const card = cardEl ? effective(cardEl) : null;
              const lead = root.querySelector('.react4j-section-lead');
              const ratioOf = el => { const bg = effective(el); return contrast(over(rgba(getComputedStyle(el).color), bg), bg); };
              let minContrast = Infinity; let minClearance = Infinity; let texts = 0;
              const range = document.createRange(); const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
              while (walker.nextNode()) { const n = walker.currentNode; if (n.textContent.trim().length === 0) { continue; }
                texts++; minContrast = Math.min(minContrast, ratioOf(n.parentElement));
                range.selectNodeContents(n); Array.from(range.getClientRects()).forEach(r => { if (r.width === 0) { return; }
                  minClearance = Math.min(minClearance, r.left - rb.left, rb.right - r.right, r.top - rb.top, rb.bottom - r.bottom); }); }
              return { found: true, surface: surface.map(Math.round), page: page.map(Math.round), card: card ? card.map(Math.round) : null,
                padding: sides.map(s => parseFloat(rs['padding' + s]) + parseFloat(bs['padding' + s])), texts: texts,
                minContrast: minContrast, minClearance: minClearance,
                leadWeight: lead ? parseInt(getComputedStyle(lead).fontWeight, 10) : null, leadContrast: lead ? ratioOf(lead) : null,
                leadTag: lead ? lead.tagName.toLowerCase() : null }; }
            """;

    /** the first opaque background from the main landmark upwards: what the page shows behind the content */
    private static final String PAGE_BACKGROUND_JS   = "(() => { for (let e = document.querySelector('main'); e; e = e.parentElement) { const c = getComputedStyle(e).backgroundColor;"
                                                       + " if (c !== 'rgba(0, 0, 0, 0)' && c !== 'transparent') { return c; } } return 'rgb(255, 255, 255)'; })()";

    private static final String EDGES_JS             = "(() => { const root = document.documentElement;"
                                                       + " return { documentScrollWidth: root.scrollWidth, documentClientWidth: root.clientWidth,"
                                                       + " bodyFullScrollWidth: document.querySelector('.body-full').scrollWidth, bodyFullClientWidth: document.querySelector('.body-full').clientWidth }; })()";

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    protected abstract String screenshotStem();

    /**
     * Colour modes to check besides the one the page is served in, each applied as {@code data-bs-theme} on the root element. Stock Bootstrap is served with
     * no colour mode, so it has no dark page of its own; Bootstrap 5.3's stock sheet has the dark variables, and the attribute is what a page sets.
     */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    // ---- freshness and structure

    @Test
    public void testTheServedBundleHoldsTheRoleContract()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-section-lead fw-bold m-0", "row row-cols-2 row-cols-md-4 g-3", "col react4j-section-item", "react4j-section alert ", "alert-warning", "alert-info",
                                    "text-body-secondary small"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    @Test
    public void testTheDashboardHoldsEveryRoleOnceWithUniqueIdsAndResolvingLabels()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);

            assertEquals(1, this.page.locator("main")
                                     .count());
            assertEquals(List.of(SectionWalkingSkeletonUI.ROLES_PAGE_TITLE), this.page.locator("main h1")
                                                                                      .allInnerTexts());
            assertEquals(List.of("summary", "warning", "note", "aside", "detail"), this.page.locator("main [data-role]")
                                                                                            .evaluateAll("els => els.map(e => e.dataset.role)"),
                         "each role of the dashboard once (the tiles of the summary are sections of the group role and carry none)");
            assertEquals(0, this.page.locator("main aside")
                                     .count(),
                         "no complementary landmark");
            assertEquals(0, this.page.locator("main [role=\"alert\"]")
                                     .count(),
                         "a static callout is not a live region");
            assertEquals(List.of(SectionWalkingSkeletonUI.ROLES_WARNING_LEAD, SectionWalkingSkeletonUI.ROLES_NOTE_LEAD), this.page.locator("main p.react4j-section-lead")
                                                                                                                                  .allInnerTexts());
            assertEquals(0, this.page.locator("main .react4j-section-lead.react4j-section-title")
                                     .count(),
                         "the lead is no heading hook");
            assertEquals(this.page.locator("main .react4j-section-title, main .react4j-section-lead")
                                  .evaluateAll("hs => hs.map(h => h.id)"),
                         this.page.locator("main [data-level][aria-labelledby]")
                                  .evaluateAll("ss => ss.map(s => s.getAttribute('aria-labelledby'))"),
                         "every section is labelled by the heading or the lead of its own header");
            assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page), "no id occurs twice");
            assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "every aria-labelledby resolves to exactly one element");
        }
    }

    // ---- SUMMARY

    @SuppressWarnings("unchecked")
    private List<String> summaryViolations(String name, int width)
    {
        Map<String, Object> m = (Map<String, Object>) this.page.evaluate(SUMMARY_JS, SUMMARY);
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(m.get("found")))
        {
            violations.add(name + ": the summary section or its tiles were not found");
            return violations;
        }
        List<Number> perRow = (List<Number>) m.get("perRow");
        int expectedPerRow = width >= 768 ? 4 : 2;
        boolean everyRowButTheLastIsFull = perRow.subList(0, perRow.size() - 1)
                                                 .stream()
                                                 .allMatch(count -> count.intValue() == expectedPerRow);
        if (!everyRowButTheLastIsFull || perRow.get(perRow.size() - 1)
                                               .intValue() > expectedPerRow
            || perRow.get(0)
                     .intValue() != expectedPerRow)
        {
            violations.add(name + ": " + perRow + " tiles per row, not " + expectedPerRow + " at " + width + "px");
        }
        for (Number gap : (List<Number>) m.get("hGaps"))
        {
            if (Math.abs(gap.doubleValue() - GUTTER) > TOLERANCE)
            {
                violations.add(name + ": the horizontal gutter is " + gap + "px, not " + GUTTER + "px");
            }
        }
        for (Number gap : (List<Number>) m.get("vGaps"))
        {
            if (Math.abs(gap.doubleValue() - GUTTER) > TOLERANCE)
            {
                violations.add(name + ": the vertical gutter is " + gap + "px, not " + GUTTER + "px");
            }
        }
        if (((List<Number>) m.get("hGaps")).isEmpty())
        {
            violations.add(name + ": no horizontal gutter was measured");
        }
        if (!((List<Number>) m.get("borders")).stream()
                                              .allMatch(border -> border.doubleValue() == 0.0))
        {
            violations.add(name + ": the level 1 summary has a border " + m.get("borders"));
        }
        if (!((List<Number>) m.get("bodyPadding")).stream()
                                                  .allMatch(padding -> padding.doubleValue() == 0.0))
        {
            violations.add(name + ": the level 1 summary has body padding " + m.get("bodyPadding"));
        }
        if (!m.get("rootBg")
              .equals(m.get("pageBg")))
        {
            violations.add(name + ": the level 1 summary has a background " + m.get("rootBg") + " other than the page's " + m.get("pageBg"));
        }
        if (!"none".equals(m.get("boxShadow")))
        {
            violations.add(name + ": the level 1 summary has a shadow " + m.get("boxShadow"));
        }
        if (m.get("siblingLeft") == null)
        {
            violations.add(name + ": no sibling level 1 section to align with");
        }
        else
        {
            double left = ((Number) m.get("left")).doubleValue() - ((Number) m.get("siblingLeft")).doubleValue();
            double right = ((Number) m.get("right")).doubleValue() - ((Number) m.get("siblingRight")).doubleValue();
            if (Math.abs(left) > TOLERANCE || Math.abs(right) > TOLERANCE)
            {
                violations.add(name + ": the tiles' outer edges are " + left + "px (left) and " + right + "px (right) off the edges of the sibling level 1 section");
            }
        }
        System.out.println("K10c summary " + name + ": perRow " + perRow + ", hGaps " + m.get("hGaps") + ", vGaps " + m.get("vGaps") + ", borders " + m.get("borders")
                           + ", bodyPadding " + m.get("bodyPadding") + ", bg " + m.get("rootBg") + " page " + m.get("pageBg") + ", edges " + m.get("left") + ".." + m.get("right")
                           + " sibling " + m.get("siblingLeft") + ".." + m.get("siblingRight"));
        return violations;
    }

    @Test
    public void testTheSummaryFlowsFourTilesPerRowAtDesktopAndTwoAtPhoneWithTheGuttersAndNoSurface()
    {
        assertEquals(List.of(), this.checkEverywhere(this::summaryViolations));
    }

    @Test
    public void testTheSummaryCheckReportsTilesPerRowGuttersASurfaceAndAMisalignment()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("""
                section[data-role="summary"][data-level="1"] { border: 3px solid red !important; background-color: #f0f !important; padding: 10px !important; margin-left: 12px !important; }
                section[data-role="summary"] > .react4j-section-body > .react4j-section-content { --bs-gutter-x: 0.25rem !important; --bs-gutter-y: 2rem !important; }
                section[data-role="summary"] .col { width: 50% !important; }
                """));

        List<String> violations = this.summaryViolations("control", DESKTOP_WIDTH);

        for (String expected : List.of("tiles per row", "horizontal gutter", "vertical gutter", "has a border", "has a background", "outer edges"))
        {
            assertTrue(violations.stream()
                                 .anyMatch(violation -> violation.contains(expected)),
                       "'" + expected + "' is reported: " + violations);
        }
    }

    // ---- SUMMARY: stat tiles of equal height (plan-372 K1)

    private static final String TILE_HEIGHTS_JS = """
            (sel) => {
              const root = document.querySelector(sel); if (!root) { return { found: false }; }
              const tiles = Array.from(root.querySelectorAll(":scope > .react4j-section-body > .react4j-section-content > .react4j-section-item > .react4j-stat-tile"));
              const rects = tiles.map(t => t.getBoundingClientRect());
              const rows = []; rects.forEach(r => { const row = rows.find(x => Math.abs(x.top - r.top) < 1); if (row) { row.heights.push(r.height); } else { rows.push({ top: r.top, heights: [r.height] }); } });
              return { found: true, tiles: tiles.length, rows: rows.map(r => r.heights) }; }
            """;

    @SuppressWarnings("unchecked")
    private List<String> tileHeightViolations(String name, int width)
    {
        Map<String, Object> m = (Map<String, Object>) this.page.evaluate(TILE_HEIGHTS_JS, SUMMARY);
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(m.get("found")) || ((Number) m.get("tiles")).intValue() != SectionWalkingSkeletonUI.ROLES_TILE_LABELS.size())
        {
            violations.add(name + ": the stat tiles of the summary were not found: " + m);
            return violations;
        }
        List<List<Number>> rows = (List<List<Number>>) m.get("rows");
        for (List<Number> heights : rows)
        {
            double min = heights.stream().mapToDouble(Number::doubleValue).min().orElse(0);
            double max = heights.stream().mapToDouble(Number::doubleValue).max().orElse(0);
            if (max - min > TOLERANCE)
            {
                violations.add(name + ": the tiles of a row are not equally high " + heights);
            }
        }
        System.out.println("K1 tile heights " + name + ": " + rows);
        return violations;
    }

    @Test
    public void testTheStatTilesOfEachSummaryRowAreEquallyHigh()
    {
        assertEquals(List.of(), this.checkEverywhere(this::tileHeightViolations));
    }

    @Test
    public void testTheTileHeightCheckReportsTilesThatAreNotEquallyHigh()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("section[data-role=\"summary\"] .react4j-stat-tile { height: auto !important; }"
                                                                       + " section[data-role=\"summary\"] .react4j-section-item { align-self: flex-start !important; }"));

        List<String> violations = this.tileHeightViolations("control", DESKTOP_WIDTH);

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("not equally high")), "unequal heights are reported: " + violations);
    }

    // ---- ASIDE

    @SuppressWarnings("unchecked")
    private List<String> asideViolations(String name, int width)
    {
        Map<String, Object> m = (Map<String, Object>) this.page.evaluate(ASIDE_JS, ASIDE);
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(m.get("found")))
        {
            violations.add(name + ": the aside or its text were not found");
            return violations;
        }
        List<Number> text = (List<Number>) m.get("text");
        List<Number> muted = (List<Number>) m.get("muted");
        for (int channel = 0; channel < 4; channel++)
        {
            if (Math.abs(text.get(channel)
                             .doubleValue()
                         - muted.get(channel)
                                .doubleValue()) > (channel == 3 ? 0.01 : 1.0))
            {
                violations.add(name + ": the aside text colour " + text + " is not the muted body colour " + muted);
                break;
            }
        }
        if (((Number) m.get("contrast")).doubleValue() < MIN_TEXT_CONTRAST)
        {
            violations.add(name + ": the aside text " + text + " has contrast " + m.get("contrast") + " against " + m.get("surface") + ", under " + MIN_TEXT_CONTRAST);
        }
        double size = ((Number) m.get("fontSize")).doubleValue();
        if (!(size < ((Number) m.get("bodyFontSize")).doubleValue()))
        {
            violations.add(name + ": the aside font " + size + "px is not below the body font " + m.get("bodyFontSize") + "px");
        }
        if (m.get("detailFontSize") == null || !(size < ((Number) m.get("detailFontSize")).doubleValue()))
        {
            violations.add(name + ": the aside font " + size + "px is not below the font of a detail section's text " + m.get("detailFontSize") + "px");
        }
        System.out.println("K10c aside " + name + ": text " + text + " muted " + muted + " on " + m.get("surface") + ", contrast " + m.get("contrast") + ", font " + size
                           + "px, body " + m.get("bodyFontSize") + "px, detail " + m.get("detailFontSize") + "px");
        return violations;
    }

    @Test
    public void testTheAsideTextIsTheMutedBodyColourReadableAndSmallerThanTheBody()
    {
        assertEquals(List.of(), this.checkEverywhere(this::asideViolations));
    }

    @Test
    public void testTheAsideCheckReportsTextThatIsNotMutedNotReadableAndNotSmaller()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("""
                [data-role="aside"] .react4j-section-content { color: #f4e9a0 !important; font-size: 1.25rem !important; background-color: #fff8c0 !important; }
                """));

        List<String> violations = this.asideViolations("control", DESKTOP_WIDTH);

        for (String expected : List.of("is not the muted body colour", "has contrast", "is not below the body font", "is not below the font of a detail"))
        {
            assertTrue(violations.stream()
                                 .anyMatch(violation -> violation.contains(expected)),
                       "'" + expected + "' is reported: " + violations);
        }
    }

    // ---- WARNING and NOTE

    private static boolean differs(List<Number> a, List<Number> b)
    {
        for (int channel = 0; channel < 3; channel++)
        {
            if (Math.abs(a.get(channel)
                          .doubleValue()
                         - b.get(channel)
                            .doubleValue()) >= MIN_SURFACE_DISTANCE)
            {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private List<String> calloutViolations(String name, String selector)
    {
        Map<String, Object> m = (Map<String, Object>) this.page.evaluate(CALLOUT_JS, selector);
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(m.get("found")))
        {
            violations.add(name + ": the callout was not found");
            return violations;
        }
        List<Number> surface = (List<Number>) m.get("surface");
        if (!differs(surface, (List<Number>) m.get("page")))
        {
            violations.add(name + ": the surface " + surface + " does not differ measurably from the page " + m.get("page"));
        }
        if (m.get("card") == null || !differs(surface, (List<Number>) m.get("card")))
        {
            violations.add(name + ": the surface " + surface + " does not differ measurably from the card " + m.get("card"));
        }
        if (((Number) m.get("minContrast")).doubleValue() < MIN_TEXT_CONTRAST)
        {
            violations.add(name + ": a text has contrast " + m.get("minContrast") + " against the surface " + surface + ", under " + MIN_TEXT_CONTRAST);
        }
        if (m.get("leadContrast") == null || ((Number) m.get("leadContrast")).doubleValue() < MIN_TEXT_CONTRAST)
        {
            violations.add(name + ": the lead has contrast " + m.get("leadContrast") + ", under " + MIN_TEXT_CONTRAST);
        }
        if (m.get("leadWeight") == null || ((Number) m.get("leadWeight")).intValue() < MIN_LEAD_WEIGHT)
        {
            violations.add(name + ": the lead has weight " + m.get("leadWeight") + ", under " + MIN_LEAD_WEIGHT);
        }
        List<Number> padding = (List<Number>) m.get("padding");
        for (int side = 0; side < 4; side++)
        {
            if (padding.get(side)
                       .doubleValue() < MIN_PADDING)
            {
                violations.add(name + ": the padding " + padding + " is under " + MIN_PADDING + "px on side " + side);
                break;
            }
        }
        if (((Number) m.get("minClearance")).doubleValue() < MIN_TEXT_CLEARANCE)
        {
            violations.add(name + ": a text is " + m.get("minClearance") + "px from the edge of the surface, closer than " + MIN_TEXT_CLEARANCE + "px");
        }
        if (!"p".equals(m.get("leadTag")))
        {
            violations.add(name + ": the lead is a " + m.get("leadTag") + ", not a paragraph");
        }
        System.out.println("K10c callout " + name + ": surface " + surface + " page " + m.get("page") + " card " + m.get("card") + ", padding " + padding + ", text contrast "
                           + m.get("minContrast") + ", lead contrast " + m.get("leadContrast") + ", lead weight " + m.get("leadWeight") + ", clearance " + m.get("minClearance"));
        return violations;
    }

    @Test
    public void testTheWarningAndTheNoteAreSurfacesWithReadableTextABoldLeadAndRoom()
    {
        assertEquals(List.of(), this.checkEverywhere((name, width) ->
        {
            List<String> violations = new ArrayList<>(this.calloutViolations(name + "-warning", WARNING));
            violations.addAll(this.calloutViolations(name + "-note", NOTE));
            return violations;
        }));
    }

    @Test
    public void testTheCalloutCheckReportsNoSurfaceUnreadableTextAThinLeadAndNoRoom()
    {
        this.openAt(DESKTOP_WIDTH);
        // the surface of the warning is the page's, its text is the surface colour, and it has no padding and a thin lead
        String pageBackground = (String) this.page.evaluate(PAGE_BACKGROUND_JS);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("section[data-role=\"warning\"] { background-color: " + pageBackground + " !important; border: 0 !important;"
                                                                       + " padding: 0 !important; } section[data-role=\"warning\"] * { padding: 0 !important; color: " + pageBackground
                                                                       + " !important; font-weight: 300 !important; }"));

        List<String> violations = this.calloutViolations("control", WARNING);

        for (String expected : List.of("does not differ measurably from the page", "has contrast", "the lead has weight", "is under", "from the edge of the surface"))
        {
            assertTrue(violations.stream()
                                 .anyMatch(violation -> violation.contains(expected)),
                       "'" + expected + "' is reported: " + violations);
        }
    }

    @Test
    public void testTheCalloutCheckReportsASurfaceThatIsTheCardSurface()
    {
        this.openAt(DESKTOP_WIDTH);
        String cardBackground = (String) this.page.evaluate("getComputedStyle(document.querySelector('main section.card[data-level=\"1\"]')).backgroundColor");
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("section[data-role=\"note\"] { background-color: " + cardBackground + " !important; }"));

        List<String> violations = this.calloutViolations("control", NOTE);

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("from the card")),
                   "a surface equal to the card's is reported: " + violations);
    }

    // ---- phone width and screenshots

    @Test
    @SuppressWarnings("unchecked")
    public void testAtPhoneWidthNothingScrollsSideways() throws IOException
    {
        this.openAt(PHONE_WIDTH);

        Map<String, Object> edges = (Map<String, Object>) this.page.evaluate(EDGES_JS);
        assertTrue(number(edges, "documentScrollWidth") <= number(edges, "documentClientWidth"), "the document scrolls sideways: " + edges);
        assertTrue(number(edges, "bodyFullScrollWidth") <= number(edges, "bodyFullClientWidth"), "the body scrolls sideways: " + edges);
        this.persistScreenshot(PHONE_WIDTH);
    }

    @Test
    public void testTheDesktopScreenshotIsWrittenAndTheColourModeIsTheExpectedOne() throws IOException
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(this.expectedColorMode(), this.page.evaluate("document.documentElement.getAttribute('data-bs-theme')"));
        this.persistScreenshot(DESKTOP_WIDTH);
    }

    // ---- support

    /**
     * Runs a check at both widths in the served colour mode and in each of {@link #extraColorModes()}, and returns every violation it reported.
     */
    private List<String> checkEverywhere(CheckAt check)
    {
        List<String> violations = new ArrayList<>();
        List<String> modes = new ArrayList<>();
        modes.add(null);
        modes.addAll(this.extraColorModes());
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            for (String mode : modes)
            {
                this.openAt(width);
                if (mode != null)
                {
                    this.page.evaluate("m => document.documentElement.setAttribute('data-bs-theme', m)", mode);
                }
                violations.addAll(check.violations(this.expectedColorModeName() + (mode == null ? "" : "+" + mode) + "@" + width, width));
            }
        }
        return violations;
    }

    @FunctionalInterface
    private interface CheckAt
    {
        List<String> violations(String name, int width);
    }

    private String expectedColorModeName()
    {
        return this.expectedColorMode() == null ? "stock" : this.expectedThemeSheet() + "-" + this.expectedColorMode();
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

    private static double number(Map<String, Object> map, String key)
    {
        return ((Number) map.get(key)).doubleValue();
    }

    private void persistScreenshot(int width) throws IOException
    {
        if (this.screenshotStem() == null)
        {
            return;
        }
        Path target = SCREENSHOT_DIRECTORY.resolve(this.screenshotStem() + "-" + width + ".png")
                                          .normalize();
        Files.createDirectories(target.getParent());
        byte[] png = this.page.screenshot(new Page.ScreenshotOptions().setFullPage(true)
                                                                      .setAnimations(ScreenshotAnimations.DISABLED)
                                                                      .setCaret(ScreenshotCaret.HIDE));
        Files.write(target, png);
        assertTrue(Files.size(target) > 3_000, "screenshot is suspiciously small: " + target);
        // plan-372 K1: the summary strip of stat tiles alone, for the user to rate
        Path summaryTarget = STAT_TILE_SCREENSHOT_DIRECTORY.resolve(this.screenshotStem()
                                                                        .replaceFirst("^roles-", "summary-")
                                                                    + "-" + width + ".png")
                                                           .normalize();
        Files.createDirectories(summaryTarget.getParent());
        Files.write(summaryTarget, this.page.locator(SUMMARY)
                                            .screenshot(new Locator.ScreenshotOptions().setAnimations(ScreenshotAnimations.DISABLED)
                                                                                       .setCaret(ScreenshotCaret.HIDE)));
        assertTrue(Files.size(summaryTarget) > 2_000, "summary screenshot is suspiciously small: " + summaryTarget);
    }
}
