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
import org.omnaest.react4j.PageWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-372 B1, acceptance criterion 9: the walking skeleton screen ({@link PageWalkingSkeletonUI}) in a real browser, as the user sees it. The subclass
 * supplies the Spring context (profile {@value PageWalkingSkeletonUI#PROFILE} plus a colour mode and a preset); each of them runs these checks.
 * <ul>
 * <li>Freshness first (testing P12): the SERVED stylesheet and the SERVED script bundle must hold the page contract. A green build can leave a stale
 * bundle that the browser tests then pass against, so every other check is meaningless until the served assets are shown to be the new ones.</li>
 * <li>Box arithmetic on {@code getBoundingClientRect}, never a screenshot comparison: at desktop width the page is centred in its scroll container, at most
 * 640px wide and the form is 24px or more from the left edge of the window; at phone width the form keeps 16px or more from both edges and nothing
 * scrolls sideways.</li>
 * <li>A permanent negative control: the same probe, run with the page rules neutralised by an injected style, must report the violations, so that
 * a probe which cannot fail is noticed.</li>
 * <li>The landmarks: exactly one {@code main}, holding the page, and the {@code h1} is the title.</li>
 * </ul>
 * The screenshots are written to {@code docs/theme-screenshots/page} of the React4J repository (outside {@code target}), after the checks passed.
 */
abstract class PageWalkingSkeletonChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH              = 1280;
    static final int            PHONE_WIDTH                = 400;
    static final int            VIEWPORT_HEIGHT            = 900;

    private static final double SUBTITLE_MIN_GAP_REM       = 0.25;
    private static final double SUBTITLE_MAX_GAP_REM       = 0.5;
    private static final double FORM_MIN_GAP_REM           = 0.75;
    private static final double BUTTON_ALIGNMENT_TOLERANCE = 1.0;
    private static final double EPSILON                    = 0.01;

    private static final String MEASURE_HEADER_JS          = "(() => {"
                                                             + " const rem = parseFloat(getComputedStyle(document.documentElement).fontSize);"
                                                             + " const title = document.querySelector('.react4j-page-header .react4j-page-title').getBoundingClientRect();"
                                                             + " const subtitle = document.querySelector('.react4j-page-header .react4j-page-subtitle').getBoundingClientRect();"
                                                             + " return { rem: rem, gap: subtitle.top - title.bottom }; })()";
    private static final String NO_MOTION_STYLE            = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                             + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS                 = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";
    private static final Path   SCREENSHOT_DIRECTORY       = Paths.get("..", "..", "..", "docs", "theme-screenshots", "page");

    /**
     * The name of the stylesheet link the served head must carry for this preset
     */
    protected abstract String expectedThemeSheet();

    /**
     * The expected {@code data-bs-theme} of the page
     */
    protected abstract String expectedColorMode();

    /**
     * The file name of the desktop screenshot below {@code docs/theme-screenshots/page}
     */
    protected abstract String desktopScreenshotName();

    /**
     * The file name of the phone screenshot, or {@code null} when this class writes none
     */
    protected String phoneScreenshotName()
    {
        return null;
    }

    @Test
    public void testTheServedStylesheetAndScriptBundleHoldThePageContract()
    {
        PageLayoutProbe.assertServedAssetsHoldThePageContract(this.page, this.baseUrl(), this.fetchServedIndexHtml(), this.expectedThemeSheet());
    }

    @Test
    public void testTheDesktopPageIsCentredNarrowAndTheFormKeepsItsDistanceFromTheWindowEdge() throws IOException
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(List.of(), this.desktopViolations(this.measure()));
        assertEquals(this.expectedColorMode(), this.htmlColorMode());
        this.persistScreenshot(this.desktopScreenshotName());
    }

    @Test
    public void testThePhoneFormKeepsItsDistanceFromBothEdgesAndNothingScrollsSideways() throws IOException
    {
        this.openAt(PHONE_WIDTH);

        assertEquals(List.of(), this.phoneViolations(this.measure()));
        if (this.phoneScreenshotName() != null)
        {
            this.persistScreenshot(this.phoneScreenshotName());
        }
    }

    @Test
    public void testExactlyOneMainHoldsThePageAndTheH1IsTheTitle()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(1, this.page.locator("main")
                                 .count(),
                     "exactly one main landmark");
        assertEquals(1, this.page.locator("main .react4j-page")
                                 .count(),
                     "the page is inside the main landmark");
        assertEquals(1, this.page.locator("h1")
                                 .count(),
                     "exactly one h1");
        assertEquals(PageWalkingSkeletonUI.TITLE, this.page.locator("h1")
                                                           .innerText());
        assertEquals(1, this.page.locator("main .react4j-page h1.react4j-page-title")
                                 .count(),
                     "the h1 is the page title inside the page");
        assertTrue(this.page.getByLabel(PageWalkingSkeletonUI.PASSWORD_LABEL)
                            .isVisible(),
                   "the password field is reachable by its label");
    }

    /**
     * Negative control (testing P13): the probes above are the same ones used here, with the page rules switched off by an injected style. They must now
     * report each violation they exist to catch; if this test is green while the checks above are green, the probes can tell.
     */
    @Test
    public void testTheProbesReportTheViolationsWhenThePageRulesAreNeutralised()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(PageLayoutProbe.NEUTRALISE_PAGE_RULES));
        List<String> desktop = this.desktopViolations(this.measure());
        assertTrue(desktop.stream()
                          .anyMatch(violation -> violation.startsWith("page width")),
                   "a page without its max width must be reported wider than 640px: " + desktop);
        assertTrue(desktop.stream()
                          .anyMatch(violation -> violation.startsWith("form left")),
                   "a page without its padding must be reported touching the window edge: "
                                                                                     + desktop);

        this.openAt(PHONE_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(PageLayoutProbe.NEUTRALISE_PAGE_RULES));
        List<String> phone = this.phoneViolations(this.measure());
        assertTrue(phone.stream()
                        .anyMatch(violation -> violation.startsWith("form left")),
                   "a phone page without padding must be reported at the left edge: " + phone);
        assertTrue(phone.stream()
                        .anyMatch(violation -> violation.startsWith("form right")),
                   "a phone page without padding must be reported at the right edge: " + phone);
    }

    /**
     * Plan-372 B1d, AC1: the header reads as a header, not as two lines glued together. Measured on the real boxes of the title and the subtitle.
     */
    @Test
    public void testTheSubtitleSitsAQuarterToHalfARemBelowTheTitleAtDesktopAndPhoneWidth()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);

            assertEquals(List.of(), this.headerViolations(), "at width " + width);
        }
    }

    /**
     * Plan-372 B1d, AC2: every Form inside the page content has room between its rows, and its button starts where its input starts.
     */
    @Test
    public void testEveryFormInsideThePageHasRowGapsAndTheButtonAlignsWithTheInputAtDesktopAndPhoneWidth()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);

            assertEquals(List.of(), this.formViolations(), "at width " + width);
        }
    }

    /**
     * Negative control (testing P13) for the two checks above: with this slice's rules reverted by an injected style, the same probes must report each
     * violation they exist to catch. The reverting style is written against the selectors of the rules under test; the red run of these checks against the
     * CSS as it was before the slice is the independent evidence.
     */
    @Test
    public void testTheSpacingProbesReportTheViolationsWhenTheSpacingRulesAreReverted()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(PageLayoutProbe.REVERT_SPACING_RULES));

        List<String> header = this.headerViolations();
        assertTrue(header.stream()
                         .anyMatch(violation -> violation.startsWith("subtitle gap")),
                   "a subtitle glued to the title must be reported: " + header);
        List<String> form = this.formViolations();
        assertTrue(form.stream()
                       .anyMatch(violation -> violation.startsWith("input to button gap")),
                   "a button glued to the input must be reported: " + form);
        assertTrue(form.stream()
                       .anyMatch(violation -> violation.startsWith("button left offset")),
                   "a button indented against the input must be reported: " + form);
        assertTrue(form.stream()
                       .anyMatch(violation -> violation.startsWith("row gap")),
                   "rows without a gap must be reported: " + form);
    }

    private List<String> headerViolations()
    {
        @SuppressWarnings("unchecked")
        Map<String, Object> boxes = (Map<String, Object>) this.page.evaluate(MEASURE_HEADER_JS);
        double rem = number(boxes, "rem");
        double gap = number(boxes, "gap");
        List<String> violations = new ArrayList<>();
        if (gap < SUBTITLE_MIN_GAP_REM * rem - EPSILON || gap > SUBTITLE_MAX_GAP_REM * rem + EPSILON)
        {
            violations.add("subtitle gap " + gap + "px is outside " + SUBTITLE_MIN_GAP_REM + "rem to " + SUBTITLE_MAX_GAP_REM + "rem (1rem = " + rem + "px)");
        }
        return violations;
    }

    private List<String> formViolations()
    {
        Locator forms = this.page.locator(".react4j-page-content form");
        assertTrue(forms.count() > 0, "the page content holds a form");
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < forms.count(); index++)
        {
            FormGeometryProbe probe = FormGeometryProbe.measure(forms.nth(index));
            double minimum = FORM_MIN_GAP_REM * probe.rem();
            if (probe.inputToButtonGap() < minimum - EPSILON)
            {
                violations.add("input to button gap " + probe.inputToButtonGap() + "px is below " + minimum + "px in " + probe);
            }
            if (Math.abs(probe.buttonLeftOffset()) > BUTTON_ALIGNMENT_TOLERANCE)
            {
                violations.add("button left offset " + probe.buttonLeftOffset() + "px differs from the input's left edge by more than "
                               + BUTTON_ALIGNMENT_TOLERANCE + "px in " + probe);
            }
            for (Number rowGap : probe.rowGaps())
            {
                if (rowGap.doubleValue() < minimum - EPSILON)
                {
                    violations.add("row gap " + rowGap + "px is below " + minimum + "px in " + probe);
                }
            }
        }
        return violations;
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

    private Map<String, Object> measure()
    {
        return PageLayoutProbe.measure(this.page);
    }

    private static double number(Map<String, Object> boxes, String key)
    {
        return PageLayoutProbe.number(boxes, key);
    }

    private List<String> desktopViolations(Map<String, Object> boxes)
    {
        return PageLayoutProbe.desktopViolations(boxes);
    }

    private List<String> phoneViolations(Map<String, Object> boxes)
    {
        return PageLayoutProbe.phoneViolations(boxes);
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

    private String htmlColorMode()
    {
        return (String) this.page.evaluate("document.documentElement.getAttribute('data-bs-theme')");
    }
}
