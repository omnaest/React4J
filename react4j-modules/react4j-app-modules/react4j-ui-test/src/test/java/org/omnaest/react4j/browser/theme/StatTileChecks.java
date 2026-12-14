package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;

/**
 * Plan-372 K1: the stat tile in a real browser, on the tones fixture of {@code SectionWalkingSkeletonUI} (profile {@code statTileTonesFixture}: one complete tile per
 * {@code StatTile.Tone}). The sheet guard of the defect class "a Bootstrap utility class React4J maps must produce its intended effect on every served sheet", on
 * MODERN, TABLER and stock Bootstrap, light and dark (stock dark through the attribute {@code data-bs-theme}), at 1280 and at 400:
 * <ul>
 * <li>the value's font size is at least {@value #MIN_VALUE_TO_BODY}x the body's and at most the Page title's (the hierarchy the section guard protects), and the
 * label's is below the body's;</li>
 * <li>per tone, the caption and the icon contrast at least {@value #MIN_TEXT_CONTRAST}:1 with the surface of the tile.</li>
 * </ul>
 * Every limb has a negative control that shows the check can fail (testing P13). The equal height of the tiles of a row is checked on the roles dashboard, whose
 * tiles differ in content ({@code SectionRolesChecks}).
 */
abstract class StatTileChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH      = 1280;
    static final int            PHONE_WIDTH        = 400;
    static final int            VIEWPORT_HEIGHT    = 900;
    static final double         MIN_TEXT_CONTRAST  = 4.5;
    static final double         MIN_VALUE_TO_BODY  = 1.4;
    static final int            TONES              = 5;

    private static final String NO_MOTION_STYLE    = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                     + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS         = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static final String TILES_JS           = """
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
              const bodySize = size(document.body); const title = document.querySelector('h1.react4j-page-title'); const titleSize = title ? size(title) : null;
              return Array.from(document.querySelectorAll('main .react4j-stat-tile')).map(tile => {
                const caption = tile.querySelector('.react4j-stat-tile-caption'); const icon = tile.querySelector('i.fas');
                const label = tile.querySelector('.react4j-stat-tile-label'); const value = tile.querySelector('.react4j-stat-tile-value');
                return { label: label ? label.textContent : null, captionContrast: caption ? ratioOf(caption) : null, iconContrast: icon ? ratioOf(icon) : null,
                  valueSize: value ? size(value) : null, labelSize: label ? size(label) : null, bodySize: bodySize, titleSize: titleSize }; }); }
            """;

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    /**
     * Colour modes to check besides the one the page is served in, each applied as {@code data-bs-theme} on the root element (stock Bootstrap has no dark page of
     * its own).
     */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    @Test
    public void testTheServedBundleHoldsTheStatTileContract()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        java.util.regex.Matcher bundle = java.util.regex.Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-stat-tile card h-100", "react4j-stat-tile-value fs-3 fw-semibold lh-sm m-0", "text-success-emphasis", "lead react4j-text-lead"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> tiles()
    {
        return (List<Map<String, Object>>) this.page.evaluate(TILES_JS);
    }

    private static double number(Map<String, Object> map, String key)
    {
        return ((Number) map.get(key)).doubleValue();
    }

    private List<String> sizeViolations(String name)
    {
        List<String> violations = new ArrayList<>();
        List<Map<String, Object>> tiles = this.tiles();
        if (tiles.size() != TONES)
        {
            violations.add(name + ": " + tiles.size() + " tiles found, not " + TONES);
        }
        for (Map<String, Object> tile : tiles)
        {
            double body = number(tile, "bodySize");
            double value = number(tile, "valueSize");
            double label = number(tile, "labelSize");
            if (value < MIN_VALUE_TO_BODY * body)
            {
                violations.add(name + " " + tile.get("label") + ": the value is " + value + "px, under " + MIN_VALUE_TO_BODY + "x the body " + body + "px");
            }
            double title = number(tile, "titleSize");
            if (value > title)
            {
                violations.add(name + " " + tile.get("label") + ": the value is " + value + "px, above the Page title " + title + "px");
            }
            if (!(label < body))
            {
                violations.add(name + " " + tile.get("label") + ": the label is " + label + "px, not below the body " + body + "px");
            }
            System.out.println("K1 size " + name + " " + tile.get("label") + ": value " + value + "px (" + value / body + "x), page title " + title + "px, label " + label + "px, body " + body + "px");
        }
        return violations;
    }

    private List<String> contrastViolations(String name)
    {
        List<String> violations = new ArrayList<>();
        List<Map<String, Object>> tiles = this.tiles();
        if (tiles.size() != TONES)
        {
            violations.add(name + ": " + tiles.size() + " tiles found, not " + TONES);
        }
        for (Map<String, Object> tile : tiles)
        {
            for (String key : List.of("captionContrast", "iconContrast"))
            {
                if (tile.get(key) == null)
                {
                    violations.add(name + " " + tile.get("label") + ": no " + key + " measured");
                }
                else if (number(tile, key) < MIN_TEXT_CONTRAST)
                {
                    violations.add(name + " " + tile.get("label") + ": " + key + " " + tile.get(key) + " is under " + MIN_TEXT_CONTRAST + ":1");
                }
            }
            System.out.println("K1 contrast " + name + " " + tile.get("label") + ": caption " + tile.get("captionContrast") + ", icon " + tile.get("iconContrast"));
        }
        return violations;
    }

    @Test
    public void testTheValueStandsOutWithoutExceedingThePageTitleAndTheLabelIsSmallerThanTheBodyOnEveryWidthAndMode()
    {
        assertEquals(List.of(), this.checkEverywhere(this::sizeViolations));
    }

    @Test
    public void testTheCaptionAndTheIconOfEveryToneContrastWithTheTileSurfaceOnEveryWidthAndMode()
    {
        assertEquals(List.of(), this.checkEverywhere(this::contrastViolations));
    }

    @Test
    public void testTheSizeCheckReportsAValueThatDoesNotStandOutAndALabelAsLargeAsTheBody()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-stat-tile-value { font-size: 1rem !important; } .react4j-stat-tile-label { font-size: 2rem !important; }"));

        List<String> violations = this.sizeViolations("control");

        for (String expected : List.of("under " + MIN_VALUE_TO_BODY + "x the body", "not below the body"))
        {
            assertTrue(violations.stream()
                                 .anyMatch(violation -> violation.contains(expected)),
                       "'" + expected + "' is reported: " + violations);
        }
    }

    @Test
    public void testTheSizeCheckReportsAValueLargerThanThePageTitle()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-stat-tile-value { font-size: 3rem !important; }"));

        List<String> violations = this.sizeViolations("control");

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("above the Page title")), "a value above the Page title is reported: " + violations);
    }

    @Test
    public void testTheContrastCheckReportsACaptionAndAnIconTheColourOfTheirSurface()
    {
        this.openAt(DESKTOP_WIDTH);
        String surface = (String) this.page.evaluate("getComputedStyle(document.querySelector('main .react4j-stat-tile')).backgroundColor");
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-stat-tile-caption, .react4j-stat-tile i { color: " + surface + " !important; }"));

        List<String> violations = this.contrastViolations("control");

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("captionContrast") && violation.contains("is under")), "the caption is reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.contains("iconContrast") && violation.contains("is under")), "the icon is reported: " + violations);
    }

    @Test
    public void testTheToneColoursReachOnlyTheCaptionAndTheIconAndEachToneHasItsOwn()
    {
        this.openAt(DESKTOP_WIDTH);

        @SuppressWarnings("unchecked")
        List<List<String>> colours = (List<List<String>>) this.page.evaluate("""
                () => Array.from(document.querySelectorAll('main .react4j-stat-tile')).map(tile => [
                  getComputedStyle(tile.querySelector('.react4j-stat-tile-caption')).color, getComputedStyle(tile.querySelector('i.fas')).color,
                  getComputedStyle(tile.querySelector('.react4j-stat-tile-value')).color, getComputedStyle(tile.querySelector('.react4j-stat-tile-label')).color])
                """);

        assertEquals(TONES, colours.size());
        for (List<String> tile : colours)
        {
            assertEquals(tile.get(0), tile.get(1), "caption and icon of a tile share the tone colour: " + tile);
            assertEquals(colours.get(0)
                                .get(2),
                         tile.get(2), "the value never takes the tone: " + tile);
            assertEquals(colours.get(0)
                                .get(3),
                         tile.get(3), "the label never takes the tone: " + tile);
        }
        assertEquals(TONES, colours.stream()
                                   .map(tile -> tile.get(0))
                                   .distinct()
                                   .count(),
                     "five tones, five caption colours: " + colours);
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
