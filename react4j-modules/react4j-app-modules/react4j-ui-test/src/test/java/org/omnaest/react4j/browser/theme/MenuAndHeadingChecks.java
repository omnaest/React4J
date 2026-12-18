package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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

/**
 * Plan-410 L2: {@code Dropdown#withScrollableMenu} and {@code Heading#withVisualLevel} in a real browser, on the fixture of {@code SectionWalkingSkeletonUI}
 * (profile {@code menuHeadingFixture}), on MODERN, TABLER and stock Bootstrap. The guard of the defect classes "an overlay clipped by an ancestor's overflow" and
 * "a Bootstrap utility class React4J maps must produce its intended effect on every served sheet":
 * <ul>
 * <li>AC1.1, at 1280x800 (and, for the menu in a card, 400x900): a dropdown of 18 items with the option, standing in the page, in a card, and as NAV in a card.
 * Opened, its menu lies inside the viewport, scrolls inside itself, every edge midpoint is reachable ({@link OverlayProbes}), the last item can be scrolled to
 * inside the menu, is reachable and clicking it runs its handler. The control dropdown without the option has a menu that does NOT fit the viewport, so the probe
 * can fail;</li>
 * <li>AC4.1: the h1 with {@code withVisualLevel(H4)} is an {@code h1} and its computed font size equals that of a plain {@code h4} and differs from a plain
 * {@code h1}, measured on the computed style because Tabler redefines utilities.</li>
 * </ul>
 */
