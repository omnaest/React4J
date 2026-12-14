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
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-372 K5: the empty state in a real browser, on the fixture of {@code SectionWalkingSkeletonUI} (profile {@code emptyStateFixture}: a Pumps section whose
 * content is an empty state with an ADD icon, a title, a text and an "Add pump" button). The sheet guard of the defect class "a Bootstrap utility class
 * React4J maps must produce its intended effect on every served sheet", on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through the attribute
 * {@code data-bs-theme}), at 1280 and at 400:
 * <ul>
 * <li>the icon is larger than the title and the title larger than the text (the hierarchy the component exists to draw);</li>
 * <li>the title is at least {@value #MIN_TITLE_TO_BODY}x the body's font size (Bootstrap's responsive font sizing shrinks the {@code fs-N} of the larger
 * sizes on a phone, so the floor is measured at both widths);</li>
 * <li>the muted text contrasts at least {@value #MIN_TEXT_CONTRAST}:1 with its surface;</li>
 * <li>the block is centred: the centre of every part of it is within {@value #CENTRE_TOLERANCE}px of the centre of its container.</li>
 * </ul>
 * Every limb has a negative control that shows the check can fail (testing P13).
 */
abstract class EmptyStateChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH        = 1280;
    static final int            PHONE_WIDTH          = 400;
    static final int            VIEWPORT_HEIGHT      = 900;
    static final double         MIN_TEXT_CONTRAST    = 4.5;
    static final double         MIN_TITLE_TO_BODY    = 1.15;
    static final double         CENTRE_TOLERANCE     = 1.0;

    private static final Path   SCREENSHOT_DIRECTORY = Paths.get("..", "..", "..", "docs", "emptystate");

    private static final String NO_MOTION_STYLE      = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                       + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS           = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static final String MEASURE_JS           = """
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
              const size = el => parseFloat(getComputedStyle(el).fontSize);
              const centre = el => { const r = el.getBoundingClientRect(); return r.left + r.width / 2; };
              const root = document.querySelector('main .react4j-empty-state');
              if (!root) { return null; }
              const icon = root.querySelector('.react4j-empty-state-icon'); const title = root.querySelector('.react4j-empty-state-title');
              const text = root.querySelector('.react4j-empty-state-text'); const action = root.querySelector('.react4j-empty-state-action');
              const container = root.parentElement; const containerCentre = centre(container);
              const parts = { icon: icon, title: title, text: text, action: action };
              const offsets = {}; Object.keys(parts).forEach(k => { offsets[k] = parts[k] ? centre(parts[k]) - containerCentre : null; });
              return { bodySize: size(document.body), iconSize: icon ? size(icon) : null, titleSize: title ? size(title) : null, textSize: text ? size(text) : null,
                textContrast: text ? ratioOf(text) : null, offsets: offsets, rootOffset: centre(root) - containerCentre }; }
            """;

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    /**
     * The stem of the screenshot files ({@code empty-modern-light}), or null for a sheet that gets none.
     */
    protected abstract String screenshotStem();

    /**
     * Colour modes to check besides the one the page is served in, each applied as {@code data-bs-theme} on the root element (stock Bootstrap has no dark page of
     * its own).
     */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    @Test
    public void testTheServedBundleHoldsTheEmptyStateContract()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        java.util.regex.Matcher bundle = java.util.regex.Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-empty-state-title fs-5 fw-semibold m-0", "react4j-empty-state-icon text-body-secondary fs-2"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> measure()
    {
        Object measured = this.page.evaluate(MEASURE_JS);
        assertTrue(measured != null, "the fixture holds no empty state inside main");
        return (Map<String, Object>) measured;
    }

    private static double number(Map<String, Object> map, String key)
    {
        return ((Number) map.get(key)).doubleValue();
    }

    private List<String> sizeViolations(String name)
    {
        Map<String, Object> measured = this.measure();
        double body = number(measured, "bodySize");
        double icon = number(measured, "iconSize");
        double title = number(measured, "titleSize");
        double text = number(measured, "textSize");
        List<String> violations = new ArrayList<>();
        if (!(icon > title))
        {
            violations.add(name + ": the icon is " + icon + "px, not larger than the title " + title + "px");
        }
        if (!(title > text))
        {
            violations.add(name + ": the title is " + title + "px, not larger than the text " + text + "px");
        }
        if (title < MIN_TITLE_TO_BODY * body)
        {
            violations.add(name + ": the title is " + title + "px, under " + MIN_TITLE_TO_BODY + "x the body " + body + "px");
        }
        System.out.println("K5 size " + name + ": icon " + icon + "px, title " + title + "px (" + title / body + "x body), text " + text + "px, body " + body + "px");
        return violations;
    }

    private List<String> contrastViolations(String name)
    {
        double contrast = number(this.measure(), "textContrast");
        System.out.println("K5 contrast " + name + ": text " + contrast);
        return contrast < MIN_TEXT_CONTRAST ? List.of(name + ": the muted text contrasts " + contrast + ":1 with its surface, under " + MIN_TEXT_CONTRAST + ":1")
                : List.of();
    }

    @SuppressWarnings("unchecked")
    private List<String> centreViolations(String name)
    {
        Map<String, Object> measured = this.measure();
        List<String> violations = new ArrayList<>();
        Map<String, Object> offsets = (Map<String, Object>) measured.get("offsets");
        if (Math.abs(number(measured, "rootOffset")) > CENTRE_TOLERANCE)
        {
            violations.add(name + ": the block is " + measured.get("rootOffset") + "px off the centre of its container");
        }
        for (Map.Entry<String, Object> part : offsets.entrySet())
        {
            if (part.getValue() == null)
            {
                violations.add(name + ": the " + part.getKey() + " is missing from the fixture");
            }
            else if (Math.abs(((Number) part.getValue()).doubleValue()) > CENTRE_TOLERANCE)
            {
                violations.add(name + ": the " + part.getKey() + " is " + part.getValue() + "px off the centre of its container");
            }
        }
        System.out.println("K5 centre " + name + ": " + offsets + ", block " + measured.get("rootOffset"));
        return violations;
    }

    @Test
    public void testTheIconOutSizesTheTitleTheTitleOutSizesTheTextAndTheTitleIsAtLeastOnePointOneFiveTimesTheBodyOnEveryWidthAndMode()
    {
        assertEquals(List.of(), this.checkEverywhere(this::sizeViolations));
    }

    @Test
    public void testTheMutedTextContrastsWithItsSurfaceOnEveryWidthAndMode()
    {
        assertEquals(List.of(), this.checkEverywhere(this::contrastViolations));
    }

    @Test
    public void testTheBlockAndEveryPartOfItAreCentredInTheirContainerOnEveryWidthAndMode()
    {
        assertEquals(List.of(), this.checkEverywhere(this::centreViolations));
    }

    @Test
    public void testTheActionIsARealButtonWithItsName()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(1, this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(SectionWalkingSkeletonUI.EMPTY_STATE_ACTION)
                                                                                        .setExact(true))
                                 .count());
    }

    // ---- negative controls

    @Test
    public void testTheSizeCheckReportsAnIconAndATitleThatDoNotOutSizeTheTextBelowThem()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-empty-state-icon { font-size: 0.5rem !important; }"
                                                                       + " .react4j-empty-state-title { font-size: 0.5rem !important; }"));

        List<String> violations = this.sizeViolations("control");

        for (String expected : List.of("not larger than the title", "not larger than the text", "x the body"))
        {
            assertTrue(violations.stream()
                                 .anyMatch(violation -> violation.contains(expected)),
                       "'" + expected + "' is reported: " + violations);
        }
    }

    @Test
    public void testTheSizeCheckReportsATitleAsLargeAsTheBodyAndAnIconSmallerThanTheTitle()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-empty-state-title { font-size: inherit !important; }"
                                                                       + " .react4j-empty-state-icon { font-size: inherit !important; }"));

        List<String> violations = this.sizeViolations("control");

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("under " + MIN_TITLE_TO_BODY + "x the body")),
                   "a title at the body size is reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("not larger than the title")),
                   "an icon not above the title is reported: " + violations);
    }

    @Test
    public void testTheContrastCheckReportsATextTheColourOfItsSurface()
    {
        this.openAt(DESKTOP_WIDTH);
        String surface = (String) this.page.evaluate("getComputedStyle(document.querySelector('main section.react4j-section')).backgroundColor");
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-empty-state-text { color: " + surface + " !important; }"));

        List<String> violations = this.contrastViolations("control");

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("under " + MIN_TEXT_CONTRAST)),
                   "the text is reported: " + violations);
    }

    @Test
    public void testTheCentreCheckReportsABlockWhoseItemsAreAlignedToTheStart()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-empty-state { align-items: flex-start !important; }"));

        List<String> violations = this.centreViolations("control");

        for (String part : List.of("the icon", "the title", "the text", "the action"))
        {
            assertTrue(violations.stream()
                                 .anyMatch(violation -> violation.contains(part + " is")),
                       part + " is reported: " + violations);
        }
    }

    @Test
    public void testTheCentreCheckReportsABlockThatIsNarrowerThanItsContainerAndStartAligned()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-empty-state { width: 50% !important; }"));

        List<String> violations = this.centreViolations("control");

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("the block is")),
                   "the off-centre block is reported: " + violations);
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
                violations.addAll(check.violations(this.expectedThemeSheet() + "-" + this.expectedColorMode() + (mode == null ? "" : "+" + mode) + "@" + width));
            }
        }
        return violations;
    }

    @FunctionalInterface
    private interface CheckAt
    {
        List<String> violations(String name);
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
