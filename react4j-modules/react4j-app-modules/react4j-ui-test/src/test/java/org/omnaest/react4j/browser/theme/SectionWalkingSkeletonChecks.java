package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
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
 * Plan-372 K10a, AC3, AC5 and AC6: the walking skeleton screen ({@link SectionWalkingSkeletonUI}, a page "Create your vault" stated as sections only) in a real
 * browser, as the user sees it. The subclass supplies the Spring context (profile {@value SectionWalkingSkeletonUI#PROFILE} plus a colour mode and a preset);
 * each of them runs these checks.
 * <ul>
 * <li>Freshness first (testing P12): the SERVED script bundle must hold the section contract, because a green build can leave a stale bundle that every
 * check below would then pass against.</li>
 * <li>The markup the section contract promises: two sections, each a region labelled by its own {@code h2}; ids unique and every id reference resolving
 * ({@link DomIdProbe}, by the browser's own resolution); one {@code main}, one {@code h1}.</li>
 * <li>The computed layout ({@link SectionLayoutProbe}): inner padding, the gap between the blocks of a section, no text touching the boundary; the form
 * of the second section really holds two password fields, the acknowledgement and the primary button; the header action sits in the header.</li>
 * <li>At phone width nothing scrolls sideways and the sections keep their distance from both window edges.</li>
 * </ul>
 * The screenshots (light desktop and phone, and the same in dark where the subclass is dark) are written to {@code docs/sections} of the React4J repository
 * (outside {@code target}) after the checks passed, under neutral names.
 */
abstract class SectionWalkingSkeletonChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH               = 1280;
    static final int            PHONE_WIDTH                 = 400;
    static final int            VIEWPORT_HEIGHT             = 900;
    static final double         PHONE_MIN_EDGE_INSET        = 16.0;
    static final double         MIN_SECTION_OVER_BODY       = 1.15;
    static final double         MIN_PAGE_OVER_SECTION       = 1.2;
    /** Bootstrap's responsive font sizing shrinks the Page title (fs-3: 28px to 23.2px) but not the Section heading (fs-5: 20px) at 400px, so 1.2x cannot hold there on the MODERN sheet (1.16) */
    static final double         MIN_PAGE_OVER_SECTION_PHONE = 1.15;

    private static final String NO_MOTION_STYLE             = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                              + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS                  = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";
    private static final Path   SCREENSHOT_DIRECTORY        = Paths.get("..", "..", "..", "docs", "sections");

    private static final String EDGES_JS                    = "(() => { const sections = Array.from(document.querySelectorAll('main section.react4j-section'));"
                                                              + " const rects = sections.map(s => s.getBoundingClientRect());"
                                                              + " const root = document.documentElement;"
                                                              + " return { viewportWidth: window.innerWidth, documentScrollWidth: root.scrollWidth, documentClientWidth: root.clientWidth,"
                                                              + " bodyFullScrollWidth: document.querySelector('.body-full').scrollWidth, bodyFullClientWidth: document.querySelector('.body-full').clientWidth,"
                                                              + " minLeft: Math.min(...rects.map(r => r.left)), minRightGap: Math.min(...rects.map(r => window.innerWidth - r.right)) }; })()";

    /**
     * The name of the stylesheet link the served head must carry for this preset
     */
    protected abstract String expectedThemeSheet();

    /**
     * The expected {@code data-bs-theme} of the page
     */
    protected abstract String expectedColorMode();

    /**
     * The file name stem of the screenshots, for example {@code section-modern-light}; {@code -1280.png} and {@code -400.png} are appended
     */
    protected abstract String screenshotStem();

    @Test
    public void testTheServedBundleHoldsTheSectionContract()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-section card", "react4j-section-body card-body p-3 p-md-4", "react4j-section-content vstack ", "contentGap:\"gap-3\"", "react4j-section-item",
                                    "fs-5 fw-semibold m-0 p-0"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    @Test
    public void testTheScreenIsTwoLabelledSectionsInsideOnePageWithOneH1()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(1, this.page.locator("main")
                                 .count(),
                     "exactly one main landmark");
        assertEquals(1, this.page.locator("h1")
                                 .count(),
                     "exactly one h1");
        assertEquals(SectionWalkingSkeletonUI.TITLE, this.page.locator("h1")
                                                              .innerText());
        assertEquals(List.of(SectionWalkingSkeletonUI.ABOUT_TITLE, SectionWalkingSkeletonUI.PASSWORD_TITLE),
                     this.page.locator("main .react4j-page-content > section.react4j-section > .card-body > header h2")
                              .allInnerTexts(),
                     "two sections, each headed by an h2, directly in the page content");
        assertEquals(List.of("1", "1"), this.page.locator("main section.react4j-section")
                                                 .evaluateAll("sections => sections.map(s => s.getAttribute('data-level'))"),
                     "both are level 1");
        assertEquals(this.page.locator("main section.react4j-section h2")
                              .evaluateAll("hs => hs.map(h => h.id)"),
                     this.page.locator("main section.react4j-section")
                              .evaluateAll("ss => ss.map(s => s.getAttribute('aria-labelledby'))"),
                     "each section is labelled by the heading of its own header");
    }

    @Test
    public void testHeadingIdsAreUniqueAndEveryIdReferenceResolves()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page), "no id occurs twice");
        assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "every aria-labelledby, aria-controls, aria-describedby and label for resolves");
        assertEquals(2, this.page.locator("main section[aria-labelledby]")
                                 .count());
    }

    @Test
    public void testTheSectionsHaveTheirPaddingAndTheirGapAtDesktopAndPhoneWidth() throws IOException
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);

            assertEquals(List.of(), SectionLayoutProbe.violations(SectionLayoutProbe.measure(this.page, ".react4j-page-content > section.react4j-section:nth-child(1)",
                                                                                             ".react4j-section-item"),
                                                                  "about@" + width));
            assertEquals(List.of(), SectionLayoutProbe.violations(SectionLayoutProbe.measure(this.page, ".react4j-page-content > section.react4j-section:nth-child(2)",
                                                                                             ".react4j-section-item form"),
                                                                  "password@" + width));
        }
    }

    @Test
    public void testThePasswordSectionHoldsTheFormAndTheHeaderActionAndTheAboutSectionHoldsTheText()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(2, this.page.locator("main section.react4j-section:nth-child(2) input[type=password]")
                                 .count(),
                     "two password fields");
        assertEquals(1, this.page.locator("main section.react4j-section:nth-child(2) input[type=checkbox]")
                                 .count(),
                     "the acknowledgement");
        assertEquals(1, this.page.locator("main section.react4j-section:nth-child(2) form button.btn-primary")
                                 .count(),
                     "one primary button");
        assertEquals(List.of(SectionWalkingSkeletonUI.ACTION_NAME), this.page.locator("main section.react4j-section:nth-child(2) header .react4j-section-actions button")
                                                                             .allInnerTexts(),
                     "the action is in the header row");
        assertEquals(List.of(SectionWalkingSkeletonUI.ABOUT_FIRST, SectionWalkingSkeletonUI.ABOUT_SECOND),
                     this.page.locator("main section.react4j-section:nth-child(1) .react4j-section-item")
                              .allInnerTexts(),
                     "each explanatory text is a block of its own, none merged into the next");
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testAtPhoneWidthNothingScrollsSidewaysAndTheSectionsKeepTheirDistanceFromBothEdges() throws IOException
    {
        this.openAt(PHONE_WIDTH);

        Map<String, Object> edges = (Map<String, Object>) this.page.evaluate(EDGES_JS);
        assertTrue(number(edges, "documentScrollWidth") <= number(edges, "documentClientWidth"),
                   "the document scrolls sideways: " + edges);
        assertTrue(number(edges, "bodyFullScrollWidth") <= number(edges, "bodyFullClientWidth"), "the body scrolls sideways: " + edges);
        assertTrue(number(edges, "minLeft") >= PHONE_MIN_EDGE_INSET, "a section is closer than " + PHONE_MIN_EDGE_INSET + " to the left edge: " + edges);
        assertTrue(number(edges, "minRightGap") >= PHONE_MIN_EDGE_INSET, "a section is closer than " + PHONE_MIN_EDGE_INSET + " to the right edge: " + edges);
        this.persistScreenshot(this.screenshotStem() + "-" + PHONE_WIDTH + ".png");
    }

    @Test
    public void testTheDesktopScreenshotIsWrittenAndTheColourModeIsTheExpectedOne() throws IOException
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(this.expectedColorMode(), this.page.evaluate("document.documentElement.getAttribute('data-bs-theme')"));
        this.persistScreenshot(this.screenshotStem() + "-" + DESKTOP_WIDTH + ".png");
    }

    /**
     * The heading hierarchy, as computed font sizes at both widths (plan-372 K10a corrective round): Page title over Section heading over body text, the
     * Section heading at least {@value #MIN_SECTION_OVER_BODY} times the body and the Page title at least {@value #MIN_PAGE_OVER_SECTION} times the Section
     * heading. Tabler redefines Bootstrap's {@code fs-N} scale, which inverted it there (12px heading under 14px text).
     */
    @Test
    public void testPageTitleOverSectionHeadingOverBodyTextAsComputedFontSizesAtDesktopAndPhoneWidth()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);

            double pageTitle = this.computedFontSize("main h1.react4j-page-title");
            double sectionHeading = this.computedFontSize("main section.react4j-section:nth-child(1) h2.react4j-section-title");
            double bodyText = this.computedFontSize("main section.react4j-section:nth-child(1) .react4j-section-item");
            String sizes = "page title " + pageTitle + "px, section heading " + sectionHeading + "px, body text " + bodyText + "px at " + width;

            assertTrue(pageTitle > sectionHeading && sectionHeading > bodyText, "the hierarchy is inverted: " + sizes);
            assertTrue(sectionHeading >= MIN_SECTION_OVER_BODY * bodyText, "the section heading is under " + MIN_SECTION_OVER_BODY + "x the body text: " + sizes);
            double minPageOverSection = width == DESKTOP_WIDTH ? MIN_PAGE_OVER_SECTION : MIN_PAGE_OVER_SECTION_PHONE;
            assertTrue(pageTitle >= minPageOverSection * sectionHeading, "the page title is under " + minPageOverSection + "x the section heading: " + sizes);
        }
    }

    private double computedFontSize(String selector)
    {
        Object size = this.page.locator(selector)
                               .first()
                               .evaluate("e => parseFloat(getComputedStyle(e).fontSize)");
        return ((Number) size).doubleValue();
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

    private void persistScreenshot(String fileName) throws IOException
    {
        Path target = SCREENSHOT_DIRECTORY.resolve(fileName)
                                          .normalize();
        Files.createDirectories(target.getParent());
        byte[] png = this.page.screenshot(new Page.ScreenshotOptions().setFullPage(true)
                                                                      .setAnimations(ScreenshotAnimations.DISABLED)
                                                                      .setCaret(ScreenshotCaret.HIDE));
        Files.write(target, png);
        assertTrue(Files.size(target) > 3_000, "screenshot is suspiciously small: " + target);
    }
}
