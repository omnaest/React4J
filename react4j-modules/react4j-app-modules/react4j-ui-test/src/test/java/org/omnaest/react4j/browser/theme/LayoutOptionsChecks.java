package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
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
 * Plan-410 L1: {@code Stack#withWrap} and {@code GridContainer.Cell#withVerticalAlignment} in a real browser, on the fixture of {@code SectionWalkingSkeletonUI}
 * (profile {@code layoutOptionsFixture}). The sheet guard of the defect class "a Bootstrap utility class React4J maps must produce its intended effect on every
 * served sheet", on MODERN, TABLER and stock Bootstrap:
 * <ul>
 * <li>AC2.1, at 400 wide: twelve badges in a horizontal stack with {@code withWrap(true)} sit on more than one line and neither the card body, the main
 * landmark nor the page scrolls or overflows sideways; the control stack without the option keeps one line and DOES overflow its card body (which shows the
 * probe can fail);</li>
 * <li>AC5.1, at 1280: a badge and a button, each in a cell with {@code withVerticalAlignment(BASELINE)}, have the baselines of their TEXT within
 * {@value #BASELINE_TOLERANCE}px (decision D-3 of plan-410: BASELINE aligns the first-line baseline of each cell, and a Bootstrap button's own text sits about
 * 2px off it because of {@code .btn vertical-align: middle}); the same row without the option is measured, printed as the before value and must be at least {@value #BASELINE_BEFORE_MIN}px (the control).</li>
 * </ul>
 * The baseline of a text is {@code top of the text's range rectangle + fontBoundingBoxAscent} of its computed font: the range rectangle of a text is its content
 * area, so this is the baseline of the glyphs and not a box edge.
 */
abstract class LayoutOptionsChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH        = 1280;
    static final int            PHONE_WIDTH          = 400;
    static final int            VIEWPORT_HEIGHT      = 900;
    static final double         BASELINE_TOLERANCE   = 2.5;
    /** The offset of the row that never asked, measured 9.6 to 10.0 px on the three sheets; the control must stay clearly above the tolerance. */
    static final double         BASELINE_BEFORE_MIN  = 8.0;

    private static final Path   SCREENSHOT_DIRECTORY = Paths.get("..", "..", "..", "docs", "layoutoptions");
    private static final String NO_MOTION_STYLE      = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                       + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS           = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    /** Overflow and line facts of one card holding a horizontal stack of badges. */
    private static final String MEASURE_STACK_JS     = """
            id => {
              const card = document.getElementById(id);
              if (!card) { return null; }
              const body = card.querySelector(':scope > .card-body');
              const stack = card.querySelector('.hstack, .d-flex');
              const badges = [...card.querySelectorAll('.badge')];
              const tops = new Set(badges.map(b => Math.round(b.getBoundingClientRect().top)));
              const main = document.querySelector('main');
              const root = document.scrollingElement;
              return { bodyScrollWidth: body.scrollWidth, bodyClientWidth: body.clientWidth,
                mainScrollWidth: main ? main.scrollWidth : 0, mainClientWidth: main ? main.clientWidth : 0,
                pageScrollWidth: root.scrollWidth, pageClientWidth: root.clientWidth,
                stackClasses: stack ? stack.className : null, stackFlexWrap: stack ? getComputedStyle(stack).flexWrap : null,
                badgeCount: badges.length, lines: tops.size, squeezedBadges: badges.filter(b => b.scrollWidth > b.clientWidth).length }; }
            """;

    /** The baseline of the first text node of an element, from the text's own range rectangle and the ascent of its computed font. */
    private static final String MEASURE_BASELINES_JS = """
            id => {
              const row = document.getElementById(id);
              if (!row) { return null; }
              const ctx = document.createElement('canvas').getContext('2d');
              const baselineOf = el => {
                const walker = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
                let node = walker.nextNode();
                while (node && !node.textContent.trim()) { node = walker.nextNode(); }
                if (!node) { return null; }
                const range = document.createRange(); range.selectNodeContents(node);
                const rect = range.getClientRects()[0];
                const cs = getComputedStyle(node.parentElement);
                ctx.font = cs.fontStyle + ' ' + cs.fontWeight + ' ' + cs.fontSize + ' ' + cs.fontFamily;
                const metrics = ctx.measureText(node.textContent.trim());
                return { text: node.textContent.trim(), baseline: rect.top + metrics.fontBoundingBoxAscent, fontSize: cs.fontSize }; };
              const cells = [...row.querySelectorAll('.column')];
              return { cells: cells.map(c => ({ alignSelf: getComputedStyle(c).alignSelf, classes: c.className })),
                badge: baselineOf(row.querySelector('.badge')), button: baselineOf(row.querySelector('button')) }; }
            """;

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    /** The stem of the screenshot files ({@code layout-modern-light}), or null for a sheet that gets none. */
    protected abstract String screenshotStem();

    @Test
    public void testTheServedBundleAndSheetHoldTheNewOptions()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        java.util.regex.Matcher bundle = java.util.regex.Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("flex-wrap", "align-self-baseline", "react4j-card-no-hscroll"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> measureStack(String locator)
    {
        Object measured = this.page.evaluate(MEASURE_STACK_JS, locator);
        assertTrue(measured != null, "the fixture holds no card with the id " + locator);
        return (Map<String, Object>) measured;
    }

    private static double number(Map<String, Object> map, String key)
    {
        return ((Number) map.get(key)).doubleValue();
    }

    /**
     * AC2.1: wrapping stack stays inside card and page and uses several lines; the control stack keeps one line and overflows its card body.
     */
    @Test
    public void testAWrappingStackOfBadgesStaysInsideItsCardAndThePageAtPhoneWidthAndTheControlOverflows()
    {
        this.openAt(PHONE_WIDTH);
        Map<String, Object> wrapped = this.measureStack(SectionWalkingSkeletonUI.WRAP_CARD_LOCATOR);
        Map<String, Object> control = this.measureStack(SectionWalkingSkeletonUI.PLAIN_ROW_CARD_LOCATOR);
        System.out.println("L1 wrap " + this.expectedThemeSheet() + "@400: wrapped " + wrapped + " | control " + control);

        assertEquals(SectionWalkingSkeletonUI.WRAP_BADGE_COUNT, ((Number) wrapped.get("badgeCount")).intValue(), "the wrapping stack holds every badge");
        assertEquals("wrap", wrapped.get("stackFlexWrap"), "computed flex-wrap of the wrapping stack, classes " + wrapped.get("stackClasses"));
        assertTrue(number(wrapped, "lines") > 1, "the badges must sit on more than one line, found " + wrapped.get("lines"));
        assertTrue(number(wrapped, "bodyScrollWidth") <= number(wrapped, "bodyClientWidth"),
                   "the card body must not overflow sideways: scrollWidth " + wrapped.get("bodyScrollWidth") + " clientWidth " + wrapped.get("bodyClientWidth"));
        assertTrue(number(wrapped, "mainScrollWidth") <= number(wrapped, "mainClientWidth"), "main overflows sideways: " + wrapped);
        assertTrue(number(wrapped, "pageScrollWidth") <= number(wrapped, "pageClientWidth"), "the page overflows sideways: " + wrapped);

        // negative control: the same stack without the option runs out of its card body on one line, so the probes above can fail
        assertEquals("nowrap", control.get("stackFlexWrap"), "the control stack keeps today's markup");
        assertEquals(1, ((Number) control.get("lines")).intValue(), "the control stack keeps its badges on one line");
        // MODERN and stock: the body is the scroller and overflows. TABLER: its .badge has overflow hidden, so the one-line row is squeezed instead and its text is
        // cut with an ellipsis (a silent loss the wrapping stack avoids); either way the row without the option does not fit, so the probes above can fail
        boolean overflowsItsBody = number(control, "bodyScrollWidth") > number(control, "bodyClientWidth");
        boolean squeezed = number(control, "squeezedBadges") > 0;
        assertTrue(overflowsItsBody || squeezed, "the control row must overflow its body or squeeze its badges, otherwise the probe cannot fail: " + control);
        assertEquals(0, ((Number) wrapped.get("squeezedBadges")).intValue(), "the wrapping stack keeps every badge whole: " + wrapped);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> measureBaselines(String locator)
    {
        Object measured = this.page.evaluate(MEASURE_BASELINES_JS, locator);
        assertTrue(measured != null, "the fixture holds no row with the id " + locator);
        return (Map<String, Object>) measured;
    }

    private static double baselineOffset(Map<String, Object> measured)
    {
        Map<String, Object> badge = (Map<String, Object>) measured.get("badge");
        Map<String, Object> button = (Map<String, Object>) measured.get("button");
        return Math.abs(number(badge, "baseline") - number(button, "baseline"));
    }

    /**
     * AC5.1: with BASELINE on both cells the text baselines of the badge and the button agree within a pixel; the row that never asked is the before value.
     */
    @Test
    public void testBadgeAndButtonTextShareABaselineWithTheOptionAndDoNotWithout()
    {
        this.openAt(DESKTOP_WIDTH);
        Map<String, Object> aligned = this.measureBaselines(SectionWalkingSkeletonUI.BASELINE_ROW_LOCATOR);
        Map<String, Object> plain = this.measureBaselines(SectionWalkingSkeletonUI.PLAIN_ALIGN_ROW_LOCATOR);
        double after = baselineOffset(aligned);
        double before = baselineOffset(plain);
        System.out.println("L1 baseline " + this.expectedThemeSheet() + "@1280: before (no option) " + before + "px, after (BASELINE) " + after + "px | aligned " + aligned
                           + " | plain " + plain);

        assertTrue(after <= BASELINE_TOLERANCE, "badge and button text baselines differ by " + after + "px with BASELINE, tolerance " + BASELINE_TOLERANCE + ": " + aligned);
        for (Object cell : (List<?>) aligned.get("cells"))
        {
            assertEquals("baseline", ((Map<?, ?>) cell).get("alignSelf"), "computed align-self of a BASELINE cell, classes " + ((Map<?, ?>) cell).get("classes"));
        }
        // negative control: without the option the offset is larger, so the probe can fail
        assertTrue(before >= BASELINE_BEFORE_MIN, "the row without the option must be off the baseline by at least " + BASELINE_BEFORE_MIN + "px (before value " + before + "px): " + plain);
    }

    @Test
    public void testScreenshots() throws IOException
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