abstract class MenuAndHeadingChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH        = 1280;
    static final int            DESKTOP_MENU_HEIGHT  = 800;
    static final int            PHONE_WIDTH          = 400;
    static final int            PHONE_HEIGHT         = 900;
    static final String         LAST_ITEM            = String.format("Item %02d", SectionWalkingSkeletonUI.MENU_ITEM_COUNT);

    private static final Path   SCREENSHOT_DIRECTORY = Paths.get("..", "..", "..", "docs", "menuheading");
    private static final String NO_MOTION_STYLE      = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                       + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS           = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static final String MENU_FACTS_JS        = """
            e => { const s = getComputedStyle(e); const r = e.getBoundingClientRect();
              return { overflowY: s.overflowY, maxHeight: s.maxHeight, scrollHeight: e.scrollHeight, clientHeight: e.clientHeight,
                       top: r.top, bottom: r.bottom, viewportHeight: window.innerHeight }; }
            """;

    private static final String HEADING_FACTS_JS     = """
            texts => { const card = document.getElementById('%s');
              if (!card) { return null; }
              const find = (text, tags) => [...card.querySelectorAll(tags)].find(h => h.textContent.trim() === text);
              const facts = h => h ? { tag: h.tagName, className: h.className, fontSize: parseFloat(getComputedStyle(h).fontSize),
                                       fontWeight: getComputedStyle(h).fontWeight } : null;
              return { visual: facts(find(texts[0], 'h1,h2,h3,h4,h5,h6')), plainH4: facts(find(texts[1], 'h1,h2,h3,h4,h5,h6')),
                       plainH1: facts(find(texts[2], 'h1,h2,h3,h4,h5,h6')) }; }
            """.formatted(SectionWalkingSkeletonUI.HEADING_CARD_LOCATOR);

    protected abstract String expectedThemeSheet();

    /** The stem of the screenshot files ({@code menuheading-modern-light}). */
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
        assertTrue(script.contains("react4j-dropdown-scroll-menu"), "freshness: the served bundle lacks the scrolling menu hook, a stale bundle was served");
        String css = this.page.request()
                              .get(this.baseUrl() + "/css/custom.css")
                              .text();
        assertTrue(css.contains(".react4j-dropdown-scroll-menu > .dropdown-menu"), "freshness: the served custom.css lacks the scrolling menu rule");
    }

    private Locator toggle(String title)
    {
        return this.page.locator(".dropdown-toggle", new Page.LocatorOptions().setHasText(title))
                        .first();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> menuFacts(Locator menu)
    {
        return (Map<String, Object>) menu.evaluate(MENU_FACTS_JS);
    }

    private static double number(Map<String, Object> map, String key)
    {
        return ((Number) map.get(key)).doubleValue();
    }

    private Locator openMenu(String toggleTitle)
    {
        Locator toggle = this.toggle(toggleTitle);
        OverlayProbes.scrollToCenter(this.page, toggle);
        toggle.click();
        Locator menu = this.page.locator(".dropdown-menu.show");
        menu.waitFor(new Locator.WaitForOptions().setTimeout(10000));
        // popper positions after the first frames: wait until the menu holds still
        com.microsoft.playwright.Locator first = menu.locator(".dropdown-item")
                                                     .first();
        org.omnaest.react4j.test.BrowserSettleUtils.waitForStablePosition(first);
        return menu;
    }

    /**
     * AC1.1 for one menu: inside the viewport, scrolling inside itself, every edge midpoint reachable, the last item scrolled to, reachable and its handler runs.
     */
    private void assertAScrollingMenuIsUsable(String toggleTitle, int width, int height)
    {
        this.openAt(width, height);
        SectionWalkingSkeletonUI.forgetMenuChoice();
        Locator menu = this.openMenu(toggleTitle);

        OverlayProbes.assertInsideViewport(menu, "scrolling dropdown menu of '" + toggleTitle + "'");
        OverlayProbes.assertEveryEdgeMidpointReachable(menu, "scrolling dropdown menu of '" + toggleTitle + "'");
        Map<String, Object> facts = this.menuFacts(menu);
        System.out.println("L2 menu " + this.expectedThemeSheet() + "@" + width + "x" + height + " '" + toggleTitle + "': " + facts);
        assertTrue("auto".equals(facts.get("overflowY")) || "scroll".equals(facts.get("overflowY")), "the menu must scroll inside itself: " + facts);
        assertTrue(number(facts, "scrollHeight") > number(facts, "clientHeight"), "the 18 items must overflow the menu so that it scrolls: " + facts);
        assertTrue(number(facts, "bottom") <= number(facts, "viewportHeight") + 0.5, "the menu's bottom edge must be inside the viewport: " + facts);

        Locator last = menu.locator(".dropdown-item", new Locator.LocatorOptions().setHasText(LAST_ITEM))
                           .last();
        last.evaluate("e => e.scrollIntoView({block: 'nearest'})");
        org.omnaest.react4j.test.BrowserSettleUtils.waitForStablePosition(last);
        OverlayProbes.assertInsideViewport(last, "last item of the menu of '" + toggleTitle + "'");
        OverlayProbes.assertReachable(last, "last item of the menu of '" + toggleTitle + "'");
        OverlayProbes.assertEveryEdgeMidpointReachable(menu, "scrolling dropdown menu of '" + toggleTitle + "' after scrolling to its end");

        last.click();
        org.omnaest.react4j.test.BrowserSettleUtils.awaitCondition(this.page, "the handler of '" + LAST_ITEM + "' to record its choice",
                                                                   () -> SectionWalkingSkeletonUI.lastMenuChoice() != null, java.time.Duration.ofSeconds(10));
        assertEquals(LAST_ITEM, SectionWalkingSkeletonUI.lastMenuChoice(), "clicking the scrolled-to last item must run its handler");
    }

    @Test
    public void testAScrollingMenuStandingInThePageIsUsableAtDesktopSize()
    {
        this.assertAScrollingMenuIsUsable(SectionWalkingSkeletonUI.MENU_STANDALONE_TOGGLE, DESKTOP_WIDTH, DESKTOP_MENU_HEIGHT);
    }

    @Test
    public void testAScrollingMenuInACardIsUsableAtDesktopSize()
    {
        this.assertAScrollingMenuIsUsable(SectionWalkingSkeletonUI.MENU_IN_CARD_TOGGLE, DESKTOP_WIDTH, DESKTOP_MENU_HEIGHT);
    }

    @Test
    public void testAScrollingNavMenuInACardIsUsableAtDesktopSize()
    {
        this.assertAScrollingMenuIsUsable(SectionWalkingSkeletonUI.MENU_NAV_TOGGLE, DESKTOP_WIDTH, DESKTOP_MENU_HEIGHT);
    }

    @Test
    public void testAScrollingMenuInACardIsUsableAtPhoneSize()
    {
        this.assertAScrollingMenuIsUsable(SectionWalkingSkeletonUI.MENU_IN_CARD_TOGGLE, PHONE_WIDTH, PHONE_HEIGHT);
    }

    /**
     * Negative control: the same menu without the option does not fit the viewport (and does not scroll), so the probes above can fail.
     */
    @Test
    public void testTheMenuWithoutTheOptionDoesNotFitTheViewportWhichShowsTheProbesCanFail()
    {
        this.openAt(DESKTOP_WIDTH, DESKTOP_MENU_HEIGHT);
        Locator menu = this.openMenu(SectionWalkingSkeletonUI.MENU_PLAIN_TOGGLE);
        Map<String, Object> facts = this.menuFacts(menu);
        System.out.println("L2 control menu " + this.expectedThemeSheet() + "@1280x800: " + facts);

        boolean inside = number(facts, "top") >= -0.5 && number(facts, "bottom") <= number(facts, "viewportHeight") + 0.5;
        assertTrue(!inside, "the menu without the option must run off the screen, otherwise the viewport probe cannot fail: " + facts);
        assertEquals(number(facts, "scrollHeight"), number(facts, "clientHeight"), 0.5, "the menu without the option does not scroll inside itself: " + facts);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Map<String, Object>> headingFacts()
    {
        Object measured = this.page.evaluate(HEADING_FACTS_JS, List.of(SectionWalkingSkeletonUI.HEADING_VISUAL_TEXT, SectionWalkingSkeletonUI.HEADING_PLAIN_H4_TEXT,
                                                                       SectionWalkingSkeletonUI.HEADING_PLAIN_H1_TEXT));
        assertTrue(measured != null, "the fixture holds no card with the id " + SectionWalkingSkeletonUI.HEADING_CARD_LOCATOR);
        return (Map<String, Map<String, Object>>) measured;
    }

    /**
     * AC4.1: the element is h1, its computed font size equals that of a plain h4 on this sheet and differs from a plain h1. Measured on computed style, because Tabler
     * redefines utilities.
     */
    @Test
    public void testAnH1WithAVisualLevelOfH4IsAnH1DrawnAtTheSizeOfAnH4()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width, PHONE_HEIGHT);
            Map<String, Map<String, Object>> facts = this.headingFacts();
            System.out.println("L2 heading " + this.expectedThemeSheet() + "@" + width + ": " + facts);
            Map<String, Object> visual = facts.get("visual");
            Map<String, Object> plainH4 = facts.get("plainH4");
            Map<String, Object> plainH1 = facts.get("plainH1");

            assertEquals("H1", visual.get("tag"), "the element keeps its semantic level: " + visual);
            assertEquals("h4", visual.get("className"), "the element carries Bootstrap's class of the visual level: " + visual);
            assertEquals("H4", plainH4.get("tag"));
            assertEquals("H1", plainH1.get("tag"));
            assertEquals(number(plainH4, "fontSize"), number(visual, "fontSize"), 0.01,
                         "the visual h4 must be as large as a plain h4 on " + this.expectedThemeSheet() + " at " + width + ": " + facts);
            assertNotEquals(number(plainH1, "fontSize"), number(visual, "fontSize"), "the visual h4 must differ from a plain h1 on " + this.expectedThemeSheet()
                                                                                     + " at " + width + ": " + facts);
            assertEquals(plainH4.get("fontWeight"), visual.get("fontWeight"), "the weight follows the visual level as well: " + facts);
        }
    }

    @Test
    public void testScreenshots() throws IOException
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width, PHONE_HEIGHT);
            // the application scrolls inside its own frame: grow the viewport so that the whole page is in the picture
            this.page.setViewportSize(width, 2600);
            this.page.waitForFunction(SETTLED_JS);
            this.write(this.screenshotStem() + "-" + width + ".png", this.page.screenshot());

            this.openAt(width, width == DESKTOP_WIDTH ? 900 : PHONE_HEIGHT);
            this.openMenu(SectionWalkingSkeletonUI.MENU_IN_CARD_TOGGLE);
            this.write(this.screenshotStem() + "-" + width + "-menu-open.png", this.page.screenshot());
        }
    }

    private void write(String name, byte[] bytes) throws IOException
    {
        Path target = SCREENSHOT_DIRECTORY.resolve(name)
                                          .normalize();
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
        assertTrue(Files.size(target) > 3_000, "screenshot is suspiciously small: " + target);
    }

    void openAt(int width, int height)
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
