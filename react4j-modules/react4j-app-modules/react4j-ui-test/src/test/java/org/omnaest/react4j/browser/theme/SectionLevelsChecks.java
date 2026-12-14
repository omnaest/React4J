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

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;
import org.omnaest.react4j.browser.theme.SectionLayoutProbe.LevelSpec;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-372 K10b, AC3 to AC6: the nested levels of {@code Section} in a real browser, on the dashboard-like fixture of {@link SectionWalkingSkeletonUI}
 * (profile {@value SectionWalkingSkeletonUI#LEVELS_PROFILE}): the section "Pumps" (level 1, a card) holds the panel "Pump 3 history" (level 2, an inset
 * surface) which holds the detail group "Last service" (level 3, a start rule). Nothing here compares a screenshot; every property is computed from the
 * browser's own layout and styles, at desktop and phone width:
 * <ul>
 * <li>the outline is h1, h2, h3, h4 and each level is labelled by the heading of its own header (ids unique, every reference resolving);</li>
 * <li>padding and gap per level ({@link SectionLayoutProbe#levelViolations}): the card {@code p-3 p-md-4} and gap 16, the panel {@code p-3} and gap 8, the
 * group {@code ps-3} and gap 4, each within 1px, the room under the last block exactly the padding, no text line closer than 8px to a padded side;</li>
 * <li>the panel surface differs from the card surface by at least {@value #MIN_SURFACE_LUMINANCE_DIFFERENCE} in relative luminance, in light and in dark, and
 * the panel has no border of its own (no second border inside the first);</li>
 * <li>the start rule of the group is at least {@value #MIN_RULE_WIDTH}px wide, solid, and its colour differs from what lies behind it by at least
 * {@value #MIN_RULE_CONTRAST}:1, and the text starts at least 8px from it;</li>
 * <li>the heading sizes: Page title over level 1 over level 2, level 2 at least level 3, level 3 at least the body text (strictly over it where
 * {@link #strictLevelTwoOverLevelThree()}), at 1280 and at 400.</li>
 * </ul>
 * Every limb has a negative control that shows the check can fail (testing P13). The served bundle is checked for freshness first (testing P12). The
 * screenshots are written to {@code docs/sections} of the React4J repository, after the checks, under neutral names.
 */
abstract class SectionLevelsChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH                    = 1280;
    static final int            PHONE_WIDTH                      = 400;
    static final int            VIEWPORT_HEIGHT                  = 900;
    static final int            MD_BREAKPOINT                    = 768;
    static final double         PHONE_MIN_EDGE_INSET             = 16.0;

    /**
     * Relative luminance (WCAG, 0 to 1) the panel surface must differ from the card surface by. Measured on the shipped sheets (the observed differences are
     * in the report of K10b): the smallest is the dark mode of MODERN. Chosen well under every measured difference and well over rounding error (one 8-bit step
     * of a mid grey is about 0.001), so that "the same surface" fails and "a visibly inset surface" passes.
     */
    static final double         MIN_SURFACE_LUMINANCE_DIFFERENCE = 0.005;
    static final double         MIN_RULE_WIDTH                   = 2.0;
    /** Contrast ratio the 2px start rule must have against what lies behind it. Not WCAG's 3:1 for graphics (the rule decorates, the heading and the nesting carry the meaning); it only has to be there. */
    static final double         MIN_RULE_CONTRAST                = 1.1;

    private static final String NO_MOTION_STYLE                  = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                                   + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS                       = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";
    private static final Path   SCREENSHOT_DIRECTORY             = Paths.get("..", "..", "..", "docs", "sections");

    static final String         LEVEL_1                          = "main section.react4j-section[data-level=\"1\"]";
    static final String         LEVEL_2                          = "main section.react4j-section[data-level=\"2\"]";
    static final String         LEVEL_3                          = "main div.react4j-section[data-level=\"3\"]";

    /** an 8-bit colour is read through a 1px canvas, so oklch() and color-mix() results of the Tabler sheet compare as the sRGB the screen shows */
    private static final String COLOR_HELPERS_JS                 = " const ctx = document.createElement('canvas').getContext('2d', { willReadFrequently: true });"
                                                                   + " const rgba = c => { ctx.clearRect(0, 0, 1, 1); ctx.fillStyle = '#000'; ctx.fillStyle = c; ctx.fillRect(0, 0, 1, 1);"
                                                                   + "   const d = ctx.getImageData(0, 0, 1, 1).data; return [d[0], d[1], d[2], d[3] / 255]; };"
                                                                   + " const effective = el => { const layers = []; for (let e = el; e; e = e.parentElement) { const c = rgba(getComputedStyle(e).backgroundColor);"
                                                                   + "   if (c[3] > 0) { layers.push(c); if (c[3] >= 0.999) { break; } } }"
                                                                   + "   let base = [255, 255, 255]; layers.reverse().forEach(c => { base = base.map((v, i) => v * (1 - c[3]) + c[i] * c[3]); }); return base; };"
                                                                   + " const lum = c => { const f = v => { v = v / 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); };"
                                                                   + "   return 0.2126 * f(c[0]) + 0.7152 * f(c[1]) + 0.0722 * f(c[2]); };";

    private static final String SURFACES_JS                      = "(sels) => {" + COLOR_HELPERS_JS
                                                                   + " const card = document.querySelector(sels[0]); const panel = document.querySelector(sels[1]);"
                                                                   + " if (!card || !panel) { return { found: false }; }"
                                                                   + " const a = effective(card); const b = effective(panel); const ps = getComputedStyle(panel);"
                                                                   + " return { found: true, card: a.map(Math.round), panel: b.map(Math.round), cardLuminance: lum(a), panelLuminance: lum(b),"
                                                                   + " panelBorderWidths: [ps.borderTopWidth, ps.borderRightWidth, ps.borderBottomWidth, ps.borderLeftWidth] }; }";

    private static final String RULE_JS                          = "(sel) => {" + COLOR_HELPERS_JS
                                                                   + " const group = document.querySelector(sel); if (!group) { return { found: false }; }"
                                                                   + " const cs = getComputedStyle(group); const behind = effective(group.parentElement);"
                                                                   + " const c = rgba(cs.borderLeftColor); const painted = behind.map((v, i) => v * (1 - c[3]) + c[i] * c[3]);"
                                                                   + " const l1 = lum(painted); const l2 = lum(behind); const contrast = (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);"
                                                                   + " const range = document.createRange(); let textLeft = Infinity; const walker = document.createTreeWalker(group, NodeFilter.SHOW_TEXT);"
                                                                   + " while (walker.nextNode()) { const n = walker.currentNode; if (n.textContent.trim().length === 0) { continue; }"
                                                                   + "   range.selectNodeContents(n); Array.from(range.getClientRects()).forEach(r => { if (r.width > 0) { textLeft = Math.min(textLeft, r.left); } }); }"
                                                                   + " const box = group.getBoundingClientRect(); const width = parseFloat(cs.borderLeftWidth);"
                                                                   + " return { found: true, width: width, style: cs.borderLeftStyle, alpha: c[3], rule: painted.map(Math.round), behind: behind.map(Math.round),"
                                                                   + " contrast: contrast, textFromRule: textLeft - (box.left + width), role: group.getAttribute('role') }; }";

    private static final String EDGES_JS                         = "(() => { const root = document.documentElement; const sections = Array.from(document.querySelectorAll('main section.react4j-section[data-level=\"1\"]'));"
                                                                   + " const rects = sections.map(s => s.getBoundingClientRect());"
                                                                   + " return { documentScrollWidth: root.scrollWidth, documentClientWidth: root.clientWidth,"
                                                                   + " bodyFullScrollWidth: document.querySelector('.body-full').scrollWidth, bodyFullClientWidth: document.querySelector('.body-full').clientWidth,"
                                                                   + " minLeft: Math.min(...rects.map(r => r.left)), minRightGap: Math.min(...rects.map(r => window.innerWidth - r.right)) }; })()";

    /**
     * The name of the stylesheet link the served head must carry for this preset
     */
    protected abstract String expectedThemeSheet();

    /**
     * The expected {@code data-bs-theme} of the page, or null where the page carries none (stock Bootstrap)
     */
    protected abstract String expectedColorMode();

    /**
     * The file name stem of the screenshots, for example {@code levels-modern-light}, or null for no screenshots
     */
    protected abstract String screenshotStem();

    /**
     * Whether the level 2 heading must be strictly larger than the level 3 heading. Tabler sizes them from its own h3 and h4 (16px and 14px); on Bootstrap's
     * scale both are {@code fs-6} (16px), as the section 17 table of plan-372 has it, and they differ by weight and colour.
     */
    protected abstract boolean strictLevelTwoOverLevelThree();

    // ---- the served bundle and the outline

    @Test
    public void testTheServedBundleHoldsTheLevelContract()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-section bg-body-tertiary rounded", "react4j-section-body p-3", "react4j-section border-start border-2 ps-3",
                                    "react4j-section-title react4j-section-title-level-3 fs-6 text-body-secondary m-0 p-0"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    @Test
    public void testTheScreenIsAnOutlineOfThreeLevelsEachLabelledByItsOwnHeading()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(1, this.page.locator("main")
                                 .count());
        assertEquals(List.of(SectionWalkingSkeletonUI.LEVELS_PAGE_TITLE), this.page.locator("main h1")
                                                                                   .allInnerTexts());
        assertEquals(List.of(SectionWalkingSkeletonUI.LEVEL_1_TITLE), this.page.locator("main h2")
                                                                               .allInnerTexts(),
                     "level 1 is headed by an h2");
        assertEquals(List.of(SectionWalkingSkeletonUI.LEVEL_2_TITLE), this.page.locator("main h3")
                                                                               .allInnerTexts(),
                     "level 2 is headed by an h3");
        assertEquals(List.of(SectionWalkingSkeletonUI.LEVEL_3_TITLE), this.page.locator("main h4")
                                                                               .allInnerTexts(),
                     "level 3 is headed by an h4");
        assertEquals(List.of("1", "2", "3"), this.page.locator("main .react4j-section")
                                                      .evaluateAll("ss => ss.map(s => s.getAttribute('data-level'))"));
        assertEquals(1, this.page.locator(LEVEL_1)
                                 .count());
        assertEquals(1, this.page.locator(LEVEL_2)
                                 .count(),
                     "level 2 is a section element");
        assertEquals(1, this.page.locator(LEVEL_3)
                                 .count(),
                     "level 3 is a div");
        assertEquals("group", this.page.locator(LEVEL_3)
                                       .getAttribute("role"));
        assertEquals(this.page.locator("main .react4j-section-title")
                              .evaluateAll("hs => hs.map(h => h.id)"),
                     this.page.locator("main .react4j-section")
                              .evaluateAll("ss => ss.map(s => s.getAttribute('aria-labelledby'))"),
                     "each level is labelled by the heading of its own header");
        assertEquals(List.of("h2", "h3", "h4"), this.page.locator("main .react4j-section-title")
                                                         .evaluateAll("hs => hs.map(h => h.tagName.toLowerCase())"),
                     "the outline is h1 > h2 > h3 > h4");
    }

    @Test
    public void testHeadingIdsAreUniqueAndEveryIdReferenceResolvesAtEveryLevel()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page), "no id occurs twice");
        assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "every aria-labelledby resolves to exactly one element");
        assertEquals(3, this.page.locator("main [data-level][aria-labelledby]")
                                 .count());
    }

    // ---- padding and gap per level

    private LevelSpec cardSpec(int width)
    {
        double padding = width >= MD_BREAKPOINT ? 24 : 16;
        return new LevelSpec(16, padding, padding, padding, padding);
    }

    private static final LevelSpec PANEL_SPEC = new LevelSpec(8, 16, 16, 16, 16);
    private static final LevelSpec GROUP_SPEC = new LevelSpec(4, 0, 0, 0, 16);

    private List<String> layoutViolations(int width)
    {
        List<String> violations = new ArrayList<>();
        violations.addAll(SectionLayoutProbe.levelViolations(SectionLayoutProbe.measureLevel(this.page, LEVEL_1), "level1@" + width, this.cardSpec(width)));
        violations.addAll(SectionLayoutProbe.levelViolations(SectionLayoutProbe.measureLevel(this.page, LEVEL_2), "level2@" + width, PANEL_SPEC));
        violations.addAll(SectionLayoutProbe.levelViolations(SectionLayoutProbe.measureLevel(this.page, LEVEL_3), "level3@" + width, GROUP_SPEC));
        return violations;
    }

    @Test
    public void testPaddingAndGapOfEveryLevelAtDesktopAndPhoneWidth()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);

            assertEquals(List.of(), this.layoutViolations(width));
        }
    }

    /**
     * The K10a item-margin rules hold inside the nested levels: the paragraph and the table that are blocks of the panel have no trailing margin, so the gap
     * of the panel is the only space between them (this is what the gap check above measures); read directly too.
     */
    @Test
    public void testTheItemMarginRulesHoldInsideThePanel()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals("0px", this.page.locator(LEVEL_2 + " > .react4j-section-body > .react4j-section-content > .react4j-section-item > p")
                                     .first()
                                     .evaluate("e => getComputedStyle(e).marginBottom"));
        assertEquals("0px", this.page.locator(LEVEL_2 + " > .react4j-section-body > .react4j-section-content > .react4j-section-item table")
                                     .first()
                                     .evaluate("e => getComputedStyle(e).marginBottom"));
    }

    @Test
    public void testTheProbeReportsAPanelWhoseBodyPaddingIsSwitchedOffAndAGroupWhoseGapIsWrong()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-section[data-level=\"2\"] > .react4j-section-body { padding: 0 !important; }"
                                                                       + " .react4j-section[data-level=\"3\"] > .react4j-section-body > .react4j-section-content { gap: 1rem !important; }"));

        List<String> violations = this.layoutViolations(DESKTOP_WIDTH);

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("level2") && violation.contains("inner padding")),
                   "the unpadded panel is reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("level2") && violation.contains("closer than")),
                   "text touching the panel edge is reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("level3") && violation.contains("level's gap")),
                   "the wrong group gap is reported: " + violations);
    }

    // ---- the surface of the panel and the rule of the group

    @SuppressWarnings("unchecked")
    private List<String> surfaceViolations(String name)
    {
        Map<String, Object> surfaces = (Map<String, Object>) this.page.evaluate(SURFACES_JS, List.of(LEVEL_1, LEVEL_2));
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(surfaces.get("found")))
        {
            violations.add(name + ": the card or the panel was not found");
            return violations;
        }
        double difference = Math.abs(((Number) surfaces.get("cardLuminance")).doubleValue() - ((Number) surfaces.get("panelLuminance")).doubleValue());
        if (difference < MIN_SURFACE_LUMINANCE_DIFFERENCE)
        {
            violations.add(name + ": the panel surface " + surfaces.get("panel") + " differs from the card surface " + surfaces.get("card") + " by " + difference
                           + " in relative luminance, under " + MIN_SURFACE_LUMINANCE_DIFFERENCE);
        }
        List<String> borders = (List<String>) surfaces.get("panelBorderWidths");
        if (!borders.stream()
                    .allMatch("0px"::equals))
        {
            violations.add(name + ": the panel has a border of its own " + borders + ", a second border inside the first");
        }
        System.out.println("K10b surfaces " + name + ": card " + surfaces.get("card") + " luminance " + surfaces.get("cardLuminance") + ", panel " + surfaces.get("panel")
                           + " luminance " + surfaces.get("panelLuminance") + ", difference " + difference);
        return violations;
    }

    @Test
    public void testThePanelSurfaceDiffersMeasurablyFromTheCardSurface()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(List.of(), this.surfaceViolations(this.expectedColorModeName() + "-panel"));
    }

    @Test
    public void testTheSurfaceCheckReportsAPanelWithTheCardSurfaceAndAPanelWithABorder()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-section[data-level=\"2\"] { background-color: transparent !important; border: 1px solid red !important; }"));

        List<String> violations = this.surfaceViolations("control");

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("relative luminance")),
                   "a panel on the card surface is reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("border of its own")),
                   "a bordered panel is reported: " + violations);
    }

    @SuppressWarnings("unchecked")
    private List<String> ruleViolations(String name)
    {
        Map<String, Object> rule = (Map<String, Object>) this.page.evaluate(RULE_JS, LEVEL_3);
        List<String> violations = new ArrayList<>();
        if (!Boolean.TRUE.equals(rule.get("found")))
        {
            violations.add(name + ": the group was not found");
            return violations;
        }
        if (((Number) rule.get("width")).doubleValue() < MIN_RULE_WIDTH)
        {
            violations.add(name + ": the start rule is " + rule.get("width") + "px wide, under " + MIN_RULE_WIDTH + "px");
        }
        if (!"solid".equals(rule.get("style")))
        {
            violations.add(name + ": the start rule is " + rule.get("style") + ", not solid");
        }
        if (((Number) rule.get("contrast")).doubleValue() < MIN_RULE_CONTRAST)
        {
            violations.add(name + ": the start rule " + rule.get("rule") + " has contrast " + rule.get("contrast") + " against " + rule.get("behind") + ", under "
                           + MIN_RULE_CONTRAST);
        }
        if (((Number) rule.get("textFromRule")).doubleValue() < SectionLayoutProbe.MIN_TEXT_CLEARANCE)
        {
            violations.add(name + ": the text starts " + rule.get("textFromRule") + "px from the rule, closer than " + SectionLayoutProbe.MIN_TEXT_CLEARANCE + "px");
        }
        System.out.println("K10b rule " + name + ": width " + rule.get("width") + ", colour " + rule.get("rule") + " on " + rule.get("behind") + ", contrast "
                           + rule.get("contrast") + ", text " + rule.get("textFromRule") + "px from the rule");
        return violations;
    }

    @Test
    public void testTheGroupRuleIsAtLeastTwoPixelsSolidVisibleAndTheTextDoesNotTouchIt()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);

            assertEquals(List.of(), this.ruleViolations(this.expectedColorModeName() + "-group@" + width));
        }
    }

    @Test
    public void testTheRuleCheckReportsAGroupWithoutARuleAndTextGluedToIt()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-section[data-level=\"3\"] { border-left-width: 1px !important; border-left-color: transparent !important; padding-left: 0 !important; }"));

        List<String> violations = this.ruleViolations("control");

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("px wide")),
                   "a thin rule is reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("contrast")),
                   "an invisible rule is reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("from the rule")),
                   "text touching the rule is reported: " + violations);
    }

    // ---- heading sizes

    private double computedFontSize(String selector)
    {
        Object size = this.page.locator(selector)
                               .first()
                               .evaluate("e => parseFloat(getComputedStyle(e).fontSize)");
        return ((Number) size).doubleValue();
    }

    private List<String> sizeViolations(int width)
    {
        double page = this.computedFontSize("main h1.react4j-page-title");
        double one = this.computedFontSize("main h2.react4j-section-title");
        double two = this.computedFontSize("main h3.react4j-section-title");
        double three = this.computedFontSize("main h4.react4j-section-title");
        double body = this.computedFontSize(LEVEL_1 + " > .react4j-section-body > .react4j-section-content > .react4j-section-item > p");
        String sizes = "page title " + page + "px, level 1 " + one + "px, level 2 " + two + "px, level 3 " + three + "px, body text " + body + "px at " + width;
        System.out.println("K10b sizes " + this.expectedColorModeName() + ": " + sizes);
        List<String> violations = new ArrayList<>();
        if (!(page > one))
        {
            violations.add("the page title is not over the level 1 heading: " + sizes);
        }
        if (!(one > two))
        {
            violations.add("the level 1 heading is not over the level 2 heading: " + sizes);
        }
        if (this.strictLevelTwoOverLevelThree() ? !(two > three) : !(two >= three))
        {
            violations.add("the level 2 heading is not " + (this.strictLevelTwoOverLevelThree() ? "over" : "at least") + " the level 3 heading: " + sizes);
        }
        if (!(three >= body))
        {
            violations.add("the level 3 heading is under the body text: " + sizes);
        }
        return violations;
    }

    @Test
    public void testHeadingSizesFallWithTheLevelAtDesktopAndPhoneWidth()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);

            assertEquals(List.of(), this.sizeViolations(width));
        }
    }

    @Test
    public void testTheSizeCheckReportsAnInvertedLevelTwoHeading()
    {
        this.openAt(DESKTOP_WIDTH);
        // the selectors out-rank the doubled-class hook rules of the Tabler sheet (0,2,0), so that the control acts on every preset
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main h3.react4j-section-title.react4j-section-title.react4j-section-title { font-size: 40px !important; }"
                                                                       + " main h4.react4j-section-title.react4j-section-title.react4j-section-title { font-size: 12px !important; }"));

        List<String> violations = this.sizeViolations(DESKTOP_WIDTH);

        assertFalse(violations.isEmpty(), "an oversized level 2 heading and an undersized level 3 heading must be reported");
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("level 1 heading is not over the level 2")),
                   violations.toString());
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("under the body text")),
                   violations.toString());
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
        assertTrue(number(edges, "minLeft") >= PHONE_MIN_EDGE_INSET, "the card is closer than " + PHONE_MIN_EDGE_INSET + " to the left edge: " + edges);
        assertTrue(number(edges, "minRightGap") >= PHONE_MIN_EDGE_INSET, "the card is closer than " + PHONE_MIN_EDGE_INSET + " to the right edge: " + edges);
        this.persistScreenshot(PHONE_WIDTH);
    }

    @Test
    public void testTheDesktopScreenshotIsWrittenAndTheColourModeIsTheExpectedOne() throws IOException
    {
        this.openAt(DESKTOP_WIDTH);

        String expectedColorMode = this.expectedColorMode();
        assertEquals(expectedColorMode, this.page.evaluate("document.documentElement.getAttribute('data-bs-theme')"));
        this.persistScreenshot(DESKTOP_WIDTH);
    }

    private String expectedColorModeName()
    {
        return this.expectedColorMode() == null ? "stock" : this.expectedThemeSheet() + "-" + this.expectedColorMode();
    }

    private void openAt(int width)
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
    }
}
